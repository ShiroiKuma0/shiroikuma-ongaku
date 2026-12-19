package app.simple.felicity.shiroikuma

import android.content.Context
import android.os.SystemClock
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.repository.database.instances.AudioDatabase
import app.simple.felicity.repository.repositories.LrcRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Fork (白い熊 音楽): timed lyrics for every song of the library that has none. First the
 * library is looked through for the songs without lyrics of their own — no file beside them
 * and none in their tags; then one song after the other is asked of every source that is
 * switched on. A version is taken only when it is timed, as long as the song, and — from the
 * sources that search loosely — carries the song's title; where there is none, text without
 * times is taken under the same conditions. A song with lyrics is never touched. Left out are
 * the songs marked as having no lyrics, and those nothing was found for in the last 30 days.
 *
 * It runs in a scope of its own, so that the page that started it can be left; its state is
 * [state], which the progress page and the row on the UI page show.
 */
object SkLyricsBatch {

    enum class Phase { IDLE, SCANNING, ASKING, SAVING, DONE }

    enum class Outcome { FOUND, NOT_FOUND, FAILED }

    /** [plain] says the version saved has no times; [key] is the song's name in the lists of the preferences. */
    data class Recent(val title: String, val outcome: Outcome, val source: String?, val plain: Boolean, val key: String)

    data class State(
            val running: Boolean = false,
            val phase: Phase = Phase.IDLE,
            /** Songs looked at, and the size of the library, while the songs without lyrics are sought. */
            val scanned: Int = 0,
            val library: Int = 0,
            val done: Int = 0,
            val total: Int = 0,
            /** Songs without lyrics that are left out: marked as having none, and not found lately. */
            val marked: Int = 0,
            val remembered: Int = 0,
            val found: Int = 0,
            val notFound: Int = 0,
            val failed: Int = 0,
            val title: String = "",
            val artist: String = "",
            val recent: List<Recent> = emptyList(),
            /** Milliseconds spent asking so far; with [done] it gives the time for one song. */
            val askedMs: Long = 0L,
            val finished: Boolean = false)

    private const val PAUSE_MS = 400L
    private const val KEEP_RECENT = 6

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState

    fun isRunning(): Boolean = job?.isActive == true

    fun stop() {
        job?.cancel()
        job = null
        mutableState.value = mutableState.value.copy(running = false, phase = Phase.DONE, finished = true)
    }

    /** [askAgain] forgets first which songs nothing was found for lately, so that they are asked again. */
    fun start(context: Context, askAgain: Boolean = false) {
        if (isRunning()) return
        if (askAgain) ShiroikumaPreferences.clearLyricsNotFound()
        val app = context.applicationContext
        mutableState.value = State(running = true, phase = Phase.SCANNING)
        SkLyricsBatchService.start(app)
        job = scope.launch {
            val repository = LrcRepository(app)
            val library = AudioDatabase.getInstance(app).audioDao()?.getAllAudioList().orEmpty().filter { it.uri != null }
            val songs = ArrayList<app.simple.felicity.repository.models.Audio>()
            val never = ShiroikumaPreferences.lyricsNever()
            val notFound = ShiroikumaPreferences.lyricsNotFoundRecently()
            var marked = 0
            var remembered = 0
            library.forEachIndexed { at, song ->
                if (!isActive) return@launch
                if (!repository.hasOwnLyrics(song.uri!!)) {
                    when (ShiroikumaPreferences.lyricsKey(song.artist, song.title ?: song.name, song.duration)) {
                        in never -> marked++
                        in notFound -> remembered++
                        else -> songs.add(song)
                    }
                }
                if (at % 8 == 0 || at == library.lastIndex) {
                    mutableState.value = State(running = true, phase = Phase.SCANNING, scanned = at + 1,
                                               library = library.size, total = songs.size,
                                               marked = marked, remembered = remembered)
                }
            }

            var current = State(running = true, phase = Phase.ASKING, scanned = library.size, library = library.size,
                                total = songs.size, marked = marked, remembered = remembered)
            mutableState.value = current
            val began = SystemClock.elapsedRealtime()
            for (song in songs) {
                if (!isActive) return@launch
                val title = song.title?.takeIf { it.isNotBlank() } ?: song.name.orEmpty()
                current = current.copy(phase = Phase.ASKING, title = title, artist = song.artist.orEmpty())
                mutableState.value = current
                val key = ShiroikumaPreferences.lyricsKey(song.artist, song.title ?: song.name, song.duration)
                var outcome = Outcome.NOT_FOUND
                var source: String? = null
                var untimed = false
                if (title.isNotBlank()) {
                    val result = repository.searchAllSources(
                            title, song.artist.orEmpty(), song.duration,
                            netEase = ShiroikumaPreferences.isLyricsNetEaseEnabled(),
                            kugou = ShiroikumaPreferences.isLyricsKugouEnabled(),
                            includePlain = true)
                    val version = result.getOrNull()?.let {
                        LrcRepository.pickUnattended(it, title, song.duration / 1000.0)
                    }
                    val lyrics = version?.syncedLyrics
                    if (result.isFailure) {
                        outcome = Outcome.FAILED
                    } else if (!lyrics.isNullOrBlank()) {
                        mutableState.value = current.copy(phase = Phase.SAVING)
                        if (repository.saveLrcToFile(lyrics, song.uri!!).isSuccess) {
                            outcome = Outcome.FOUND
                            source = version.sourceName
                        } else {
                            outcome = Outcome.FAILED
                        }
                    } else {
                        // Nothing timed: text without times is better than nothing.
                        val fallback = result.getOrNull()?.let {
                            LrcRepository.pickUnattendedPlain(it, title, song.duration / 1000.0)
                        }
                        val text = fallback?.plainLyrics
                        if (!text.isNullOrBlank()) {
                            mutableState.value = current.copy(phase = Phase.SAVING)
                            if (repository.saveTxtToFile(text, song.uri!!).isSuccess) {
                                outcome = Outcome.FOUND
                                source = fallback.sourceName
                                untimed = true
                            } else {
                                outcome = Outcome.FAILED
                            }
                        }
                    }
                }
                if (outcome == Outcome.NOT_FOUND) ShiroikumaPreferences.markLyricsNotFound(key)
                current = current.copy(
                        done = current.done + 1,
                        found = current.found + (if (outcome == Outcome.FOUND) 1 else 0),
                        notFound = current.notFound + (if (outcome == Outcome.NOT_FOUND) 1 else 0),
                        failed = current.failed + (if (outcome == Outcome.FAILED) 1 else 0),
                        recent = (listOf(Recent(title, outcome, source, untimed, key)) + current.recent).take(KEEP_RECENT),
                        askedMs = SystemClock.elapsedRealtime() - began)
                mutableState.value = current
                delay(PAUSE_MS)
            }
            mutableState.value = current.copy(running = false, phase = Phase.DONE, title = "", artist = "", finished = true)
        }
    }
}
