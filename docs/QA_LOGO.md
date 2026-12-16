# Dynamic Launcher Icon — Build & Device QA Checklist

> Note: Per `AGENTS.md` §1.1 & §20, build, lint, unit tests, and ADB/device checks have not been executed by the agent and must be run by the user.

---

## 1. Automated Build, Lint & Unit Tests (Run Locally)

```powershell
.\gradlew.bat assembleDebug lintDebug testDebugUnitTest --console=plain
```

Verify that `DynamicIconPolicyTest` passes all 7 test cases:
- Mood-to-alias mapping (`CHILL..OVERWHELMED` -> `.icon.Chill..Overwhelmed`) & `computeMoodBand`
- `COMPONENT_ENABLED_STATE_DEFAULT` enabled-only-for-Chill resolution
- 10-minute debounce & daily highest-peak retention
- Local midnight reset bypassing debounce & DST-safe delay calculation
- Completed break reset bypassing debounce & fresh post-break peak tracking
- Profile toggle OFF immediate reset to `CHILL` & switch suppression
- In-foreground deferral flushing cleanly on `onAppBackgrounded()`

---

## 2. Single Active Launcher Activity Verification (ADB)

After installing the debug APK on a device or emulator (`.\gradlew.bat installDebug`), verify that **exactly one** `MAIN`/`LAUNCHER` component is enabled at any time (no duplicate icons, never zero icons):

```powershell
adb shell pm query-activities -a android.intent.action.MAIN -c android.intent.category.LAUNCHER com.dynobyte.mindscroll
adb shell cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.LAUNCHER com.dynobyte.mindscroll
```

Expected:
- On fresh install: only `com.dynobyte.mindscroll/.icon.Chill` is returned.
- After each mood switch: only `com.dynobyte.mindscroll/.icon.<Mood>` is returned.
- Explicit widget / accessibility settings launches targeting `com.dynobyte.mindscroll/.MainActivity` still open MindScroll cleanly.

---

## 3. Emulator / Device Functional & Screenshot Matrix

Capture launcher home-screen shots for each mood (`out/logo/launcher_<mood>.png`) by triggering/simulating a session end for each band (or checking each alias state after backgrounding MindScroll), returning to the Home screen, waiting for launcher icon refresh, and running:

```powershell
adb shell input keyevent KEYCODE_HOME
Start-Sleep -Seconds 3
adb exec-out screencap -p > out/logo/launcher_chill.png
```

Repeat for `aware`, `wobbly`, `tired`, and `overwhelmed` (`out/logo/launcher_<mood>.png`).

---

## 4. Real-Device Manual QA Checklist

### A. Pinned Home-Screen Icon Survival
- [ ] Pin MindScroll's icon onto the home screen (not only in the app drawer).
- [ ] Trigger a Reels session reaching `AWARE` (5–9 reels) and exit Instagram/YouTube.
- [ ] Confirm the pinned home-screen icon updates to `AWARE` rather than disappearing from the home screen or showing a greyed-out/broken shortcut.
- [ ] Repeat through `WOBBLY` -> `TIRED` -> `OVERWHELMED` -> completed break (`CHILL`), confirming the pinned slot survives every transition and still launches `MainActivity`.
- [ ] Verify the app drawer never displays two MindScroll icons simultaneously.

### B. Background Switch & Foreground Deferral
- [ ] While MindScroll is in the **background** (viewing Instagram Reels, then returning Home or switching to another app), confirm the launcher icon updates after the Reels session ends without interrupting or popping MindScroll forward.
- [ ] Open MindScroll while an alias update is pending (or toggle ON after a break/midnight state), confirm MindScroll does **not** flicker or self-close while on screen, and updates once you press Home (`onAppBackgrounded`).
- [ ] Inside Profile -> App behavior, toggle **Dynamic app icon** OFF while the icon is `TIRED` or `OVERWHELMED`: confirm it resets immediately to `CHILL`, highlights `CHILL` in the preview row, and stops changing after subsequent Reels sessions.

### C. Android 13+ Material You Themed Icons
- [ ] Enable **Themed icons** in Android Wallpaper & style settings (Android 13 / API 33+).
- [ ] Switch across dark wallpaper and light wallpaper accents and verify all 5 monochrome glyphs (`chill`, `aware`, `wobbly`, `tired`, `overwhelmed`) render tinted cleanly without inverted blocks, clipped edges, or illegible eyes/mouths at 48dp.
- [ ] Confirm Android 12+ SplashScreen always shows the static `CHILL` Mindy art regardless of the current launcher icon mood.

### D. Launcher Refresh Delay & Flicker Across Launchers
> Note: Android launchers cache component icons asynchronously and never guarantee real-time switching. Document exact observed timings below.

- [ ] **Current test device launcher** (`<device / launcher name>`):
  - Observed refresh latency after switch: `___ s`
  - Launcher shortcut flicker or brief icon vanish observed? `Yes / No`
  - Required Home swipe / launcher reload? `Yes / No`
- [ ] **Pixel Launcher** (Google Pixel / AOSP emulator):
  - Observed refresh latency: `___ s`
  - Pinned icon survived alias transition without duplicate/disappearing shortcut? `Yes / No`
  - Android 13+ themed monochrome icon verified? `Yes / No`
- [ ] **Samsung One UI Home** (if available):
  - Observed refresh latency: `___ s` (One UI icon cache may take several seconds or require folder close/reopen)
  - Pinned icon & Edge/Recents label/icon verified? `Yes / No`
- [ ] **Xiaomi MIUI / HyperOS Launcher** (if available):
  - Observed refresh latency: `___ s` (HyperOS may cache adaptive icons aggressively across restarts)
  - Pinned icon survived transition without disappearing from workspace? `Yes / No`

### E. Localization & Profile UI
- [ ] Switch language in Profile -> Mindy style across **English**, **English + Hinglish**, **Hindi**, and **Telugu**, verifying the `"Dynamic app icon"` title, privacy helper note, and 5-icon preview labels update cleanly with no text truncation or overlap.
- [ ] Confirm **WorkManager** midnight reset (`mindscroll_dynamic_icon_midnight_reset`) returns the icon to `CHILL` after crossing `00:00` local time (or verified via `adb shell cmd jobscheduler` / WorkManager inspector).
