# Phase 0 Recon — Mindy Motion Redesign

**Branch:** `feat/mindy-motion` (branched from `main` at `f094c8d`)
**Date:** 2026-12-13

## 1. Existing Architecture Map

### Theme & Design System
- [Color.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/theme/Color.kt): Fixed dark Material 3 palette:
  - Background `#10110F`, Surface `#191A17`, Elevated `#24251F`, Highest `#30312D`, Border `#36372F`
  - Text Primary `#F3F0E7`, Muted `#A4A398`
  - Accents: Amber `#F2B56B` (primary / `#9A6627` lip), Coral `#F28F9B` (warning / `#9D4452` lip), Lime `#C6E477` (success / `#6F8731` lip)
- [Type.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/theme/Type.kt) & [Spacing.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/theme/Spacing.kt) & [Theme.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/theme/Theme.kt): Spacing tokens (`xxs=4dp` .. `xxxl=40dp`), corner radii (`xs=6dp` .. `xxl=32dp`, `pill=100%`), dark theme wiring.
- [MindScrollMotion.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollMotion.kt): Existing `rememberReducedMotion()` reading `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` (`AccessibilityManager` checkable alongside it), tactile press modifiers (`tactilePress`, `MindScrollTactileOffset`), existing spring/duration defaults (`Fast=150ms`, `Medium=250ms`, `Slow=420ms`, `SpringSnappy`, `SpringGentle`).
- [MindScrollComponents.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollComponents.kt): Tactile 3D lip cards (`MindScrollCard`), `MindScrollPrimaryButton`, `MindScrollSecondaryButton`, `MindScrollChip`, `MindScrollProgressBar`, `MindScrollScoreRing`, `MindScrollSegmentedPill`, `MindScrollExpandableSection`, `MindScrollStateCard`.
- [MindyMascot.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyMascot.kt) & [MindyReactions.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyReactions.kt):
  - Existing `MindyExpression` enum (10 values): `Calm`, `Warm`, `Focused`, `Rest`, `Cheeky`, `Skeptical`, `Concerned`, `Tired`, `Determined`, `Proud` — currently mapped onto only 5 static PNGs (`mascot_normal`, `mascot_excited`, `mascot_overexcited`, `mascot_sad`, `mascot_depressed` in `app/src/main/res/drawable/`).
  - Existing `MindScrollRive.kt` hosts `mindscroll_splash.riv` (117,263 B in `app/src/main/res/raw/`) via `rememberRiveWorkerOrNull`, `rememberRiveFile(RiveFileSource.RawRes.from(...))` using `Resources.getIdentifier`, `rememberArtboardResult`, `rememberViewModelInstanceResult`, and Compose `Rive(...)`.

### Overlay Theme (Verified from Code & `.cloud-attachments/`)
- [ReelOverlayController.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/ReelOverlayController.kt) and [GuidanceCardController.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/GuidanceCardController.kt) render over Instagram/YouTube using:
  - Cream surface `#FFE9C7` (`COLOR_CREAM`)
  - Borders: `#F5CFA0` (base), `#E8B26A` (amber), `#E0917A` (coral), `#D97C7C` (red/high mood)
  - Primary ink `#5A3A1E`, Muted ink `#8A6A4A`, Primary CTA fill `#8A4B1E` (verified matching attached overlay screenshot `.cloud-attachments/8d416442...webp`).
- Note on reference screenshots: `.cloud-attachments/` contained 3 `.webp` screenshots (break card closeup, Groq model table, legacy Reels dev tab); current Home/Trends/Goals/Profile layouts were inspected directly in `HomeScreen.kt`, `TrendsScreen.kt`, `GoalsScreen.kt`, and `ProfileScreen.kt`.

### Screens, ViewModels & Preferences
- [MindScrollRoot.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt): Splash handoff + 4-tab navigation (`home`, `trends`, `goals`, `profile`) + `session_detail/{sessionId}`, `privacy_center`, `dev/*`.
- Screens:
  - `HomeScreen.kt`: MSS score ring, Mindy hero, daily time bar, 7-day bar chart, late-night card, setup banner, pull-to-refresh.
  - `TrendsScreen.kt`: Time range pill (`7d`/`14d`/`30d`), Bezier trend curve + scrubber, 3-segment personal baseline card, behavior score bars, top topics chips, expandable insight cards.
  - `GoalsScreen.kt`: Daily usage target slider (`15..240m`), Preset offline swaps (`PresetRedirections`: `"5-min walk"`, `"Water & stretch"`, `"Read a few pages"`, `"Listen to music"`, `"Quick journal"`, `"Message a friend"` + user custom items), gentle/balanced/proactive pace, evening bedtime cutoff card, "days met" badge.
  - `ProfileScreen.kt` & `PrivacyCenterScreen.kt`: Tone selector (`ReminderPersonality`), language selector (`PreferredLanguage`), Privacy Center link + permissions dashboard, Sign out button.
- Preferences ([AppPrefs.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt), SharedPreferences `mindscroll_prefs`):
  - Tone: `reminderPersonality` (`"Supportive"`, `"Sarcastic"`, `"Minimal"`)
  - Pace: `reminderFrequency` (`"Gentle"`, `"Balanced"`, `"Proactive"`)
  - Language: `preferredLanguage` (`"English"`, `"English + Hinglish"`, `"Hindi"`, plus `"Telugu"` / `"Tamil"` already in list)
  - Target/Bedtime/Swaps: `dailyUsageTargetMinutes` (default `90`), `bedtimeHour` (default `23`), `alternativeActivities`, pill snooze/hidden flags.
- Database ([MindScrollDatabase.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDatabase.kt)): Room DB `version = 8`, 13 entities (`exportSchema = false`), explicit migrations in `MindScrollMigrations.kt`.

## 2. Key Architectural Answers

### How the Pill & Break Overlays Are Hosted
- `ScrollWatcherService` (`AccessibilityService`) owns `ReelOverlayController` and `GuidanceCardController`.
- Currently both controllers build plain Android `View` hierarchies (`LinearLayout`, `ImageView`, `TextView`, `GradientDrawable`) attached to `WindowManager` via `TYPE_ACCESSIBILITY_OVERLAY` (or `TYPE_APPLICATION_OVERLAY` when user preference + permission allow) with `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL`.
- **Lifecycle requirement if hosting `ComposeView` / Rive in `ScrollWatcherService`:** An `AccessibilityService` does not implement `LifecycleOwner`, `ViewModelStoreOwner`, or `SavedStateRegistryOwner`. Any overlay root View wrapping `ComposeView` (or Rive `RenderBackend` observers) must explicitly attach a custom `OverlayLifecycleOwner` implementing all three interfaces via `setViewTreeLifecycleOwner`, `setViewTreeViewModelStoreOwner`, and `setViewTreeSavedStateRegistryOwner`, advancing `INITIALIZED -> CREATED -> STARTED -> RESUMED` on window attach and tearing down `PAUSED -> STOPPED -> DESTROYED` + clearing `ViewModelStore` on detach, paired with `ViewCompositionStrategy.DisposeOnDetachedFromWindow`.

### How the 10-Reel Break & Fast-Skip Nudge Flow
1. `ScrollWatcherService` dispatches accessibility scroll/window events into `ReelTracker`.
2. `ReelTracker` tracks reel identity, dwell time (`>= 5s` counts as a watched reel toward recommendation pacing), skips, and OCR digest snapshots, calling `GuidanceCoordinator.onCloseStarted(...)` and `GuidanceCoordinator.onDigestReady(...)`.
3. `GuidanceCoordinator.onCloseStarted(...)` feeds `FastScrollNudgeDetector.recordClose(...)`: `>= 3` consecutive rapid skips (`< 2s` dwell) trigger `GuidanceCardController.showNudge(...)` (10-second pause screen — this is the exact existing fast-skip event hook for the pill `burst` dizzy animation).
4. `GuidanceCoordinator.onDigestReady(...)` invokes `ActivityRecommender.maybeRecommend(...)`: every `REELS_PER_ACTIVITY = 10` watched reels (subject to active cooldown), it aggregates session topics and calls Groq (`LlmClient`) to generate a `Recommendation` delivered to `GuidanceCardController.showActivity(...)`.
5. "Not now" calls `GuidanceCoordinator.onCardNotNow(...)` -> `ActivityRecommender.resolveCard(...)`, resetting `reelsSinceLast = 0` and enforcing cooldown.

### Where "Days Met" Is Computed
- Computed inline in `GoalsScreen.kt` (lines 133–141) over `multiDayTrends.last7Days`:
  `activeDays = last7Days.filter { it.durationMs > 0L }` and `metDays = activeDays.count { it.durationMs <= targetMs }`.
- This logic will be extracted into a shared pure-Kotlin streak/days-met domain helper (without touching scoring/Room historical schemas) so Home, Goals, `spark_ledger`, and the streak sheet share one source of truth.

## 3. Splash Baseline Reuse Check
- `mindscroll-splash/` exists and contains:
  - `assets/svg/mindy/parts/` (22 SVGs, `viewBox="0 0 512 512"`), `assets/svg/mindy/expressions/` (11 SVGs), `assets/svg/props/` (14 SVGs), `assets/MANIFEST.md`, `assets/PIVOTS.md`, sampled hex colors, and working RML files (`mindy.rml`, `view_models.rml`, `props.rml`, `splash.rml`).
  - **Rule:** Do not modify anything inside `mindscroll-splash/`; reuse its SVGs, palette, and `PIVOTS.md` coordinates in `assets/`.

## 4. Rive CLI & Android Toolchain Recon
- `rive doctor`: `rive 1.14.1` installed; `Signed in as v.phanindhrav`; `RZCY90B5NCM ready for --android`; `adb devices` currently empty (no physical device / emulator attached).
- `rive create rive-ui`: Executed and inspected (`rive-ui/AGENTS.md` read). Studied Rive samples: `rml_vm_input`, `pointer_reactive`, `keyboard_menu`, `tests_demo`, `rml_split`.
- CLI flags check (`rive --help` & `docs/publishing.md`):
  - `--once` does not exist in `rive 1.14.1`; `--verify --format=json` and `rive inspect --summary` verify compilation cleanly.
  - `--publish` (`--publish=local`) is the only CLI command that writes `.riv` binary files to disk (`--verify`, `--commands`, `--test`, `--bench`, `--screenshot` compile in memory and report compiled byte size). Because Hard Rule 6 prohibits `--publish` and `rive login`, see `docs/DECISIONS.md` for how `.riv` compilation, byte budgets, and Android fallbacks are handled cleanly.
- `app.rive:rive-android:11.17.1` (inspected in `classes.jar` via `javap`):
  - Modern Compose API (`app.rive.*`): `rememberRiveWorkerOrNull`, `rememberRiveFile`, `rememberArtboardResult`, `rememberViewModelInstanceResult`, `ViewModelInstance` (`setNumber`, `setBoolean`, `setString`, `fireTrigger`, `getTriggerFlow`, `getBooleanFlow`, `getNumberFlow`), `Rive(...)`.
  - Classic View API (`app.rive.runtime.kotlin.*`): `RiveAnimationView` + `addEventListener(RiveFileController.RiveEventListener)`.
  - Accessibility XML check (`app/src/main/res/xml/accessibility_config.xml`): `AccessibilityService` capability supports `performGlobalAction(GLOBAL_ACTION_HOME)` with zero extra manifest permissions needed.
- Tracing stack check: `vectorcraft` is not installed; `vtracer 1.0.0`, `svgo`, `resvg_py 0.5.0`, `pillow 12.3.0`, `opencv-python` are verified available under `C:\Users\phani\AppData\Local\Python\bin\python.exe`.

## 5. Baseline Build Result
- Command: `.\gradlew.bat assembleDebug --console=plain "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr"`
- Result: `BUILD SUCCESSFUL in 25s` (38 actionable tasks).
- Existing unit tests in `app/src/test/`: `ActivityRecommenderTest.kt`, `ReelSessionHistoryTest.kt`.
