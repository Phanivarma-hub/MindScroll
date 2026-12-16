# Architectural & Tooling Decisions Log — Mindy Motion Redesign

## D01 — Vectorizer Selection (Phase 0 / Phase 1)
- **Observation:** `vectorcraft` is not available in the local toolchain.
- **Decision:** Use VTracer (`vtracer 1.0.0` in Python 3.14) + Pillow/OpenCV preprocessing (`svg/svgo` optimization, `resvg_py` headless raster verification), following the proven pipeline in `mindscroll-splash/tools/trace_pngs.py` (`viewBox="0 0 512 512"`). Existing SVGs and pivots from `mindscroll-splash/assets/` are reused verbatim without modifying `mindscroll-splash/`.

## D02 — Rive Binary Publishing vs Hard Rule 6 (Phase 0 / Phase 2)
- **Observation:** `rive 1.14.1` compiles, verifies (`--verify`), inspects (`inspect --summary`), tests (`--test`), benchmarks (`--bench`), and renders screenshots (`--screenshot` / `--commands`) purely in memory, logging the exact compiled `.riv` byte count (`built (<N> bytes)`). Per `rive docs publishing`, `--publish=local` is the **only** CLI command in `rive 1.14.1` that writes a `.riv` file to disk, and it requires `--publish` + account session (`--publish` is explicitly forbidden by Hard Rule 6).
- **Decision:**
  1. Author full RML + Luau test suites for all 5 Rive projects (`rive/mindy_pill`, `rive/mindy_core`, `rive/mindy_break`, `rive/mindy_reward`, `rive/mindy_ui`), verify 0 errors / 0 warnings with `rive --verify --format=json`, enforce byte budgets from compiled output (`<= 60 KB` pill, `<= 150 KB` others), and verify every visual beat with `--screenshot` and `--commands`.
  2. Do **not** invoke `--publish` or `rive login`. Keep the runtime loading pattern already established in [MindScrollRive.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollRive.kt) (`Resources.getIdentifier("<name>", "raw", packageName)`): when the user builds/places published `.riv` binaries in `app/src/main/res/raw/` (e.g., via `rive <dir> --publish=local -o ../app/src/main/res/raw/<name>.riv`), Android loads and data-binds the Rive artboards automatically; when absent in `res/raw/`, high-craft reduced-motion-aware Compose Vector/Canvas Mindy renderers act as a seamless non-crashing visual fallback matching the exact 512x512 artboard specs and color tokens.

## D03 — Rive ViewModel Triggers + RiveEvent Dual Emission (Phase 0 / Phase 2)
- **Observation:** `app.rive:rive-android:11.17.1` Compose `Rive(...)` binds directly to `app.rive.ViewModelInstance` (`setNumber`, `setBoolean`, `fireTrigger`, `getTriggerFlow`, `getBooleanFlow`), whereas legacy `RiveEventListener` lives on `RiveAnimationView`.
- **Decision:** Emit **both** `<StateMachineFireEvent>` (visible to `rive inspect` / headless CLI logs / `RiveAnimationView`) and `<StateMachineFireTrigger>` + `<ListenerViewModelChange>` (`settled` / `settledBool` on the root ViewModel) where completion callbacks are needed (`mindy_reward`).

## D04 — Overlay Hosting Strategy (Phase 0 / Phase 3)
- **Decision:** Use a single lightweight `OverlayLifecycleOwner` (`LifecycleOwner` + `SavedStateRegistryOwner` + `ViewModelStoreOwner`) attached via WindowManager `ComposeView` (with `ViewCompositionStrategy.DisposeOnDetachedFromWindow`) for both `ReelOverlayController` (pill) and `GuidanceCardController` (pause + break card). This lets both overlays share Compose springs, `AppPrefs` locale strings, haptic helpers, and `MindScrollRiveStage` with graceful fallback. Keep `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL` for passive pill drag/tap behavior and restore interactive touchable window flags during the break sheet presentation.

## D05 — Translation & Localization Provenance (Phase 3 Pending Log)
- All new user-facing copy for break cards, draggable break sheet cues, reward headlines, streak sheets, and tone previews in **English**, **Hinglish**, and **Hindi** live exclusively in `strings.xml` and [MindyStrings.kt](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyStrings.kt) (never baked into `.riv`), following `/ponytail` minimal lookup tables.
- **Machine-written translations flagged for review:** All Hinglish (`English + Hinglish`) and Hindi (`\u092e\u093f\u0902\u0921\u0940...`) strings in `MindyStrings.kt` were AI-authored and should be reviewed by a native speaker before production launch.

---

# Architectural & Tooling Decisions Log — Dynamic Mood-Reactive Logo (`feat/dynamic-logo`)

## D06 — Pre-Branch Baseline, Dependencies, Mood Source of Truth & Verification Policy (Pre-Phase 0 / User-Confirmed)
- **Git isolation:** Committed pre-existing uncommitted `SoundEffects`, persistent daily pill mood, and reel fixes cleanly on `main` (`252b1d3`) before branching `feat/dynamic-logo`.
- **Dependencies:** User explicitly approved adding `androidx.datastore:datastore-preferences` and `androidx.work:work-runtime-ktx` in `gradle/libs.versions.toml` and `app/build.gradle.kts` (`AGENTS.md` §9).
- **Mood source of truth:** Reuse existing `MindyMoodMath.moodBandFor(computeContinuousMood(effectiveCount, skipRate))` (`MindyMoodBand`) unchanged so the dynamic launcher icon always matches Mindy's floating pill mood (`D06` supersedes creating a duplicate `MoodBand.kt` with divergent thresholds).
- **Peak reset & foreground switch policy:** Completed breaks reset the daily icon peak to `CHILL` (subsequent sessions that day track a fresh post-break peak), and in-app alias changes defer until MindScroll leaves the foreground (`ProcessLifecycleOwner` / `onStop`) except when toggling the Profile switch OFF (which resets immediately to `CHILL`).
- **Verification boundary (`AGENTS.md` §1.1 & §20):** Author all unit tests and `docs/QA_LOGO.md`, leaving `./gradlew assembleDebug`, lint, unit-test execution, and `adb`/emulator verification for the user to run.

## D07 — Pure-White Background Matting & Nano Banana Quota Fallback Scope (Phase 1)
- **Observation:** The `image-generator` subagent (`gemini-nano-banana-3`) outputs 1024×1024 opaque `.jpg` files rather than alpha-transparent PNGs, and `rembg`/`magick` are not installed locally; additionally, `gemini-nano-banana-3` hit `HTTP 429 ResourceExhausted` (4h51m reset) after generating all 5 winning mood images (`chill` ×3+, `aware` ×3, `wobbly` ×2, `tired` ×1, `overwhelmed` ×1).
- **Decision:**
  1. Generate on flat pure-white (`#FFFFFF`) and remove background deterministically in Python (`cv2` border-connected flood-fill + 3px un-premultiplied color decontamination against `#FFFFFF` + safe-zone scaling into `<= 60%` diameter), preserving all interior whites (eye sclera/highlights) and guaranteeing `alpha == 0` corners with zero halo on `#10110F`.
  2. Use the generated `gemini-nano-banana-3` images as the winning master (`assets/logo/master/<mood>.png`) for **all 5 moods** (`chill_v2`, `aware_v3`, `wobbly_v2`, `tired_v1`, `overwhelmed_v1`), and compose `svg-fallback` candidates from `assets/svg/mindy/` via `resvg_py` solely to fill the remaining `_v2`/`_v3` candidate slots blocked by HTTP 429 (`wobbly_v3`, `tired_v2`, `tired_v3`, `overwhelmed_v2`, `overwhelmed_v3`).

## D08 — Monochrome Glyph Derivation & In-App `MindyLogo` Fallback (Phase 2 / Phase 3)
- **Monochrome glyphs:** Derived programmatically in `tools/build_icons.py` from each `assets/logo/master/<mood>.png` alpha mask as `#FFFFFF`, cutting out dark features (`lum < 102`), major local-contrast brain-fold grooves (`local_mean - lum > 22`, area `>= 180` px to avoid chin shadow speckles), and cool pale-blue sweat/tear accents (`B - R > 10`), then thickened for 48px Material You legibility. Visual inspection on dark Material You tiles confirmed clear 48px separation across all 5 moods without re-generating monochrome art.
- **In-app WebP & Rive fallback:** `drawable-nodpi/logo_<mood>.webp` trims the 61%-safe master padding to 88% fill at 512×512 for crisp UI presentation in `MindyLogo(band, size)`. `MindyCoreView` uses `MindyLogo` as the Rive fallback for standard neutral poses (`pose == 0 && !waiting && !nightcap`), preserving `MindyVectorFallback` for specialized pose/nightcap overrides (`proud`, `determined`, `relaxed`, `dizzy`, `sleepy`, `nightcap`, and pill burst animations).
- **Splash icon:** `drawable-nodpi/ic_splash_mindy.png` (288×288) is built reproducibly from static `chill.png`.

## D09 — Dynamic Icon Switching, Debounce, Foreground Deferral & Launcher Delay Caveat (Phase 3)
- **Manifest aliases:** `MAIN`/`LAUNCHER` intent-filter removed from `.MainActivity` and placed on 5 `<activity-alias>` entries (`.icon.Chill` enabled by default; `.Aware`, `.Wobbly`, `.Tired`, `.Overwhelmed` disabled). Existing explicit `MainActivity` launches (4 home-screen widgets and `accessibility_config.xml`) remain intact.
- **Switcher ordering & state interpretation:** `AndroidIconComponentSwitcher` enables the target alias FIRST with `PackageManager.DONT_KILL_APP`, then disables the other 4 aliases, treating `COMPONENT_ENABLED_STATE_DEFAULT` as enabled only for `.icon.Chill`.
- **Foreground deferral & resets:** Per user decision, in-app alias switches defer via `pendingBand` in `DynamicIconState` until `MindScrollApp`'s `ActivityLifecycleCallbacks` sees all non-config-change activities stop (`onAppBackgrounded()`), except toggling the Profile switch OFF (resets immediately to `CHILL`) or repairing an invalid (`0` or `>1`) OS alias count on app open. Completed breaks reset `peakBandToday` to `CHILL` so subsequent sessions today compute a fresh post-break peak, and `MidnightResetWorker` schedules exact next-local-midnight `OneTimeWorkRequest`s (DST-safe) with 10-minute debounce bypassed on break completion, midnight reset, and toggle OFF.
- **Launcher delay caveat:** Android home-screen launchers cache and refresh package component icons asynchronously and may delay or briefly flicker when switching `<activity-alias>` icons; switching is never real-time per reel and occurs only at session end / break / midnight / toggle transitions.

## D10 — Multi-Language String Resources for In-App & System Locales (Phase 3)
- **Decision:** All dynamic-icon UI strings (title, helper copy, preview heading, and 5 mood labels) reside in `app/src/main/res/values/strings.xml` across English (`*_en`), Hinglish (`*_hinglish`), Hindi (`*_hi`), and Tenglish (`*_te`), plus `app/src/main/res/values-hi/strings.xml` for Android Hindi system locale, resolved via `MindyStrings` `@StringRes` selectors so MindScroll's in-app language switcher updates live from XML string resources. Hinglish/Hindi/Tenglish copy is AI-authored and should be reviewed by a native speaker before production launch.

