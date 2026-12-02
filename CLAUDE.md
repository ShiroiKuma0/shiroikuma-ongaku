# shiroikuma-ongaku

白い熊's customized fork of [Felicity Music Player](https://github.com/Hamza417/Felicity) (by Hamza417) for Android — package **`shiroikuma.ongaku`**, label **白い熊 音楽** — installable side-by-side with the official Felicity. Same fork model as 白い熊's other Android forks (Inure, futokxkb, Jami, ArcaneChat, FairEmail, Messeji, SimpleX). Felicity is by the same developer as Inure, so this repo mirrors `shiroikuma-inure` closely.

## Branch & remote model (same as the sister forks)

| Branch | Purpose | Update mode |
|--------|---------|-------------|
| `master` | Mirrors `Hamza417/Felicity` master. Never carries our changes. | Fast-forward only |
| `custom` | Carries all our commits, rebased onto each upstream release **tag**. | Rebase + force-with-lease |

- `origin` = `git@github.com:ShiroiKuma0/shiroikuma-ongaku.git` (SSH, push here).
- `upstream` = `https://github.com/Hamza417/Felicity.git` (HTTPS, **fetch only**).
- Upstream tags releases `X.Y.Z_alpha` (no `v`); master usually sits one untagged patch ahead of the newest tag. `custom` tracks the **latest release tag** (currently `0.0.36_alpha`).

## Skills (`.claude/skills/`)

- **`ongaku-build`** — the build/sign/deploy pipeline + every concrete fact (identity, versioning, customization commits, toolchain). Read this first.
- **`upstream-new-version`** — check for a newer upstream release tag; present a **proceed-gated feature table** before rebasing, then ff `master`, rebase `custom`, rebuild.
- **`publish-version`** — publish the newest built APK as a GitHub release (bare-versionName tag, README + CHANGELOG, default branch → `custom`).

## Build, versioning, signing

- **Flavor:** `foss` (not `play`) → `:music:assembleFossRelease`. **ABI:** `arm64-v8a` only.
- **versionName** = `<base_tag>+<NNN>` with the counter **zero-padded to three digits** (e.g. `0.0.36_alpha+001`); **versionCode** = `<upstream code>*10000 + N` (e.g. `360001`, plain integer — padding is text only). `N` is a local counter in `~/tmp/.shiroikuma_ongaku_build`, **reset to 1 on each upstream-tag change**, injected via `-PshiroikumaVersionName` / `-PshiroikumaVersionCode` (no per-build commit). Padding is the global `after-build` rule (2026-08-01) so names and tags sort in build order; tags published before it (`0.0.27_alpha+1` and earlier) keep their unpadded form and are never renamed.
- **APK:** `shiroikuma-ongaku_<versionName>_arm64-v8a.apk` → `~/tmp/` then delivered by `/after-build`.
- **Signing:** keystore `~/.android-keystores/shiroikuma-ongaku.jks` (alias `ongaku`); password in `~/.android-keystores/shiroikuma-ongaku.pw` (mode 600, **out of repo**) + the vault. `local.properties` is regenerated each build (gitignored) reading that `.pw` — **no secret ever enters git**.
- **Toolchain:** JDK 21, SDK platform-36 / build-tools 36.x, NDK `28.2.13676358` (installed, matches upstream pin), CMake 3.22.1, AGP 9.1.1 / Kotlin 2.3.21 / KSP 2.3.4, Gradle 9.8.1 wrapper. Invoke `sh ./gradlew` (gradlew is committed mode 644 — never `chmod +x`).

## Working rules (override harness defaults where noted)

- **Never push to GitHub on your own initiative.** Build locally, let 白い熊 test on-device, push only on explicit say-so. (Delivery to the phone via `/after-build` is automatic and separate.)
- Run `git`, `gh`, `scp`, keystore reads **unsandboxed** (`dangerouslyDisableSandbox: true`) — the repo and keystore live outside the sandbox write-allowlist.
- **No Claude/Anthropic attribution** in commit messages, tags, or PR/release bodies — end at the last line of the body.
- **Keep the docs showing what `custom` is actually sitting on** (hard rule, 白い熊 2026-10-20). `git describe --tags --abbrev=0 --exclude='*+*'` on `custom` is the authority — not this file. Whenever a build or a rebase shows a base tag different from the one named in "Current status", the `custom` row above, or the skills' examples, fix all of them in the same session, before reporting the build. `CHANGELOG.md` and the README release line are **history** and are never rewritten for this; they move only when `publish-version` cuts a release. (The fork sat on `0.0.31_alpha` from 2026-10-02 while every doc still said `0.0.30_alpha`, so a build was nearly numbered off the wrong base.)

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
| Version | `<upstream>+N` / `upstream*10000+N` via `-P` | `music/build.gradle` defaultConfig |
| Signing | `shiroikuma-ongaku.jks` (alias `ongaku`) | `~/.android-keystores/` + vault |

## Current status

Tracking upstream tag `0.0.36_alpha` (rebased 2026-11-29, from `0.0.35_alpha`); 78 commits on `custom` before the release commit. Current build = `0.0.36_alpha+003` (code `360003`, built and delivered 2026-12-02, published the same day; it adds the player layout guard; `+002` of 2026-11-29 was the theme build, `+001` the plain rebase; the release before it is `0.0.35_alpha+003`). Since `+002` the UI page opens with “App language” (`music/.../shiroikuma/SkLanguage.kt`: the short list, the picker with bundled flags from `tools/sk_flags.py`, and the application-wide locale; the stored value is upstream's own `ConfigurationPreferences` language), toasts have roles of their own, and upstream's new `CardPopupMenu` draws pill rows. It carries the black-yellow theme applied in full (pill buttons and menus, outlined switches, the folding UI page with its chip index, per-item colour roles — since `+003` also role-coloured icons on the Dashboard, the ArtFlow side bar and the unfilled tiles of the tiled home, and the dialog roles on every one of upstream's dialogs) and a **complete Japanese translation**: upstream itself has none, so `shared/src/main/res/values-ja/` (`strings.xml`, `plurals.xml`, `play_strings.xml`) is the fork's own and must gain every key a new upstream tag adds — compare the key sets after each rebase.

**Open fault — collapsed player (2026-12-02).** Opened by the automation intent in the car, the player once showed only the seek bar at the top edge (content measured with almost no height). The cause is unknown: seventeen attempts over adb (fresh screen over a live service, folded and unfolded, forced rebuilds) laid it out correctly. Since `+003` `BasePlayerFragment.checkPlayerLayout()` looks 0.9 s after the player comes to the front, writes `player-layout` lines with the whole geometry to the diagnostic file when it is collapsed, forces a re-layout and, failing that, reopens the page once. When the fault next occurs, read those lines first — they are the evidence for the real fix; the guard is a net, not the fix.

---

**Commit convention — no Claude attribution.** Never add a `Co-Authored-By: Claude …` / "Generated with Claude" trailer. (Global rule: `~/.claude/CLAUDE.md`.)
