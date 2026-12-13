# MindScroll Animated Splash & Mascot Integration Guide

This guide documents how to compile the Rive project into `mindscroll_splash.riv` and integrate it into MindScroll's Android Jetpack Compose UI without modifying existing behavior until you choose to enable it.

> **Local `.riv` Build Command:** `--output-dir` is resolved relative to `<project-dir>`, so re-publishing locally uses:
> ```powershell
> rive login
> rive mindscroll-splash\rive --publish=local --output-dir=..
> Copy-Item mindscroll-splash\mindscroll_splash.riv app\src\main\res\raw\mindscroll_splash.riv
> ```
> Current published `.riv` binary on disk: `117,263 bytes` (~114.5 KB).

---

## 1. Artboards, State Machines & Data-Binding Contract

All five screen artboards share one `MindScroll` Rive file (`main: Splash`), use `#10110F` background (`FF10110F`), adapt across `360×800`, `390×844`, `412×915`, and tablet `800×1280` viewports, and bind the same ViewModel (`MindScrollVM`).

### Screen Artboards

| Artboard Name | Default State Machine | Purpose & Duration | Emits `splashFinished`? |
|---|---|---|---|
| `Splash` *(main)* | `SplashSM` | Wake-Up Blink (~2.0s), `hour`-based mood (morning sun, day default, late-night moon + yawn) | Yes (at ~2.0s or ~0.2s if `reducedMotion=true`) |
| `Loading` | `LoadingSM` | ~4.0s looping breathing Mindy + amber `TrimPath` ring; static ring when `reducedMotion=true` | No (infinite loader until dismissed) |
| `ScrollStopper` | `ScrollStopperSM` | ~4.15s rushing blurred reel cards + jittery pupils → stop hand freeze → 5s pause amber ring → smile + Wordmark | Yes (at ~4.15s or ~0.18s if `reducedMotion=true`) |
| `DizzyCounter` | `DizzyCounterSM` | ~4.4s top pill counts `1→10`, dizzy spirals + coral accents around `8–9`, flips to Lime-Check `Break time` card at `10` | Yes (at ~4.4s or ~0.18s if `reducedMotion=true`) |
| `PeekABoo` | `PeekABooSM` | ~2.5s Mindy peeks over bottom edge, hoists `Wordmark` while kicking feet, pops amber sparks on lock-in | Yes (at ~2.5s or ~0.18s if `reducedMotion=true`) |

Reusable character component artboard: `Mindy` (`512×512`, `MindySM`, ViewModel `MindyVM`).

### `MindScrollVM` ViewModel Properties

Every top-level artboard binds to `MindScrollVM` (plus emits the Rive event `splashFinished`):

| Property / Event Name | Type | Direction | Values / Meaning |
|---|---|---|---|
| `start` | Trigger | Input | Restarts/re-evaluates the state machine from the entry `Router` state |
| `hour` | Number | Input (`0–23`) | Used by `Splash`: `5–11` Morning (`SunLime` + overhead stretch), `12–20` Day default, `21–23` & `0–4` Late Night (`Moon` + droopy lids + yawn) |
| `reducedMotion` | Boolean | Input | `true` → skips multi-beat animations and loops (`Splash`/`ScrollStopper`/`DizzyCounter`/`PeekABoo` fade ≤200ms directly to settled pose; `Loading` holds calm static ring) |
| `progress` | Number | Input (`0–100`) | Standardized contract slot for future progress-driven hooks |
| `splashFinished` | Boolean | Output | Set to `true` immediately when entering `Finished*` state (recommended Compose Flow observer) |
| `splashFinished` | Rive `<Event>` | Event | Legacy Rive Event fired at `occursValue="0"` on entering every `Finished*` state |

---

## 2. Gradle Dependencies (`gradle/libs.versions.toml` & `app/build.gradle.kts`)

Current MindScroll `gradle/libs.versions.toml` uses AGP `8.11.2`, Kotlin `2.0.21`, and Compose BOM `2024.06.00`. Because `app.rive:rive-android:11.17.1` transitively pulls `androidx.core:core-ktx:1.17.0` (`>= compileSdk 36`) and Compose `1.9.5` (`>= compileSdk 35`), `:app` sets `compileSdk = 36` while keeping `targetSdk = 34` and `minSdk = 26`.

Add to `gradle/libs.versions.toml`:

```toml
[versions]
riveAndroid = "11.17.1"
startupRuntime = "1.2.0"
coreSplashscreen = "1.0.1"

[libraries]
rive-android = { group = "app.rive", name = "rive-android", version.ref = "riveAndroid" }
androidx-startup-runtime = { group = "androidx.startup", name = "startup-runtime", version.ref = "startupRuntime" }
androidx-core-splashscreen = { group = "androidx.core", name = "core-splashscreen", version.ref = "coreSplashscreen" }
```

And in `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation(libs.rive.android)
    implementation(libs.androidx.startup.runtime)
    implementation(libs.androidx.core.splashscreen)
}
```

Call `app.rive.runtime.kotlin.core.Rive.init(this)` in your `Application.onCreate()` (`MindScrollApp`): `rive-android:11.17.1` explicitly removes `RiveInitializer` from `androidx.startup.InitializationProvider` via `tools:node="remove"`, so native libraries do not load automatically at startup.

---

## 3. Jetpack Compose Integration (Rive Android `11.x` Compose API)

MindScroll already provides `rememberReducedMotion()` in `com.dynobyte.mindscroll.ui.designsystem.MindScrollMotion.kt` (reading `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`). Pass that directly into `MindScrollVM.reducedMotion`.

Per current `app.rive:rive-android` (`11.x` Compose Data Binding API), load the `.riv` asynchronously via `rememberRiveWorker()` and `rememberRiveFile(...)`, configure the `ViewModelInstance` before setting `playing = true`, and observe completion via `vmi.getBooleanFlow("splashFinished")` with a fixed-duration fallback coroutine.

```kotlin
package com.dynobyte.mindscroll.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rive.ExperimentalRiveComposeAPI
import app.rive.Result
import app.rive.Rive
import app.rive.RiveFileSource
import app.rive.ViewModelSource
import app.rive.rememberRiveFile
import app.rive.rememberRiveWorker
import app.rive.rememberViewModelInstance
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import java.util.Calendar
import kotlinx.coroutines.delay

private val SplashBg = Color(0xFF10110F)

@OptIn(ExperimentalRiveComposeAPI::class)
@Composable
fun MindScrollSplashScreen(
    artboardName: String = "Splash",
    onFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY).toFloat() }

    val riveWorker = rememberRiveWorker()
    val fileResult = rememberRiveFile(
        source = RiveFileSource.RawRes.from(R.raw.mindscroll_splash),
        riveWorker = riveWorker
    )

    var hasNavigated by remember { mutableStateOf(false) }
    val finishOnce = remember(onFinished) {
        {
            if (!hasNavigated) {
                hasNavigated = true
                onFinished()
            }
        }
    }

    // Hard safety fallback in case .riv fails to load or device stalls
    val fallbackTimeoutMs = remember(artboardName, reducedMotion) {
        if (reducedMotion) 450L else when (artboardName) {
            "PeekABoo" -> 3000L
            "ScrollStopper", "DizzyCounter" -> 4800L
            else -> 2600L // Splash (~2.0s)
        }
    }
    LaunchedEffect(artboardName, reducedMotion) {
        delay(fallbackTimeoutMs)
        finishOnce()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashBg)
    ) {
        when (val res = fileResult) {
            is Result.Loading -> {
                // System SplashScreen + #10110F background matches Frame 0 (splash_static.png)
            }
            is Result.Error -> {
                LaunchedEffect(res) { finishOnce() }
            }
            is Result.Success -> {
                val riveFile = res.value
                val vmi = rememberViewModelInstance(
                    riveFile = riveFile,
                    source = ViewModelSource.Named("MindScrollVM").defaultInstance()
                )
                var isPlaying by remember { mutableStateOf(false) }

                // Configure inputs BEFORE starting playback so Frame 0 routes cleanly
                LaunchedEffect(vmi, hour, reducedMotion) {
                    vmi.setNumber("hour", hour)
                    vmi.setBoolean("reducedMotion", reducedMotion)
                    isPlaying = true
                }

                // Primary completion signal: ViewModel boolean output set on Finished* entry
                val splashDone by vmi.getBooleanFlow("splashFinished")
                    .collectAsStateWithLifecycle(initialValue = false)

                LaunchedEffect(splashDone) {
                    if (splashDone) finishOnce()
                }

                Rive(
                    file = riveFile,
                    artboardName = artboardName,
                    viewModelInstance = vmi,
                    playing = isPlaying,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
```

### Driving `Loading` (Looping In-App Placeholder)

For in-app async loading states (e.g., stats aggregation or onboarding transitions), render `artboardName = "Loading"` with `ViewModelSource.Named("MindScrollVM").defaultInstance()` and pass `reducedMotion = rememberReducedMotion()`. Because `LoadingSM` loops infinitely on `BreatheLoop` (and stays calm on `ReducedHold` when reduced motion is enabled), omit the `splashFinished` / navigation timeout listener.

---

## 4. Seamless Static System Splash Handoff (`splash_static.png`)

Android's `SplashScreen` displays before the first Compose frame renders. `mindscroll-splash/splash_static.png` (`390×844`, `#10110F`) is rendered from **Frame 0 of `Splash`** (`MaxDiff == 0` verified against `Splash` initial frame).

To avoid any visual jump between Android's cold-start splash window and the animated `Splash` artboard:

1. **Vector/Bitmap Icon:** Extract the centered sleepy Mindy graphic (`splash_static.png` center crop or vector drawable on `#10110F` background, keeping it inside the Android 12 circular safe zone ~`160dp` inside a `288dp` adaptive canvas) as `res/drawable/ic_splash_mindy.xml` (or mipmap/png drawable).
2. **Splash Theme (`app/src/main/res/values/themes.xml`):**
   ```xml
   <style name="Theme.MindScroll.Starting" parent="Theme.SplashScreen">
       <item name="windowSplashScreenBackground">#FF10110F</item>
       <item name="windowSplashScreenAnimatedIcon">@drawable/ic_splash_mindy</item>
       <item name="postSplashScreenTheme">@style/Theme.MindScroll</item>
   </style>
   ```
   Reference `@style/Theme.MindScroll.Starting` in `AndroidManifest.xml` `<application android:theme="...">` / `MainActivity`.
3. **Hold System Splash Until Rive Frame 0 Is Ready (`MainActivity.kt`):**
   ```kotlin
   var keepSplashOnScreen = true
   installSplashScreen().setKeepOnScreenCondition { keepSplashOnScreen }
   ```
   Flip `keepSplashOnScreen = false` once `fileResult is Result.Success` (and `vmi.setNumber("hour", ...)` + `isPlaying = true` has laid out the first frame) — matching `Theme.MindScroll`'s existing `#FF10110F` `windowBackground` with zero flash or pop.
