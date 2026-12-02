---
name: upstream-new-version
description: Check whether Felicity Music Player upstream (Hamza417/Felicity) has a newer release tag and, if so, sync the shiroikuma.ongaku fork to it — present 白い熊 a proceed-gated table of what the new upstream version introduces, then (on go-ahead) fast-forward `master`, rebase the `custom` commit stack onto the new tag, and build the new signed APK per the ongaku-build skill. Use this skill whenever 白い熊 runs /upstream-new-version, or asks to "check for a new Felicity version", "sync to the latest Felicity release", "update to the new upstream", "rebase onto the new tag", or otherwise wants the ongaku fork brought up to a newer upstream release. This is the orchestration layer on top of ongaku-build; read that skill for all the build/rebase/version detail this one references.
---

# Sync the ongaku fork to a new upstream release

One-command upstream sync for 白い熊's `shiroikuma.ongaku` fork: **check → briefing gate → (if go) rebase → build → test → push**. This is the **orchestration layer**; every concrete fact (remotes, keystore, version scheme, the build pipeline, the customization commits) lives in the **`ongaku-build`** skill — **read it before running this**, especially "Customization commits", "Versioning", and "Build + sign + deploy pipeline".

## The one discipline that overrides everything: don't push to GitHub until 白い熊 says so

The entire rebase + build happens on the **local** working tree as a scratchpad. **No `git push` — not `master`, not `custom` — until 白い熊 explicitly tells you to push.** A rebase rewrites local `custom` history and is freely re-runnable (`git rebase --abort`, or reset to `origin/custom`) right up until that point. Build and let 白い熊 test on-device first. (Delivery of the build to the phone is separate and **automatic** — `/after-build`; only pushing to GitHub is held back.)

## Step 0 — Preconditions

- cwd is the repo (`~/git/shiroikuma-ongaku`); remotes are `origin` (SSH, fork) and `upstream` (HTTPS, Hamza417, fetch-only) — confirm with `git remote -v`.
- Working tree clean (`git status --short` empty). If dirty, surface it and ask before proceeding (`local.properties` is gitignored, so it never shows here).
- Currently on (or able to check out) `custom`.
- Run git/`gh` unsandboxed (`dangerouslyDisableSandbox: true`).

## Step 1 — Check upstream for a newer release tag

Felicity tags releases as bare `X.Y.Z_alpha` (e.g. `0.0.36_alpha`) — no `v` prefix. The fork tracks the **latest release tag**, not in-development master (upstream's master runs ahead of the newest tag; on 2026-11-23 `0.0.35_alpha` was the newest tag and also the tip of master). A commit rebased onto while still untagged can pick up a release tag later, which silently moves the tracked tag without a rebase — always re-read it with `git describe` rather than trusting the docs.

```bash
cd ~/git/shiroikuma-ongaku
git fetch upstream --tags
git fetch origin                 # so origin/master / origin/custom are current for later

# base tag of the custom stack = the nearest release tag custom was rebased onto
base_tag=$(git describe --tags --abbrev=0 --exclude='*+*' custom)

# latest upstream release tag (version-sorted; the "_alpha" suffix sorts fine under sort -V)
latest_tag=$(git tag -l | grep -E '_alpha$' | sort -V | tail -1)

echo "custom is based on:        $base_tag"
echo "latest upstream tag:       $latest_tag"
```

- **`latest_tag == base_tag`** → already on the newest upstream release tag. Report it and **stop**.
- **`latest_tag != base_tag`** → continue to Step 1.5. First gather the range for the briefing: `git log --oneline "$base_tag".."$latest_tag"` and the replay count `git rev-list --count "$base_tag"..custom`.

(If upstream ever adds pre_alpha/preview tags you don't want as a base, restrict the grep accordingly. Cross-check `base_tag` against `~/tmp/.shiroikuma_ongaku_build`'s first field if it exists.)

## Step 1.5 — ⛔ PROCEED GATE: new-features briefing (mandatory, BEFORE any rebase)

**HARD GATE.** Before ANY fast-forward or rebase, you MUST present 白い熊 a **descriptive table of what the new upstream version(s) introduce** and **wait for an explicit "proceed"**. Never skip it, never fold it into the rebase turn. This is mandatory on every sync.

Gather what changed between our base and the new tag:

```bash
git log --format='%h | %an | %s' "$base_tag".."$latest_tag"
git log --stat --format='%n### %h  %s%n%b' "$base_tag".."$latest_tag"   # full messages + files touched
git diff "$base_tag".."$latest_tag" -- changelogs.md fastlane/metadata/android/en-US/changelogs/   # Felicity's changelog surfaces
```

Present 白い熊 a **Markdown table**, one row per feature/change (fold recurring noise like `i18n:`/translation bumps into a single "translations" row), with these columns:

| Area | Change | Relevance to our fork |
| --- | --- | --- |
| … | plain-language sentence from the commit **body**, not just the subject | High / Medium / Low **and why** |

For the **Relevance** column, flag anything that:
- touches a **file our customization layer patches** — `music/build.gradle` `defaultConfig`/`foss` flavor (identity commit), `TrialPreferences.kt` (force-full-version commit), the launcher-icon assets, or `non_translatable_string.xml` — these are likely **rebase conflicts**;
- changes the **trial / licensing / paywall** logic (could reintroduce a gate our patch must re-cover);
- is a **genuinely useful fix** for 白い熊 (audio engine, visualizer, DSP, crash fixes).

If several upstream versions are jumped at once, cover each. End with a one-line takeaway (e.g. "one useful visualizer fix; the trial code is untouched so our force-full-version patch still applies cleanly — rebase should be clean"), then **STOP and wait**. Only an explicit go-ahead ("proceed", "go", "yes", …) continues to Step 2; otherwise stay on the current base.

## Step 2 — Fast-forward `master` (local only; push deferred)

`master` is a pure mirror of upstream, fast-forward only, never carries our changes.

```bash
git checkout master
git merge --ff-only upstream/master
git checkout custom
```

Do **not** `git push origin master` here — defer it to the push step.

## Step 3 — Rebase the `custom` stack onto the new tag

```bash
git rebase "$latest_tag"
```

Then triage the outcome.

### Clean rebase → continue to Step 4.

### The one expected, recurring conflict: the version lines in `music/build.gradle`

Commit 1 (`Customize for shiroikuma side-by-side install`) **replaced** upstream's literal `versionCode <N>` / `versionName "X.Y.Z_alpha"` lines with our `-P`-driven block. Upstream bumps those literals every release, so replaying commit 1 conflicts on exactly those lines **almost every time**. This is **"not huge"** — resolve in place:

- **Keep OUR `-P` block** (the `versionCode((project.findProperty('shiroikumaVersionCode') …` + `versionName(project.findProperty('shiroikumaVersionName') …` lines and their comment); **discard upstream's new literal `versionCode`/`versionName`.** The stale example inside our fallback comment need not be updated — the pipeline always passes `-P`, so the fallback is never used.
- Keep our `applicationId "shiroikuma.ongaku"` and the `foss` `abiFilters "arm64-v8a"` narrowing; take upstream's surrounding changes.
- The `app_name` edit in `non_translatable_string.xml` only conflicts if upstream edits near it (rare) → keep `白い熊 音楽`.
- The `TrialPreferences.kt` force-full-version commit conflicts only if upstream edits those methods → keep ours (re-derive if they restructured the class).

Then `git add` the resolved files and `git rebase --continue`.

### Other conflicts → decide: "not huge" vs "significant"

**"Not huge" — resolve in place, `git add`, `git rebase --continue`:** the version-line conflict above; pure context-line shifts where our hunk obviously slots into moved-but-equivalent code; a commit going **empty** because upstream did the same thing (let git skip it); a small handful (≈1–3) of mechanical conflicts where our change clearly maps onto the new code.

**"Significant" — STOP, do not guess, plan with 白い熊:**
- Upstream **refactored / moved / renamed** something a customization commit depends on (e.g. reworked `TrialPreferences`, the icon resource wiring, or `defaultConfig`) so a patch no longer maps cleanly.
- Many commits conflict, or the **same file conflicts repeatedly**.
- A **semantic** conflict: hunks merge textually but behaviour upstream changed (e.g. a new paywall path our force-full-version patch doesn't cover).

**When significant**, don't `--abort` silently and don't force a resolution:
1. Gather the picture without changing anything: `git status`, the conflicted hunks (`git diff`), and what upstream changed (`git log --oneline "$base_tag".."$latest_tag" -- <file>` / `git show`).
2. Identify **which of our commits** is conflicting and **why**.
3. **Present a plan and ask how to proceed** (AskUserQuestion, or EnterPlanMode for a multi-commit mess). Typical options: resolve together; re-derive the affected commit from `ongaku-build`; drop/defer the conflicting commit; or abort the whole sync (`git rebase --abort`, which returns the tree to exactly where it was — nothing lost). Make clear aborting is safe and re-runnable.

Don't push through a significant rebase just to "get it building" — a silently mis-resolved trial patch (paywall reappears) or icon regression is worse than a paused sync.

## Step 4 — Build the new APK (apply the ongaku-build pipeline)

Build directly with Bash per **ongaku-build**'s pipeline. The version counter **resets to N=1** automatically because the base tag changed → versionName `<new tag>+001` (e.g. a new `0.0.36_alpha` tag → `0.0.36_alpha+001`; the counter is always zero-padded to three digits). No submodules to init.

**Then update the fork docs to the tag just landed on**, in the same session: `CLAUDE.md`'s "Current status" (tag, rebase date, commit count, current build) and the `custom` row, plus any now-stale example in `ongaku-build`. Leave `CHANGELOG.md` and the README release line alone — `publish-version` owns those. (白い熊, 2026-10-20.)

- If the build **fails on the rebase result** (a compile error in code our commits touch), treat it like a significant conflict: diagnose, and if it stems from the rebase, replan with 白い熊 rather than patching blindly.
- Toolchain reminders: JDK 21, SDK platform-36, NDK `28.2.13676358` (installed). `sh ./gradlew --stop` if a stale daemon picked the wrong JVM.

## Step 5 — 白い熊 tests on-device

On a successful build, deliver it **automatically** via the global **`/after-build`** skill. Then **wait** — 白い熊 installs over the previous fork build (same signing key → in-place update) and verifies the customizations still work (side-by-side install, no paywall, custom icon/label) on the new base. Iterate locally on any regression — still no push to GitHub.

## Step 6 — Only when 白い熊 says to push to GitHub

```bash
git push origin master                      # the deferred ff from Step 2
git push --force-with-lease origin custom    # the rebased stack (history rewritten)
```

`--force-with-lease` (never bare `--force`) so a surprise update to `origin/custom` aborts the push instead of clobbering it.

Then **update the docs to the new base**: the version/tag examples in `ongaku-build`'s *Project identity* / *Versioning* / *Customization commits*, and the base-tag references in this skill's Step 1. Commit those doc updates on `custom` (plain subject, no prefix) and push (force-with-lease). Treat the sync as incomplete until the docs reflect the new base.

## Reference — conflict watch-points (condensed from ongaku-build)

- **Commit 1** (`Customize for shiroikuma side-by-side install`): `music/build.gradle` `defaultConfig` (applicationId + `-P` version block — conflicts on upstream's literal version bump every release → keep ours) and the `foss` `abiFilters` narrowing; plus `non_translatable_string.xml` `app_name` → `白い熊 音楽`. Leave `namespace`, the `play` flavor, and upstream's `versionNameSuffix` lines untouched.
- **Force-full-version commit**: `preferences/.../TrialPreferences.kt` — the forced returns on the query methods. Conflicts only if upstream edits those methods; keep ours (a missed one re-introduces the paywall → `INSTALL`-succeeds-but-`TrialExpired`-screen).
- **Icon commit**: the `drawable/ic_launcher_ongaku_foreground.xml` + `mipmap-anydpi-v26/*` + regenerated rasters. Conflicts only if upstream reworks its launcher icon.
- **Scanner status pill** (`Clean-phone restore …` commit): `repository/.../notifications/LoaderNotification.kt` carries six one-line `LibraryScanState.begin/total/progress/end` hooks inside `begin()`, `setTotal()`, `updateProgress()`, `dismiss()`, `dismissForce()`. Upstream restructured this class in `0.0.30_alpha` (generation tokens + `synchronized(lock)`, rate-limited updates, `invalidate()`) and **again in `0.0.33_alpha`** (a `Phase` enum, `postRateLimitedLocked()`, `scannedFiles`/`totalFiles`, context passed in for resource strings) — expect it every second release. Take upstream's structure verbatim and re-insert the hooks: `progress` goes *before* the early return and the rate-limited post (the pill is cheap, so it is never rate-limited), and `invalidate()` gets no `end()` — it is always followed by a fresh `begin()`.
- **Visualizer** (`PowerAmp-style visualizer` + `PowerAmp-style player screen` commits): the single biggest watch-point. `decorations/.../views/FelicityVisualizer.kt` is upstream's most actively rewritten file (`0.0.33_alpha`: +474/−341 — a Block skin, spectrum colours per band, FFT-resolution and latency options, `updatePeak()` extracted, `bandPaint(i)`/`peakPaint(i)` replacing the single `barPaint`). **Re-derive, never merge**: extract upstream's version (`git show :2:<path>`) and re-apply our changes onto it — the `ShiroikumaPreferences.VISUALIZER`/`UI_ENABLED` branch, the `buildAccentColors()` fork branch, `dropToSilence()`/`wakeFromSilence()` + the `silenced` latch (plus the snap-to-zero in the band-target loop), `visualizerPrimaryColor()`, `BAR_THICKNESS_DP` replacing upstream's `BAR_GAP_FRACTION`, and the two-pass `drawBars()` (physics over the 40 real bands, then the dense interpolated thin-bar pass — pass the real band index `j` to `bandPaint`/`peakPaint`).
- **Particles and caps are gone upstream** (`0.0.33_alpha` deleted `PARTICLES_ENABLED`/`CAPS_ENABLED`, `are/setParticlesEnabled`, `are/setCapsEnabled`, the `VisualizerConfig` toggles, the `BasePlayerFragment` wiring and the `vizParticlesEnabled`/`vizCapsEnabled` XML attributes). Our commits only *defaulted* them off, so those hunks are dropped; `capsEnabled` now lives in `FelicityVisualizer` as a **fork-local flag defaulting to `false`** (nothing assigns it from a preference any more) and the cap draw is guarded by it. A leftover `app:vizParticlesEnabled` in a layout is an **AAPT error, not a merge marker** — after the rebase, grep the tree for the removed names.
- **Semantic conflicts only the compiler catches.** `0.0.33_alpha` added a third parameter to `AudioRepository.artistFieldMatchesName(artistField, name, whitelist)` for the new artist whitelist; our Android Auto browse tree called the 2-arg form, which merges cleanly and then fails as `No value passed for parameter 'whitelist'`. Our fix exposes `AudioRepository.getWhitelist()` (upstream has it instance-private) and passes it, so the car's artist listing splits names exactly as the app does. Always build the rebase result before reporting it.
- **Base-class refactors under our own screens.** `0.0.33_alpha` moved `binding`/`headerBinding` into `PreferenceFragment` (typed for `FragmentPreferenceAppearanceBinding`, inflated only when `titleRes != 0`). Our `ShiroikumaUi` page inflates its own layout, so its fields now *hide* the base members and the module fails to compile. They cannot be `override`s — the type differs — so ours are named `skBinding`/`skHeaderBinding`; the base's lifecycle code stays inert because the page leaves `titleRes` at 0. Whenever upstream pulls shared plumbing into a base class, check every fork screen that extends it.
- **A first build straight after a rebase can fail on stale incremental state.** `:repository:kspReleaseKotlin` failed with Room `[MissingType] … EqualizerPreset references a type that is not present` because KSP read the *pre-rebase* `:shared` jar, which predates upstream's new `ParsedBand`. Re-running the same task alone succeeded. Before chasing such an error, re-run it — and only treat it as real if it survives a second run.
- **`onPlaybackResumption` in `FelicityPlayerService.kt`** (Android Auto commit): we override the **3-arg** media3 overload (`…, isForPlayback: Boolean`); upstream's `0.0.30_alpha` ForegroundServiceDidNotStartInTimeException fix overrides the deprecated **2-arg** one. media3 calls only the 3-arg overload (its default delegates to the 2-arg), so upstream's override is unreachable in our fork — anything upstream adds there must be folded into ours (its `MediaPlaybackManager.setSongs(…, isRestore = true)` + `setActiveQueueId` sync already is). If upstream migrates to the 3-arg signature, the two will collide textually: merge the bodies, keep our `toPlayableMediaItem()` items and the recent-songs fallback.
- **The player fragment and its layouts** (`PowerAmp-style …`, `音楽端灯 …` and `Player dim …` commits): `0.0.35_alpha` added the sleep timer and the dynamic immersive mode to `BasePlayerFragment.kt` (+179/−31), which conflicted in four of our commits — always in the same two places, the setup block after `updateMediaControlOverlap()` and `onResume()`. Keep **both** sides: upstream's `updateSleepTimerIcon()`, `showSeekButtons` and `resetImmersiveFadeTimer()` beside our `attachEdgeMeteors()`, `liftLyricsAboveVisualizer()`, `updatePlaybackDim()` and `updateEdgeMeteorsState()`. Upstream also renamed `seekbar` to `waveformSeekbar`.
- **A button upstream adds to the player toolbar lands in the old place.** Our player commit moved the toolbar row up in `fragment_player_carousel.xml` and `fragment_player_faded_waveform.xml`; upstream's new `@+id/sleepTimer` button arrived in the row we had removed. Take our side of the conflict and add the new button to the moved row (after `@+id/search`) — the fragment's `override val sleepTimer` needs the id in every player layout.
- **`binding.root` is a `View` in our default player.** `DefaultPlayer.fadeImmersiveViews()` (new in `0.0.35_alpha`) passes it to `TransitionManager.beginDelayedTransition`, which wants a `ViewGroup`; our layout's root is typed `View` by the binding, so the call is cast (`Adapt to 0.0.35_alpha …` commit).
- **The black-yellow hooks in upstream's widget classes** (`Black-yellow theme, applied fully` commit) are small and marked `Fork (白い熊 音楽 UI)`: `DynamicRippleTextView.setHighlightBackgroundColor()` and `forkDrawableTint()`, `TypeFaceTextView.setDrawableTint()`, `FelicitySwitch.onDraw()`, `CheckBox` (the tick colour), `ThemeDivider` (menu dividers), and the row loop of `SharedScrollViewPopup` / `SharedScrollViewPopupNonContainer` (plus their `maxHeight`). All drawing lives in our own `decorations/.../shiroikuma/SkPills.kt`; on a conflict take upstream's version and re-insert the few hook lines. A new upstream button id that should be a main pill, or must not become a pill at all, is added to `mainNames` / `notButtons` there.
- **Crossfade owns the player** (`0.0.36_alpha`): `FelicityPlayerService` no longer has a `lateinit var player` — `player` is a getter over `playerManager.activePlayer` (`CrossfadePlayerManager`), so `::player.isInitialized` does not compile; fork code asks `isPlayerInitialized` instead (the meteor overlay's `updateMeteorOverlay()` does). The session is built on `playerManager.getSessionPlayer()`; our `.setBitmapLoader(…)` line on that builder merges cleanly. Imports are where this file conflicts: keep ours and upstream's, but drop any import upstream removed (`ComponentName`, `AudioAttributes`).
- **A function upstream adds under a name we already use.** `0.0.36_alpha` added `MediaPlaybackManager.isPlaybackActive()` (the playback *intent*, for engine rebuilds after a decoder swap); ours of the same name painted playback state and also read the controller mirror. Git merges both silently and the compiler reports `Conflicting overloads`. Ours is now `isPlaybackShown()` (callers: `MainActivity.openPlayerIfPlaying()`, `BasePlayerFragment` dim and meteors); upstream's keeps its name and semantics.
- **`setMediaController()`** (`Fix the leak …` commit): `0.0.36_alpha` releases a controller that is being replaced. Merged form: return early when it is the same controller, remove our `disconnectWatcher` from the old one, then release it.
- **The lyric line moved** (`0.0.36_alpha`): `@+id/lrc` in `fragment_player_carousel.xml` now sits in a `FrameLayout` over the pager, not at the top of the controls column. In the conflict with our moved toolbar row, take our row and drop the old `LrcLineView` that comes with our side — otherwise the id is declared twice.
- **When resolving by hand, a `/**` shared by both sides sits outside the conflict markers.** Keeping both sides of a hunk that starts inside a doc comment needs the opening `/**` re-added for the second block (`Syntax error: Expecting member declaration` otherwise).
- **A new popup class upstream adds is unthemed until it is hooked.** `0.0.36_alpha` added `decorations/.../popups/CardPopupMenu.kt` (long-press on an EQ preset card) as a third copy of the popup row loop. It carries the same five marked hook lines as `SharedScrollViewPopup` since `+002`: `SkPills.menuRow` in place of the foreground ripple, `menuIconColor`, the regular weight with `menuLabelColor`, `addMenuChevron`, and the whole-height `maxHeight`. After each rebase, list the classes under `decorations/.../popups/` and check that every row loop has them.
- **The language list is written twice, and both must agree.** The fork's picker reads `SkLanguage.pinned` / `others` (`music/.../shiroikuma/SkLanguage.kt`); upstream's own picker reads `LocaleUtils.langLists`, to which the fork adds `fr-FR` and `ja-JP`. When upstream adds a language, measure it (four fifths of upstream's strings) and add it to both, with its flag in `tools/sk_flags.py`.
- **Japanese is the fork's own.** Upstream has no `values-ja`; ours in `shared/src/main/res/values-ja/` translates every upstream string. After each rebase, compare the key sets of `values/strings.xml`, `plurals.xml` and `play_strings.xml` with their `values-ja` copies and translate every new or reworded key before the build is called done.
- **General rule:** if a conflict feels non-trivial, re-derive the affected commit from `ongaku-build` rather than fighting the merge; take the "significant → plan with 白い熊" path.

---

**Commit convention — no Claude attribution.** Never add a `Co-Authored-By: Claude …` / "Generated with Claude" trailer to commit messages or PR bodies; end the message at the last line of the body. This overrides the harness default. (Global rule: `~/.claude/CLAUDE.md`.)
