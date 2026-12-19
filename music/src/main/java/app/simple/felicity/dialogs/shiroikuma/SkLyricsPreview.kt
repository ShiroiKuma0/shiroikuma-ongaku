package app.simple.felicity.dialogs.shiroikuma

import android.content.res.ColorStateList
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import app.simple.felicity.R
import app.simple.felicity.decorations.lrc.model.LrcData
import app.simple.felicity.decorations.lrc.parser.LrcParser
import app.simple.felicity.decorations.lrc.parser.TxtParser
import app.simple.felicity.decorations.lrc.view.FelicityLrcView
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.engine.managers.MediaPlaybackManager
import app.simple.felicity.preferences.LyricsPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.repository.models.LrcLibResponse
import app.simple.felicity.repository.repositories.LrcRepository
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Fork (白い熊 音楽): the versions of a song's lyrics, tried one after the other before one is
 * saved. A page over the whole screen: at the top the way to the previous and the next
 * version, then what the song has on file and what this version is, the version running
 * against the song, and the song's own controls — play and pause, back and forth, the
 * position — so that a version can be judged where it matters. 「Use this one」 saves it;
 * nothing is written before that.
 */
object SkLyricsPreview {

    private const val TICK_MS = 200L
    private const val STEP_MS = 10_000L
    private val TIMED = Regex("\\[\\d{1,2}:\\d{2}[.:]\\d{2,3}]")

    private fun parse(text: String?): LrcData? = try {
        if (text.isNullOrBlank()) null else LrcParser().parse(text).takeIf { !it.isEmpty }
    } catch (_: Exception) {
        null
    }

    private fun parsePlain(text: String?): LrcData? = try {
        if (text.isNullOrBlank()) null else TxtParser().parse(text).takeIf { !it.isEmpty }
    } catch (_: Exception) {
        null
    }

    private fun sourceColor(source: String): Int = SkScreen.role(when (source) {
        LrcLibResponse.SOURCE_NETEASE -> ShiroikumaPreferences.MENU_ICON_SHARE
        LrcLibResponse.SOURCE_KUGOU -> ShiroikumaPreferences.MENU_ICON_WRITE
        else -> ShiroikumaPreferences.MENU_ICON_CONNECT
    })

    fun show(fragment: Fragment, versions: List<LrcLibResponse>, start: Int, onUse: (LrcLibResponse) -> Unit) {
        val context = fragment.context ?: return
        if (versions.isEmpty()) return
        val dp = { v: Int -> SkDialogChrome.dp(context, v) }
        val accent = SkDialogChrome.accentColor()
        val dim = SkDialogChrome.secondaryTextColor()
        var index = start.coerceIn(0, versions.lastIndex)
        var onFile: String? = null

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }

        // The top: previous, where we are, next.
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val place = SkDialogChrome.text(context, "", 16F, TypeFaceTextView.BOLD, accent).apply { gravity = Gravity.CENTER }
        val source = SkDialogChrome.text(context, "", 12F, TypeFaceTextView.BOLD).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }
        val middle = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(place)
            addView(source, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(3)
            })
        }

        // The card: the song, what it has on file, what this version is.
        val card = SkScreen.card(context)
        val title = SkDialogChrome.text(context, "", 19F, TypeFaceTextView.BOLD, accent)
        val artist = SkDialogChrome.text(context, "", 13F, TypeFaceTextView.REGULAR, dim).apply { setPadding(0, dp(1), 0, dp(6)) }
        val (fileRow, fileValue) = SkScreen.line(context, R.drawable.ic_file_info,
                                                 SkScreen.role(ShiroikumaPreferences.MENU_ICON_PERSON), context.getString(R.string.sk_lyrics_on_file))
        val (versionRow, versionValue) = SkScreen.line(context, R.drawable.ic_cloud,
                                                       SkScreen.role(ShiroikumaPreferences.MENU_ICON_CONNECT), context.getString(R.string.sk_lyrics_this_version))
        val (lengthRow, lengthValue) = SkScreen.line(context, R.drawable.ic_time,
                                                     SkScreen.role(ShiroikumaPreferences.MENU_ICON_SHARE), context.getString(R.string.duration))
        card.addView(title)
        card.addView(artist)
        card.addView(fileRow)
        card.addView(versionRow)
        card.addView(lengthRow)

        val lyrics = FelicityLrcView(context).apply {
            val size = LyricsPreferences.getLrcTextSize()
            setTextSizes(size, size * 1.2F)
            setFadeLength(FelicityLrcView.DEFAULT_FADE_LENGTH / 2)
            setEmptyText(context.getString(R.string.no_lyrics_found))
        }

        // The song's own controls.
        val position = SkDialogChrome.text(context, "", 12F, TypeFaceTextView.BOLD, accent)
        val length = SkDialogChrome.text(context, "", 12F, TypeFaceTextView.REGULAR, dim)
        var seeking = false
        val seek = SeekBar(context).apply {
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(dim)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) position.text = DateUtils.formatElapsedTime(progress / 1000L)
                }

                override fun onStartTrackingTouch(bar: SeekBar) {
                    seeking = true
                }

                override fun onStopTrackingTouch(bar: SeekBar) {
                    seeking = false
                    MediaPlaybackManager.seekTo(bar.progress.toLong())
                    lyrics.updateTime(bar.progress.toLong())
                }
            })
        }
        val timeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(position)
            addView(seek, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
            addView(length)
        }
        fun jump(by: Long) {
            val to = (MediaPlaybackManager.getSeekPosition() + by).coerceIn(0L, MediaPlaybackManager.getDuration().coerceAtLeast(0L))
            MediaPlaybackManager.seekTo(to)
            lyrics.updateTime(to)
        }
        val play = SkScreen.roundButton(context, R.drawable.ic_play, 60, main = true) {
            if (MediaPlaybackManager.isPlaying()) MediaPlaybackManager.pause() else MediaPlaybackManager.play()
        }
        val transport = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(8))
            addView(SkScreen.roundButton(context, R.drawable.ic_fast_rewind, 44) { jump(-STEP_MS) })
            addView(play)
            addView(SkScreen.roundButton(context, R.drawable.ic_fast_forward, 44) { jump(STEP_MS) })
        }

        val dialog = SkScreen.dialog(context, root)

        fun describe(text: String?, data: LrcData?): String = when {
            text.isNullOrBlank() -> context.getString(R.string.sk_lyrics_on_file_none)
            else -> listOf(
                    context.getString(if (TIMED.containsMatchIn(text)) R.string.synced else R.string.sk_lyrics_plain),
                    context.getString(R.string.sk_lyrics_lines, data?.entries?.size ?: text.lines().count { it.isNotBlank() })
            ).joinToString(" · ")
        }

        fun bind() {
            val version = versions[index]
            val untimed = version.syncedLyrics.isNullOrBlank()
            val text = if (untimed) version.plainLyrics else version.syncedLyrics
            val data = if (untimed) parsePlain(text) else parse(text)
            place.text = "${index + 1} / ${versions.size}"
            val color = sourceColor(version.sourceName)
            source.text = version.sourceName
            source.setTextColor(color)
            source.background = SkScreen.outline(context, color, 100)
            title.text = version.trackName
            artist.text = listOfNotNull(version.artistName.takeIf { it.isNotBlank() },
                                        version.albumName?.takeIf { it.isNotBlank() }).joinToString(" · ")
            val same = onFile != null && !untimed && onFile?.trim() == version.syncedLyrics?.trim()
            fileValue.text = if (same) context.getString(R.string.sk_lyrics_same) else describe(onFile, parse(onFile))
            // A version without times is the lesser one: its line says so, in the warning orange.
            versionValue.text = if (untimed) context.getString(R.string.sk_lyrics_untimed_long, data?.entries?.size ?: 0)
                                else describe(text, data)
            versionValue.setTextColor(if (untimed) SkScreen.role(ShiroikumaPreferences.MENU_ICON_SHARE)
                                      else SkDialogChrome.textColor())
            val song = MediaPlaybackManager.getDuration()
            val apart = (version.duration - song / 1000.0).roundToInt()
            lengthValue.text = DateUtils.formatElapsedTime(version.duration.toLong()) +
                    (if (song > 0L && apart != 0) " (${if (apart > 0) "+" else "−"}${abs(apart)} s)" else "")
            lyrics.reset()
            if (data != null) lyrics.setLrcData(data, MediaPlaybackManager.getSeekPosition()) else lyrics.setEmptyLrcData()
        }

        val previous = SkDialogChrome.pill(context, "‹ " + context.getString(R.string.sk_lyrics_previous)) {
            index = (index - 1 + versions.size) % versions.size
            bind()
        }
        val next = SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_next) + " ›") {
            index = (index + 1) % versions.size
            bind()
        }
        top.addView(previous)
        top.addView(middle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        top.addView(next)

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            addView(SkDialogChrome.pill(context, context.getString(R.string.cancel)) { dialog.dismiss() })
            addView(View(context), LinearLayout.LayoutParams(dp(10), 1))
            addView(SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_use), main = true) {
                dialog.dismiss()
                onUse(versions[index])
            })
        }

        root.addView(top)
        root.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })
        root.addView(lyrics, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F).apply {
            topMargin = dp(6)
        })
        root.addView(timeRow)
        root.addView(transport)
        root.addView(buttons)
        if (versions.size < 2) {
            previous.visibility = View.INVISIBLE
            next.visibility = View.INVISIBLE
        }

        // The version follows the song for as long as the page is open.
        val handler = Handler(Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                val at = MediaPlaybackManager.getSeekPosition()
                val whole = MediaPlaybackManager.getDuration().coerceAtLeast(0L)
                if (!seeking) {
                    seek.max = whole.toInt()
                    seek.progress = at.toInt()
                    position.text = DateUtils.formatElapsedTime(at / 1000L)
                    lyrics.updateTime(at)
                }
                length.text = DateUtils.formatElapsedTime(whole / 1000L)
                play.setImageResource(if (MediaPlaybackManager.isPlaying()) R.drawable.ic_pause else R.drawable.ic_play)
                handler.postDelayed(this, TICK_MS)
            }
        }
        dialog.setOnShowListener { handler.post(tick) }
        dialog.setOnDismissListener { handler.removeCallbacks(tick) }

        bind()
        dialog.show()

        // What the song has on file is read beside; the card is filled in when it is known.
        val uri = MediaPlaybackManager.getCurrentSong()?.uri
        if (uri != null) {
            fragment.viewLifecycleOwner.lifecycleScope.launch {
                onFile = LrcRepository(context.applicationContext).readLrcSidecar(uri)
                if (dialog.isShowing) bind()
            }
        }
    }
}
