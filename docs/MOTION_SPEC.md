# Mindy Motion Redesign — Motion Specification (`docs/MOTION_SPEC.md`)

## 1. Motion Tokens (`MindScrollMotion.kt`)
- **Micro:** `120 ms` (`MICRO_MS` / `TAP_FEEDBACK_MS`) — hover, focus, chip toggles, tap scale
- **Chunky Button Press:** `80 ms` (`CHUNKY_PRESS_MS`), downward press `3.5.dp` (`mindScrollChunkyPress`) into tactile 3D bottom lip
- **Standard:** `250 ms` (`STANDARD_MS`), easing `CubicBezierEasing(0.2, 0, 0, 1)` (`MindScrollEasings.Standard`)
- **Emphasis:** `400 ms` (`EMPHASIS_MS`), Pop spring `dampingRatio = 0.6f, stiffness = 300f` (`MindScrollSprings.Pop`)
- **Celebration:** `1600–2500 ms` (`CELEBRATION_MIN_MS..CELEBRATION_MAX_MS`, full template `2500 ms`, skippable after `600 ms`)
- **Specialized Timings:** Odometer `140 ms`, Score Ring `800 ms`, Trend Draw `900 ms`, Bar Stagger `50 ms`, Topic Stagger `40 ms`
- **Reduced Motion:** `ANIMATOR_DURATION_SCALE == 0f` switches Rive `reducedMotion` boolean `true` (static pose + fade, zero idle loops) and collapses Compose spring/tween durations to `0 ms` or short crossfades.

## 2. Continuous Mood Mapping Curve
Driven continuously into `PillVM.mood` and `MindyCoreVM.mood` (`0f..100f`):
- **Anchors:** `0 reels -> 0`, `5 reels -> 25`, `10 reels -> 45`, `20 reels -> 70`, `30+ reels -> 90` (piecewise linear interpolation between anchors, plus continuous skip-rate nudge `min(10f, skipRate * 14f)` clamped to `0f..100f`).
- **Blend States (`BlendState1DViewModel`):**
  - `0`: `chill` (soft open eyes, relaxed brows, warm smile)
  - `25`: `aware` (open eyes, small `"o"` mouth, alert spark)
  - `45`: `wobbly` (smirk, asymmetric raised brow, temple sweat drop, amber-coral shift)
  - `70`: `tired` (heavy half-lids, sorrowful tilted brows, frown)
  - `90`: `overwhelmed` (squeezed chevron eyes, tear ribbons, open crying mouth, sympathetic droop — never shames user)
  - `100`: `dizzy` (spiral pupils)

## 3. Rive Files, Budgets & Contracts

*(Note: Zero text is baked inside any `.riv` file; all localized labels render in Android Compose. Verified compiled `.riv` byte sizes from Rive CLI 1.14.1; local binary publishing via `--publish=local` is intentionally deferred per Hard Rule 6 — see `docs/DECISIONS.md` D02.)*

| Project (`rive/<name>`) | Budget | Verified Built Bytes | Artboards | ViewModel Name |
|---|---:|---:|---|---|
| `mindy_pill` | `<= 60 KB` | `39,687 B` (`38.8 KB`) | `Pill` (`160x160`) | `PillVM` |
| `mindy_core` | `<= 150 KB` | `53,901 B` (`52.6 KB`) | `Mindy` (`512x512`), `MindyAvatar` (`512x512`) | `MindyCoreVM` |
| `mindy_break` | `<= 150 KB` | `39,326 B` (`38.4 KB`) | `BreakMindy` (`512x320`) | `BreakMindyVM` |
| `mindy_reward` | `<= 150 KB` | `38,270 B` (`37.4 KB`) | `Reward` (`512x512`) | `RewardVM` |
| `mindy_ui` | `<= 150 KB` | `46,651 B` (`45.6 KB`) | `LockUnlock`, `MoonStars`, `CheckPop`, `SparkBurst`, `RefreshMindy`, `SleepingMini` (`128x128`) | `UiIconsVM` |

### 3.1 `mindy_pill` (`Pill`) — `PillVM`
- **Inputs:**
  - `count` (`Number`, `0`): Current reel count (paired with Compose `140ms` odometer counter).
  - `mood` (`Number`, `0..100`): Drives 5-pose `BlendState1DViewModel` & progress ring tint (`#E8B26A` amber -> `#F28F9B` coral).
  - `progress` (`Number`, `0..1`): Data-bound directly to `TrimPath.end` toward the next 10 reels (`(count % 10) / 10f`, `1f` at multiples of 10).
  - `tick` (`Trigger`): Per-reel `140ms` vertical mini-bob (skipped when `reducedMotion`).
  - `milestone` (`Trigger`): Every-5-reels happy wiggle + `spark_1`/`spark_2` flash.
  - `burst` (`Trigger`): Hooked to `FastScrollNudgeDetector` fast-skip trigger — dizzy spiral eyes + horizontal pill tremor (`1.1s`).
  - `dim` (`Boolean`): Idle fade to `0.70` alpha after `~3s` inactivity; suspends blink loop.
  - `reducedMotion` (`Boolean`): Disables idle 4s blink loop & decorative bursts/bobs.
- **Headless Perf (`rive --bench=60`):** `advance mean 0.149ms p50 0.093ms p95 0.325ms max 1.448ms`, `render mean 2.808ms p50 2.087ms`, `+0` wasm page growth.

### 3.2 `mindy_core` (`Mindy` & `MindyAvatar`) — `MindyCoreVM`
- **Inputs:**
  - `mood` (`Number`, `0..100`): Continuous `BlendState1DViewModel`.
  - `persona` (`Number`): `0` Supportive, `1` Sarcastic (raised brow + smirk), `2` Minimal (dot eyes).
  - `waiting` (`Boolean`): Incomplete-setup curious pose (tilted head `-0.11 rad` + amber `?` spark).
  - `tap` (`Trigger`): Squash-and-stretch wave bounce; also triggered by native `<StateMachineListenerSingle>` (`MindyTapListener`, pointer `click` on `MindyHitBox`), emitting `mindyTapped` event.
  - `giggle` (`Trigger`): Happy cheering wiggle (`~650ms`) on Home Hero Mindy tap.
  - `reducedMotion` (`Boolean`): Suspends 4s blink & avatar breathing aura loop.
  - `pose` (`Number`, extension default `0`): `0=auto (mood)`, `1=proud`, `2=determined`, `3=relaxed`, `4=dizzy`, `5=sleepy` (tailored for Goals slider & 100% cap).
  - `nightcap` (`Boolean`, extension default `false`): Stretch P6 clear-evenings wardrobe cap.

### 3.3 `mindy_break` (`BreakMindy`) — `BreakMindyVM`
- **Inputs:**
  - `prop` (`Number`, `0..6`): `0` walk (`prop_shoe`), `1` water (`prop_water_glass`), `2` read (`prop_book`), `3` music (`prop_headphones`), `4` journal (`prop_pencil`), `5` message (`prop_chat_bubble`), `6` custom (`prop_sparkle_custom`).
  - `enter` (`Trigger`): Springs Mindy up from bottom sheet edge with overshoot + swinging prop, settling into subtle breathing + 4s blink.
  - `accept` (`Trigger`): Happy nod & cheers.
  - `decline` (`Trigger`): Shrug shoulders & tilt head (`DeclineShrug`).
  - `reducedMotion` (`Boolean`): Static fade in without bounce/swing.

### 3.4 `mindy_reward` (`Reward`) — `RewardVM`
- **Inputs:**
  - `kind` (`Number`, `0..5`): `0` break (`sun`), `1` evening (`moon_stars` + sleepy Mindy), `2` goal (`check_badge`), `3` streak (`spark_lg`), `4` baseline (`prop_sparkle_custom`), `5` setup (`lock_open`).
  - `tier` (`Number`): Streak milestone (`3`, `7`, `14`, `30`) modulating inner glow scale.
  - `play` (`Trigger`): Replays `0-200ms` glow expansion -> `200-600ms` overshoot mascot & 9-piece multi-shape confetti burst -> settled idle.
  - `reducedMotion` (`Boolean`): `200ms` soft fade to celebration pose.
- **Outputs & Deviation Note:** Emits legacy `<Event name="settled">` (`RiveAnimationView` / CLI logs) AND ViewModel outputs `settled` (`Trigger`) + `settledDone` (`Boolean`) at intro settlement (~`600ms`) so Compose `app.rive.Rive(...)` (`ViewModelInstance.getTriggerFlow("settled")`) receives settlement identically without requiring `RiveAnimationView`.

### 3.5 `mindy_ui` (`UiIconsVM`)
- `LockUnlock`: `unlocked` (`Boolean`) + `reducedMotion`
- `MoonStars`: `breached` (`Boolean`) + `reducedMotion`
- `CheckPop`: `checked` (`Boolean`) + `pop` (`Trigger`) + `reducedMotion`
- `SparkBurst`: `burst` (`Trigger`) + `reducedMotion`
- `RefreshMindy`: `pullProgress` (`Number`, `0..1` via `BlendState1DViewModel`) + `refreshing` (`Boolean`) + `reducedMotion`
- `SleepingMini`: `reducedMotion` (`Boolean`) — breathing + floating `Zzz` glyphs
