# Phase 0 Recon — Dynamic Mood-Reactive Logo & Launcher Icon

**Branch:** `feat/dynamic-logo` (branched from `main` at `252b1d3`)
**Date:** 2026-12-16

---

## 1. SDK, Manifest, Main Activity & Current Launcher Icon Setup

- **SDK versions** ([`app/build.gradle.kts`](file:///c:/Users/phani/Desktop/MindScroll/app/build.gradle.kts)):
  - `namespace = "com.dynobyte.mindscroll"`, `applicationId = "com.dynobyte.mindscroll"`
  - `compileSdk = 36`, `minSdk = 26`, `targetSdk = 34`
  - Since `minSdk = 26` (Android 8.0 Oreo), Android adaptive icons (`mipmap-anydpi-v26`) are supported on every target device; legacy pre-26 mipmap launcher PNGs are not required by Phase 2 (`only if minSdk < 26`).
- **Current launcher icon setup**:
  - [`AndroidManifest.xml`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/AndroidManifest.xml): `<application>` sets `android:icon="@mipmap/ic_launcher"`, `android:roundIcon="@mipmap/ic_launcher_round"`, `android:label="@string/app_name"`, `android:theme="@style/Theme.MindScroll"`.
  - [`mipmap-anydpi-v26/ic_launcher.xml`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml) & `ic_launcher_round.xml`: starter `<adaptive-icon>` pointing `<background>` to `@drawable/ic_launcher_background` (starter Android green grid vector) and `<foreground>` / `<monochrome>` to `@drawable/ic_launcher_foreground` (starter Android robot glyph).
  - Starter legacy mipmap webps exist in `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher*.webp`.
- **Splash icon** ([`res/values/themes.xml`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/res/values/themes.xml)):
  - `Theme.MindScroll.Starting` (`parent="Theme.SplashScreen"`) sets `windowSplashScreenBackground = #FF10110F` and `windowSplashScreenAnimatedIcon = @drawable/ic_splash_mindy` (`res/drawable-nodpi/ic_splash_mindy.png`).
  - Phase 2 requires the Android SplashScreen icon to always remain static CHILL art (will be updated/kept static from CHILL master or `ic_splash_mindy`).
- **Main activity & launch targets** ([`MainActivity.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/MainActivity.kt)):
  - `MainActivity` currently declares the `MAIN`/`LAUNCHER` `<intent-filter>` directly in `AndroidManifest.xml`.
  - Existing direct `MainActivity` component references in code/resources:
    - Four widget providers (`DailyOverviewWidgetProvider`, `MssScoreWidgetProvider`, `ReelCounterWidgetProvider`, `ScreenTimeWidgetProvider`) build `Intent(context, MainActivity::class.java)`.
    - [`accessibility_config.xml`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/res/xml/accessibility_config.xml) sets `android:settingsActivity="com.dynobyte.mindscroll.MainActivity"`.
  - Moving `MAIN`/`LAUNCHER` off `MainActivity` onto 5 `<activity-alias>` entries (`.icon.Chill`, `.icon.Aware`, `.icon.Wobbly`, `.icon.Tired`, `.icon.Overwhelmed`) with `targetActivity=".MainActivity"` preserves all explicit `MainActivity` widget/settings launches while preventing duplicate launcher icons.
- **Dependencies** ([`gradle/libs.versions.toml`](file:///c:/Users/phani/Desktop/MindScroll/gradle/libs.versions.toml), [`app/build.gradle.kts`](file:///c:/Users/phani/Desktop/MindScroll/app/build.gradle.kts)):
  - Currently lacks `androidx.datastore:datastore-preferences` and `androidx.work:work-runtime-ktx` (user-approved in conversation before Phase 3).

---

## 2. Existing Mood Mapping (Single Source of Truth)

- **Primary definition**: [`MindyMoodMath.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyMoodMath.kt)
  - `enum class MindyMoodBand { CHILL, AWARE, WOBBLY, TIRED, OVERWHELMED }`
  - `computeContinuousMood(reelCount: Int, skipRate: Float = 0f): Float` (anchors `0->0f`, `5->25f`, `10->45f`, `20->70f`, `30+->90f`, plus `skipRate * 10f`, clamped `0f..100f`)
  - `moodBandFor(mood: Float): MindyMoodBand`:
    - `< 20f` -> `CHILL`
    - `< 40f` -> `AWARE`
    - `< 60f` -> `WOBBLY`
    - `< 85f` -> `TIRED`
    - `>= 85f` -> `OVERWHELMED`
- **Consumers**:
  - [`ReelOverlayController.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/ReelOverlayController.kt): computes `effectiveCount = (dailyCount - bus.breakBaseline).coerceAtLeast(0)`, `skipRate = sessionSkipCount / sessionCount`, `mood = computeContinuousMood(effectiveCount, skipRate)`, and `moodBandFor(state.mood)`.
  - [`HomeScreen.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt): passes `computeContinuousMood(dashboard.reelCount, skipRate)` (combined with `mss.score`) into `MindyCoreView`.
  - [`MindyVectorFallback.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyVectorFallback.kt) & Rive `PillVM`/`MindyCoreVM`: consume continuous `mood: Float`.
- **Decision (user-confirmed)**: Reuse `MindyMoodMath.moodBandFor(computeContinuousMood(effectiveCount, skipRate))` directly without altering existing pill/Rive thresholds, ensuring the dynamic launcher icon always matches Mindy's pill mood.

---

## 3. Where Reels Sessions End (Accessibility & Overlay Lifecycle)

- **Accessibility collector** ([`ScrollWatcherService.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/collectors/ScrollWatcherService.kt)):
  - `handleEvent()` monitors `TYPE_WINDOW_STATE_CHANGED`, `TYPE_VIEW_SCROLLED`, and watched/launcher `TYPE_WINDOW_CONTENT_CHANGED` (ignoring system UI & IMEs), calling `ForegroundTracker.update(packageName, timestamp)` and `ReelTracker.onForegroundChanged(packageName)`.
  - `screenReceiver` handles `Intent.ACTION_SCREEN_OFF` -> `ReelTracker.onScreenOff()`.
  - `teardown()` (`onUnbind` / `onDestroy`) detaches `overlayController` and calls `ReelTracker.detach()`.
- **Reels state machine** ([`ReelTracker.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/reels/ReelTracker.kt)):
  - `exitMode(reason, endElapsed)` closes the active reel (`closeCurrentAt`), sets `_inReelsMode.value = false`, `_reelsPackage.value = null`, and calls `scheduleSessionEnd()` (60 s idle timer logging `SESSION_END`).
  - Triggered from `onForegroundChanged()` when leaving the active Reels package, `onScreenOff()`, `onCollectionDisabled()`, `tick()` when collection turned off, or mode-ID loss in `evaluate()`.
- **Floating pill overlay** ([`ReelOverlayController.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/ReelOverlayController.kt)):
  - `reconcile()` shows/updates the overlay only when `collectionEnabled && overlayEnabled && screenOn && watchedForeground != null && (stats.inReelsMode || showAlways) && !suppressed`.
  - Calls `removeOverlay(reason)` whenever the pill is dismissed (`not-in-reels`, `not-watched-foreground`, `screen-off`, `collection-off`, `disabled`, `snooze-15m`, `hide-today`, `detach`).
  - `removeOverlay(...)` + `ReelTracker.exitMode(...)` / `MainActivity.onResume` / `ProcessLifecycleOwner` background transition provide clean session-end and foreground-exit hooks without touching detection or scoring logic.

---

## 4. Where Completed Breaks Are Recorded & Where Profile Settings Live

- **Completed breaks**:
  - [`GuidanceCardController.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/GuidanceCardController.kt) `showActivityNow()` invokes `onBreakFinished = { minutes -> MindyOverlayBus.emitBreakCompletedAt(AppPrefs.syncDailyReelDate()); onBreakCompleted(minutes); hideNow("break-completed") }`.
  - [`MindyOverlayBus.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/overlay/MindyOverlayBus.kt) `emitBreakCompletedAt(dailyCount)` stores `AppPrefs.setDailyBreakBaseline(clamped)` (also mirrored by `AppPrefs.dailyBreakBaseline`), resetting the effective daily pill count back to `0` (`CHILL`) until more reels are watched.
- **Profile settings & localization**:
  - [`ProfileScreen.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt) section `3. App Behavior Switches` (`"App behavior"` card) renders `ProfileSwitchRow` controls for:
    - `"Local capture enabled"`
    - `"Reel count pill"`
    - `"Take me home on break"`
    - `"Sound effects"`
  - [`MindScrollViewModel.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt) exposes `AppPrefs` `StateFlow`s and setter methods for Profile toggles.
  - [`AppPrefs.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt) manages `mindscroll_prefs` (`SharedPreferences`), daily reel date rollover (`syncDailyReelDate`), and `resetAll()`.
  - [`strings.xml`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/res/values/strings.xml) and [`MindyStrings.kt`](file:///c:/Users/phani/Desktop/MindScroll/app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyStrings.kt) hold localized UI copy across **English**, **English + Hinglish**, **Hindi**, and **Telugu (Tenglish)**.

---

## 5. Character Reference Assets Found

- **Raster PNGs** (identical SHA-256 across all 3 locations):
  - `public/images/{normal,exicited,overexicited,sad,depressed}.png`
  - `mindscroll-splash/assets/png_original/{normal,exicited,overexicited,sad,depressed}.png`
  - `app/src/main/res/drawable/mascot_{normal,excited,overexcited,sad,depressed}.png`
- **Vector SVG parts & expressions**:
  - `assets/svg/mindy/{parts,expressions}/` and `mindscroll-splash/assets/svg/mindy/{parts,expressions}/` (512×512 unified coordinate system; documented in `assets/MANIFEST.md`).
