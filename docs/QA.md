# MindScroll — Mindy Motion Manual QA Checklist

Device verification checklist for Phase 4 covering the Instagram overlay (`ScrollWatcherService`), break cards (`GuidanceCardController`), offline reward flows (`RewardScreen`), reduced motion, TalkBack, and Reels battery sanity.

## Pre-Conditions
- [ ] Install debug APK (`./gradlew assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`).
- [ ] In **Profile -> Privacy Center**, confirm **Usage Access**, **Accessibility Service**, **Display Over Apps** (or Accessibility overlay mode), and **Battery Unrestricted** all show unlocked (`4/4` segments lit).
- [ ] In **Profile**, confirm **Take me home when I start a break** starts `OFF` (default).
- [ ] If `.riv` binaries were built locally and placed in `app/src/main/res/raw/`, confirm `mindy_pill.riv`, `mindy_core.riv`, `mindy_break.riv`, `mindy_reward.riv`, and `mindy_ui.riv` load cleanly; otherwise confirm Compose vector fallbacks render smoothly.

---

## 1. Floating Reel Pill (`ReelOverlayController`)
Open **Instagram -> Reels** and scroll slowly/steadily while observing the cream pill (`#FFE9C7`, `#8A4B1E`):
- [ ] **Mood progression (continuous)**:
  - `0` reels -> Chill Mindy, clean border.
  - `5` reels -> Aware Mindy + wiggle + 4-point sparkle burst, amber ring 50% complete.
  - `10` reels -> Wobbly Mindy + ring reaches 100% + pulse -> hands off cleanly to break card.
  - `20` reels -> Tired Mindy (droopy eyelids), ring shifts deeper Amber/Coral.
  - `30+` reels -> Overwhelmed Mindy (tears / heavy brow), Coral progress ring + rim contrast preserved over bright/white reels.
- [ ] **Per-reel micro-motion**: Every single reel increment triggers a ~140ms vertical digit roll and a small Mindy bob only (never a heavyweight full-screen jump).
- [ ] **Fast-skip burst**: Rapidly flick past reels to trigger the existing fast-skip nudge detector -> confirm pill Mindy switches briefly to dizzy spiral eyes (`burst`), shakes subtly (~6px dampened), and settles cleanly.
- [ ] **Idle dim & frame pause (~3s)**: Pause scrolling on a reel for >= 3.2s -> confirm pill smoothly dims to ~70% alpha and stops active motion ticks except an occasional calm blink. Resume scrolling -> dims clear immediately.
- [ ] **Tap expansion**: Tap the pill once -> expands for 3s showing real `"N reels · Nm · M skips"` (with >= 48dp touch area), then collapses back automatically.
- [ ] **Long-press snooze**: Long-press the pill -> confirm `"Snooze 15m"` and `"Hide today"` buttons (>= 48dp touch targets) appear:
  - Test `"Snooze 15m"` -> pill hides immediately; reappears automatically after 15 minutes (or via Profile toggle reset).
  - Test `"Hide today"` -> pill remains hidden for the current calendar day until next day or preference reset.
- [ ] **Corner drag snapping**: Drag pill across screen -> release snaps cleanly to the nearest horizontal/vertical safe corner and persists across Reels reopen.
- [ ] **Break completion reset**: After finishing a break (countdown or `"I did it"`), return to Instagram Reels -> Mindy returns to chill pose (`0` baseline offset).

---

## 2. Break Suggestion Card (`GuidanceCardController`)
Reach a 10-reel break trigger over Instagram Reels:
- [ ] **Entry & Contrast**: Scrim dims Instagram to ~45% (`200ms`), cream sheet springs up (`350ms`, zero content bleed-through), `BreakMindy` (`96dp`) pops at `+120ms` peeking over the top edge with matched prop.
- [ ] **Copy & Localization**:
  - Single Groq title shown (never duplicated in reason/subtitle).
  - Real reason line reads `"N reels in M min"` with duration chip.
  - Switch **Profile -> Language** across **English**, **Hinglish**, **Hindi** and **Tone** across **Supportive**, **Sarcastic**, **Minimal** -> confirm copy & Mindy persona match.
- [ ] **Action targets & Morph**:
  - `"Do it"` primary pill >= 56dp height, chunky press translate down.
  - `"Not now"` ghost button >= 48dp height with crisp contrast on `#FFE9C7`.
  - Tap `"Do it"` -> Mindy nods (`accept`), sheet morphs cleanly into Compose countdown ring starting at the suggested duration, with `"I did it"` button.
- [ ] **Decline & Backoff**:
  - Tap `"Not now"` -> Mindy shrugs (`decline`), sheet slides down in `220ms`, next suggestion holds off for at least 10 additional reels.
- [ ] **Optional Take-Home Toggle**:
  - Enable **Profile -> Take me home when I start a break** -> trigger `"Do it"` -> confirm Accessibility `GLOBAL_ACTION_HOME` returns device to launcher cleanly. Revert toggle off after verifying.

---

## 3. Core Screens & P5/P6 Flows
- [ ] **Home**: Score ring sweeps (~800ms) with integer count-up (`Lime <=30`, `Amber 31–60`, `Coral >60`). Tap Hero Mindy -> giggle animation. With setup incomplete -> shows waiting `?` face (not sad). Pull down from top -> `RefreshMindy` header spins/bobs and refreshes stats. Incomplete setup card shows 4 lock/unlock nodes (`1/4`..`4/4`).
- [ ] **Trends**: Switching `Daily / Weekly / Monthly` slides range pill and smoothly morphs curve. Curve draws left-to-right (~900ms) with `SparkBurst` at peak. Scrubbing curve updates mini Mindy tooltip (eyes widen near peak).
- [ ] **Goals**: Dragging slider ticks haptically on 15m snaps, rolls target digits smoothly, shifts Mindy (`tight -> determined`, `balanced -> proud`, `loose -> relaxed`). Tap Spark streak chip -> opens 7-day `StreakWeekSheet`. Tap swap chips -> plays prop preview. Toggle app switch -> squashes and settles.
- [ ] **Rewards (`RewardScreen`)**: Completing a break / keeping evening quiet / meeting daily target queues a Spark reward and plays the ~2.5s `RewardScreen` on next app open (skippable after 600ms via tap). Confirm zero push notifications were posted for rewards.
- [ ] **Profile & Tone Preview**: Tapping tone segments updates `MindyCoreView` persona overlay and runs the ~25ms/char typewriter sample. `"Log out"` uses an outlined button (not high-emphasis fill).
- [ ] **Weekly Recap & Nightcap (P5/P6)**: Open app after Sunday 8 PM (when 7+ days recorded) -> verify 3-card swipeable `WeeklyRecapSheet` appears once per week. Verify purple nightcap unlocks when `clearEveningsCount >= 7`.

---

## 4. Accessibility, Reduced Motion & Battery Sanity
- [ ] **Reduced Motion ON** (Android Developer Options -> Animator duration scale = `Off` / `0x`, OR Tone = `Minimal`):
  - Confirm `MindScroll` uses static poses + crisp fades across Pill, Break Card, Reward screen, Score ring, and Typewriter (zero confetti particles or bounce loops).
- [ ] **TalkBack ON**:
  - Navigate bottom dock tabs (`Home`, `Trends`, `Goals`, `Profile`), tap Hero Mindy, and long-press overlay pill -> confirm meaningful spoken descriptions and that overlay pill `contentDescription` updates only every 5 reels (no repetitive speech spam on every single scroll).
- [ ] **Battery & Jank Sanity (10 min continuous Reels)**:
  - Watch Reels continuously for 10 minutes with overlay visible. Confirm idle pill pauses active rendering after ~3s of no count change, zero UI stutter over Instagram, and `ScrollWatcherService` stays responsive on pause/home transitions.
