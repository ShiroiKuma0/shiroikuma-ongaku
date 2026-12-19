package app.simple.felicity.activities

import android.app.SearchManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.app.ShareCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import app.simple.felicity.R
import app.simple.felicity.callbacks.MiniPlayerCallbacks
import app.simple.felicity.core.singletons.AppOrientation
import app.simple.felicity.crash.CrashReporter
import app.simple.felicity.databinding.ActivityMainBinding
import app.simple.felicity.databinding.DialogDeleteSongBinding
import app.simple.felicity.databinding.DialogSelectionMenuBinding
import app.simple.felicity.decorations.miniplayer.MiniPlayer
import app.simple.felicity.decorations.miniplayer.MiniPlayerItem
import app.simple.felicity.decorations.popups.SimpleDialog
import app.simple.felicity.decorations.typeface.TypeFace
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.decorations.utils.PermissionUtils.isPostNotificationsPermissionGranted
import app.simple.felicity.decorations.utils.PermissionUtils.isReadMediaAudioPermissionGranted
import app.simple.felicity.decorations.utils.PermissionUtils.isSAFAccessGranted
import app.simple.felicity.dialogs.app.VolumeKnob
import app.simple.felicity.shiroikuma.SkVolumeSwipe
import app.simple.felicity.dialogs.app.VolumeKnob.Companion.showVolumeKnob
import app.simple.felicity.dialogs.playlists.AddMultipleToPlaylistDialog.Companion.showAddMultipleToPlaylistDialog
import app.simple.felicity.dialogs.shiroikuma.SkDirectoryGrantDialog
import app.simple.felicity.dialogs.shiroikuma.SkPendingRestoreDialog
import app.simple.felicity.engine.managers.MediaPlaybackManager
import app.simple.felicity.engine.managers.PlaybackStateManager
import app.simple.felicity.engine.usb.UsbDacDriver
import app.simple.felicity.extensions.activities.BaseActivity
import app.simple.felicity.extensions.fragments.BasePlayerFragment
import app.simple.felicity.extensions.fragments.MediaFragment
import app.simple.felicity.extensions.fragments.ScopedFragment
import app.simple.felicity.glide.util.AudioCoverUtils.loadArtIntoBitmap
import app.simple.felicity.interfaces.MiniPlayerPolicy
import app.simple.felicity.managers.LyricsManager
import app.simple.felicity.preferences.AppearancePreferences
import app.simple.felicity.preferences.AudioPreferences
import app.simple.felicity.preferences.LibraryPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.preferences.ShufflePreferences
import app.simple.felicity.preferences.TrialPreferences
import app.simple.felicity.preferences.UserInterfacePreferences
import app.simple.felicity.repository.constants.MediaConstants
import app.simple.felicity.repository.database.instances.AudioDatabase
import app.simple.felicity.repository.loader.LibraryScanState
import app.simple.felicity.repository.managers.SelectionManager
import app.simple.felicity.repository.models.Audio
import app.simple.felicity.repository.repositories.AudioRepository
import app.simple.felicity.repository.repositories.LrcRepository
import app.simple.felicity.repository.services.AudioDatabaseService
import app.simple.felicity.repository.utils.AudioUtils.getProperArtists
import app.simple.felicity.repository.utils.AudioUtils.getProperTitle
import app.simple.felicity.shared.utils.ConditionUtils.invert
import app.simple.felicity.shared.utils.ConditionUtils.isNotNull
import app.simple.felicity.shared.utils.ConditionUtils.isNull
import app.simple.felicity.shared.utils.UnitUtils.dpToPx
import app.simple.felicity.shiroikuma.SkBackup
import app.simple.felicity.theme.managers.ThemeManager
import app.simple.felicity.ui.home.ArtFlowHome
import app.simple.felicity.ui.home.Dashboard
import app.simple.felicity.ui.home.SimpleHome
import app.simple.felicity.ui.home.TiledHome
import app.simple.felicity.ui.launcher.Setup
import app.simple.felicity.ui.launcher.TrialExpired
import app.simple.felicity.ui.panels.Selections
import app.simple.felicity.ui.player.CarouselPlayer
import app.simple.felicity.ui.player.PlayerFaded
import app.simple.felicity.ui.player.SimplePlayer
import app.simple.felicity.utils.SkFlash
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : BaseActivity(), MiniPlayerCallbacks {

    private lateinit var binding: ActivityMainBinding

    /**
     * The central lyrics' coordinator. Injected here so we can ask it to do a
     * re-lookup whenever the app comes back to the foreground and the current
     * song still has no lyrics — handy when the user manually dropped an .lrc
     * file into the right directory while Felicity was in the background.
     */
    @Inject
    lateinit var lyricsManager: LyricsManager

    @Inject
    lateinit var audioRepository: AudioRepository

    private var isFirstLaunch = true

    /** Ensures the DAC launch-pulse only runs once, on the first resume. */
    private var dacPulseDone = false

    /**
     * Fork (白い熊 音楽 UI): true once the activity has been stopped, i.e. the app really went
     * away rather than merely being covered by a dialog or a permission prompt. Only a return
     * from that counts as "launching the app" for the auto-player below.
     */
    private var wasBackgrounded = false

    /** Fork (白い熊 音楽 UI): true until the first [onResume], which is a launch just as much. */
    private var isFirstLaunchResume = true

    /**
     * Fork (白い熊 音楽 UI): armed while the app is entering the foreground, so a playback start
     * that lands a beat later — the 自由作業盤 shortcut fires its play op and the launch at the
     * same moment — still opens the player. Disarmed the moment the player opens, when the app
     * stops, or once the arm window expires, so playing from the mini player later on never
     * yanks the user off the page they are on.
     */
    private var autoPlayerArmed = false

    private val autoPlayerHandler = Handler(Looper.getMainLooper())

    private val autoPlayerDisarm = Runnable { autoPlayerArmed = false }

    /**
     * Fork (白い熊 音楽 UI): while armed, look again a few times. Launch and play op sent at the
     * very same instant (seen on 2026-12-02) can deliver "playing" before the screen is resumed
     * and armed, and then no further event comes to open the player — the music played over the
     * home panel.
     */
    private var autoPlayerRetries = 0
    private val autoPlayerRetry = object : Runnable {
        override fun run() {
            if (!autoPlayerArmed) return
            openPlayerIfPlaying()
            if (autoPlayerArmed && ++autoPlayerRetries < AUTO_PLAYER_RETRY_COUNT) {
                autoPlayerHandler.postDelayed(this, AUTO_PLAYER_RETRY_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        /**
         * Initialize the crash reporter to intercept uncaught exceptions
         */
        CrashReporter(applicationContext).initialize()

        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyMiniPlayerResponsiveLayout(UserInterfacePreferences.getMiniplayerWidth())

        binding.miniPlayer.callbacks = object : MiniPlayer.Callbacks {
            override fun onPageSelected(position: Int, fromUser: Boolean) {
                // Only forward to MediaPlaybackManager when the swipe originated from the
                // user.  Programmatic setCurrentItem calls (fromUser = false) must
                // be ignored; otherwise the position feedback loop causes the wrong
                // song to be played.
                if (fromUser) {
                    MediaPlaybackManager.updatePosition(position)
                }
            }

            override fun onLoadArt(position: Int, payload: Any?, setBitmap: (Bitmap?) -> Unit) {
                if (payload is Audio) {
                    loadArtIntoBitmap(payload, setBitmap)
                }
            }

            override fun onPlayPauseClick() {
                // Restart the service if it died while the app was in the foreground,
                // then perform the play/pause action once the connection is back.
                ensureServiceRunning {
                    MediaPlaybackManager.flipState()
                }
            }

            override fun onItemClick(position: Int) {
                val topFragment = supportFragmentManager.fragments.lastOrNull() as? ScopedFragment
                if (topFragment.isNotNull()) {
                    // Already looking at a player — there is nothing to navigate to.
                    if (topFragment is BasePlayerFragment) return

                    // A player is very often already sitting in the back stack: the user
                    // opened the lyrics panel, the queue, the equalizer… from it. Walking
                    // back to that instance restores the exact player they came from.
                    // Pushing a fresh player instead would stack a second one on top, and
                    // then Back would keep bouncing between the same two screens forever.
                    val playerEntry = findPlayerBackStackEntry()
                    if (playerEntry != null) {
                        supportFragmentManager.popBackStack(playerEntry.id, 0)
                        return
                    }

                    val player = openPlayerForCurrentPreference()
                    topFragment?.openFragment(player, BasePlayerFragment.TAG)
                }
            }
        }

        // Seek via long-press drag on the miniplayer
        binding.miniPlayer.seekListener = { fraction ->
            val duration = MediaPlaybackManager.getDuration()

            if (duration > 0L) {
                MediaPlaybackManager.seekTo((fraction * duration).toLong())
            }
        }

        if (savedInstanceState.isNull()) {
            // Cold start: push the miniplayer off-screen immediately so it is not
            // visible before the song queue and themes are fully restored.
            // onStateReady() will reveal it once everything is ready.
            binding.miniPlayer.hide(animated = false)
            setHomePanel()

            startAudioDatabaseService()
        }

        lifecycleScope.launch {
            MediaPlaybackManager.songSeekPositionFlow.collect { position ->
                // Skip external updates while the user is scrubbing to avoid
                // the flow fighting the touch handler and causing jitter.
                if (binding.miniPlayer.isSeeking) return@collect
                val duration = MediaPlaybackManager.getDuration()
                if (duration > 0L) {
                    // animate = false: snap directly for real-time ticks; no tween lag.
                    binding.miniPlayer.setProgress(
                            fraction = position.toFloat() / duration.toFloat(),
                            animate = false
                    )
                }
            }
        }

        lifecycleScope.launch {
            MediaPlaybackManager.songPositionFlow.collect { position ->
                val currentPagerItem = binding.miniPlayer.currentItem
                if (currentPagerItem != position) {
                    binding.miniPlayer.setCurrentItem(
                            position = position,
                            // Smooth scroll if the new position is within 5 items of the current position
                            smoothScroll = false)
                }
            }
        }

        lifecycleScope.launch {
            MediaPlaybackManager.songListFlow.collect { songs ->
                val items = songs.map { audio ->
                    MiniPlayerItem(
                            title = audio.getProperTitle(),
                            artist = audio.getProperArtists(),
                            payload = audio
                    )
                }

                binding.miniPlayer.setItems(items)
                val songPosition = MediaPlaybackManager.getCurrentSongPosition()
                binding.miniPlayer.setCurrentItem(
                        if (songPosition < songs.size) songPosition else 0,
                        smoothScroll = false
                )

                val duration = MediaPlaybackManager.getDuration()
                val seekPosition = MediaPlaybackManager.getSeekPosition()

                if (duration > 0L) {
                    binding.miniPlayer.setProgress(seekPosition.toFloat() / duration.toFloat(), animate = false)
                } else {
                    binding.miniPlayer.setProgress(0f)
                }
            }
        }

        lifecycleScope.launch {
            MediaPlaybackManager.playbackStateFlow.collect { state ->
                when (state) {
                    MediaConstants.PLAYBACK_PLAYING -> {
                        binding.miniPlayer.setPlaying(true)
                        // Fork (白い熊 音楽 UI): playback that starts right after the app was
                        // opened (the 自由作業盤 shortcut) still lands on the player.
                        openPlayerIfPlaying()
                    }
                    MediaConstants.PLAYBACK_PAUSED -> binding.miniPlayer.setPlaying(false)
                }
                // Fork (白い熊 音楽 UI): keep the screen awake while music plays (settable).
                updateKeepScreenOn()
            }
        }

        lifecycleScope.launch {
            MediaPlaybackManager.shutdownAppFlow.collect {
                finishAndRemoveTask()
            }
        }

        // Watch the selection basket — when songs pile in, show the action bar above the card.
        // When the basket empties, tuck it away again so things look clean.
        lifecycleScope.launch {
            SelectionManager.selectedAudios.collect { selected ->
                updateActionBar(selected)
                binding.selectionCount.setSelectedSongsSize(selected.size)
            }
        }

        // Keep the action bar perfectly above the mini player by mirroring its
        // translationY every frame. This runs before every draw, so they always
        // move as one unit — no manual syncing needed anywhere else.
        binding.root.viewTreeObserver.addOnPreDrawListener {
            binding.miniPlayerActionBar.translationY = binding.miniPlayer.translationY
            positionLibraryStatus()
            true
        }

        // Fork (白い熊, 2026-09-10): the library status pill — "scanning — 楽曲 n/m" and a
        // restore waiting for that scan. A restored copy used to open on an empty home screen and
        // sit silent for the minutes a full scan takes, indistinguishable from a broken one.
        styleLibraryStatus()
        binding.skLibraryStatus.setOnClickListener {
            // The pill is also the door to the waiting room — tap to see and settle the items.
            if (SkBackup.pending.value?.isEmpty == false) SkPendingRestoreDialog.show(supportFragmentManager)
        }
        lifecycleScope.launch(Dispatchers.IO) { SkBackup.refreshPending(applicationContext) }
        lifecycleScope.launch {
            combine(LibraryScanState.state, SkBackup.pending) { scan, pending -> scan to pending }
                .collect { (scan, pending) -> updateLibraryStatus(scan, pending) }
        }
        lifecycleScope.launch {
            SkBackup.applied.collect { done ->
                SkFlash.show(this@MainActivity, getString(R.string.sk_status_applied, done.favorites, done.playlists, done.songs), long = true)
            }
        }

        // Reposition the action bar whenever the mini player's layout changes —
        // this handles both the initial placement AND nav-bar inset updates.
        binding.miniPlayer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val lp = binding.miniPlayer.layoutParams as? ViewGroup.MarginLayoutParams
            val totalMiniPlayerSpace = binding.miniPlayer.height + (lp?.bottomMargin ?: 0)
            val gap = dpToPx(4f).toInt()
            val alp = binding.miniPlayerActionBar.layoutParams as? ViewGroup.MarginLayoutParams
            if (alp != null && alp.bottomMargin != totalMiniPlayerSpace + gap) {
                alp.bottomMargin = totalMiniPlayerSpace + gap
                binding.miniPlayerActionBar.requestLayout()
            }
        }

        // Wire up the three action bar buttons — delete, share, and the three-dots more menu.
        // HighlightImageButton automatically handles its own icon tinting, so no manual tint needed.
        binding.actionDelete.setOnClickListener {
            deleteSelectedSongs()
        }

        binding.actionShare.setOnClickListener {
            shareSelectedAudios(SelectionManager.selectedAudios.value)
        }

        binding.actionMore.setOnClickListener {
            showSelectionMenu()
        }

        binding.selectionCount.setOnClickListener {
            // Open the full selections panel so the user can see and manage
            // every song in the basket — much more comfortable than a tiny dialog.
            val topFragment = supportFragmentManager.fragments.lastOrNull() as? ScopedFragment
            topFragment?.openFragment(Selections.newInstance(), Selections.TAG)
        }
    }

    private fun startAudioDatabaseService() {
        // SAF access (at least one directory granted) is enough to start the scan.
        if (applicationContext.isSAFAccessGranted()) {
            AudioDatabaseService.startScan(applicationContext)
        }
    }

    /**
     * Dynamically resizes the mini player (and its floating action bar) based on a
     * provided slider value, allowing for fluid width scaling.
     *
     * - Width: Linearly interpolates between a minimum of 1/4th the screen width (at 0.0f)
     *   up to full screen width / MATCH_PARENT (at 1.0f).
     * - Alignment: Docks to the bottom edge in portrait mode, and the bottom-start edge
     *   in landscape mode to optimize available screen real estate.
     *
     * The action bar is resized and positioned identically, as it floats directly
     * above the mini player and must always maintain visual alignment.
     *
     * @param sliderValue A float between 0.0f and 1.0f representing the desired width scale.
     */
    private fun applyMiniPlayerResponsiveLayout(sliderValue: Float) {
        if (AppOrientation.isLandscape().invert()) {
            // In portrait mode, the mini player is always full width, so no scaling needed.
            return
        }

        val clampedValue = sliderValue.coerceIn(0f, 1f)

        val screenWidth = resources.displayMetrics.widthPixels
        val minWidth = screenWidth / 4f
        val maxWidth = screenWidth.toFloat()

        val targetWidth = if (clampedValue == 1f) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            (minWidth + (maxWidth - minWidth) * clampedValue).toInt()
        }

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val gravity = if (isLandscape) {
            Gravity.BOTTOM or Gravity.START
        } else {
            Gravity.BOTTOM
        }

        (binding.miniPlayer.layoutParams as? CoordinatorLayout.LayoutParams)?.let { params ->
            params.width = targetWidth
            params.gravity = gravity
            binding.miniPlayer.layoutParams = params
        }

        (binding.miniPlayerActionBar.layoutParams as? CoordinatorLayout.LayoutParams)?.let { params ->
            params.width = targetWidth
            params.gravity = gravity
            binding.miniPlayerActionBar.layoutParams = params
        }
    }

    private fun runDatabaseScanner() {
        if (isFirstLaunch.not()) {
            if (LibraryPreferences.isScannerOnResumeEnabled()) {
                if (applicationContext.isSAFAccessGranted()) {
                    AudioDatabaseService.refreshScan(applicationContext)
                }
            }
        }
    }

    private fun setHomePanel() {
        val allPermissionsGranted = isSAFAccessGranted() &&
                isPostNotificationsPermissionGranted() &&
                isReadMediaAudioPermissionGranted()

        when {
            !allPermissionsGranted -> {
                // Show Setup screen first to request permissions
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, Setup.newInstance(), Setup.TAG)
                    .commit()
            }
            TrialPreferences.isTrialExpired() -> {
                // Trial has expired — show the paywall screen instead of home
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, TrialExpired.newInstance(), TrialExpired.TAG)
                    .commit()
            }
            else -> {
                // All permissions granted and trial is still active, go directly to home
                showHome()
                // Fork (白い熊, 2026-09-10): a directory in the list this install cannot read — the
                // shape of every restore and reinstall — is asked for back here, at launch,
                // rather than discovered as a library with nothing in it.
                SkDirectoryGrantDialog.showIfNeeded(supportFragmentManager, this)
            }
        }
    }

    /**
     * Creates and returns the player fragment instance that corresponds to the
     * currently selected player interface preference.
     *
     * @return a [BasePlayerFragment] subclass instance ready to be committed
     */
    private fun openPlayerForCurrentPreference(): BasePlayerFragment {
        return when (UserInterfacePreferences.getPlayerInterface()) {
            UserInterfacePreferences.PLAYER_INTERFACE_FADED -> PlayerFaded.newInstance()
            UserInterfacePreferences.PLAYER_INTERFACE_CAROUSEL -> CarouselPlayer.newInstance()
            else -> SimplePlayer.newInstance()
        }
    }

    /**
     * Returns the newest back-stack entry created by a player screen, or null when the
     * current screen was reached without passing through the player (for example when
     * the lyrics panel was opened straight from the home screen).
     *
     * Every player variant is committed with [BasePlayerFragment.TAG] as both the
     * fragment tag and the back-stack name, so a single name check identifies them.
     * When an entry exists we pop back to it — reusing the player instance the user
     * came from instead of piling a second player on top of the back stack.
     */
    private fun findPlayerBackStackEntry(): FragmentManager.BackStackEntry? {
        val fragmentManager = supportFragmentManager
        for (index in fragmentManager.backStackEntryCount - 1 downTo 0) {
            val entry = fragmentManager.getBackStackEntryAt(index)
            if (entry.name == BasePlayerFragment.TAG) {
                return entry
            }
        }
        return null
    }

    /**
     * Fork (白い熊 音楽 UI): arms the auto-player for one foreground entry and tries it
     * immediately. Called when the app is launched or comes back from the background —
     * the two moments 白い熊 expects to land on the playing view rather than the library.
     */
    private fun armAutoPlayer() {
        autoPlayerArmed = true
        autoPlayerHandler.removeCallbacks(autoPlayerDisarm)
        openPlayerIfPlaying()
        autoPlayerRetries = 0
        autoPlayerHandler.removeCallbacks(autoPlayerRetry)
        if (autoPlayerArmed) autoPlayerHandler.postDelayed(autoPlayerRetry, AUTO_PLAYER_RETRY_MS)
        // Only start the countdown once the queue is actually known: on a cold start the
        // database restore can take longer than the window itself, and onStateReady() starts
        // the countdown instead.
        if (autoPlayerArmed && MediaPlaybackManager.getSongs().isNotEmpty()) {
            autoPlayerHandler.postDelayed(autoPlayerDisarm, AUTO_PLAYER_ARM_WINDOW_MS)
        }
    }

    /**
     * Fork (白い熊 音楽 UI): opens the player over the home panel when the app is entered while
     * music is playing — the shortcut that starts a song, or the launcher icon tapped mid-song.
     * Landing on the library and having to tap the mini player line first was the complaint.
     *
     * The player is opened through the very same [ScopedFragment.openFragment] call the mini
     * player line makes, so the page that appears is identical to the one 白い熊 gets by hand,
     * back-stack behaviour and all: one press of back returns to the library.
     *
     * Deliberately narrow — it only ever covers the home panel, which is the one screen
     * committed without a back-stack entry. If the user had navigated somewhere (a list, the
     * equalizer, preferences), that page is theirs and is left alone.
     */
    private fun openPlayerIfPlaying() {
        if (!autoPlayerArmed) return
        if (!MediaPlaybackManager.isPlaybackShown()) return
        if (MediaPlaybackManager.getSongs().isEmpty()) return
        if (supportFragmentManager.backStackEntryCount != 0) return

        val top = supportFragmentManager.fragments.lastOrNull()
        // Nothing committed yet (cold start, home transaction still pending) — a later
        // onStateReady() or playback event will try again while the arm is still live.
        if (top !is ScopedFragment) return
        // The setup and paywall screens are not something to bury under a player.
        if (top is Setup || top is TrialExpired) return

        autoPlayerArmed = false
        autoPlayerHandler.removeCallbacks(autoPlayerDisarm)
        top.openFragment(openPlayerForCurrentPreference(), BasePlayerFragment.TAG)
    }

    fun showHome() {
        when (UserInterfacePreferences.getHomeInterface()) {
            UserInterfacePreferences.HOME_INTERFACE_DASHBOARD -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, Dashboard.newInstance(), Dashboard.TAG)
                    .commit()
            }
            UserInterfacePreferences.HOME_INTERFACE_TILED -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, TiledHome.newInstance(), TiledHome.TAG)
                    .commit()
            }
            UserInterfacePreferences.HOME_INTERFACE_ARTFLOW -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, ArtFlowHome.newInstance(), ArtFlowHome.TAG)
                    .commit()
            }
            UserInterfacePreferences.HOME_INTERFACE_SIMPLE -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, SimpleHome.newInstance(), SimpleHome.TAG)
                    .commit()
            }
        }
    }

    // ------------------------------------------------------------ fork: library status pill

    private fun styleLibraryStatus() {
        val enabled = ShiroikumaPreferences.isEnabled()
        val background = if (enabled) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BACKGROUND)
        else ThemeManager.theme.viewGroupTheme.backgroundColor
        val accent = if (enabled) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.ACCENT)
        else ThemeManager.accent.primaryAccentColor
        val border = if (enabled) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BORDER)
        else ThemeManager.accent.primaryAccentColor
        val density = resources.displayMetrics.density
        binding.skLibraryStatus.background = GradientDrawable().apply {
            setColor(background)
            cornerRadius = 50 * density // a pill, like the fork's dialog buttons
            setStroke((1.5F * density).toInt(), border)
        }
        binding.skLibraryStatus.setTextColor(accent)
        binding.skLibraryStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13F)
        binding.skLibraryStatus.typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), TypeFaceTextView.BOLD, this)
    }

    /** When the current scan began (elapsedRealtime), or 0 while none is running. */
    private var libraryScanStartedAt = 0L

    private val libraryStatusRecheck = Runnable {
        updateLibraryStatus(LibraryScanState.state.value, SkBackup.pending.value)
    }

    /**
     * Two lines at most: the scan, then what is waiting for it. Gone when there is nothing to say.
     *
     * A scan with nothing waiting on it is shown only once it has run for [LIBRARY_STATUS_GRACE_MS]:
     * the refresh-on-resume scan of an unchanged library finishes in well under that, and a pill
     * that blinked on every return to the app would teach 白い熊 to ignore it.
     */
    private fun updateLibraryStatus(scan: LibraryScanState.Scan, pending: SkBackup.Pending?) {
        val view = binding.skLibraryStatus
        view.removeCallbacks(libraryStatusRecheck)
        val waiting = pending?.takeIf { !it.isEmpty }
        if (scan.running) {
            if (libraryScanStartedAt == 0L) libraryScanStartedAt = SystemClock.elapsedRealtime()
        } else {
            libraryScanStartedAt = 0L
        }
        val ranFor = if (scan.running) SystemClock.elapsedRealtime() - libraryScanStartedAt else 0L
        val showScan = scan.running && (waiting != null || ranFor >= LIBRARY_STATUS_GRACE_MS)
        if (scan.running && !showScan) {
            view.postDelayed(libraryStatusRecheck, LIBRARY_STATUS_GRACE_MS - ranFor)
        }
        val text = buildString {
            if (showScan) {
                append(if (scan.total > 0) getString(R.string.sk_status_scanning_n, scan.scanned, scan.total)
                       else getString(R.string.sk_status_scanning))
            }
            if (waiting != null) {
                if (isNotEmpty()) append('\n')
                append(getString(if (scan.running) R.string.sk_status_pending else R.string.sk_status_pending_idle,
                                 waiting.favorites, waiting.playlists, waiting.songs))
            }
        }
        if (text.isEmpty()) {
            if (view.isVisible) {
                view.animate().alpha(0f).setDuration(160).withEndAction { view.visibility = View.GONE }.start()
            }
            return
        }
        view.text = text
        if (!view.isVisible) {
            view.alpha = 0f
            view.visibility = View.VISIBLE
            view.animate().alpha(1f).setDuration(200).start()
        }
    }

    /**
     * Above the mini player while it is shown, above the navigation bar once it has slid away —
     * the pill follows the player's translation but never leaves the screen with it.
     */
    private fun positionLibraryStatus() {
        val view = binding.skLibraryStatus
        if (!view.isVisible) return
        val player = binding.miniPlayer
        val lp = player.layoutParams as? ViewGroup.MarginLayoutParams
        val playerSpace = player.height + (lp?.bottomMargin ?: 0)
        val gap = dpToPx(6f).toInt()
        val actionBar = if (binding.miniPlayerActionBar.isVisible) binding.miniPlayerActionBar.height else 0
        val margin = playerSpace + actionBar + gap
        val vlp = view.layoutParams as? ViewGroup.MarginLayoutParams
        if (vlp != null && vlp.bottomMargin != margin) {
            vlp.bottomMargin = margin
            view.layoutParams = vlp
        }
        // When the player is fully hidden its translation equals its whole space; cap ours so the
        // pill stops just above the navigation bar instead of following the player off-screen.
        val navInset = ViewCompat.getRootWindowInsets(binding.root)?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        val furthest = (playerSpace - navInset).coerceAtLeast(0).toFloat()
        view.translationY = player.translationY.coerceIn(0f, furthest)
    }

    /**
     * Shows or hides the action bar above the mini player based on how many songs
     * are currently selected. When songs are selected, the bar slides into view with
     * a gentle fade. When the basket is empty, it quietly disappears.
     *
     * @param selected The current list of selected tracks.
     */
    private fun updateActionBar(selected: List<Audio>) {
        val shouldShow = selected.isNotEmpty()
        if (shouldShow && !binding.miniPlayerActionBar.isVisible) {
            binding.miniPlayerActionBar.visibility = View.VISIBLE
            binding.miniPlayerActionBar.animate().alpha(1f).setDuration(200).start()
        } else if (!shouldShow && binding.miniPlayerActionBar.isVisible) {
            binding.miniPlayerActionBar.animate().alpha(0f).setDuration(160).withEndAction {
                binding.miniPlayerActionBar.visibility = View.GONE
            }.start()
        }
    }

    /**
     * Shows the delete-confirmation dialog for all currently selected songs.
     * The dialog tells the user exactly how many songs are about to be wiped and gives them
     * a chance to back out before anything irreversible happens. If they confirm, every
     * selected song gets removed from the playback queue (or playback skips forward if one
     * is currently playing), then the physical files and database rows are deleted.
     */
    private fun deleteSelectedSongs() {
        val songsToDelete = SelectionManager.selectedAudios.value.toList()
        if (songsToDelete.isEmpty()) return

        SimpleDialog.Builder(
                container = binding.appContainer,
                inflateBinding = DialogDeleteSongBinding::inflate)
            .onViewCreated { dialogBinding ->
                // Show exactly how many songs are about to meet their maker.
                // e.g. "4 Songs will be permanently deleted from storage."
                val countLabel = getString(R.string.x_songs, songsToDelete.size)
                dialogBinding.deleteSummary.text = getString(R.string.delete_audio_summary, countLabel)
            }
            .onDialogInflated { dialogBinding, dismiss, _ ->
                dialogBinding.sure.setOnClickListener {
                    dismiss()
                    performBulkDelete(songsToDelete, deleteLyrics = dialogBinding.deleteLyricsCheckbox.isChecked)
                }
                dialogBinding.cancel.setOnClickListener { dismiss() }
            }
            .onDismiss { /* nothing to clean up after a confirmation dialog */ }
            .build()
            .show()
    }

    /**
     * Does the actual heavy lifting of deleting every song in [songs].
     * For each song we:
     *   1. Pull it out of the playback queue (or skip forward if it is playing right now).
     *   2. Delete the file via SAF using DocumentsContract — because the URI is a
     *      content:// address, not a file-system path, so File.delete() won't work.
     *   3. Remove its record from the database.
     *   4. Optionally nuke the associated internally-stored lyrics sidecar files too.
     *
     * @param songs        The batch of tracks to permanently delete.
     * @param deleteLyrics Whether to also remove any .lrc / .txt sidecar lyrics files.
     */
    private fun performBulkDelete(songs: List<Audio>, deleteLyrics: Boolean) {
        lifecycleScope.launch {
            // Step 1: Kick every song out of the queue on the main thread first, so playback
            // never tries to read a URI we are about to delete.
            songs.forEach { audio ->
                val queueIndex = MediaPlaybackManager.getSongs().indexOfFirst { it.id == audio.id }
                when {
                    queueIndex != -1 -> MediaPlaybackManager.removeQueueItemSilently(queueIndex)
                    MediaPlaybackManager.getCurrentSong()?.id == audio.id -> MediaPlaybackManager.next()
                }
            }

            // Step 2: Delete files + database rows on the IO thread.
            withContext(Dispatchers.IO) {
                val db = AudioDatabase.getInstance(applicationContext)
                songs.forEach { audio ->
                    runCatching {
                        // Use DocumentsContract.deleteDocument for SAF content URIs.
                        DocumentsContract.deleteDocument(contentResolver, audio.uri.toUri())
                        db.audioDao()?.delete(audio)

                        if (deleteLyrics) {
                            LrcRepository.deleteSidecarsStatic(applicationContext, audio.uri)
                        }
                    }.onFailure { e ->
                        Log.e("MainActivity", "Failed to delete ${audio.title}: ${e.message}", e)
                    }
                }
            }

            // Step 3: Clear the selection basket now that everything is gone.
            SelectionManager.clear()
        }
    }

    /**
     * Opens a dialog showing how many songs are selected and what actions can be performed
     * on the whole batch. The user gets to feel powerful — like a DJ with a big remote control.
     */
    private fun showSelectionMenu() {
        val selected = SelectionManager.selectedAudios.value
        SimpleDialog.Builder(
                container = binding.appContainer,
                inflateBinding = DialogSelectionMenuBinding::inflate)
            .onViewCreated { binding ->
                binding.selectionCount.setSelectedSongsSize(selected.size)
            }
            .onDialogInflated { dialogBinding, dismiss, _ ->
                dialogBinding.play.setOnClickListener {
                    MediaPlaybackManager.setSongs(selected, autoPlay = true)
                    createSongHistoryDatabase(selected)
                    dismiss()
                }
                dialogBinding.deleteAll.setOnClickListener {
                    dismiss()
                    // Route through the same confirmation dialog used by the action bar button.
                    deleteSelectedSongs()
                }
                dialogBinding.shareAll.setOnClickListener {
                    shareSelectedAudios(selected)
                    dismiss()
                }
                // Drop all selected songs onto the end of the current playback queue in one shot.
                dialogBinding.addAllToQueue.setOnClickListener {
                    selected.forEach { MediaPlaybackManager.addToQueue(it) }
                    SelectionManager.clear()
                    dismiss()
                }
                // Open the batch add-to-playlist dialog so the user can pick which playlists to add them to.
                dialogBinding.addToPlaylist.setOnClickListener {
                    dismiss()
                    supportFragmentManager.showAddMultipleToPlaylistDialog(selected)
                }
                dialogBinding.clearSelection.setOnClickListener {
                    SelectionManager.clear()
                    dismiss()
                }
                // Flag all selected songs as always-skip so they'll be auto-skipped during playback.
                dialogBinding.alwaysSkipAll.setOnClickListener {
                    lifecycleScope.launch {
                        audioRepository.setAlwaysSkipBatch(selected, skip = true)
                    }
                    SelectionManager.clear()
                    dismiss()
                }
                // Remove the always-skip flag from all selected songs — welcome back to the queue!
                dialogBinding.neverSkipAll.setOnClickListener {
                    lifecycleScope.launch {
                        audioRepository.setAlwaysSkipBatch(selected, skip = false)
                    }
                    SelectionManager.clear()
                    dismiss()
                }
            }
            .onDismiss { /* nothing to clean up */ }
            .build()
            .show()
    }

    /**
     * Fires an Android share sheet containing all of the [songs] at once.
     * Each audio URI is already a SAF content:// address with a persisted permission grant,
     * so we pass them directly to the chooser — no FileProvider detour required.
     *
     * @param songs The tracks to share.
     */
    private fun shareSelectedAudios(songs: List<Audio>) {
        val uris = songs.map { it.uri.toUri() } as ArrayList<Uri>
        if (uris.isEmpty()) return

        val intent = ShareCompat.IntentBuilder(this)
            .setType("audio/*")
            .apply { uris.forEach { addStream(it) } }
            .createChooserIntent()
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(intent)
    }

    /** Fork (白い熊 音楽): the volume swipe at the right edge of the player takes its touches here. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (SkVolumeSwipe.onDispatch(this, ev) { cancel -> super.dispatchTouchEvent(cancel) }) return true
        return super.dispatchTouchEvent(ev)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Fork: with the boost on, a volume key first takes the boost away.
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
                SkVolumeSwipe.onVolumeKey(keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            return true
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                showVolumeKnob()
                true
            }

            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                showVolumeKnob()
                true
            }

            else -> {
                super.onKeyDown(keyCode, event)
            }
        }
    }

    override fun onHideMiniPlayer() {
        binding.miniPlayer.hide(animated = true)
    }

    /**
     * Called by [BaseActivity] once the media queue and playback state have been fully
     * restored.  At this point it is safe to reveal the miniplayer without showing it
     * while the screen is still loading.
     *
     * @author Hamza417
     */
    override fun onStateReady() {
        if (MediaPlaybackManager.getSongs().isEmpty()) return
        val fragment = supportFragmentManager.fragments.lastOrNull { it.isVisible }
        val wantsVisible = (fragment as? MiniPlayerPolicy)?.wantsMiniPlayerVisible ?: true
        if (wantsVisible) {
            binding.miniPlayer.show(animated = true)
        }

        // Fork (白い熊 音楽 UI): the queue is only now known, so this is the first honest
        // moment to decide whether the launch should land on the player — and the moment the
        // arm window can start counting.
        openPlayerIfPlaying()
        if (autoPlayerArmed) {
            autoPlayerHandler.removeCallbacks(autoPlayerDisarm)
            autoPlayerHandler.postDelayed(autoPlayerDisarm, AUTO_PLAYER_ARM_WINDOW_MS)
        }
    }

    /**
     * Fork (白い熊 音楽 UI): holds the window's KEEP_SCREEN_ON flag while music is playing
     * (and the preference — default on — allows it), so the display never times out during
     * playback. The flag only affects this app's foreground window; pausing, stopping, or
     * disabling the preference releases it and normal screen timeout resumes.
     */
    private fun updateKeepScreenOn() {
        if (ShiroikumaPreferences.isKeepScreenOnEnabled() && MediaPlaybackManager.isPlaying()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        super.onSharedPreferenceChanged(sharedPreferences, key)
        when (key) {
            TrialPreferences.HAS_LICENSE_KEY -> {

            }
            ShiroikumaPreferences.KEEP_SCREEN_ON -> {
                // Fork (白い熊 音楽 UI): apply the toggle immediately, even mid-playback.
                updateKeepScreenOn()
            }
            AudioPreferences.IS_USB_DAC -> {
                // If the user toggled the USB DAC preference, we need to re-check for a DAC
                // and re-initialize the audio output path accordingly.
                if (AudioPreferences.isUsbDacEnabled()) {
                    UsbDacDriver.getInstance(this).checkForExistingDac()
                }
            }
            UserInterfacePreferences.MINIPLAYER_WIDTH -> {
                applyMiniPlayerResponsiveLayout(UserInterfacePreferences.getMiniplayerWidth())
            }
        }
    }

    override fun onShowMiniPlayer() {
        if (supportFragmentManager.fragments.last() is MediaFragment) {
            val currentFragment = supportFragmentManager
                .fragments
                .lastOrNull { it.isVisible }

            val visible = (currentFragment as? MiniPlayerPolicy)?.wantsMiniPlayerVisible ?: true

            if (visible) {
                binding.miniPlayer.show(animated = true)
            }
        } else {
            binding.miniPlayer.show(animated = true)
        }
    }

    override fun onAttachMiniPlayer(recyclerView: RecyclerView?) {
        recyclerView?.let {
            binding.miniPlayer.attachToRecyclerView(it)
        }
    }

    override fun onDetachMiniPlayer(recyclerView: RecyclerView?) {
        Log.d("MainActivity", "Detaching mini player from RecyclerView")
        recyclerView?.let {
            binding.miniPlayer.detachFromRecyclerView(it)
        }
    }

    override fun onAttachMiniPlayerScrollView(scrollView: NestedScrollView?) {
        scrollView?.let {
            binding.miniPlayer.attachToScrollView(it)
        }
    }

    override fun onDetachMiniPlayerScrollView(scrollView: NestedScrollView?) {
        scrollView?.let {
            binding.miniPlayer.detachFromScrollView(it)
        }
    }

    override fun onMakeTransparentMiniPlayer() {
        binding.miniPlayer.makeTransparent(animated = true)
    }

    override fun onMakeOpaqueMiniPlayer() {
        binding.miniPlayer.makeOpaque(animated = true)
    }

    override fun onStart() {
        super.onStart()
        // Intentionally not starting the scan here — the scan is already kicked off
        // from onCreate() via the permission observer, and running it again on every
        // onStart() would re-trigger a full scan every time the user switches back to
        // the app from any other screen. That is the exact behavior that was causing
        // "why does the library refresh every time I resume?" — mystery solved!
    }

    override fun onResume() {
        super.onResume()
        // If the user stepped away, placed an .lrc file next to a song, and came back,
        // we want the lyrics to show up immediately without forcing a full song reload.
        // refreshIfNoLyrics() is smart enough to skip this when lyrics are already loaded.
        lyricsManager.refreshIfNoLyrics()
        runDatabaseScanner()

        // Flipped AFTER runDatabaseScanner() so the very first onResume() following a
        // cold start (where isFirstLaunch is still true) never races with the initial
        // scan kicked off from onCreate(). See startAudioDatabaseService() for details.
        isFirstLaunch = false

        // One-shot pulse to discover a USB DAC that was already plugged in before the
        // app launched. The broadcast receiver only catches hotplug events while the
        // process is alive, so we manually scan the USB device list on first resume.
        if (AudioPreferences.isUsbDacEnabled()) {
            if (!dacPulseDone) {
                dacPulseDone = true
                UsbDacDriver.getInstance(this).checkForExistingDac()
            }
        }

        // Fork (白い熊 音楽 UI): a cold start (isFirstLaunchResume) or a return from the
        // background is an app launch as far as 白い熊 is concerned — go to the playing view.
        // A dialog or a permission prompt closing is not: those never stop the activity.
        if (isFirstLaunchResume || wasBackgrounded) {
            isFirstLaunchResume = false
            wasBackgrounded = false
            armAutoPlayer()
        }
    }

    override fun onStop() {
        super.onStop()
        savePlaybackState()
        // Fork (白い熊 音楽 UI): the app is away — the next resume counts as a launch, and
        // no arm from this visit may survive into it.
        wasBackgrounded = true
        autoPlayerArmed = false
        autoPlayerHandler.removeCallbacks(autoPlayerDisarm)
        autoPlayerHandler.removeCallbacks(autoPlayerRetry)
    }

    private fun savePlaybackState() {
        lifecycleScope.launch(Dispatchers.Main.immediate) {
            PlaybackStateManager.saveCurrentPlaybackState(applicationContext, "MainActivity")
        }
    }

    private fun TextView.setSelectedSongsSize(size: Int) {
        text = resources.getQuantityString(R.plurals.songs_selected, size, size)
    }

    private fun createSongHistoryDatabase(songs: List<Audio>) {
        val seek = MediaPlaybackManager.getSeekPosition()
        val shuffleEnabled = ShufflePreferences.isShuffleEnabled()

        // Save the original (unshuffled) queue with the index pointing to the current song
        // inside that original order, so a restore can re-apply shuffle from a clean starting point.
        val queueToSave = MediaPlaybackManager.getOriginalQueue().takeIf { it.isNotEmpty() } ?: songs
        val currentSong = MediaPlaybackManager.getCurrentSong()
        val idx = if (currentSong != null) {
            queueToSave.indexOfFirst { it.id == currentSong.id }.coerceAtLeast(0)
        } else {
            MediaPlaybackManager.getCurrentSongPosition()
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val audioDatabase = AudioDatabase.getInstance(baseContext)
            PlaybackStateManager.savePlaybackState(
                    db = audioDatabase,
                    queueHash = queueToSave.map { it.hash },
                    index = idx,
                    position = seek,
                    shuffle = shuffleEnabled,
                    repeat = 0
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSearchIntent(intent)
    }

    private fun handleSearchIntent(intent: Intent) {
        if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            val query = intent.getStringExtra(SearchManager.QUERY)
            Log.d("MainActivity", "Search query: $query")
        } else {
            Log.d("MainActivity", "Received non-search intent: ${intent.action}")
        }
    }

    companion object {
        /** How long a scan with nothing waiting on it runs before the status pill admits it. */
        private const val LIBRARY_STATUS_GRACE_MS = 1500L

        /**
         * Fork (白い熊 音楽 UI): how long after entering the foreground a playback start still
         * counts as "part of this launch" and opens the player. Long enough for the shortcut's
         * play op to reach the service and come back as PLAYING, short enough that pressing
         * play on the mini player minutes later leaves the current page alone.
         */
        private const val AUTO_PLAYER_ARM_WINDOW_MS = 3000L

        /** Fork (白い熊 音楽 UI): the armed auto-player looks again this often, this many times. */
        private const val AUTO_PLAYER_RETRY_MS = 250L
        private const val AUTO_PLAYER_RETRY_COUNT = 12
    }
}