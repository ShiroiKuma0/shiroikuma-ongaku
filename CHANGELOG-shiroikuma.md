# Changelog — 白い熊 音楽 (shiroikuma-ongaku)

Everything built on top of stock Felicity, rebased onto each upstream release tag. Newest on top.

## 0.0.38_alpha+015 — 2027-01-01

### 白い熊 音楽

- **Our own file dialog** replaces Android's picker wherever the app opens or saves a file or chooses a directory: the export, its directory and the import, the font, the cover of a song, the picture of an album or an artist, the equalizer preset, both Poweramp imports and the directory for the diagnostics. Five looks of the list, four orders, the storages and the directories used last, and a search by name, by tags or by regular expression through all directories below, with filters.
- **Our own share dialog** replaces Android's sheet for songs, pictures and the diagnostics. Its pills can be moved, hidden and edited (name, icon, colour), and a destination inside another app can be added as a pill of its own.
- **Access to all files** is asked for at a start by hand, as long as it is missing. Without it the app goes on with Android's picker.
- **The music directories are chosen in our file dialog too**, at set-up, on the page “Manage Music Directories” and where access was lost. A directory chosen there needs no grant of its own, only the access to all files. Directories granted earlier in Android's picker stay as they are.
- **A song keeps its place in the library when its directory is chosen anew**, whichever way: same row, same favourite mark, same playlists. A file that lies in two of the directories comes into the library once, where one of them was chosen in our dialog.
- **Nothing is deleted because a directory is out of reach.** With the card out, or the access to all files off, the songs of a directory chosen in our dialog step aside at the next scan and come back with the first scan after it returns.
- **UI page:** two new sections, “File dialog” (the access, the tag list, the colours) and “Share dialog” (the colours), with their Japanese strings.
- **The buttons of the app's small dialogs have their pill frames.** Material's text button tinted the frame transparent.
- “Reset the filter order” also resets the filters of the file dialog's search.
- The build `+014` was a step of this work, the two dialogs without the music directories, and was not released.

## 0.0.38_alpha+013 — 2026-12-28

### 白い熊 音楽

- **Nothing runs while nothing plays.** Paused behind the home screen the app used 5.6 % of one core in `+006`; in this build it uses 0.006 % — two hundredths of a second in five and a half minutes, measured on the phone on 2026-12-28. The entries below are what was found and removed, in the order it was found.
- **A scrolling title no longer keeps the app busy behind the home screen.** With a track paused and the app left, a title that scrolls (the marquee of single-line texts) went on asking for a frame on every display refresh — about 5 % of a core on the main thread, with nothing drawn. The marquee now runs only while its text is visible, and starts again when the screen returns.
- The **audio mixer thread** sleeps while nothing plays. Upstream's mixer woke every 20 ms from the start of the player service to its end — just under 1 % of a core around the clock. It is now woken by play, pause, a seek and every fade, and parks otherwise.
- **A paused player is put away.** A second and a half after a pause the player gives back its decoder, its buffers and the open file, and its thread sleeps; until now it woke once a second for as long as a track stayed loaded — 0.1 % of a core around the clock. The queue, the position, the duration and the controls on the notification, the lock screen and in the car stay as they were. Play loads the track again from where it stood, which costs a moment; a pause shorter than that second and a half resumes at once.
- **The app returns to the screen it was left on.** Started again from the launcher, a widget or the media notification while it was still running, the app put a second main screen on top of the first: the home panel with the mini player instead of the player that had been left, “Scanning the library…” on every return, and about 100 MB more memory. There is now one main screen, and a start from anywhere brings it back as it was.
- **Opening the app no longer scans the library.** Upstream started a scan whenever the main screen was created, which showed “Scanning the library…” on every cold start. The library is now scanned at set-up, when a directory is granted, by the refresh in the Library settings, and — with **Scan on App Resume** switched on — on every return to the app, the first one included.
- **Diagnostics → Incoming**, a new switch beside Automation: one line for everything that reaches the app from outside — every broadcast, every call into its automation and its media session, every start of a service, every change of the volume — with the caller where Android names it. It is there to say who wakes the app when it has nothing to do. Off by default, with its Japanese strings.
- **The app is no longer woken by every change of a system setting.** Upstream's volume observer watched the whole of the system settings and ran for each change — the screen brightness alone changes some seventy times a second while the display fades, and each change woke the main thread. The observer exists only to carry the system volume to a USB DAC: it is now registered only while **USB DAC** is switched on, and reacts to volume keys only. Found with the new Incoming diagnostics.
- **The paused app is no longer woken when the screen goes off or on.** The player service listened for both from its start to its end, for the edge-light overlay (音楽端灯) that exists only while music plays. It now listens only while the overlay could be shown — music playing and the overlay switched on — and reads the state of the screen afresh when it begins.
- The builds `+007` to `+012` were steps of this work and were not released.

## 0.0.38_alpha+006 — 2026-12-28

### 白い熊 音楽

- **No more load while nothing plays.** Left in the background with the music paused, the app kept its main thread busy at 6 to 9 % of a core, around the clock. The cause was upstream's **Weather Effect** view: it asked for a frame on every display refresh for as long as the main screen existed — with the effect switched off, and with the app hidden — and drew nothing. It now asks for frames only while its window is visible and a season is active. Measured on the phone afterwards: 0.0 %.
- The **crossfade monitor**, a 200 ms timer on the main thread, no longer runs from the start of the service to its end. It runs while a track is set to play or a fade is in progress, and stops otherwise. The crossfade itself is unchanged.
- **Diagnostics → Main thread**, a new switch: every 30 seconds it records the main thread's processor time, the busiest message handlers and the stacks the thread was most often found in. It works in the signed release build and is what found the fault above. Off by default, with its Japanese strings.
- The builds `+002` to `+005` were steps of that hunt and were not released.

## 0.0.38_alpha+001 — 2026-12-23

### 白い熊 音楽

- **Next and previous start the chosen track at once** instead of blending it into the current one for three seconds. The switch is upstream's **Crossfade Manual Skips** in the audio settings, now off by default; the crossfade at the natural end of a track is unchanged.
- With that switch off, a skip pressed during an automatic crossfade no longer fades the chosen track in from silence.

## 0.0.38_alpha+000 — 2026-12-23

### 白い熊 音楽

- Rebased onto upstream's release tag `0.0.38_alpha`, 99 upstream commits on from `0.0.37_alpha`; the build counter starts again at `+000`.
- Upstream's new **Mixes blacklist** and the **Carousel animation** choice come with their Japanese strings; so do the **Tilt** and **Add Band** labels.
- Our one-controller-per-process change and our uniform shuffle are merged with upstream's new restore logic; the auto-open player and the diagnostics stay.

### Upstream Felicity 0.0.38_alpha

Upstream's own notes for the release:

#### Engine

- Re-enabled full **USB DAC driver**, and it is ready for use.
  - Fixed a lot of internal sync and buffer issues, see the full changelogs for all issues covered so far.

#### User Interface

- Added **Mixer Playlist** folder blacklisting. (by @H1DDENADM1N)
- Added new passive layout for PEQ bands for easy design changes and optimizations.
- Added animation choices for **Carousel Player**.

#### Bug Fixes

- Fixed multiple **Player** instances stacking in the back stack. (by @H1DDENADM1N)
- Fixed ffmpeg decoder re-building for every track causing ANR. (by @H1DDENADM1N)
- Decode bitmaps through pre-def sample size for large covers in UI to prevent huge memory allocation. (by @H1DDENADM1N)
- Fixed **Speed** and **Pitch** closing volume dialog and rapid firing causes app crash. #248
- Fixed excessive knob draws.
- Fixed player not initialized crash.
- Fixed **Crossfade** reusing previous track's sample rate throughout subsequent playbacks. #255

#### Improvements

- Improve **Waveform** decoding. (by @H1DDENADM1N)
- Improve **App Navigation**. (by @H1DDENADM1N)
- Sync deleted **Queue** entries as well to instantly reflect library changes.
- See to beginning from mid-play should count as +1 replay after a threshold has reached/crossed.

## 0.0.37_alpha+000 — 2026-12-19

### 白い熊 音楽

- **The song's menu has the “no lyrics” mark**: “Mark this song as having no lyrics”, or “Take off the ‘no lyrics’ mark” on a marked song.
- **The versions page lists the versions without times too**, as the lesser ones: after the timed versions, dimmed, with “Not timed” first on their line in orange and without the star. The page where a version is tried says that it will not follow the song. Chosen, such a version is saved as the song's “`.txt`”; a timed file the song had is kept as “`.lrc.bak`”.
- Rebased onto upstream's release tag `0.0.37_alpha`, 85 upstream commits on from `0.0.36_alpha`; the build counter starts again at `+000`. The Japanese translation has the five new strings and drops the five upstream removed. Our volume swipe and boost stay in front of upstream's volume dialog, the playing queue has our favourite mark beside upstream's drag lock, and the black-yellow visualizer bars are kept beside upstream's new Tracers style.

### Upstream Felicity 0.0.37_alpha

Upstream's own notes for the release:

#### Decoder
- Added native **Resampler** to allow passthrough modes and prevent forced system resampling.
- Added proper AIFF, AIFC, AIF format support.
- Handle RAW audio in the native audio pipeline.

#### Equalizer
- Wave graph for tonal knobs that includes **Bass**, **Treble**, **Tape Saturation**, and **Stereo Widening**.
- Wave graph for reverb knobs and its values.

#### Additions, fixes and improvements
- Added new **Tracer** theme for **Visualizer**.
- Added drag lock button for **Playing Queue** panel. #200
- Added **Finish Last Song** toggle in the **Sleep Timer**. #216
- Added reset button for **Speed** and **Pitch**.
- Fixed list style not changing in the **Simple Home**.
- Fixed deleting a song starts playing the next song if the current state was paused.
- Fixed **Waveform** animating its initial states.
- Fixed **Pager** recycling everything on canceled predictive back gesture event.
- Fixed **LRC Line View** contrast issues.
- Fixed crash caused by **Pager** transition. #206
- Fixed some minor contrast issues in **Knob**.
- Fixed various visibility logic for **Volume** dialog.
- Fixed observer colliding with manual volume changes creating two volume knob owners preventing temporarily volume changes.
- Fixed some memory leaks.
- Fixed abnormal 0-value deflection on **Speed** and **Pitch**.
- Progressive **Waveform** data transition for a much smoother and premium effect.
- Smooth delete animation for pager in **Player** panels.
- Blend weather transitory phases for smooth weather shifts.
- Improved auto-swipe for **Pager** for even smoother scrolling on song changes.
- Improved **Visualizer** to have interpolated colors and appropriate palettes.
- Landscape layout for **Sleep Timer**. #216
- Accent/Diacritic insensitive filtering in **Search**. #236
- Always load **Waveform** from database before debouncing. #225
- Optimize the **Knob** to consume less resources and improve performance significantly.

#### Changes
- Relative seeking on **Waveform** for full mode instead of absolute seeking.
- Skip including stale M3U playlists. #205
- Moved **Speed**, **Pitch** and **Balance** knobs to the **Volume** dialog.
- Prevent generating **Waveform** for really long audio files.
- Default **Player** style to **Carousel**.
- Removed **Volume Dialog** toggle: a volume key always opens upstream's volume dialog.
- Removed **Volume Position** options.
- Removed pan line, blinking, and round indicator from **Knob**.

## 0.0.36_alpha+017 — 2026-12-19

Built in thirteen steps, `0.0.36_alpha+005` to `+017`; this is where they arrived.

### 白い熊 音楽

**Volume**

- **Volume swipe.** On the player, a finger that goes down in the right fifth of the screen and moves up or down changes the volume. A tap in that strip still reaches the button under it. Switch: UI → Player.
- **The swipe is the faster the faster the finger moves**: slowly it changes 1 % at a time, and a short quick stroke runs through the whole scale.
- **Steps of 1 % over the whole scale.** The system's media volume has only a few steps; the engine's own gain carries the rest between two of them. A volume key puts that gain back to 1 before it steps.
- **Volume above 100 %.** Past the system's highest step the swipe goes on into a boost, up to 200 % by default (the ceiling is a slider in UI → Player, 100–200 %). The boost is the last stage of the audio engine and has a soft limiter, so that peaks are rounded off instead of cut. With the boost on, a volume key first takes it away.
- **The value is shown alone**, as “Volume: 85%” (「音量: 85%」) in an outlined pill in the middle of the screen, clear of the finger; above 100 % in the boost's colour.

**Lyrics — where they come from**

- **More sources.** Beside LRCLIB, NetEase and Kugou are asked at the same time; every version shows its source and how far its length is from the song's. Each of the two has a switch in UI → Player.
- **A version is tried before it is saved**, on a page over the whole screen: “Previous” and “Next” at the top go through the versions, a card says what the song has on file and what this version is (source, timed or not, lines, length against the song's), the version runs against the song, and the song's own controls are there — play and pause, ten seconds back and forth, the position. “Use this one” saves it; the file it replaces stays beside the song as “`.lrc.bak`”.
- **The way to the versions, in words**: a small pill at the bottom right of the lyrics page, left of the looking-glass — “Download lyrics” while the song has none, “Other versions” once it has. Held, the player's lyrics button goes straight there.
- **Lyrics for the whole library** (UI → Library → “Download lyrics for every song without them”), on a page of its own: a ring with the share done, tiles with the counts — without lyrics, found, not found, failed, to go — the song that is being asked, the time left and the time for a song, and the latest results with their source. “Start” at the bottom right becomes the red “Stop” once the run is going, with “Hide” beside it; the page is left by the arrow beside its title, or by Back.
- **The run has a notification** while it is going: the progress, the song in hand and “Stop”. It keeps the run alive when the app is put away, and a line stays behind saying how the run came out.
- **What an unattended download takes**: a version only when its length and title agree with the song — timed if there is one, otherwise text without times (from LRCLIB and NetEase), saved beside the song as “`.txt`”. A song that has a lyrics file, or lyrics in its tags, is never touched. The automatic download of the lyrics page uses the same sources and the same test.
- **A song nothing was found for is not asked for again for 30 days** — by the run and by the player's own download. The run's page says how many songs are left out and has “Ask again for those not found”.
- **A song can be marked as having no lyrics**, and is then never asked for: with the pill under the search field on the versions page, or by tapping a song that was not found in the run's latest results. A second tap takes the mark off.
- Both lists travel in the export and the import, with the UI settings; a song is named there by artist, title and length, so the lists hold on another device.

**Lyrics — how they look**

- **In the theme's colours**: the line being sung in the accent, the other lines in the dim yellow — also over the cover art, where they were white and grey. Two roles of their own in UI → Player.
- **They hold still when touched.** A tap or a drag holds the lyrics where the finger leaves them; they no longer go back to the song's place by themselves. The pill “Follow the song” lets them follow again, and a tap on a line while they are held seeks there, as before.
- **The lines stand close together** (8 dp between them, where upstream had 22 dp), so more of the lyrics is on the screen at once.
- **The cover behind the lyrics is seen**: not blurred, and dimmed less, where upstream blurred and dimmed it almost to black.
- **The looking-glass and the menu button of the lyrics page are yellow.**

**Search, after the filter rule**

- The count of what was found, a cross that clears every filter and three dots (shuffle, total time, list style) stand inside the search field.
- Under the field: the kinds of result as chips with their counts — a tap narrows to one — or, when something is on, only that, as tokens with a cross; at the right the round fold button with the number of things on. It unfolds 「Show」 and 「Sort by」 as lines of chips, in two sizes; a tap on the chosen order turns it round. The filter dialog and the sort dialog are no longer opened from this page.
- A chosen chip or token has a soft glow beside its thick frame. A chip is carried by holding it — the phone ticks once when it is ready: within its group it changes its place, carried up into the row it is pinned there, and a pinned one carried back down is unpinned; held and let go, it says what it does.
- UI → Filters holds the colours (kinds, the other chips, the badge) and the measures (both frames, the glow, the size of the badge); UI → Maintenance has “Reset filter order”.

**Further**

- **The playing queue shows the favourites**: a favourite carries the favourite mark before its title.
- **音楽端灯 can be hidden over chosen apps**: the broadcast `shiroikuma.ongaku.action.METEORS_SUPPRESS` (extra `suppress`, behind the automation gate) takes the system-wide meteors away while a listed app is in front; 自由作業盤's 「音楽端灯」 project sends it.

### Upstream Felicity 0.0.36_alpha

- Nothing new: the base is the same release tag as in `0.0.36_alpha+004`.

## 0.0.36_alpha+004 — 2026-12-14

### 白い熊 音楽

- The version code is now a plain number of the fork's own, one higher with every build (`FORK_VERSION_CODE` in `gradle.properties`), no longer computed from upstream's; the build counter (`BUILD_NUMBER`) is tracked beside it. The version name keeps its form, `<upstream version>+<NNN>`.
- One build task, `buildFork`, builds the signed APK, copies it to `~/tmp` without ever overwriting an older build, and raises both numbers.
- This file is `CHANGELOG-shiroikuma.md` now, newest on top; upstream's own `changelogs.md` is untouched.

### Upstream Felicity 0.0.36_alpha

- Nothing new: the base is the same release tag as in `0.0.36_alpha+003`.

## 0.0.36_alpha+003 (2026-12-02, base 0.0.36_alpha)

### Rebased onto Felicity 0.0.36_alpha

The fork stack — 78 commits — replays onto upstream’s new release tag, 81 upstream commits on from `0.0.35_alpha`; the build counter restarts (versionCode `360003`).

**What upstream brings**

- **Crossfade.** Songs fade into each other through a shared mixer with a gain envelope per source: a master switch, a duration slider from one second, a switch for manual skips, ReplayGain applied per source and a soft clipper on the output.
- **Audiobooks:** `.m4b` files are played, with `.lrc` and `.srt` sidecar lyrics.
- **Equalizer:** a card menu of its own for presets, redesigned preset info badges, more device profiles, and a fix for the toggle state after applying a preset.
- **The audio pipeline dialog** is a bottom sheet and shows ReplayGain information.
- **Simple Home and the MusicBrainz info section** are redesigned; the inline lyric line is redrawn, with word-by-word highlighting fixed.
- **Scanner:** faster, with clearer notification texts and a background crash fixed.
- **Fixes:** the song pausing on a decoder shift, playback stopping after the FFmpeg fallback rebuild, the playback position not saved on seek and the blank mini-player seek state on a cold launch (#184), the widget crashing from the background and its empty background, waveform label clipping, the weather effect not restarting on resume, delay-buffer clamping at hi-res sample rates.
- **Licensing** concerns upstream’s Play flavour only (#190); this fork has no trial and no purchase.

### New in the fork

**App language, first on the UI page**

- The 白い熊 音楽 UI page opens with “App language” — the first section and the first chip. 日本語 and English are two pinned pills; below them one framed list scrolls by itself, with “System default” first and then Deutsch, Español, Français, Italiano, Polski, Türkçe, Русский, Українська, فارسی and 简体中文, each with a bundled flag, the country and the language tag.
- It sets the same stored value as upstream’s own language picker, so the two cannot disagree; French, 88 % translated, is added to upstream’s picker as well.
- The chosen language is applied application-wide: notifications, the player service and the widget follow it. Upstream applied it to screens only.

**Theme**

- **Toasts have colour roles of their own** — ground, frame and text — under Dialogs → “Toasts”. Each keeps its present look until set, and “Reset all colours” covers them.
- **Upstream’s new EQ-preset card menu draws pill rows** like every other menu: full-width outlined rows, role-coloured icons, a red Delete, and the whole screen height before it scrolls.
- **Row icons sit on the first line of their label**, not on the middle of a label that wraps.
- **The crossfade rows of the Audio settings** take the audio role colour.

**Japanese**

- The translation gains upstream’s eight new strings (crossfade, the Inure bundle) and the fork’s seven; twelve strings upstream reworded are translated again. The key sets of every module match.

### Fixes & behaviour

- **A guard under the player layout.** Opened by the automation intent, the player once showed only the seek bar at the top edge — its content laid out with almost no height. The cause is not found yet. The player now checks its own layout 0.9 s after it comes to the front; if it is collapsed it writes the whole geometry to the diagnostic file, forces a re-layout and, failing that, reopens itself once.
- **The auto-open looks again.** When launch and play command arrive at the same instant, the music could start over the home panel; while armed, the auto-open now retries for three seconds.

### Fork patches that met upstream’s changes

- **Crossfade owns the player.** `player` is now a getter over the active crossfade player, so the service’s `::player.isInitialized` checks became upstream’s `isPlayerInitialized`.
- **A function of the same name.** Upstream added `MediaPlaybackManager.isPlaybackActive()`; the fork’s query for the shown state is now `isPlaybackShown()`.
- **`setMediaController`** keeps the fork’s listener hand-over and takes upstream’s release of the replaced controller.
- **The carousel player’s lyric line** moved into a frame over the pager upstream; the fork’s toolbar row was kept and its old lyric slot dropped.
- **`music/build.gradle`, the Play strings, the Dashboard and the page adapter** resolved as on every sync.

## 0.0.35_alpha+003 (2026-11-24, base 0.0.35_alpha)

### Major features

**The black-yellow theme, applied in full**

- **Every button is an outlined pill.** Upstream’s text buttons — in dialogs, sheets, panels and the player — are drawn as pills in one central place: the main action of a block with a 3 dp frame and bold label, every other with a 1.25 dp frame; a button that deletes lends its red to frame and label; a disabled one drops to 38 %. Nothing is filled.
- **Every menu row is a full-width pill.** Popup, long-press and overflow menus draw each action as an outlined pill across the whole menu width, its icon inside at the left and a › at the right when the row opens something. Group dividers are a clear 1 dp darker-accent line, and a menu no longer scrolls while the screen has room for it.
- **Icons are coloured by what the row does** — seven roles: play, start and refresh in green, editing in heavy blue, people and collections in light blue, sharing, queues and playlists in orange, viewing in the accent, skipping and cancelling in rose, deleting in red. This holds in menus, in the settings lists, in the simple home list, on the Dashboard’s panel chips and bar buttons, on the ArtFlow side bar, and on the tiled home.
- **The tiled home’s panel tiles are no longer filled.** They carry the button ground and a thin button frame, so their icons can show a role colour and their labels the text colour.
- **Switches are outlined pills with a solid dot**, right and accent when on, left and an opaque dim yellow when off; check boxes take their tick colour from a role.
- **The 白い熊 音楽 UI page folds.** Its eighteen sections are folded by default, each heading with its own icon in one of seven section colours. Under the title sit a pill that opens the app’s own settings and a wrapping index of chips — tap one to unfold its section and jump there, long-press to drag it, and the sections reorder to match. Fold state and section order are remembered, travel in the export, and can be reset.
- **Every item has a colour role of its own**, set in the section it belongs to: button text, frame, ground and delete red; dialog ground, frame, title, text and note; switch outline and dot, on and off; the check-box tick; menu label, row frame, divider and the seven icon roles; the seven section-icon colours; chip text and frame. Each resets by itself, and “Reset all colours” sits in Maintenance behind a confirmation.
- **Upstream’s dialogs take the dialog roles.** Every bottom sheet and dialog paints its panel from the dialog ground and frame, and its texts from the title, text and note roles; buttons and accent-coloured values inside keep their own roles.

**Japanese for the whole app**

- Felicity has no Japanese translation. This build carries the fork’s own: all 555 of upstream’s strings, its 6 plurals and its 22 billing strings, beside the 300 strings the fork itself adds — the UI page, the diagnostics, the restore dialogs. “日本語 (Japanese)” is in the language list.
- The key sets of the English and Japanese files are compared before every build, so no screen shows English between Japanese lines.

### Rebased onto Felicity 0.0.35_alpha

The fork stack — now 73 commits — replays onto upstream’s new release tag, 89 upstream commits on from `0.0.33_alpha` and across `0.0.34_alpha`; the build counter restarts (versionCode `350003`).

**What upstream brings**

- **AutoEQ headphone profiles** in a section of their own in the EQ presets panel, for 10-band and PEQ profiles, with several DSP fixes for PEQ. The separate “Import PEQ Preset” button is gone.
- **A band input dialog** to type equalizer band values by hand (#169).
- **A weather effect** over the whole app — autumn, summer or winter — with a weather chip on the Dashboard.
- **A sleep timer**, with a button on every player screen and a chip on the Dashboard.
- **Dynamic immersive mode** for the player panels, hiding parts of the interface while playing; toggled in the User Interface preferences.
- **Volume knob position** is selectable (#176), and forward and rewind buttons can be shown on the player.
- **Lyrics search** shows its best matches and previews of the lyrics in the results.
- **Fixes:** album art squeezed in the mini player (#173), swipe-down not working over the album art in the player panels (#174).

### Fork patches that met upstream’s changes

- **The player screens.** Upstream’s sleep-timer button, seek buttons and immersive fade landed in the same `BasePlayerFragment` and player layouts the fork’s visualizer, edge meteors and playback dim live in. Both sides were kept: upstream’s new calls beside the fork’s, and the sleep-timer button re-added to the toolbars the fork had moved.
- **The immersive transition assumed a `ViewGroup` root**, which the fork’s default player no longer has; it now casts and skips the transition otherwise. Only the compiler caught this.
- **The Dashboard’s settings long-press**, the visualizer processor’s imports and the version lines in `music/build.gradle` resolved as on every sync.
- **The trial patch needed nothing.**

### Fixes & behavior

- **A process whose first component is a service no longer dies.** Android Auto binding the media library service, or a Bluetooth media button on a cold process, crashed in the player service’s field initializers; the plain preference singleton is now initialized in the application’s `onCreate`.
- **Relaunching with music loaded no longer crashes.** The last-song restore of a reused media controller is posted to the main looper, so it cannot reach the main activity before its binding is inflated.

### Packaging

- versionName `0.0.35_alpha+003`, versionCode `350003`, foss flavor, arm64-v8a only, signed with the same key as every build since `0.0.26_alpha`, so it updates the previous build in place. Builds `+001` and `+002` were intermediate and are not published.

## 0.0.33_alpha+001 (2026-11-11, base 0.0.33_alpha)

### Rebased onto Felicity 0.0.33_alpha

The 62-commit fork stack replays onto upstream’s new release tag, 115 upstream commits on from `0.0.32_alpha`; the build counter restarts at `+001` (versionCode `330001`). The fork adds no feature of its own in this build — but this is the largest upstream release it has absorbed so far, and the first one to delete code the fork’s own visualizer was built on top of.

**What upstream brings**

- **PEQ preset import.** The equalizer imports parametric presets from AutoEQ and similar tools (#118) — a universal parser, the JSON auto-eq format included — and saves an imported preset automatically under its own name. Several real bugs went with it: a locale mismatch in the parser produced wrong biquad coefficients and therefore the wrong sound, the save-preset dialog previewed PEQ bands as plain EQ, deleting a preset removed the wrong one, resetting the PEQ left its bands behind, and the knobs lost touch focus on rotation.
- **The equalizer graph was reworked.** A self-compensating curve that actually represents the applied values, a proper PEQ preview with inner vertical grid lines, values moved outside the graph boundary, a wave line across the screen, per-band colour tinting, a morph animation when switching modes, and eager preset matching that re-checks every stored preset against the current curve.
- **FFT resolution is selectable** in the **Audio** preferences — a lower resolution costs less battery and renders the visualizer at a faster rate — and the **visualizer latency** has a slider of its own.
- **Visualizer: a new Block skin** (a stacked-block wall, with a non-square variant), **spectrum colour hits** that flash the band that peaked, wider colour spread in wave mode, and skin selection moved from a button group into a menu.
- **Particles and the peak caps are gone.** Upstream removed both toggles from the visualizer menu and deleted the preferences behind them.
- **Lyrics got a magnifying highlight box.** A moving box with physics-driven animation tracks the current line and the current word, with dynamic margins making room for it, gap handling that fades it during instrumental stretches, and a boundary check that stops it breaking mid-word. The renderer stopped caching and dropping static layouts on every frame — a large rendering-performance win — and stopped clipping, so text may overflow its boundary and read as one fluid line. The LRC parser understands romanization and adlibs, blur is no longer cancelled on touch, and a random negative padding that crashed the panel is fixed.
- **Mixes replace the Recommended section.** The dashboard now generates dynamic playlists, with a voronoi-polygon cover generator drawing each card and a refresh control; the card style and its accessibility were revised twice.
- **Search** gained grid layouts for every data type (songs stay a list), an album and artist menu, and shares its album art between the list and the menus instead of loading it twice.
- **Queue management** was reworked: insert-and-play, more handling options, and a last-used timestamp on every stored queue so the oldest one is the one replaced.
- **The library scanner reports multiple states** — discovering, scanning, finishing — with the notification built against a context so it can read its own strings, no longer cancelling the media-control notification out of the shade, and a potential deadlock between the database scanner threads fixed.
- **Album-art accent colours** got **Retro**, **Chic** and **Pastel** palette styles and a zone selector, and the palette generator produces smoother colours in dark mode.
- **The Tiled Home uses a spanned layout manager** for more natural tile sizes, and stopped losing its scroll position, its mini-player padding and some of its tiles outright.
- **Accessibility:** the outline toggle is decoupled from the highlight toggle, so an outlined surface no longer has to carry the accent stroke as well.
- **Fixes:** a random OOM on faulty bitmaps stuck in the processing pipeline (#165), duplicate view-holder item ids that crashed the app (#165), the wrong album art in the mini player, an empty shuffle button on some panels, a hidden margin in the equalizer, overscroll and nested-scroll behaviour in the view flipper, and seekbar labels clipping while sliding. Deleting a song now deletes its lyrics sidecar by default.
- **Translations:** new French and Polish from Crowdin; `Purchase.kt` was refactored, with no new paywall path.
- The toolchain is untouched: Gradle 9.8.1, AGP 9.1.1, Kotlin 2.3.21, KSP 2.3.4, NDK `28.2.13676358`, as in the previous release.

### Fork patches that met upstream’s changes

Five rebase conflicts and two semantic ones — the heaviest sync since the fork started.

- **The visualizer was re-derived, not merged.** Upstream rewrote `FelicityVisualizer.kt` for the Block skin, the spectrum hits and the latency slider, including the whole of `drawBars()` and a new per-band `updatePeak()` / `bandPaint()` structure; a three-way merge of the fork’s version against that would have been guesswork. Upstream’s file was taken whole and the fork’s ten changes re-applied onto it by assertion, each one failing loudly if its anchor had moved: the `ShiroikumaPreferences` import, the theme branch that honours the fork’s visualizer colour and master switch, the fork branch in `buildAccentColors()`, `visualizerPrimaryColor()`, the `@Volatile` silence latch with `dropToSilence()` / `wakeFromSilence()`, the latch check and snap-to-zero inside the band-target loop, the absolute `BAR_THICKNESS_DP = 2f` in place of upstream’s `BAR_GAP_FRACTION`, and the two-pass `drawBars()` — physics over the 40 real bands through upstream’s new `updatePeak()`, then the dense interpolated thin-bar pass painting through upstream’s `bandPaint(j)` / `peakPaint(j)`. The result is the same 2 dp blue bar wall that eases to zero on pause, now drawn with upstream’s current machinery.
- **Peak dots stay off without a preference to turn them off.** Upstream deleted `VisualizerPreferences.CAPS_ENABLED` and `setVisualizerCapsState()` along with the toggles, so the fork’s hunks that defaulted them off had nothing left to patch. The internal `capsEnabled` flag and `applyCapAlpha()` survive inside the visualizer and now default to `false` — the only switch left, and it keeps the caps off. The dead `app:vizParticlesEnabled` attribute came out of all three player layouts, which keep the fork’s moved overlay element.
- **The scanner status pill met a restructured `LoaderNotification` for the second time.** Upstream’s multi-state notification brought a `Phase` enum, a `postRateLimitedLocked()` helper and separate `scannedFiles` / `totalFiles` counters. Upstream’s structure was taken verbatim and all six `LibraryScanState` hooks re-inserted — `begin()`, `setTotal()`, `updateProgress()` ahead of both the early return and the rate-limited post, `dismiss()` and `dismissForce()` — with `invalidate()` deliberately left without an `end()`, since a fresh `begin()` always follows it and the pill must not blink.
- **Upstream’s ten new scan-state strings say “directories”.** They landed in the same `strings.xml` hunk as the fork’s folder-to-directory pass, so `scan_state_discovering` and `scan_library_summary` were written the fork’s way rather than merged and then swept later.
- **The artist whitelist reached Android Auto.** Upstream added a whitelist of artist names that must never be split on separators, changing `AudioRepository.artistFieldMatchesName()` to take it as a third parameter. The signature change compiled everywhere except the fork’s own car browse tree, which filters by that predicate — the `ARTIST_PREFIX` branch now passes the very same set the app uses, and `getWhitelist()` loses its `private` modifier for it. A merge that silently dropped the parameter would have given the car a different artist listing from the app.
- **The settings page lost its binding fields to its base class.** Upstream consolidated common statements into `PreferenceFragment`, which now declares `binding` and `headerBinding` itself, typed for `FragmentPreferenceAppearanceBinding` and inflated only when `titleRes != 0`. The 白い熊 音楽 UI page inflates its own layout, so its fields cannot be overrides of those; they are renamed `skBinding` / `skHeaderBinding` (34 call sites), and the base’s lifecycle code stays inert because the page leaves `titleRes` at 0.
- **Smaller ones:** the dashboard’s settings long-press merged with upstream’s renamed Mixes refresh (`binding.refreshMixes` / `mixesViewModel.refresh()`, where Recommended used to be), upstream’s new `setOutlinedRippleBackground()` was kept beside the fork’s border stroke in `LayoutBackground`, and the version lines in `music/build.gradle` resolved as on every sync.
- **The trial patch needed nothing.** `TrialPreferences.kt` is byte-identical to its `0.0.32_alpha` state and all four gate call sites are unchanged, so the force-full-version commit replayed verbatim; `Purchase.kt`’s refactor adds no new gate.
- **One build failure was not a conflict at all.** `:repository:kspReleaseKotlin` failed with `[MissingType]` on `EqualizerPreset` and a Room processor that could not process `EqualizerDatabase`. The same task built fine at the plain tag in a throwaway worktree and fine on a second run in the fork: KSP’s incremental state still held the pre-rebase `:shared` jar, which predates upstream’s new `ParsedBand`. Nothing to fix.

### Packaging

- versionName `0.0.33_alpha+001`, versionCode `330001`, foss flavor, arm64-v8a only, signed with the same key as every build since `0.0.26_alpha` (certificate SHA-256 `926145a9…6451f47`), so it updates the previous build in place.

## 0.0.32_alpha+004 (2026-11-10, base 0.0.32_alpha)

### Switches are an outlined pill with a solid dot

Upstream's `FelicitySwitch` paints a filled track and a hollow **white** ring, and white is the one colour the black-yellow theme has no place for — a hollow ring also reads as a hole rather than as a control.

The fork's own switch, `SkSwitch`, draws it the way the rest of the theme is drawn: a 2 dp fully round outline with the background showing through, and a solid dot inside it that sits on the right when on and on the left when off. 52 × 28 dp, the dot 46 % of the track height, 180 ms to travel.

It is modelled on 白い熊 自由作業盤's switch with two corrections. The on state is **not** a filled yellow slab — it is that app's *off* treatment, outline plus a solid dot, in the accent `#FFFF00`. And the off state is the same outline in a dimmer, **opaque** yellow rather than a faded bright one: dimming by alpha looks disabled and lets the background through unevenly. Three values were rendered and compared — `#C8C800`, `#B3B300` and `#8C8C00` — and the darkest was chosen, so a switch that is off is never mistaken for one of the dim-gold notes beside it.

Keeping one shape for both states means a column of switches reads as one column; only the brightness and the dot's side change.

Neither colour is a constant. On follows the accent, and off is a new settable role — **Switch off (outlined)** — deriving to `#8C8C00` from the foundation slots and carrying its own row under Colors, so it can be retuned on the phone. It is deliberately separate from the existing **Switch off**, which fills the track of the stock switches and would be far too loud at this brightness. **Settings note**, added in the previous build, joins the colour-key list it should have been in.

This is scoped to the fork's own settings rows. Swapping the widget app-wide would mean rewriting roughly forty `(view as FelicitySwitch)` casts in upstream's `PreferenceFragment`, so the upstream preference screens keep theirs for now.

## 0.0.32_alpha+003 (2026-11-10, base 0.0.32_alpha)

### The app was leaking a screen per fold

白い熊 音楽 was flagged `LEAKING` by 白い熊 応用管理's process monitor: **7 activities, 2 windows**. Reading the live process on the phone confirmed it exactly. `dumpsys activity activities` showed one `MainActivity` record holding **six** `ConnectionRecord`s to `FelicityPlayerService` and a second holding one — seven live service bindings, matching `Activities: 7` and `ViewRootImpl: 2` in `dumpsys meminfo`. Five destroyed screens were still resident, with 1482 Views, 208 MB of native heap and 137 MB of GPU memory behind them: **406 MB against a 93 MB baseline**.

Each of those bindings was one `MediaController`. `BaseActivity` built its controller with the **Activity** as the Context and then skipped releasing it whenever the teardown was a configuration change, to avoid the brief audio freeze a rebuild causes. But the recreated Activity starts with a null field, so it built another one — and the old controller, holding its Activity in its own `context` field, in its `SessionServiceConnection` and in the binding that connection opened, kept that whole screen alive. Every fold, unfold and rotation stranded one more.

The controller now belongs to the process:

- `MediaPlaybackManager` owns it. `getConnectedController()` hands the live one back, `attachUi()`/`detachUi()` count the attached screens, and the controller is released only when the last one is destroyed for good — never on a configuration change, and never while another Activity is still up.
- `initMediaController()` reuses that controller instead of building a second, and builds on the **application** Context when there is none.
- The disconnect watcher moved from an anonymous `Player.Listener` inside `BaseActivity` into the manager, so the controller's listener set no longer reaches a screen.
- `onDestroy` drops its reference and cancels a still-pending future rather than releasing a controller someone else may now be using.

The audio freeze the old code worked around does not come back: the controller is no longer torn down across a configuration change at all, so there is nothing to reconnect and re-prepare.

### Diagnostics in the UI settings

Finding that leak meant reading `dumpsys` over adb with the leaking process still alive — which only works if someone is at the PC at the right moment. The app now records it for itself. A new **Diagnostics** section on the 白い熊 音楽 UI page, modelled on 白い熊 地図's, with every log behind its own switch and all of them off by default.

- **Screens and leaks** — every screen created and destroyed with the configuration-change flag, and then the test that matters: each destroyed screen is held by a weak reference and looked at again after a forced collection. Still reachable means it leaked, and the line says `RETAINED`. LeakCanary's core trick without the library, so it works in the signed release build.
- **Memory samples** — once a minute, the same figures `dumpsys meminfo` prints for the process: total PSS and the Java, native and graphics splits, plus live screens, retained screens and how many media controllers the process holds. The graphics figure is what gave this leak away.
- **Playback** — play, pause, stop, track changes, seeks and queue replacements.
- **Service and session** — the player service starting and stopping, and every controller built, reused, opened, closed or disconnected.
- **Library** — scans, with how long they took.
- **Automation** — intents and broadcasts, and whether each was let in.

Then **Recorded data**: what is stored (counted off the main thread), keep for N days (0 = everything, the default, applied at start and on leaving the page), export into a dated subdirectory of a directory picked each time, share through the app's FileProvider, and purge behind a dialog that first says how many files, how big, and which days go. While anything is recording an ongoing notification says so, with **Mark** — a numbered line to find afterwards — and **Turn all off**.

Files live in `/sdcard/Android/data/shiroikuma.ongaku/files/diag/`, one per day, capped at 64 MB, and are **always `.txt`, never `.log`** — EMUI's Phone Manager deletes `*.log` under `Android/data` overnight while the phone charges. Anything an older build wrote as `.log` is renamed in on start, prepending when that day's `.txt` already exists. The writer also checks its file still exists before each line: a stream held open across a deletion goes on writing into the unlinked inode, silently, and every later line is lost.

The machinery lives in `:shared`, so every module can record into the same switches.

### Every pressable row on the settings page is a pill

The page gave no clue that "Export / Import…" or "Import PowerAmp ratings" were things to press — they were drawn exactly like the headings above them. A row that does something when tapped is now an outlined pill, never filled, **as wide as its label** rather than stretched across the line, with its explanation beneath it in dim gold.

Seven rows became pills: Export / Import… as the section's one panel, so the 3 dp bold main pill; Waiting restore, Import PowerAmp ratings, Import PowerAmp album art and All-files access, each with a chevron since each opens something; Regenerate token and Download missing album art without one, since they act in place. Rows carrying their own control — switches, colour swatches, sliders, the font and token values — stay plain rows, because the control is already the affordance.

With it:

- A new settable colour role, **Settings note (dim gold)**, for the descriptions and the thin rule down an explained item's left edge. It derives from the foundation slots (`#C8C800` on black-yellow) so it follows a changed text colour, and it has its own row under Text rather than being a hard-coded constant.
- **Minimal row padding everywhere** — 2 dp top and bottom, with the platform's 48 dp minimum height stripped off the rows and the switches inside them.
- The two automation switches, whose meaning is not obvious from their labels, became described rows.
- **Dialog pills tell main from regular by weight again.** Every button had been drawn at 1.5 dp bold, so a confirm and a Cancel looked identical; the positive button now gets 3 dp bold and the rest 1.25 dp regular, in `SkDialogChrome` and the Export/Import panel alike. Use and Choose… in the waiting-restore sheet are marked as their block's main action.
- Ripples go to the specified 30 % accent.

### A directory is a directory

Every user-visible string that said "folder" now says "directory": the **Directories** library mode and its **Directory Hierarchy**, Storage Directory Access and the setup screen behind it, Skip Hidden Directories, Manage Music Directories, both play/shuffle scope dialogs with their subdirectories, the scan summary, and the fork's own directory-grant repair dialog. `SkFolderGrants` and `SkFolderGrantDialog` were renamed to `SkDirectoryGrants` and `SkDirectoryGrantDialog` with the comment prose around them.

The string *names* and upstream's private identifiers keep their spelling — nobody reads them, and renaming them would conflict on every rebase for no visible gain. The nine translation files are untouched.

## 0.0.32_alpha+001 (2026-10-20, base 0.0.32_alpha)

### Shuffle draws from the whole library again

The reason for this build. With thousands of songs in the library, pressing **Shuffle** on the Songs page kept playing from the same pool of roughly a hundred tracks — a different order each time, but the same songs and the same artists.

Upstream's `smartShuffle` grouped every song by artist, sorted those groups by descending size, dealt them round-robin into as many buckets as the most prolific artist had songs, shuffled each bucket, and then concatenated the buckets **in a fixed order**. Bucket 0 therefore always supplied the opening stretch of the queue, and its membership was decided by a stable sort rather than by chance — so the same small set of artists opened every single shuffle.

It is replaced by a plain uniform Fisher–Yates shuffle followed by one bounded forward pass that swaps a song with the nearest later song by a different artist whenever two neighbours share one, preserving upstream's intent that the same artist should not play back-to-back. The repair pass looks ahead at most 32 positions; when an artist genuinely dominates the rest of the queue the repeat is accepted rather than scanned for endlessly.

Measured over 12 shuffles of a 3000-song library, the old algorithm drew its first 100 songs from a pool of 434 with 42.7 % mean pairwise overlap and 22 songs present every time. The new one matches the true-random baseline exactly — 1010 distinct songs, 3.2 % overlap, none always present — while holding adjacent same-artist repeats at zero, where a bare shuffle leaves about 62. On the phone, fifteen consecutive shuffles of a 1515-track library produced fifteen different songs by fifteen different artists.

The redundant second shuffle inside `MediaPlaybackManager.setSongs()` is dropped at the same time. The shuffle button shuffles the list itself so that it works even with the shuffle preference off, and the manager then reshuffled the already-random queue — a second full pass over the library for no benefit. A `preShuffled` flag now tells the manager to take the caller's order as given, and the queue position is no longer forced to 0 on that path.

### Rebased onto Felicity 0.0.31_alpha and 0.0.32_alpha

Two upstream releases land in this build: `0.0.31_alpha` was tracked from 2026-10-02 but never published from this fork, so its changes ship here for the first time. The stack is 51 commits; the build counter restarts at `+001` (versionCode `320001`).

**From 0.0.31_alpha (57 upstream commits)**

- **Queue management dialog**, and a shuffle button on the **Folders Hierarchy** panel.
- **Search got substantially better**: untagged files are matched by filename and path rather than being invisible, exact title matches rank first (#136), and more search filters were added.
- **Volume dialog revamped** with dot indicators.
- **Miniplayer**: a slider to resize it in landscape (#23), and a fix for its scaling leaking into portrait.
- Artists and albums are **sorted before being added to the queue** (#158).
- **Waveform**: yaw rotation applied to the bookmark dots, and the optics proportions corrected under that rotation.
- **Fixes**: the first LRC line's highlight; a scanning notification that persisted across rescans; a pause delay on both the AAudio and Oboe sinks; the crash-activity layout; the artist-panel button in the ArtFlow home (#23); dismissing the keyboard popping fragments and three separate padding and window-bar problems in the metadata editor (#155); the cancel button in the app-label dialog; a double measure pass and text overlapping drawn buttons in the media-aware layouts; and artist-artwork cache collisions.
- The extra queue and lyrics buttons were removed, and the shuffle button was hidden when the queue held fewer than two songs — a change `0.0.32_alpha` then reversed.
- **Persian** and **Ukrainian** language support, with Russian and Polish updates; non-translatable strings relocated.

**From 0.0.32_alpha (25 upstream commits)**

- **The Lyrics interface was revamped** — an album-art toggle, Felicity media controls inside the panel, true crossfade on the album art, a vignette, and theme and status-bar colour fixes.
- A dialog to **play songs recursively in the Folders Hierarchy** — the current directory alone, or it together with all its subdirectories — plus a media-state consistency fix there.
- **Playback no longer freezes after audio-focus loss during a call.** Upstream rewrote roughly 800 lines of the AAudio and Oboe native players for this; it is by far the largest change in the release.
- **A dashboard crash** when a song was played too early during app launch.
- Fixes for a low tile count in the tiled home, clearing selections popping two screens at once, and the dot-indicator colour in the volume knob.
- The hidden-shuffle-button behaviour added in `0.0.31_alpha` was reverted.
- New **Polish** translations.

### Fork patches that met upstream's changes

- **One conflict across 51 replayed commits** — upstream's literal `versionCode` / `versionName` lines in `music/build.gradle` against the fork's `-P`-driven block, as on every sync. Resolved the usual way.
- **The shuffle fix and upstream's shuffle-button change share a file.** `0.0.32_alpha` deletes the queue-size check that hid the shuffle button, seven lines inside `MediaFragment.kt`; the fork's `preShuffled` call site sits about 970 lines away in the same file, and the two merged without touching each other.
- **Every other customization anchor was untouched upstream** in this range — `TrialPreferences.kt`, `Shuffle.kt`, `MediaPlaybackManager.kt`, `LoaderNotification.kt` and `FelicityPlayerService.kt` — so the trial removal, the scanner status pill and the Android Auto resumption override all replayed clean. `LoaderNotification.kt` does change on upstream's master, but only in commits that came after the `0.0.32_alpha` tag.
- Verified in the compiled bytecode rather than the source: `Shuffle.class` carries the new `spreadGroups` pass with exactly one `shuffled()` call and no trace of the bucket code, and `TrialPreferences.isFullVersion()` / `isTrialExpired()` compile to constant `true` / `false`.

### Packaging

- **Gradle wrapper 9.3.1 → 9.8.1** (upstream's bump; the `distributionSha256Sum` pin was dropped with it). AGP 9.1.1, Kotlin 2.3.21, KSP 2.3.4 and the NDK pin `28.2.13676358` are unchanged, and `org.gradle.tooling.parallel` was enabled upstream.
- versionName `0.0.32_alpha+001`, versionCode `320001`, foss flavor, arm64-v8a only.

## 0.0.30_alpha+001 (2026-09-13, base 0.0.30_alpha)

### Rebased onto Felicity 0.0.30_alpha

The whole fork stack (46 commits) replays onto upstream's new release tag; the build counter restarts at `+001` (versionCode `300001`). What upstream brings, and what it did to our layer:

- **Waveform seekbar, two ways.** The player screens now offer two waveform styles, switched from the waveform menu: a *scrolling* waveform that moves right-to-left under the playhead as the song plays, and a *full* waveform that shows the entire song at once with the played portion highlighted. Full mode gets a congestion normalisation so a dense song does not collapse into a wall; the optics lens works in both; a waveform no longer re-animates on relaunch, and full mode no longer trims the wave at the ends. The same waveform preferences now also drive the waveform in the Lyrics panel. The seekbar itself stopped jumping backwards while it re-syncs to the player — its position is monotonic again. Upstream rewrote most of `WaveformSeekbar.kt` for this; the fork's thin-seekbar attributes (`wsbUpsample` and friends) merged without a conflict.
- **A crash on cold-start resume.** When a media-button press — Bluetooth play, a headset button, Android Auto — started the player service from a dead process, media3 asked for a queue, got none, never called `startForeground()`, and the framework killed the app with a `ForegroundServiceDidNotStartInTimeException`. Upstream now answers that request with the last saved queue. See below for how this meets the fork's own resumption path.
- **Favourites stay consistent.** Toggling a favourite from a song list whose `Audio` object is a different instance than the one now playing used to leave the player screen and the notification with a stale heart; upstream now updates the real now-playing instance too.
- **Playing queue.** A **Clear queue** button in the queue header; the queue index no longer drifts out of step after edits (#131); with repeat-queue on, the pager scrolls in an infinite loop instead of stopping at the ends.
- **Player.** Tapping the artist or album name in the player opens that artist or album page.
- **Accessibility.** A **Reduce animations** toggle in the accessibility preferences; the dashboard's "recommended" grid no longer over-animates.
- **Dashboard.** The scroll view kept losing its bottom padding when the mini player re-attached, so the mini player overlapped the last rows; fixed.
- **Library scanner.** The "Scanning Library" notification was rebuilt: each scan gets a generation token that every progress update and dismissal must present, a lock guards the whole state so a cancelled scan's straggling producer can never resurrect the notification (the ghost "Scanning Library" that stayed forever), updates are rate-limited so a big library no longer storms the shade, and an `invalidate()` lets a cancel-and-restart replace the notification in place without a blink.
- Also new upstream: the song menu no longer shows an extra divider when artist and album are empty, several button-group preferences in the behaviour panel became popup menus so localised labels stop overflowing, and Polish translations.

### Fork patches that met upstream's changes

- **Scanner status pill.** The pill above the mini player (`LibraryScanState`) is fed by six one-line hooks inside `LoaderNotification`; upstream restructured exactly those methods. The hooks are re-derived onto the new class: `begin()` raises the pill inside the lock, `setTotal()` and `dismiss()` only for the matching generation, and the progress hook sits *ahead* of upstream's new rate limit, so the pill keeps counting every file while the shade is throttled. `invalidate()` deliberately leaves the pill up — a fresh `begin()` always follows it, so the pill does not blink either.
- **Cold-start playback resumption.** Upstream's crash fix overrides media3's deprecated two-argument `onPlaybackResumption`; the fork's Android Auto layer has overridden the three-argument one since `0.0.26_alpha+19`, and media3 calls only that overload (its default delegates to the two-argument one). Upstream's override is therefore unreachable in this build and the crash was already covered here — the fork's override has been returning the saved queue, or the recently-added songs when there is none, all along. Its one genuine addition, mirroring the restored queue and active queue id into `MediaPlaybackManager` so the in-app queue matches what media3 is about to play, is folded into the fork's override for both paths. The car UI keeps the fork's richer items (artwork, duration).
- **Favourite flips.** The automation layer re-emits `TRACK_CHANGED` when the current song's favourite state flips, so 自由作業盤 self-corrects; that broadcast now sits inside upstream's corrected block, after the now-playing instance has been updated.
- The two perennial conflicts — upstream's literal version lines in `music/build.gradle` and the fork README — resolved as every sync.

## 0.0.29_alpha+005 (2026-09-10, base 0.0.29_alpha)

The first restore onto a wiped phone through 白い熊 応用管理 came back with an app that opened on the Setup screen and showed nothing: the settings had arrived, but the music folder's grant had not — it belongs to an installation, not to its data — and the favourites and playlists had been matched against a library that was still empty, and reported as restored. This release makes that restore finish itself. (+003 and +004 were the two intermediate builds; +005 is what ships.)

### The music folder's grant is asked for back

- **The folder list travels.** `saf_granted_tree_uris` is no longer excluded from the export; on import it is merged as a **union** with whatever the phone already has, because a list of folders is a record, not a setting to overwrite.
- **The SAF check answers from reality.** `isSAFAccessGranted()` used to read the folder list alone, which after a restore said 「音楽」 while nothing could be read, and sent the app straight to an empty home screen. It now requires that a recorded folder is actually held by this installation (`SkFolderGrants`, in the decorations module so the permission check can reach it).
- **The Setup screen names what is missing.** Under the granted-folders list: 「Access lost — needs granting again (the picker opens there): • 〇/[277] 音楽」, and the folder button opens the system picker *at* that folder, so re-granting is a confirmation rather than a search. Re-picking the same folder yields a **byte-identical** tree URI — document ids are path-based — so every row that pointed at it works again with nothing rewritten (the model 書籍閲覧 proved on the same phone the day before).
- **A launch-time gate for every later launch** (`SkFolderGrantDialog`): whenever the list names a folder this install cannot read, a black-yellow dialog names it, with 「Choose the folder」 (picker opens there, then the scan starts), 「Forget it」 (the folder leaves the list) and 「Not now」 (asked again next launch — a folder declined today may be wanted back tomorrow, and the cost is one glance). A re-grant of a *parent* folder counts as covering the old one.
- When 応用管理 restores the URI grant itself (its permissions stage carries SAF grants when it has the privilege), none of this is needed and none of it appears; it is the fallback for when the grant does not come across.

### The data restore is deferred, never dropped

- **Every favourite or playlist song that finds no library row is kept waiting** in `files/shiroikuma_pending_restore/` and tried again at the end of every library scan (`AudioDatabaseLoader.onLibraryScanned` → `SkBackup.applyPending`). What matches drains out of the file; what still matches nothing stays for the next scan. A song favourited by the first pass and un-favourited by hand afterwards is not in the file any more, so it is never re-favourited behind your back. A second restore before the scan merges into the first — favourites as a set, playlists by name with their owed songs appended once.
- **Import into a never-launched install is now the intended order.** The provider header's `requires_launch_first` is `false`: nothing merges against first-run defaults, and the scan that fills the library cannot run before the folder has been granted anyway. The import summary says 「N kept waiting for the next library scan」.
- **Preference writes in the import path use `commit()`** rather than `apply()`, so they are on disk before the reply that triggers 応用管理's force-stop — the same fence 書類管理 added the week before.

### Songs are identified by document id, path second — archive format 2

- Upstream's `path` column is **approximate**: it is filled after the scan by matching each row's (title, artist, album) against MediaStore, so two files with the same tags share one path and a file MediaStore describes differently has none. On the new phone five of 341 favourites sat unmatched after a full scan with their files present and scanned.
- The scanner's real key is the **SAF document id** (`primary:〇/[277] 音楽/…/x.mp3`), derived from the path alone and identical wherever the same files sit under the same folder. Favourites and playlist songs are now written as `{"doc": …, "path": …}` objects (`manifest.json` version 2, `min_format_readable` still 1); format-1 archives still read, and a bare path is converted to a document id before matching. Matching order: document id, path, path-as-document-id — each exact and NFC-normalised.

### The app says what it is doing

- **A library status pill above the mini player** (`LibraryScanState`, fed by the same calls that drive the shade notification): 「Scanning the library — 楽曲 1234/8942」 while a scan runs, 「Restore waiting for the scan: 341 favorites · 2 playlists (38 songs)」 while data waits (「…waiting for a library scan」 when no scan is running yet), and a 「✓ Restored 341 favorites · 2 playlists (38 songs)」 flash when a pass attaches something. It follows the mini player and stops above the navigation bar once the player has slid away. A scan with nothing waiting on it earns the pill only after 1.5 s, so the refresh-on-resume scan of an unchanged library never blinks it. A restored copy used to open on an empty home screen and sit silent for the minutes a full scan takes, indistinguishable from a broken one.
- **The waiting room** (`SkPendingRestoreDialog`), opened from the pill or from the new 「Waiting restore…」 row under Export / Import on the UI page (visible only while something waits): every unmatched favourite and playlist song with its file name and folder, beside what the library holds under the same file name — one hit → 「Use」, several → 「Choose…」, none → just 「Discard」 — plus 「Retry now」 (the automatic pass), 「Use all suggestions」 (every one-hit entry at once), 「Discard all」 and 「Close」. Nothing there is guessed on your behalf.

### Smaller things in the same layer

- `SkDialogChrome` carries the fork's dialog look (bordered window, pill buttons, app typeface) for the dialogs outside the UI page.
- The headless export progress feed is unchanged and worth knowing about: it lets through at most one progress broadcast every 500 ms plus the unthrottled final 完了, so a sub-second export shows only 区分 1/6 and 6/6 in 応用管理's log while all six categories are written.

## 0.0.29_alpha+002 (2026-09-04, base 0.0.29_alpha)

### 保存復元 v2 — the token stops being the gate

- **Automation is on out of the box, and the token is opt-in.** The master switch used to ship off and every caller had to present a secret pasted out of this app's settings. That is the wrong shape for what this is now for: a pasted secret **cannot survive a wipe**, and the case the automation family exists to serve is 白い熊 応用管理 restoring apps *and their data* onto a clean phone, where nothing has been configured and nobody has pasted anything. So `sk_automation_enabled` now defaults **on**, and a new 「Use authorization token?」 switch — default **off** — decides whether a token is checked at all. It stays a switch rather than being removed: it is the only way to close this app off, and a feature that can be turned on but never off is one you cannot retreat from.
- **A token sent to an app that is not asking for one is ignored, never refused.** Tokens live in task arguments and workspace variables that outlive the setting they were pasted for, so a caller configured last year keeps working. Refusing it would turn "a switch was turned off" into "half the batch mysteriously fails".
- **One `refuse()` is the whole gate.** The headless export receiver, the new data door and the `shiroikuma.ongaku.AUTOMATION` activity all ask the same function, so "automation disabled" and "bad token" cannot drift apart between them — they remain distinct answers because they debug differently.
- **The AUTOMATION intent surface is untouched.** Same action string, and both rejection lines byte-for-byte what they were, so the 良 / 削除 / play-playlist tasks in 白い熊 自由作業盤's workspace keep working — the relaxed gate reached them without renaming anything they key on.

### The data door — a backup that survives a clean phone

- **A `ContentProvider` at `shiroikuma.ongaku.automation`**, answering `describe` / `export` / `import` / `cancel`. It exists because **a broadcast cannot tell you who sent it**: the old answer to that was the shared secret, and taking the secret away would otherwise mean any app on the phone could harvest this one's data, since the *caller* supplies the destination. A provider gets the caller's identity from the framework.
- **The caller is checked three ways, each because the one before it is not enough:** an exact package name from a two-entry map (never a prefix — a name cannot be taken while the real package is installed, but any sideloaded app may call itself `shiroikuma.evil` and pass a prefix test); the uid the kernel reports, which cannot be borrowed; and a **pinned signing certificate**, which closes the real gap — whichever caller is absent from a device is a name anyone can take, and a clean phone is exactly a device where not everything is installed yet.
- **The archive moves through a descriptor the caller opened**, not a path and not a URI. 応用管理 assembles a backup in a temporary directory it renames on commit, and encrypts and checksums *per file it knows about* — a file this app dropped in itself would be renamed out from under it, would sit in plaintext inside an encrypted backup, and would be unverified rather than verified-and-failing. A descriptor is also a capability that expires when it is closed.
- **`import` exists only here.** It never gets a broadcast action: an import overwrites this app's data, and the export receiver is exported with no permission, so an import there would let any app on the phone wipe this one.
- The work runs in a foreground service — a binder call returns in milliseconds and this can run for minutes — with the descriptor duplicated before it leaves the provider (the original belongs to the binder transaction and is closed the moment the call returns) and closed in a `finally` on every path, including a foreground start the platform refuses.
- **`"requires_launch_first": true`.** This app is one of the exceptions, deliberately: ratings and playlists are stored as file paths and re-attached at import by matching them against the scanned library, so importing into a freshly installed, never-launched app would match nothing and report success over silently dropped favourites and playlists.

### Every automation setting now stays on this phone

- The token was already excluded from the export ZIP; **the master switch and the new token-required switch now are too.** Unlike most sister apps, this fork keeps its automation state in the app's ordinary preferences rather than a device-local file, so that exclusion set is the only thing holding them here. A require-token flag travelling in a backup would demand a secret the restoring phone has never been given; an enabled flag restored as off would quietly close the app off on a phone just set up — precisely the clean-phone case this version exists for.
- The exclusion is **fail-closed for the whole category** rather than a name-by-name list: a preference added to the automation store later cannot start travelling merely because nobody remembered to name it.
- **Consequence, stated plainly:** the `automation` export category now writes an empty object. Its id is kept anyway so a caller holding a saved item list is never answered `ERROR:unknown category in items`, and it is relabelled **“Automation (device-local)”** so the empty file is not a puzzle. An older ZIP that still carries the flags cannot reintroduce them either — import filters through the same predicate.

### A `<queries>` element the fork never had

- Android 11+ filters package visibility, and `setPackage()` on a reply broadcast **fails silently** without a declaration — the export runs, writes correctly, and is never heard of. This fork carried **no `<queries>` element at all**, so every reply it has ever sent has been resting on implicit visibility (granted because the caller had just started one of our components) rather than on anything declared. Both callers — 白い熊 応用管理 and 白い熊 自由作業盤 — are now named. The same filtering applies to `getPackageInfo` and `getPackagesForUid`, so without it an invisible caller would fail the new identity check as "signature unreadable" rather than merely losing its reply.

### Smaller things in the same layer

- **One progress sender for both doors.** The export receiver's throttled reporter and the data door's are now the same object, parameterised on the correlation id, which it sets in both the `reply_id` and `job_id` extras so one reader serves both. Two copies of the same watchdog drift, and the one that drifts is always the one nobody is looking at. Real counts, never a percentage; the mandatory final message is sent on both paths.
- The settings page gains the 「Use authorization token?」 row inside the existing Export/Import section — not a section of its own, because this is a backup feature — and the token and Regenerate rows are hidden unless it is on: a secret sitting under an off switch invites pasting it somewhere it will do nothing.

## 0.0.29_alpha+001 (2026-08-24, base 0.0.29_alpha)

### Rebased onto Felicity 0.0.29_alpha

The whole fork stack (40 commits) replays onto upstream's new release tag. What it brings, and what it did to our layer:

- **Audio engine.** Upstream fixed a state-change latency bug in the AAudio and Oboe sinks — pause used to take seconds to actually go quiet while the playback thread worked through a backlog of already-decoded buffers; it now silences the active native route on the spot. Alongside it: static gaps in both sinks, and inconsistent DSP processing when audio runs through a secondary sink. All of it lands in code the fork does not patch, so it arrives intact.
- **USB DAC teardown.** Detaching a DAC could take the player service down with it. Upstream reordered `onDestroy()` so the player and media session are released *first* — `ExoPlayer.release()` blocks until the sink has removed its own USB listener on the correct thread — and only then detaches the driver. Our 音楽端灯 teardown (dropping the system-wide overlay and its screen-state receiver) keeps its place at the top of that method, above upstream's reordered sequence.
- **Lyrics.** The plain-lyrics curtain animation no longer starts from the top, so lines stop taking an age to fully appear.
- Also new upstream: a shuffle button in the playing-queue header, a clear button in the search panel, the fast-scroll button hidden when search results are empty, bookmarks animating again, the dashboard header strip's fading edge fixed, and tapping the widget now opens the app.

### Browse pages — upstream turned our ordering into a setting

- 0.0.29_alpha ships **“Show Songs First”**, a preference in the UI settings that decides whether the song list leads a detail page or trails the album, artist and genre carousels. That is precisely what this fork's own `PageAdapter` commit had hard-coded since `0.0.26_alpha+30`, so the commit is **dropped** in favour of upstream's implementation — one less patch to carry, and the behaviour is now yours to change without a rebuild.
- Upstream defaults the toggle to songs-first. The fork **defaults it to off**, keeping the order established here — the cumulative sections lead, the individual songs form the final block — so nothing moves under you on update. Flip it in the interface preferences, under the new **Pages** heading, if you want the stock order back.

### Fork patches that met upstream's changes

- **Waveform seekbar.** Upstream added `wsbOptics`, a fish-eye lens strength that bends the waveform around the playhead (default `0.0`, flat, with a slider in the waveform menu). It sits beside our `wsbUpsample` attribute — the interpolated bars that keep the thin 2 dp waveform as dense as the visualizer's row — both attributes kept, neither overriding the other.
- **Visualizer.** Upstream removed the “disable bars” toggle entirely: the `BARS_ENABLED` preference, its dialog row and layout, and the wiring in the player fragment are gone, though the view's `barsEnabled` property remains. Nothing in the fork depended on that preference, so the removal is taken as-is; our particles-off and caps-off defaults, and the live repaint on a 白い熊 音楽 UI colour change, are untouched.

### Heads-up on an upstream default change

- Upstream flipped **“Skip Hidden Files”** and **“Skip .nomedia”** to **off** by default. The fork does not patch those, so an install that never touched either toggle will now let a library rescan pick up hidden files and `.nomedia` folders it previously ignored. Turn them back on in the library settings if that is not what you want.

## 0.0.28_alpha+005 (2026-08-12, base 0.0.28_alpha)

### The player opens where the music is

- **Launching the app now lands on the playing view.** Tapping the launcher icon mid-song, or firing a 自由作業盤 shortcut that starts a track, used to leave you on the home panel with the playing song reduced to the mini player line at the bottom — one more tap away from the screen you actually opened the app for. The player is now opened for you, through the very same `ScopedFragment.openFragment` call that line makes, so the page is identical to the one reached by hand: same transition, same back-stack position, one press of back returns to the library.
- Deliberately narrow, so it never hijacks a page that is yours:
  - **Only over the home panel.** Home is the one screen committed without a back-stack entry, so an empty back stack is a reliable "the user has not navigated anywhere". A song list, the equalizer, preferences — left alone. The setup and paywall screens are never covered either.
  - **Only on a real launch.** A flag set in `onStop()` separates the app actually going away from a dialog or a permission prompt merely covering it; without that distinction every dismissed dialog would throw you back to the player.
  - **Only while playing**, and only for a moment. The shortcut fires its play op and the launch at the same instant, so playback may not have started when the app decides what to show — the auto-open is therefore armed for three seconds after entering the foreground and also fires on a `PLAYBACK_PLAYING` that lands inside that window. Once it expires, pressing play on the mini player leaves the current page where it is. On a cold start the countdown only begins at `onStateReady()`, since the database restore can outlast the window itself.

### The playback dim no longer misses the beat it was told about

- **Symptom:** the player screen reached by relaunching the app, or open when an automation shortcut started a song, stayed at full brightness — the PowerAmp-style dim that hands the screen to the visualizer never arrived, making a page that was otherwise pixel-for-pixel correct read as a different, "pseudo" screen. Closing it and reopening it from the mini player line produced the properly dimmed page every time.
- **Cause:** `updatePlaybackDim()` re-derived "are we playing?" from `MediaPlaybackManager.isPlaying()` — a read of the live `MediaController` — *while handling the `PLAYBACK_PLAYING` event that had just said so*. The service pushes that event from its own ExoPlayer listener one IPC hop before the app-side controller mirror flips, and after an activity re-creation the controller is `null` outright, because it is connected asynchronously well after the first fragment's `onViewCreated`. The dim asked in exactly the wrong instant, was told "not playing", and — since playback state does not change again just because the user came back — was never asked a second time. The play/pause icon set in the same branch was correct throughout, because it is set from the event rather than re-derived, which is why the page showed a pause glyph on an undimmed screen.
- **Fix:** the state to paint is now passed in by the caller that already knows it, and everyone else reads the new `MediaPlaybackManager.isPlaybackActive()` — true if *either* the controller or the last state the service pushed says playing. Callers that drive playback keep the controller-backed `isPlaying()`.
- `onResume()` on the player re-snaps the dim and the in-app meteors, so a page returning to the front is right in its first frame regardless of what happened while the app was away; the non-animated path cancels any fade still in flight, which would otherwise overwrite that snap the moment it resumed.
- `handleQueueEnded()` now updates the cached playback state as well — the end of a queue arrives as `STATE_ENDED` and bypassed `notifyPlaybackState()` entirely, which would have left the new helper reporting "playing" after the music had run out.
- The in-app edge meteors were reading the same lying mirror and are fixed by the same change.

## 0.0.28_alpha+003 (2026-08-08, base 0.0.28_alpha)

### 音楽端灯 — the system-wide overlay no longer swallows every touch on the screen
- **Symptom:** with 音楽端灯 in overlay mode, starting playback killed touch input across the entire device. The meteors ran correctly over other apps, but nothing responded to taps — not the launcher, not any app — and it never recovered on its own; only `am force-stop shiroikuma.ongaku` brought touch back.
- **Cause:** since Android 12 the system *discards* a touch before it reaches the app underneath when an untrusted overlay from another UID covers the touch point at a combined opacity above `maximum_obscuring_opacity_for_touch` (platform default `0.8`). The overlay window already carried `FLAG_NOT_TOUCHABLE`, but that flag only stops the window from **receiving** touches — it does nothing about **obscuring** them, and a non-touchable window still counts fully toward the obscuring opacity. The value the system reads is `WindowManager.LayoutParams.alpha`, the window alpha composited by SurfaceFlinger — not the per-pixel transparency of what is drawn, and not `View.alpha`. It was never set, so it sat at the default `1.0` across a full-screen window over everything.
- **Fix:** `meteorOverlayParams()` now sets `params.alpha = 0.8f` — exactly the platform limit, since the rule blocks when the opacity is *greater than* the maximum, making this the brightest a plain app overlay can be and still let taps through. The assignment lives inside the params builder rather than at the `addView` call site, because `onConfigurationChanged` rebuilds the params through that same function on every fold/unfold and would otherwise restore the blocking `1.0` the first time the phone is opened.
- `FLAG_NOT_TOUCHABLE` is kept — still required, so the overlay does not consume the touches itself; it is simply not sufficient alone. The window geometry (real-panel pinning, cutout mode) and the renderer are untouched.
- The opacity is deliberately **not** exposed as a 音楽端灯 slider: any value above `0.8` silently makes the whole screen untappable while music plays, a total and invisible failure. It is a hard platform constraint, not a taste setting. The meteors lose 20 % opacity, which on the black background is barely perceptible; if they read too dim the answer is the glow strength and head-glow sliders, never the window alpha.
- Known platform limit, unchanged by this: the system sums the opacity of *all* untrusted overlays covering the touch point (`1 − (1−a₁)(1−a₂)`), so another non-system app's overlay on screen at the same time can push the combined figure back over the limit.

## 0.0.28_alpha+002 (2026-08-06, base 0.0.28_alpha)

Upstream sync: the whole 31-commit customization stack rebased onto Felicity `0.0.28_alpha`. No new fork features in this build — it exists to carry the fork onto the new base and to reconcile it where upstream grew into the same ground.

### Upstream 0.0.28_alpha brings
- **USB DAC detach crash fixed** in the player service — unplugging a DAC mid-playback no longer takes the service down.
- **Album-art palettes are cached in the database** (new `AlbumArtColors` model, DAO and migration) instead of being recomputed on every load, so theme reloading off album art is markedly faster.
- **Waveforms move to a DB-first pattern** (new `WaveformData` model and DAO) — computed once per track, reused thereafter.
- **Visualizer bars can be switched off**, with the toggle and its preference exposed in the visualizer tuning dialog, and peak-hold caps gained their own `capsEnabled` property; a bug that re-enabled caps after every track change is fixed.
- The waveform/bookmark menu now opens on **long press instead of tap**, so tapping the waveform seeks.
- **Forward/rewind buttons auto-hide** when the media-control row cannot fit the available width.
- Vertical slide mode for every pager mode (`FelicitySlider` plus new attributes).
- Room schema 20 → 22 with real migrations, so an in-place update keeps the existing library database.
- Missing translations filled in for German, French, Italian, Polish, Russian, Turkish and Chinese.

### Fork layer re-anchored on the new base
- **Two independent `capsEnabled` implementations merged into one.** Upstream added a public `capsEnabled` property with an invalidating setter for the same feature this fork had built at `0.0.26_alpha+23` — a private tracked flag plus `applyCapAlpha()`. Left side by side they would have been a redeclaration and a JVM signature clash. They are now a single public `var capsEnabled` whose setter does both: upstream's `invalidate()` and the fork's alpha reapplication, which is what keeps disabled caps from being resurrected every time a colour assignment resets the cap paint's alpha. Upstream's new `barsEnabled` sits beside it untouched.
- **Upstream's new bars toggle wired into the fork's renderer.** Upstream gated its per-band drawing call with `if (barsEnabled)` — but that loop is exactly what the PowerAmp-style commit replaced with the dense upsampled pass, so the gate would have been dropped along with the code it guarded. It now sits on the fork's own bar-drawing call, and the toggle works as upstream intended. Their `capsEnabled` gate had already landed on the interpolated cap draw unaided.
- Verified after the rebase: app id `shiroikuma.ongaku`, the arm64-only foss ABI filter, the 白い熊 音楽 label, the launcher icon, and all seven forced trial gates.

### Packaging
- The build counter is now **zero-padded to three digits** in the versionName, the APK filename and the release tag (`0.0.28_alpha+002`), so builds sort in build order everywhere. The versionCode stays a plain integer (`280002`). Earlier tags keep their unpadded names and are never renamed.

## 0.0.27_alpha+1 (2026-07-31, base 0.0.27_alpha)

First build on upstream Felicity `0.0.27_alpha`; the whole 29-commit customization stack rebased onto it.

### 保存復元 — the app states its own defaults, and the export can be stopped
- `LIST_CATEGORIES` now answers `id⇥label⇥parent⇥on|off` — the contract's optional fourth field. Whether a backup item starts ticked becomes this app's own statement instead of something the caller's picker has to guess; the third (parent) field stays empty because the category list is flat, but is still sent, since the fourth is positional.
- Every category here answers `on`: nothing this app exports is large, derived *and* re-creatable (the rule exists for things like downloaded map tiles or a regenerable thumbnail cache). A category added later can declare `off` and both pickers follow it.
- The in-app Export / Import sheet seeds its checkboxes from the same flag, so the panel and 保存復元's item editor start from one answer rather than two, and an absent `items` extra now means literally the `on` set.
- **`shiroikuma.ongaku.action.CANCEL_EXPORT`** — a third token-gated action on the same exported receiver, so a running export can be stopped from outside. Extras: `token` (required) and an optional `reply_id` (absent = the export in flight, unambiguous because two at once are forbidden).
- Cancellation is a `@Volatile` flag the export core polls at every entry boundary — between categories, and inside the ratings and playlist sweeps — never a thread interrupt, so a `write()` in flight always completes and the zip unwinds cleanly.
- A cancelled run leaves the backup directory **exactly as it found it**: the partial zip is deleted on the way out, on both the SAF and the plain-file path. The original request then answers `ERROR:cancelled` through its own reply channel, guarded by the same `AtomicBoolean` that prevents a double terminal reply — sent even if nobody is still listening, because it is what proves the run ended rather than continuing unseen.
- The cancel action itself never replies, not even `OK:`. Arriving when nothing is running, after the export already finished, or with a `reply_id` that does not match, it is a silent no-op — safe to send at any time, including a moment too late.

### Upstream 0.0.27_alpha brings
- **Route-based audio sink** replacing the double-clock architecture: an exclusive playback pipeline that halves the CPU cost of playback, saves battery, and addresses audio-underrun artefacts on some devices.
- Playback correctness fixes riding on it: pause latency in both AAudio and Oboe, AAudio not resuming, audio buffer pulsing while paused, sinks ignoring the play/paused state, inconsistent playback state, and a nanosecond-level clock.
- Now Playing gained a toggle to stack the waveform and media controls, a waveform menu, and an option to change the timer position; flex layouts gained margin support, animated stack changes, and a clipping fix.
- Library lists now sort case-insensitively — title, artist, album, name, composer and path previously used UTF-16 code-unit order, which pushed every lowercase-named entry to the end.
- Spanish translations added.

### Fork layer re-anchored on the new base
- Upstream wrapped the seekbar and the media-control row in a new `FlexStackLayout` (`seekbar_container`) in all three player skins. The PowerAmp-style restyle was re-applied onto that structure rather than merged textually: 2 dp seekbar bars with 2 dp gaps and 3× upsampling, the 0.40 visualizer overlay alpha, and the controls-row bottom margin all sit in their new home, and the relocated utility toolbar (favorite / visualizer / equalizer / search / menu, above the chip row) kept its position without leaving a duplicate copy — or duplicate view ids — behind.
- The edge-meteor attach and the lyric lift now run alongside upstream's new `updateMediaControlOverlap()` in the base player's `onViewCreated`.
- Verified after the rebase: app id, arm64-only foss ABI filter, the 白い熊 音楽 label, the launcher icon, and all seven forced trial gates.

## 0.0.26_alpha+30 (2026-07-25, base 0.0.26_alpha)

### 保存復元 — headless state-export automation
- New exported, token-gated broadcast receiver implementing the 白い熊 自由作業盤 保存復元 wire contract, so one 自由作業盤 run backs up this app alongside every sister app and collects the results into a single summary.
- `shiroikuma.ongaku.action.EXPORT_STATE` runs the existing category-zip export headlessly — no Activity, no user interaction — and replies `OK:<absolute path>|<bytes>|<human size>|<n> categories`. `shiroikuma.ongaku.action.LIST_CATEGORIES` answers instantly with one `id⇥label` line per selectable category, so the caller can render a picker without knowing anything about this app; the ids are the same stable ones used as the zip entry names.
- Extras: `token` (required), `path` (absolute directory override), `items` (comma-separated category ids; absent = everything), `progress_action`, `reply_action`, `reply_package`, `reply_id` (echoed back verbatim, never interpreted).
- The reply is a fresh package-targeted broadcast carrying `FLAG_INCLUDE_STOPPED_PACKAGES` and nothing else — no `ResultReceiver`, no `PendingIntent`, no `Messenger`, since EMUI will not reliably carry a live Binder into another app's manifest receiver and severs the ordered-broadcast result channel between third-party apps. `setResultData` is still set when the broadcast is ordered (correct AOSP, and it makes `am broadcast` print the answer) but is never the only reply. Exactly one terminal reply per request, guarded by an `AtomicBoolean` so an async success and a synchronous error can never both fire.
- Directory precedence: `path` extra → the configured export directory → `ERROR:no-directory`. Writing to an arbitrary absolute path needs All-Files-Access, so `MANAGE_EXTERNAL_STORAGE` is declared and a new settings row shows the grant state and opens the system page; without the grant `path` is ignored only when a SAF directory is configured, otherwise `ERROR:no-storage-access`.
- Distinct, debuggable errors: `automation disabled` and `bad token` are reported separately, and `ERROR:unknown category in items: …` echoes what was sent without writing a file.
- Progress broadcasts are numbers-first, never a percentage: `区分 n/m — <category>`, `楽曲 n/m` across the ratings sweep, `プレイリスト n/m`, each carrying `text`, `current`, `total` and `unit`, throttled to at most one per 500 ms with an unthrottled final one at completion.
- The export core gained an optional progress sink so the Export/Import panel and the receiver are two thin callers of one function — the headless path produces a normal, restorable backup, never a special format.

### Fixes & behavior
- **The automation token no longer travels in backups.** The automation category was writing `sk_automation_token` into every export zip in plaintext; it is now excluded on export *and* on import, so a restored zip can no longer clobber the local token either. Backups written by earlier builds contain the secret — delete them and regenerate the token.
- Backup filenames are now `shiroikuma-ongaku_<yyyy-MM-dd_HH-mm-ss>.zip` — the app name and the datetime, with the version and the `-export` marker dropped. The "last export" probe still recognises the older names, so pre-rename backups keep counting.
- Automation moved out of its own settings section into a subgroup of Export / Import, directly under the export row: the token, the All-files grant and the receiver all exist to drive that export.

## 0.0.26_alpha+26 (2026-07-25, base 0.0.26_alpha)

### Export / Import of every setting (Kōjiki flow)
- New first section at the top of the 白い熊 音楽 UI page: an Export/Import row whose status line is refreshed on every page open by querying the configured directory for the newest export ("Last export: <timestamp>", red warnings when no directory or no export yet).
- Settable export directory via the SAF tree picker, persisted with a durable permission grant in a device-local store that is itself never exported; a save-as picker is the fallback while no directory is set.
- Six categories, each a checkbox in the panel (with a bold "Select all" master): 白い熊 UI theme (all theme keys plus font, corner radius, list spacing), 音楽端灯 edge meteors, automation, app settings (every remaining preference key, minus device-local SAF grants and crash state), ratings (favorites), and playlists.
- Export format: a zip named `shiroikuma-ongaku-<version>-export_<timestamp>.zip` holding a manifest plus one type-tagged JSON per category — every SharedPreferences key round-trips with its type, and import is a per-key merge (never a clear), so old exports load into newer builds and vice versa.
- Ratings and playlists are data categories read from the library database and matched by file path on import (exact + NFC-normalized), strictly additively: favorites are never cleared; playlists merge by name with missing songs appended at the end in manual order, unknown names are created with the exported metadata (description, pinned, shuffle, sort); M3U-scanned playlists are excluded (they regenerate from their files); unmatched paths are counted, never invented.
- Panel buttons in the ArcaneChat dialog style: round pill outline buttons, Cancel alone on the left, Import and Export grouped on the right; Export/Import never auto-dismiss the panel.
- Dialog chain: a black-yellow bordered "✓ Export finished" OK dialog — OK closes the info dialog, the panel beneath it, and the UI page itself; "✓ Import finished" shows the per-category restore summary with "Restart now" (relaunches the app) and "Later" (closes the same chain). Failures ("Export failed…", "Import failed…", "No categories selected.") are themed flashes that leave the panel open.

### UI page restyle (kxkb look)
- Section headings 20 sp bold accent with a 2.5 dp underline exactly as wide as the text; sub-headings 17 sp with a 1.5 dp text-wide underline; 1 px accent hairline spacers between sections (none above the first); 36/54/72/90 dp indent cascade.
- The page-top preview box is gone — each section that sets an item now carries its own live preview card directly under its heading: the full color card under Colors, the text tiers under Typography, and a minimal bordered box under Shape & spacing (the card surface itself previews corner radius and border). All previews keep updating live.

## 0.0.26_alpha+24 (2026-07-17, base 0.0.26_alpha)

- **Keep screen on while playing**: new switch in the 白い熊 音楽 UI Player section, on by default — the display never times out while music plays and the app is in the foreground; pause/stop (or the toggle, applied live) releases it.
- **Android Auto icon fixed**: the launcher icon is now adaptive-only (all legacy raster mipmaps and the separate round icon deleted — dead weight at minSdk 29). Head units picked up the square legacy raster and plated it on a white disc; with only the adaptive icon they circle-mask the black background full-bleed — a pure black-yellow circle, matching the sister forks.
- The built-in HTTP server's app-icon fallback renders the launcher drawable instead of bitmap-decoding the removed raster.

## 0.0.26_alpha+23 (2026-07-16, base 0.0.26_alpha)

### PowerAmp-style player screen
- **Playback dim**: while music plays with the visualizer enabled, the whole player content column (album art, text, chips, seekbar, controls) fades to 30 % over 600 ms so the bar wall owns the screen; pause/stop restores full brightness. The lifted lyric line and the edge meteors sit above the visualizer and stay bright. All three player skins.
- **Subdued bar wall**: visualizer overlay alpha lowered 0.55 → 0.40 — pure-blue bars now composite to a dark PowerAmp-like navy over the black instead of a bright curtain.
- **Seekbar matches the visualizer**: bars slimmed 7 dp → 2 dp with 2 dp gaps, and a new `wsbUpsample` waveform attribute inserts linearly interpolated "computed" bars between the real per-second samples (3× in the player skins) so the row stays dense and the scroll feel unchanged; still yellow, still fraction-exact for seeking/flinging.
- **Toolbar reorder**: the favorite/visualizer/equalizer/search/menu toolbar moves from the very bottom to directly above the count/Lyrics/Shuffle/PCM chip row (carousel and faded-waveform skins), so the transport controls end the screen like PowerAmp.
- **Peak dots removed**: the peak-hold cap pills and the drifting ash particles default to off (their settings toggles still work). Also fixed the bug that made caps immortal: assigning a color to the cap paint resets its alpha to opaque, so every accent/theme/color update silently resurrected disabled caps — the enabled state is now a tracked flag reapplied after every color assignment, and cap drawing is skipped entirely when off.

## 0.0.26_alpha+21 (2026-07-16, base 0.0.26_alpha)
- "Album art download/change" (renamed): the art sheet in the song menu and album page adds manual sources — pick an image from storage or paste from the clipboard (image clip, image URL, uri, or path), transcoded to JPEG and embedded only after the preview confirmation, single song or whole album, replacing existing art.

## 0.0.26_alpha+19 (2026-07-16, base 0.0.26_alpha)

### Major features
- **Android Auto**: media-app declaration + full library browse tree (Recently added / Favorites / Albums / Artists / Playlists, search, cold-start safe); tapping a song queues its folder; resumption restores the saved queue; artwork served to the car UI.
- **Album-art download — automatic**: "Download missing album art" sweeps albums with no embedded art, resolves them on MusicBrainz (rate-limited) and embeds Cover Art Archive covers into the files' tags, with live progress and an honest tally.
- **Album-art download — interactive**: "Download album art" in the song menu and album page: editable search, up to 8 cover alternatives with release details, larger-preview confirmation, embed only on Apply (single file or whole album, replaces existing art).
- **PowerAmp import**: ratings (.poweramp-backup → favorites, path-matched) and album art (embedded into tags via TagLib), both with live themed progress cards.

### UI & behavior
- Browse pages: cumulative sections (albums/artists/genres carousels) first, songs last — everywhere.
- All flashes/toasts themed: black card, yellow text and border, app font.
- Playlist manual drag-reorder honored by Android Auto and automation playback.

## 0.0.26_alpha+14 (2026-07-16, base 0.0.26_alpha)

### Major features

**白い熊 音楽 UI — theming engine & settings page**
- New settings page "白い熊 音楽 UI" (first row in Settings; long-press on the home-screen settings cog jumps straight to it), in the sister-fork layout language: bold underlined section headings, deep per-level indentation, tight rows, live preview card at the top.
- Two-tier color model: foundation slots (background / text / accent / border, hard black-yellow defaults) + 15 derived slots (surfaces, text levels, icons, accents, switch, visualizer) that inherit until explicitly overridden. Master enable switch restores stock theming.
- Overrides injected into every theme via the ThemeManager setters (colors before listeners fire; accent interception with stock restore), so changes repaint the app live.
- 4-slider RGBA color picker: R/G/B/A channel sliders with numeric readouts, old-vs-new swatches, live `#AARRGGBB` hex, one-click boxes prefilled with recently applied colors, per-slot Default reset.
- External font support: import `.ttf`/`.otf` via the system document picker into the app's font dir; the font picker renders every choice (bundled + imported) in its own glyphs; selection applies instantly app-wide.
- Global text-size scale (50–200 %) and font-weight adjustment (−300…+300) on top of every style.
- Border engine: every dynamic-corner surface, chip, and the miniplayer carries a configurable border (width slider to 0 = none, color from the Border slot).
- Corner-radius and list-spacing sliders (to 0), all with live preview.

**PowerAmp-style spectrum visualizer**
- Full-screen overlay in all three player skins — bars grow from the bottom edge to the top of the screen over every player element; touches pass through.
- Super-thin 2 dp bars with equal gaps; the 40 real FFT bands are upsampled into a dense interpolated row (count derived from screen size), heights bridging progressively between real neighbors; peak caps interpolated to match.
- Dedicated visualizer color (default pure blue `#0000FF`), settable in the UI page; falls back to stock accents when the theme is off.
- Pause/stop eases the spectrum to zero via a silence latch (survives late FFT frames draining from the pipeline) and clears entirely — no frozen bars, no baseline stubs.
- The inline lyric line is lifted above the visualizer at runtime (invisible placeholder keeps its slot; per-frame pinning preserves each skin's exact position).

**音楽端灯 — native edge meteors**
- Comet ribbons orbit the screen perimeter in a thin glowing band, beat-locked to the music; exact port of the tuned 自由作業盤 implementation (all shipped constants).
- Native beat source (`MusicPulse`): PCM tap on the decoder output fed from the visualizer processor on both audio paths (works under A2DP offload / USB DAC; no `android.media.audiofx.Visualizer`, no RECORD_AUDIO) — RMS level with fast-attack/slow-release, bass-onset detection, and a tempo phase-lock grid (IOI folding into the 60–180 BPM band, modal clustering, PLL nudging, confidence fade).
- GPU-native renderer: corner-split axis-aligned capsule runs, layered glow passes with `(1−t)^1.6` falloff, gradient core taper, beat-swelling head star, single PorterDuff.CLEAR band-hole punch, static corner masks, frame-skip FPS cap — no wide anti-aliased paths, no even-odd clipPath, no BlurMaskFilter.
- Renders in-app over the player (suppressed while the system overlay is active — no double bands) and optionally as a system-wide `TYPE_APPLICATION_OVERLAY` window while music plays: added on play, removed on pause/stop/screen-off, re-laid-out on fold/unfold, pinned to the real panel bounds with insets-fitting disabled so the band hugs the physical screen edge over the status bar regardless of the foreground app (also sidesteps the Mate XT folded-portrait window misreport).
- Full 音楽端灯 settings section: enable, system-wide overlay (steers to the permission grant), music-reactive, direction, and 22 sliders (ribbon counts/lengths/speeds, band geometry, glow stack, twinkle, hue drift, FPS cap, beat reaction gains).

**Automation surface**
- Outgoing broadcasts: `shiroikuma.ongaku.STATUS_CHANGED` (play/pause flips: paused, id, title, artist, favorite) and `shiroikuma.ongaku.TRACK_CHANGED` (track transitions and every favorite toggle: path, uri, id, title, artist, favorite, paused). The `path` extra is always human-readable — real filesystem path when known, otherwise decoded from the SAF document id (`primary:` → `/sdcard/`), never a percent-encoded blob.
- Token-secured intent endpoint (`shiroikuma.ongaku.AUTOMATION`, headless translucent activity, constant-time token check, disabled by default): `TOGGLE_FAVORITE`, `DELETE_CURRENT` (queue-advance → SAF/file delete → database, lyric sidecars cleaned), `PLAY_PLAYLIST` by name (case-insensitive; optional `shuffle`; optional `track` — start at the case-insensitively matching title, track wins over shuffle, miss warns and starts at the top), `PLAY_PAUSE` / `NEXT` / `PREVIOUS` — all cold-start-safe via the widget's MediaController restore pattern.
- Automation settings section: enable toggle (default OFF), tap-to-copy 128-bit token, one-tap regeneration.

**Playlist manual reordering**
- Drag songs up/down on the playlist page via the row's right-edge drag handle (long-press still opens the song menu); rows move live and the order persists atomically as the playlist's manual order ("As Added"), honored by in-app playback and the automation `PLAY_PLAYLIST` path alike.

### UI & theming details
- Black-yellow home surfaces: the no-album-art placeholder is the yellow-traced record glyph on black (replaced the gray upstream PNG served by the cover loader); the ArtFlow "Recommended" chip is a solid-black, yellow-bordered, yellow-text box; every highlight pill (1/1, Lyrics, Shuffle, LQ…) carries the standard fork border.
- Miniplayer: black card with the standard yellow border; progress wash alphas lowered so it reads as a black box with a subtle played-portion fill.
- Black-yellow traced launcher icon (yellow line-art on black, adaptive) and in-app app-logo drawables to match.
- App label 白い熊 音楽.

### Fixes & behavior
- Trial timer removed — permanent full version (all gates forced open).
- Edge-meteor overlay and in-app copies never render simultaneously.

### Packaging
- App id `shiroikuma.ongaku` — installs side-by-side with official Felicity; namespace/JNI untouched (`app.simple.felicity`).
- foss flavor, arm64-v8a only; versionName `<upstream-tag>+<N>`, versionCode `<upstream-code>×10000+N`, injected at build time (no per-build commits).
