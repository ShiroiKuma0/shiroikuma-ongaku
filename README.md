<div align="center">

<img src="music/src/main/ic_launcher-playstore.png" width="120" alt="白い熊 音楽 icon" />

# 白い熊 音楽

**A black-yellow, beat-lit, automation-ready music player.**

A fork of [Felicity Music Player](https://github.com/Hamza417/Felicity) with **major additions**: a full black-yellow theming engine with its own settings page, a complete Japanese translation that upstream does not have, category export/import of every setting including ratings and playlists (also driveable headlessly for batch backups), file and share dialogs of its own in place of Android's, a PowerAmp-style full-screen spectrum visualizer, the 音楽端灯 edge-meteor light show driven by a sample-accurate PCM beat tracker, a Diagnostics section that catches a leaking screen by itself, an automation surface external workspaces drive without a pasted secret, a data door that hands this app's whole backup — settings, ratings and playlists — to 白い熊 応用管理 so it survives a wiped phone, a restore that finishes itself on that wiped phone (the access to the music directory asked for back, favourites and playlists attached the moment the library is scanned, a waiting room for whatever could not be matched), Android Auto with full library browsing, album-art download/change (automatic, interactive, storage pick, clipboard paste), PowerAmp ratings/art import, and manual playlist reordering.

Installs **side-by-side** with Felicity (app id `shiroikuma.ongaku`).

**📥 Latest release: [`0.0.38_alpha+015`](https://github.com/ShiroiKuma0/shiroikuma-ongaku/releases/latest)** — [all releases & APK downloads »](https://github.com/ShiroiKuma0/shiroikuma-ongaku/releases)

</div>

---

## 🖤💛 白い熊 音楽 UI — the black-yellow theming engine
A dedicated settings page (first row in Settings, or long-press the home-screen cog) controls the whole look: black background, yellow text, yellow borders everywhere by default. Nineteen color slots with two-tier inheritance (change the foundation, everything derives), each edited in a 4-slider RGBA picker with live preview, hex readout, and one-click recent-color boxes. External `.ttf`/`.otf` fonts import via the file dialog and every font choice renders in its own glyphs; global text-size and font-weight sliders, corner radius and border width down to 0. Sections carry text-wide underlined headings with in-section live preview cards, so every change shows right where it's made. Nothing is ever filled: buttons, action rows and even the switches are outlined pills — a switch is a round outline with a solid dot that sits right when on, left when off, in the accent on and an opaque dim yellow off. Menus follow the same rule — every action a full-width outlined pill with its icon coloured by what it does, in seven roles from play-green to delete-red — and so do the icons of every list, the Dashboard, the ArtFlow side bar and the tiled home. The page itself folds: twenty-two sections behind a draggable index of chips, and every item of the app — each text, frame, ground, icon, divider and switch state — has a colour role of its own, set in the section it belongs to.

## 🇯🇵 日本語 — the whole app in Japanese
Felicity ships no Japanese. This fork translates all of it — every one of upstream’s 555 strings, its plurals and its billing texts, beside the more than 570 strings the fork adds — in natural Japanese with one word for one thing, and checks the key sets before every build so no screen mixes the two languages. The 白い熊 音楽 UI page opens with “App language”: 日本語 and English as two pinned pills, the other well-translated languages in a list with their flags, and “System default” to let the system decide — and the choice reaches notifications, the player service and the widget too, not only the screens.

## 📂 A file dialog of its own
Opening, saving and choosing a directory — exports and imports, fonts, covers, equalizer presets, and the music directories of the library themselves — happen in one black-yellow dialog instead of Android's picker. Five looks of the list from columns to large tiles, four orders, the storages and the directories used last, a path to type, and a search through everything below: by name, by tags, codes and years, or by regular expression, with filters that count what they would show. It needs the access to all files; without it Android's picker stands in. A directory that is out of reach for a while — its card is out — costs nothing: its songs step aside and come back with the next scan.

## 📤 A share dialog of its own
Every app that takes what is shared is a pill with its icon and name. Hold one to move it, rename it, give it another icon or colour, or hide it — and add a direct target inside another 白い熊 app, such as a chat of 白い熊 GNU Jami, as a pill of its own.

## 💾 Export / Import — everything, by category
The first section of the UI page exports every settable item to a chosen directory (queried on open for the latest export) and imports it back by category: theme, edge meteors, automation, app settings, plus ratings and playlists straight from the library database — matched by SAF document id with the file path as fallback, strictly additive, portable across versions. Round-pill panel, black-yellow result dialogs, one-tap restart after import.

## 🗄️ 保存復元 — headless backup on request
The same export runs without ever opening the app: a broadcast makes it write itself to a directory of the caller's choosing and reply with the path, byte count and category total, so one 白い熊 自由作業盤 run can back up every sister app in a batch and summarise the lot. A companion action lists the selectable categories — each stating whether it starts ticked, so the caller's picker never has to guess — and progress is reported in real counts (`楽曲 1234/8942`, never a percentage). A running export can be stopped from outside: it unwinds at the next entry boundary, deletes its partial zip so the backup directory is left exactly as it was found, and answers `ERROR:cancelled` for the request it was serving. The automation settings themselves never travel: the token, the master switch and the token-required switch are all excluded from the ZIP, so a backup restored onto another phone cannot demand a secret that phone has never been given, or quietly close the app off. The exclusion is fail-closed for the whole category rather than a name-by-name list, so a setting added later cannot start travelling by omission.

## 🔐 Data door — a backup that survives a clean phone
Automation is on out of the box and the token is opt-in (「Use authorization token?」, off by default) — a pasted secret cannot survive a wipe, and the point of this half is a phone where nothing has been configured yet. A token sent anyway is ignored rather than refused, so a caller configured last year keeps working. In its place a content provider identifies the caller three ways — exact package name (never a prefix), a uid cross-check the kernel answers, and a pinned signing certificate — and the archive moves through a file descriptor the caller opened, so it lands inside 白い熊 応用管理's encryption and checksums instead of beside them. 応用管理 can therefore back this app up *with* its data and put it back on a wiped device — into a never-launched install, deliberately, so nothing merges against first-run defaults.

## 🧳 A restore that finishes itself on a clean phone
A Storage Access Framework grant belongs to an installation, not to its data, so a restored copy knows exactly which directory its music lives in and is not allowed to look. The list of directories travels in the backup, and the app asks for the access back: the Setup screen names the directory and opens the file dialog *at* it, and every later launch that finds a directory the install cannot read raises the same question (「Choose the directory」 / 「Forget it」 / 「Not now」). A directory chosen in the file dialog needs only the access to all files, and choosing one anew keeps every song, favourite and playlist where it was. Favourites and playlists that find no library row at restore time are not dropped but kept waiting and attached at the end of the next scan — matched by document id first, path second — while a status pill above the mini player says what is happening: 「Scanning the library — 楽曲 1234/8942」, 「Restore waiting for the scan: 341 favorites · 2 playlists (38 songs)」, then 「✓ Restored …」. Whatever still matches nothing sits in a waiting room behind that pill — each entry beside what the library holds under the same file name, with 「Use」, 「Choose…」 and 「Discard」 — so the residue of a restore is settled by a person, never guessed.

## 📊 PowerAmp-style visualizer
The player's spectrum reaches over the whole screen: super-thin blue bars (2 dp), upsampled from 40 real frequency bands with progressive height interpolation, overlaying every player element while lyrics float above. While music plays the whole player screen dims PowerAmp-style so the dark-navy bar wall owns the view; pause restores full brightness and eases the bars to zero instead of freezing them. The waveform seekbar matches the visualizer's geometry — 2 dp yellow bars with interpolated bars between the real per-second samples. Color is settable from the UI page.

## 🌠 音楽端灯 — edge meteors
Comet ribbons orbit the screen perimeter, glowing and beat-locked to the music. The beat source is a native tap on the decoder output (no `Visualizer` API, works under BT offload) with onset detection and a tempo phase-lock grid; the renderer is GPU-native layered capsules tuned over weeks. Runs in-app over the player, and optionally as a system-wide overlay window that lights the screen edge over any app while music plays — every knob (counts, speeds, glow, twinkle, palette, reaction) exposed in settings.

## 🩺 Diagnostics — the app watches itself
Every log behind its own switch, all off by default, written as plain text into the app's own directory. **Screens and leaks** holds each destroyed screen by a weak reference and looks again after a forced collection — still reachable means it leaked, and the line says `RETAINED`. **Memory samples** record once a minute what `dumpsys meminfo` would tell you: resident size, the Java, native and graphics splits, live and retained screens, and how many media controllers the process holds. **Main thread** says what the main thread spends its time on — its processor time, the busiest message handlers and the most frequent stacks, every 30 seconds, in the signed release build; it is how a view that woke the app sixty times a second while nothing played was found. **Incoming** writes a line for everything that reaches the app from outside — broadcasts, calls into its automation and its media session, starts of its services — with the caller where Android names it; it is how the app came to do nothing at all while nothing plays. Playback, service and session, library scans and automation each get their own switch. Keep them for N days, export into a dated directory, share them, or purge behind a dialog that first says exactly what disappears — and while anything is recording, a notification says so, with a **Mark** button to pin the moment something went wrong. Files are always `.txt`, never `.log`, because EMUI deletes those overnight.

## 🤖 Automation surface
Play/pause and track-change broadcasts (with title, artist, favorite state, and a human-readable path), plus an intent endpoint for external automation (token optional, and ignored when not asked for): toggle favorite, delete the current track, transport controls, and play-playlist-by-name — optionally starting at a named track — all cold-start-safe.

## 🔊 Volume swipe — and past 100 %
A finger moving up or down in the right fifth of the player sets the volume: 1 % at a time when it moves slowly, the whole scale in one short stroke when it moves fast, the value alone in the middle of the screen. Past the system's highest step it goes on into a boost of the audio engine — up to 200 %, with a soft limiter that rounds peaks off instead of cutting them.

## 🎤 Lyrics — from three sources, for the whole library
LRCLIB, NetEase and Kugou are asked together. A version is tried on a full-screen page against the playing song — previous, next, what is on file, the song's own controls — before it is saved, and the file it replaces is kept. One run fetches lyrics for every song without them, on a page of its own with a ring, counts, the song in hand and the time left, and a notification that keeps it going in the background; it falls back to untimed text, leaves a song nothing was found for alone for 30 days, and never asks for a song marked as having no lyrics. On screen the lyrics are black-yellow, stand close together, hold still when touched, and the cover shows behind them unblurred.

## 🔎 Search with chips
The count, a clearing cross and the menu sit inside the search field; under it the kinds of result are chips with their counts, what is on shows as tokens, and a fold-under holds “Show” and “Sort by”. Chips are carried to reorder them and pinned into the row.

## 🎵 Player & library
Opening the app while music plays lands on the playing view, not the library — the launcher icon and an automation shortcut that starts a song both go straight there, and one press of back returns to browsing. Shuffle genuinely draws from the whole library: upstream deals songs into artist buckets and always concatenates those buckets in the same order, so the first stretch of every shuffle comes from the same handful of prolific artists — this fork replaces it with a uniform Fisher–Yates shuffle plus a bounded repair pass that still keeps two songs by the same artist from landing back to back. Manual drag-reorder of playlist songs (right-edge drag handle, persisted order that playback honors), keep-screen-on while playing (settable, on by default), black-yellow traced placeholder art, bordered chips and miniplayer, and the trial timer removed — permanent full version.

---

## Built on Felicity
A fork of [Felicity Music Player](https://github.com/Hamza417/Felicity) by [Hamza417](https://github.com/Hamza417) (app id `shiroikuma.ongaku`, so it coexists with the official build). Felicity is a beautifully engineered modern Android music player; this fork carries a personal customization layer rebased onto each upstream release. The code remains under AGPL-3.0.

## Building
```bash
git clone https://github.com/ShiroiKuma0/shiroikuma-ongaku
cd shiroikuma-ongaku
git checkout custom
sh ./gradlew :music:buildFork
```
Requires JDK 21, Android SDK platform 36, NDK 28.2.13676358, CMake 3.22.1. The release build signs with your own keystore via `local.properties` (`KEYSTORE_PATH`, `SIGNING_*`).
