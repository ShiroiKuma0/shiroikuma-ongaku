# shiroikuma-ongaku

白い熊's customized fork of [Felicity Music Player](https://github.com/Hamza417/Felicity) (by Hamza417) for Android — package **`shiroikuma.ongaku`**, label **白い熊 音楽** — installable side-by-side with the official Felicity.

Sync, commit and release are the global skills “up”, “c”, “p” with the sheet `~/.claude/skills/up/repos/shiroikuma-ongaku.md`. The build is `sh ./gradlew :music:buildFork` (`fork.gradle`); the counter and the version code are `BUILD_NUMBER` and `FORK_VERSION_CODE` in `gradle.properties`; our changelog is `CHANGELOG-shiroikuma.md`.

## Repo layout (upstream Hamza417/Felicity)

Multi-module Groovy-DSL Gradle project. App module `:music`; libraries `:theme :decorations :preferences :core :shared :repository :engine :milkdrop :blur`. Four modules build native code via CMake (`engine`, `repository`, `milkdrop`, `blur`). AGPL-3.0.

## Fork identity (the standing customization layer)

| Item | Value | Where |
|------|-------|-------|
| App id | `shiroikuma.ongaku` | `music/build.gradle` defaultConfig |
| Namespace (UNCHANGED) | `app.simple.felicity` | build-time only (R/BuildConfig, JNI) — never touch |
| Label | `白い熊 音楽` | `shared/src/main/res/values/non_translatable_string.xml` (`app_name`) |
| Icon | black-yellow traced Felicity record/arc glyph (yellow `#FFFF00` line-art on black `#000000`, adaptive) | `music/src/main/res/drawable/ic_launcher_ongaku_foreground.xml`, `mipmap-anydpi-v26/`, regenerated `mipmap-*` rasters |
| Trial timer | **removed** — permanent full version | `preferences/.../TrialPreferences.kt` (forced query returns) |
| Version | `<upstream versionName>+<NNN>` / the plain `FORK_VERSION_CODE` | `fork.gradle`, `gradle.properties` (upstream's literals in `music/build.gradle` stay untouched) |
| Signing | `shiroikuma-ongaku.jks` (alias `ongaku`) | `~/.android-keystores/`; upstream's release config reads the gitignored `local.properties` |

## Standing work

The fork carries the black-yellow theme applied in full (pill buttons and menus, outlined switches, the folding UI page with its chip index, per-item colour roles — also role-coloured icons on the Dashboard, the ArtFlow side bar and the unfilled tiles of the tiled home, and the dialog roles on every one of upstream's dialogs). The UI page opens with “App language” (`music/.../shiroikuma/SkLanguage.kt`: the short list, the picker with bundled flags from `tools/sk_flags.py`, and the application-wide locale; the stored value is upstream's own `ConfigurationPreferences` language), toasts have roles of their own, and upstream's `CardPopupMenu` draws pill rows.

**File and share dialog (`0.0.38_alpha+014`, `+015`)**: `music/.../shiroikuma/dialog/`, ported from 白い熊 ArcaneChat; each stands on a transparent activity of its own. Use the contracts `SkOpenFile`, `SkOpenDirectory`, `SkSaveFile` and `SkShareDialog.open`, never Android's picker or sheet. The music directories chosen there are trees of our own `SkMusicProvider` (authority `shiroikuma.ongaku.documents`, the document ids of Android's storage provider). **Ask `SkMusicTrees.held(context)` for the readable directories, never `persistedUriPermissions`** — upstream code that does is changed at every rebase.

**Complete Japanese translation**: upstream itself has none, so `shared/src/main/res/values-ja/` (`strings.xml`, `plurals.xml`, `play_strings.xml`) is the fork's own and must gain every key a new upstream tag adds — compare the key sets after each rebase.

**Open fault — collapsed player (2026-12-02).** Opened by the automation intent in the car, the player once showed only the seek bar at the top edge (content measured with almost no height). The cause is unknown: seventeen attempts over adb (fresh screen over a live service, folded and unfolded, forced rebuilds) laid it out correctly. Since `0.0.36_alpha+003` `BasePlayerFragment.checkPlayerLayout()` looks 0.9 s after the player comes to the front, writes `player-layout` lines with the whole geometry to the diagnostic file when it is collapsed, forces a re-layout and, failing that, reopens the page once. When the fault next occurs, read those lines first — they are the evidence for the real fix; the guard is a net, not the fix.

---

**Commit convention — no Claude attribution.** Never add a `Co-Authored-By: Claude …` / "Generated with Claude" trailer. (Global rule: `~/.claude/CLAUDE.md`.)
