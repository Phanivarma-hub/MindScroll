# MindScroll — Consumer UI Redesign Plan

**Author role:** senior UI/UX design engineer (Duolingo-style consumer product)
**Scope of this document:** design analysis and plan only. No app code was changed.
**Status of every statement is marked:** `VERIFIED` (read in this repo), `INFERRED`
(reasoned from what I read), `NOT VERIFIED` (needs a build, a device, or a Rive
asset that does not exist yet).

---

## 0. Executive summary

The product already has a real identity: dark warm-charcoal, amber/coral/lime
accents, a mascot, a score ring, and a design-system file. The problem is not the
style. The problem is **density, repetition, and an emotional layer that does not
move**.

Three findings drive the whole redesign:

1. **The mascot is wallpaper, not a character.** `MindyMascot` is a static PNG with
   a gentle float. It appears at **26 call sites**, in 10 declared expressions that
   collapse to **5 actual images**. 4 expressions are the same picture. That is the
   single biggest gap versus Duolingo, where the mascot reacts, blinks, looks at
   you, and celebrates.
2. **The same five facts are shown on every screen.** Late-night usage, the 7-day
   chart, the score, topics, and the baseline each appear on Home *and* Trends.
   `Goals` also shows a progress bar. Users learn nothing new by switching tabs.
3. **Consumer screens carry developer and power-user surface.** JSON/CSV export
   buttons, a `retained (24h)` counter, a monospace date label, and a
   `Setup/Active/Paused` pill that navigates into diagnostics.

The fix is not more UI. It is **fewer cards, one job per screen, and one mascot that
acts**. That is also the cheaper option to build.

---

## 1. Platform decision — Rive + Compose, or Rive + Flutter?

This is the first decision, because it changes everything else.

### What the app is today (`VERIFIED`)

- Native Android, Kotlin + Jetpack Compose. `minSdk 26`, `compileSdk 34`,
  Kotlin 2.0.21, Compose BOM `2024.06.00` (`app/build.gradle.kts`,
  `gradle/libs.versions.toml`).
- ~11,800 lines of Kotlin UI in `ui/`, including 7 hidden diagnostics screens.
- The valuable, hard part is **not** UI. It is Android-platform-bound:
  - `ScrollWatcherService` — an Accessibility Service
  - `UsageCollector` — `UsageStatsManager`
  - `ScreenOcrService` — `MediaProjection` + ML Kit
  - `ReelOverlayController` — a **plain View drawn over other apps**
    (`TYPE_ACCESSIBILITY_OVERLAY`)
  - Room database, FileProvider exports, foreground services
- No `.riv` files exist. No custom fonts exist (`res/font/` is absent; typography
  falls back to `SansSerif`).

### Option A — Stay native, add Rive for Android (`RECOMMENDED`)

`app.rive:rive-android` has two APIs (`VERIFIED` from rive.app docs and the
rive-android repo):

- **New Compose API (beta):** entry point is the `Rive(file: RiveFile, …)`
  composable, with `rememberArtboard`, `rememberStateMachine`, and
  `rememberViewModelInstance`. Rive describes it as *"feature complete, production
  ready, and recommended for any new projects using Compose."* Supported minSdk is
  **21**. The published artifact was at **11.17.2** on Maven Central when checked;
  pin the newest stable release instead of a remembered number.
- **Legacy View API:** `RiveAnimationView` (package `app.rive.runtime.kotlin`).
  This matters because **the system overlay is a plain View**, not Compose. The
  overlay can host a small Rive artboard through `RiveAnimationView` (or a
  `ComposeView`) without converting the overlay to Compose.

Cost: one dependency, one `.riv` file, small wrappers around existing components.
Nothing in the collectors, schema, exports, or permissions moves.

### Option B — Rewrite the UI in Flutter (`NOT RECOMMENDED NOW`)

Flutter's Rive package is `rive` (`VERIFIED`, stable `^0.14.11`, `0.15.0-dev`
prerelease), with `RiveWidget`, `RiveWidgetController`, `RiveWidgetBuilder`,
`StateMachineSelector`.

The honest problem: **Flutter cannot replace the parts of this app that carry the
value.**

| Capability | Can Flutter own it? | Consequence |
|---|---|---|
| Home, Trends, Goals, Profile, Session Detail, Onboarding, Privacy | Yes | Rewite of ~7 screens |
| Accessibility Service (scroll + text capture) | No — Android Service | Stays Kotlin |
| UsageStats, MediaProjection + ML Kit, Room, exports | No — platform APIs | Stays Kotlin |
| Overlay drawn over Instagram/YouTube | **No** — must be an Android window owned by a native service | Stays Kotlin, or a second renderer |
| Future iOS parity | No — iOS has no equivalent of an Accessibility Service | Unreachable goal |

So Flutter here means a **hybrid app**: Kotlin core + Flutter UI + MethodChannel
and EventChannel for every metric, plus two build systems, two Rive runtimes if the
overlay also animates Mindy, and a data-marshalling layer with no user-visible
benefit. That is a large amount of work that does not make the mascot better. Rive
is the thing that makes the mascot better, and Rive works on native Android today.

**Recommendation:** Option A. Use Flutter only if shipping a *separate* iOS or web
product is a real business requirement. Do not port this app to Flutter for
animation quality — Rive delivers that on both platforms.

> **Decision needed from you:** Option A (native + Rive) or Option B (Flutter
> hybrid rewrite). Everything below assumes **Option A**. The motion design is
> runtime-agnostic, so it also survives an Option B decision.

---

## 2. Clutter audit — what to remove, merge, or move

Legend: **DELETE** = remove from the screen · **MERGE** = combine two cards into
one · **MOVE** = belongs on another screen · **KEEP** = earns its place.

### 2.1 Home (`HomeScreen.kt`, 1,306 lines, 8 stacked cards — `VERIFIED`)

Current order: header → hero score card → asymmetric telemetry row → 7-day chart →
observation card → apps card → topics card → disclaimer footnote.

| Element | Verdict | Why |
|---|---|---|
| Mono date label `EEE · MMM d` | **DELETE** | Debug typography on a consumer home. The greeting already sets time context. |
| Greeting `Hey <name>` | **KEEP** | Cheapest personalization in the app. |
| `Setup / Active / Paused` pill that opens diagnostics | **MERGE** | Keep a 8 dp status dot, no border, no text, no navigation. If setup is incomplete, show one inline banner instead of a pill that leads to a dev screen. |
| Hero: MSS ring + Mindy + today-vs-goal + yesterday delta | **KEEP, simplify** | This is the one screen that deserves a hero. But it currently holds 4 data points. Keep score, goal bar, and Mindy. Move the delta to Trends. |
| Telemetry row: late-night card **+** weekly/baseline card, split 5:7 | **DELETE the right half** | Baseline and 7-day belong to Trends. Two asymmetric cards with different accent colors directly under the hero is the strongest visual noise on the screen. |
| 7-day arch chart card | **MOVE to Trends** | Home already shows today. Trends is where time series lives. Duplicating it costs ~132 dp of scroll for nothing new. |
| Observation card: Mindy + headline + body + **2 CTAs** | **MERGE into the hero** | Two buttons on an insight card splits the action. Fold the text into the hero as one speech line, with zero or one CTA. |
| App breakdown card | **KEEP** | This is the "so what" of the day. Keep top 3, with app icons. |
| Topic distribution card | **MOVE to Trends** | A classifier output is analysis, not today's headline. On Home it is a wall of chips below the fold. |
| Non-clinical disclaimer footnote | **MOVE to Privacy Center** | Legal/honesty text is not a Home element. Keep a single `ⓘ` next to the score, tappable, opening the same disclaimer. |

**Home after redesign — 3 zones, one screen of scroll:**
1. **Header** — greeting, date-less, status dot.
2. **Mindy hero** — score ring with a live Mindy inside it, one speech line, goal bar with `today / target`.
3. **Today card** — top 3 apps, tap to open Trends.

That is it. Everything else earns its place on another screen.

### 2.2 Trends (`TrendsScreen.kt`, 1,825 lines — `VERIFIED`)

Current: header + 3-window pill → hero curve → (Daily) app proportion → late-night +
baseline pair → MSS meter → topic pills → "recent sessions" + list → **export card**.
Weekly/Monthly repeat the late-night pair and the MSS meter.

| Element | Verdict | Why |
|---|---|---|
| Editorial header + `DAILY/WEEKLY/MONTHLY` pill | **MERGE** | Keep only the 3-window segmented pill. The large display header above it is a second title bar for the same screen. |
| Hero trend curve | **KEEP** | The best element in the app. Make it taller and interactive (scrub to read a value). |
| `AppProportionBreakdownCard` — segmented ribbon **and** ranked list | **DELETE the ribbon** | Two drawings of one dataset. Keep the ranked list with proportion bars; the ribbon communicates nothing extra and breaks under 4+ apps. |
| `LateNightAndBaselinePair` (two cards, 5:7) | **MERGE** into one "Your rhythm" card | Late-night hours and personal baseline are the same story: *when* you scroll. One card, two rows. |
| `MindlessScoreMeterCard` (SLR + disabled E/N) | **KEEP once** | Show it once below the curve; do not render it again in Weekly/Monthly. Disabled components must state *why* they are disabled in one line, not sit there greyed out. |
| Topic pill cluster | **KEEP** | Correct home for topics. |
| `x retained (24h)` mono counter next to "Recent sessions" | **DELETE** | Implementation detail of the retention window. Say it once, in the empty state, in normal English. |
| Session timeline list | **KEEP** | Strong, tappable, connects to Session Detail. |
| Export card (JSON / CSV / Logs) at the bottom of a consumer screen | **MOVE to Profile → Data** | Export is not an insight. It lives in exactly one place. Currently it also exists on Profile and in Privacy Center (`INFERRED` from the screens' contents). |

**Trends after redesign:** window pill → big scrubbable curve with Mindy commentary
→ "Your rhythm" (late-night + baseline) → app ranking → score breakdown → topics
→ recent sessions.

### 2.3 Goals (`GoalsScreen.kt`, 911 lines — `VERIFIED`)

| Element | Verdict | Why |
|---|---|---|
| Header + `x / y days met` lime badge | **KEEP badge, DELETE subtitle** | The badge is a real, cheap progress signal. "Flexible targets. Zero guilt streaks." is a slogan that repeats the product promise the user already accepted. |
| Daily target slider card (slider + Mindy + progress bar + reaction text) | **KEEP, cut one layer** | Slider + Mindy + the resulting number. Delete the extra progress bar: Home already owns "today vs goal". |
| Bedtime card with expand/collapse accordion | **MERGE** into the target card | Two sibling `item`s answering "when do I stop?" — one "Limits" card, two rows, both directly editable. |
| Tracked apps: one full card per package, each with title, subtitle, switch, and remove icon | **MERGE into a compact list** | 5–7 full-width cards is the tallest block in the app. Use one outlined container with 56 dp rows: icon, name, switch. Custom packages keep the remove affordance on the row. |
| `x active` monospace counter | **DELETE** | Duplicates the switches the user can count. |
| Offline swap ideas: chips + text field + save + list | **MERGE** into a "Breaks" card | Keep the chips and the add field. Collapse when not editing. |
| Personality + humor + frequency + language as 4 separate blocks | **MERGE** into one "Mindy" card | These are all "how Mindy talks". One card, 4 rows, each opening a small picker sheet. |

**Goals after redesign:** header with badge → Limits (time target, bedtime) →
Mindy (tone, humour, language) → Breaks (swap chips) → Tracked apps → Milestones.

### 2.4 Profile (`ProfileScreen.kt`, 907 lines — `VERIFIED`)

| Element | Verdict | Why |
|---|---|---|
| Identity card with **hardcoded `MindyExpression.HAPPY`** + Edit + inline field + "Saved locally" | **KEEP structure, fix the face** | Mindy is happy on Profile even when the user is 3 hours over target. One expression everywhere is a trust bug, not a style bug. |
| "Mindy & personalization": three rows that all navigate to Goals | **DELETE, keep one row** | The Goals tab already owns these. Three dead-end rows is duplication with extra taps. Replace with one `Personalization →` row that opens Goals. |
| App behaviour switches (capture, overlay) | **KEEP** | Real settings with real consequences. |
| Privacy Center row | **KEEP** | Honest, on-brand. |
| Data controls: reset baseline, delete usage, log out and wipe | **KEEP, group into "Data"** | Three destructive actions need one container and destructive styling, not three separate cards. |
| Export JSON/CSV buttons (third place they appear) | **MERGE into Data** | One home for export and erase. |
| Dev diagnostics toggle opening a 7-tool grid | **KEEP, one row** | Diagnostics must stay reachable. But a grid of 7 chips on a consumer screen is clutter: one `Diagnostics` row, then the existing dev chip bar. |

### 2.5 Session Detail (`SessionDetailScreen.kt` — `VERIFIED`)

- Back chip `← Trends` **inside a row** plus the title "Session detail" → **MERGE**
  into one real back arrow in a top bar.
- Header card with duration / reels / scrolls → **KEEP**, but arrange as one metric
  row instead of stacked boxes (`DetailMetricBox` is already the right idea).
- Reel list → **KEEP**. Add cumulative dwell so the list has a shape, not just rows.

### 2.6 Onboarding (`OnboardingScreen.kt`, 1,221 lines, 11 steps — `VERIFIED`)

Eleven screens before the app does anything. Six are optional. That is where
curiosity dies.

| Step | Verdict | Why |
|---|---|---|
| 0 Welcome + privacy | **KEEP** | First promise. |
| 1 Nickname | **MERGE with step 0** | A name field on the welcome screen costs zero extra taps. |
| 2 Daily scroll habit | **KEEP** | Fast, one tap, personalizes everything later. |
| 3 Apps to watch | **KEEP** | Required for the product to work. |
| 4 Interests | **MERGE into step 5** | Interests and scroll times are one "when and what" screen. |
| 5 Scroll times + bedtime | **MERGE with 4** | Both are scheduling. |
| 6 Offline swap ideas | **MERGE into step 7 (Mindy tone)** | Both are "how Mindy helps me". |
| 7 Personality/tone | **MERGE with 6** | |
| 8 Language | **MOVE to the end** | Not needed to compute anything. |
| 9 Permissions | **KEEP** | Cannot be skipped, must stay honest. |
| 10 Summary | **KEEP** | The payoff screen, and the first place a Rive Mindy should shine. |

Target: **7 steps**, each with one idea, one Mindy reaction, one primary button.
Also: `MindyMessageCard` is used **8 times** in onboarding (`VERIFIED` at
`OnboardingScreen.kt:672,706,739,834,866,920,951,1003`). That is the correct
instinct and the correct place for Rive: one expression change per selection instead
of eight static PNG swaps.

### 2.7 Global shell (`MindScrollRoot.kt`, 378 lines — `VERIFIED`)

- Floating pill dock, 4 destinations, icon + label, selected = amber fill, 48 dp
  min height: **KEEP**. It is better than stock Material.
- Selected tab gets `weight(1.15f)` vs `0.95f` → the dock **changes width while
  animating**. This causes label ghosting on narrow screens (`INFERRED`). Use a
  fixed weight and animate only the background pill.
- Dev chip bar: **KEEP**, appears only on `dev/*` routes. Correct.
- Animate the tab change itself: the selected pill should **slide** to the new tab
  (250 ms) instead of crossfading two backgrounds. This is the single cheapest
  "Duolingo feeling" win in the app.

### 2.8 Design-system debt found during the audit (`VERIFIED`)

| Item | Problem | Action |
|---|---|---|
| `MindyExpression` has 10 values → 5 PNGs | `SAD`, `UNIMPRESSED`, `DRAINED` share one image; `VERY_SAD`, `SHOCKED` share another | Rive fixes this. Until then, do not *pretend* expressions differ. |
| Magic numbers in screens | `132.dp` and `92.dp` chart heights, ad-hoc `2.dp` spacers | Move to tokens when the card is rewritten; do not sweep-refactor. |
| `FontFamily.SansSerif` fallback | Typography is a placeholder (`Theme.kt` / `Type.kt`) | Pick one family, ship two weights. This affects the "Duolingo feel" more than any animation. |
| `MindScrollSpacing.xs = 8.dp` used as both gap and padding everywhere | Reads fine, but cards use `sm/md/lg` inconsistently | Standardize card padding to `lg` (20 dp) during the rewrite of each card. |
| Colour accents per card | Coral late-night + lime baseline + amber hero side by side | One accent per screen. Coral = problem, lime = good, amber = neutral/Mindy. |

---

## 3. Target information architecture

```
Onboarding (7 steps)
└─ Main shell: floating pill dock (Home · Trends · Goals · Profile)
   ├─ Home        "How is today going?"        3 zones, one Mindy, one score
   ├─ Trends      "What is my pattern?"          curve first, everything else under it
   ├─ Goals       "What do I want to change?"    4 setting groups
   ├─ Session     drill-down from Trends (no tab)
   └─ Profile     "Me and my data"               identity, data, privacy, diagnostics
        ├─ Privacy Center
        └─ Diagnostics (7 existing screens, unchanged)
```

Rule of one: **each screen answers exactly one question.** If a card does not answer
that question, it moves.

---

## 4. Mindy — where the mascot lives, and what it does

### 4.1 Placement map

| Surface | Size | Mindy's job | Interaction |
|---|---|---|---|
| **Home hero** | 96–120 dp, inside the score ring | Mirror the day. Reacts to score band changes, blinks, looks at the ring. | Tap = one speech line + optional breathing hint |
| **Home idle** | 0 | Absent. One Mindy per screen. | — |
| **Trends curve** | 56 dp, anchored to the peak point of the curve | Point at the worst hour during scrub | Follows the scrub handle, expression from that hour |
| **Goals limits** | 72 dp, next to the slider | Reacts live while dragging (proud → worried) | Drag = continuous reaction, release = settle |
| **Onboarding steps** | 88 dp, centre stage | Guide. Each selection triggers a reaction. | Enter/exit per step, celebration on last step |
| **Profile identity** | 54 dp | Real state, not `HAPPY` | Tap = "why this face?" sheet |
| **Empty / error / loading states** | 56 dp | Already correct in `MindScrollStateCard` | Rive idle loop |
| **Reel pill overlay** | 28–32 dp | Worsening face as the reel count climbs | Long-press reset (exists) |
| **Nudge overlay (5 s block)** | 120 dp, centre | Calm, breathing, no judgement | Countdown ring around Mindy |
| **Break activity card** | 64 dp | Encouraging, presenting the activity | Slides up with Mindy already animating |

Two rules to keep it Duolingo and not annoying:

1. **Mindy never blocks a primary action.** She sits beside or behind content, never
   in front of the CTA.
2. **Mindy speaks once per screen.** Today Home has Mindy in the hero *and* in the
   observation card *and* the profile card. One voice, one place.

### 4.2 Behaviour rules (the emotional contract)

- **Praise effort, not abstinence.** Do not celebrate "0 minutes". Celebrate "20
  minutes under target" and "bedtime met 3 days".
- **No guilt loops.** The product promise is "zero guilt streaks" (`VERIFIED` in the
  Goals header copy). No red X, no broken streak, no sad face for a normal day.
- **Escalation is slow.** `pickMascotExpressionForState` (`VERIFIED`) already
  escalates on late-night ≥ 30 min, quick-skips ≥ 20, or 1.5× target. Keep those
  thresholds; add one intermediate pity-free state instead of jumping to `VERY_SAD`.
- **Reduced motion = a still, warm pose.** Not a frozen loading frame.

---

## 5. Rive asset specification

### 5.1 Files

Keep it to **one `.riv` file** and **one artboard family**. Multiple artboards are
fine (they share the same artwork); multiple `.riv` files are not.

```
res/raw/mindy.riv
├─ artboard  Mindy_Hero       (320×320, full body, room for the ring)
├─ artboard  Mindy_Pill       (64×64,  head only, readable at 28 dp)
├─ artboard  Mindy_Celebrate  (320×320, arms up + confetti)
└─ artboard  Mindy_Calm       (320×320, breathing loop, for the nudge)
```

### 5.2 One view model, driven by data binding

Rive's own guidance is that **state-machine inputs are deprecated and data binding
is the contract** (`VERIFIED` from the Rive runtime docs). Design the file around a
view model, not around `fire()` calls.

```
ViewModel "MindyVM"
├─ mood      : Enum   { calm, happy, proud, curious, sleepy, unimpressed, drained, shocked, celebrate }
├─ energy    : Number (0..1)      // drives posture, blink rate, head bob
├─ progress  : Number (0..1)      // today / target — drives the ring Mindy holds
├─ talking   : Boolean            // true while a speech line is visible
├─ tone      : Enum   { supportive, factual, playful }
└─ intensity : Number (0..1)      // how strong the reaction is; 0 = idle only
```

Android binding, per Rive's Compose docs: create the instance with
`rememberViewModelInstance(file, ViewModelSource.Named("MindyVM").namedInstance("main"))`
and pass it to `Rive(file, viewModelInstance = vmi)`. Set properties by name
(`setNumber`, `setEnum`, `setBoolean`) and observe them back with
`getNumberFlow(...)` / `collectNumberAsState(...)`. **Verify the exact helper names
against the pinned runtime version before writing code** — the Compose API is in
beta and names have changed between 10.x and 11.x.

### 5.3 Artboard internals (what the animator must deliver)

Every artboard: idle loop **always running**, reactions additive on top.

- Eyelids: 2-frame blink, random interval 3–6 s (driven by `energy`, faster when
  low).
- Head: 3-state tilt (centre / left / right) for `curious`.
- Brows: 3 poses (neutral / raised / flat).
- Mouth: 4 shapes (neutral / smile / flat / open).
- Breath: 2.4 s chest scale 1.00 → 1.02 → 1.00.
- `Mindy_Celebrate` only: arm raise + 8-particle confetti burst, 900 ms, plays once.
- No baked text. Speech lives in Compose, never in the `.riv`.

### 5.4 Wrapper API (keep the existing signature)

`MindyMascot(expression, modifier, size, showAccentRing, ambientFloat)` already has
26 call sites (`VERIFIED`). Keep that signature. Replace the body with Rive and add
one optional parameter for the driven values. This keeps the migration to a
one-file change and leaves every screen compiling.

`MindyExpression` stays as the public vocabulary so screens do not learn Rive
internals. Map it to `MindyVM.mood` in one place.

---

## 6. Motion inventory

Base tokens already exist in `MindScrollMotion.kt` (`VERIFIED`): 120 ms tap,
280 ms surface enter, 320 ms mascot pop, 500 ms emphasized, plus
`rememberReducedMotion()`. Keep them. Add only what the mascot needs.

| # | Animation | Where | Trigger | Duration / easing | Reduced motion |
|---|---|---|---|---|---|
| 1 | Tab pill slide | Bottom dock | Tab change | 250 ms `SurfaceEnter` | Instant |
| 2 | Tab icon bounce | Bottom dock | Selected | 320 ms `MascotPop` | None |
| 3 | Screen enter (fade + 12 dp rise) | All tabs | Navigation | 220 ms | Fade only |
| 4 | Push transition (slide 1/4 width) | Session Detail, Privacy | Navigate | 280 ms | Instant |
| 5 | Score ring sweep | Home hero | First compose / score change | 700 ms, then settle | Static value |
| 6 | Ring pulse | Home hero | Within 10 % of target | 2 s loop, ±2 % scale | Off |
| 7 | Mindy mood crossfade | All Mindy instances | Mood change | 200 ms | Instant swap |
| 8 | Mindy blink | All | Idle timer | 120 ms | Off |
| 9 | Mindy breath | All | Always | 2.4 s loop | Off |
| 10 | Mindy happy hop | Home hero | New best day / under target | 600 ms, once | Off |
| 11 | Mindy celebration + confetti | Home, onboarding end | Target met / setup done | 900 ms, once per day | Static pose |
| 12 | Slider reaction | Goals | Drag | Continuous, 100 ms lag | Instant |
| 13 | Chart line draw | Trends | Screen enter | 700 ms `ChartDraw` | Instant |
| 14 | Chart scrub head | Trends | Finger drag | 0 ms (follows finger) | — |
| 15 | Bar grow | Home today card | Data change | 400 ms stagger 40 ms | Instant |
| 16 | App row enter | Home / Trends | List appear | 240 ms, 30 ms stagger | Instant |
| 17 | Chip select pop | Onboarding, Goals | Select | 140 ms scale 1 → 1.06 → 1 | Colour only |
| 18 | Card press scale | Cards, buttons | Press | 120 ms → 0.97 | None (exists) |
| 19 | Speech bubble in | Mindy cards | New line | 200 ms fade + 8 dp | Instant |
| 20 | Onboarding step slide | Onboarding | Next / back | 280 ms directional | Instant |
| 21 | Onboarding progress dots | Onboarding | Step change | 200 ms fill | Instant |
| 22 | Reel pill count pop | Overlay | Reel counted | 150 ms (exists) | None |
| 23 | Reel pill mood morph | Overlay | Every 5 reels | 300 ms | Static |
| 24 | Nudge countdown ring | Nudge overlay | Fast-skip block | 5 s linear | Numeric only |
| 25 | Break card slide-up | Break overlay | Trigger | 280 ms | Instant |
| 26 | Success check | Goals save | Save | 240 ms draw | Instant |

**Hard rules**

- Nothing animates longer than 900 ms. Nothing loops except breath, blink, and the
  ring pulse, and those three stop when the screen is not visible.
- `rememberReducedMotion()` already reads `ANIMATOR_DURATION_SCALE`. When true: no
  loops, no confetti, no travel — colour and text only. Rive must be paused
  (`playing = false`) and shown as a static frame, not hidden.
- One screen = at most two simultaneous Rive instances.

---

## 7. Screen-by-screen redesign

### 7.1 Home

```
┌───────────────────────────────────────┐
│ Good evening, Phani            ●      │  greeting 24sp, dot = 8dp status
│                                       │
│        ╭───────────────╮              │
│        │   ( Mindy )   │   today      │  ring 180dp, sweep on load
│        │      42       │  1h 20m      │  score 40sp, goal below
│        ╰───────────────╯   / 1h 30m   │  goal bar, amber → lime when met
│                                       │
│  "Twenty minutes under target.        │  one speech line, no CTA
│   Nice."                              │
│                                       │
│  Today                                │
│  ▸ Instagram      42m   28 reels      │  top 3, tap → Trends
│  ▸ YouTube        31m                 │
│  ▸ TikTok          7m                 │
│                                       │
│                            [Trends →] │  one text link, not a button pair
└───────────────────────────────────────┘
```

- **Removed:** telemetry row, 7-day chart, observation card, topics, footnote,
  date label, `Active/Paused` pill.
- **States:** no data → ring empty with Mindy `curious` and one line: "Turn on
  tracking and I'll start reading your day." Setup incomplete → one amber inline
  banner above the ring with a `Finish setup` button (not a dev-screen link).

### 7.2 Trends

```
┌───────────────────────────────────────┐
│  [ Daily ][ Weekly ][ Monthly ]       │  segmented pill, sticky on scroll
│                                       │
│       ╱╲    ╱╲                        │  curve, 160dp, scrub
│      ╱  ╲__╱  ╲___                    │  scrub → value bubble + Mindy at peak
│                                       │
│  Your rhythm                          │
│  Late night        0h 25m   ▲ 5m      │  merged card
│  Bedtime           11:00 PM  met 3/7  │
│                                       │
│  Where the time went                  │  ranked list only, no ribbon
│  Instagram  ████████████ 52%          │
│  YouTube    ███████      31%          │
│  TikTok     ██           17%          │
│                                       │
│  Score breakdown                      │  once, not repeated per window
│  Sessions  ████░                      │
│  Sleep     ██░░░                      │
│                                       │
│  Topics   [fitness] [comedy] [news]   │
│                                       │
│  Recent sessions                      │  timeline rows
│  ● 9:12 PM · Instagram · 14m · 22 reels│
└───────────────────────────────────────┘
```

- **Removed:** display header, ribbon, duplicate MSS meter in weekly/monthly, export
  card, `retained (24h)` counter.
- Scrubbing the curve is the signature interaction. When the finger passes a peak,
  Mindy reacts and the speech line names it ("3 PM was your longest stretch").

### 7.3 Goals

```
┌───────────────────────────────────────┐
│ Goals                    [ 4 / 7 met ]│
│                                       │
│ Limits                                │
│ Daily target          1h 30m          │
│  ├────●──────────┤      (Mindy 72dp,   │
│                          reacts live) │
│ Bedtime               11:00 PM  ›     │
│                                       │
│ Mindy                                 │
│ Tone        Supportive  ›             │  one row per setting
│ Humour      On                [switch]│
│ Language    English     ›             │
│                                       │
│ Breaks                                │
│ [Walk] [Stretch] [Water] [Music] [+]  │  chips
│                                       │
│ Tracked apps                          │
│ ┌ Instagram        [on] ┐             │  compact rows in one container
│ ┌ YouTube          [on] ┐             │
│ ┌ TikTok           [off]┐             │
│                                       │
│ Milestones                            │
│ 3-day bedtime streak  ███░░           │
└───────────────────────────────────────┘
```

- Bedtime expands **in place** as a bottom sheet, not as an accordion that pushes the
  page (current behaviour changes layout height mid-scroll — `INFERRED` from the
  `expanded` flag).
- Slider: keep it. A "Duolingo-style dial" is a nicer toy but a worse input for a
  bounded number with 15-minute steps, and it costs an interaction to learn.

### 7.4 Profile

```
┌───────────────────────────────────────┐
│ (Mindy, real face)  Phani        Edit │
│ Local profile · English               │
│                                       │
│ Personalization                    ›  │  single row → Goals
│                                       │
│ Behaviour                             │
│ Local capture          [switch]       │
│ Floating pill          [switch]       │
│                                       │
│ Privacy                               │
│ Privacy Center                     ›  │  permissions, DB size, disclaimer
│                                       │
│ Data                                  │
│ Export JSON                        ›  │
│ Export CSV                         ›  │
│ Reset baseline                     ›  │
│ Delete all usage data              ›  │  coral text
│                                       │
│ Diagnostics                        ›  │  → dev chip bar
│ Version 0.1.0                         │
└───────────────────────────────────────┘
```

- Mindy's face on this screen comes from the same `pickMascotExpressionForState`
  used by Home, not a constant. Tapping the face opens a small sheet: "I look like
  this because …". That sheet is the honest, delightful fix for a mascot that
  expresses state.
- Every destructive action keeps `MindScrollConfirmDialog`. No change.

### 7.5 Session Detail

Top bar (`←` + date/time) → one metric row (duration · reels · scrolls · longest
reel) → reel list with a small dwell bar per row and a "quick-skipped" chip where it
applies → Mindy observation at the bottom only if the session has a story ("You
watched 8 reels in 40 seconds").

### 7.6 Onboarding (7 steps)

| # | Step | Mindy | Animation |
|---|---|---|---|
| 1 | Welcome + name + one-line privacy promise | centre, 88 dp, `curious` | enters with a wave on first frame |
| 2 | How much do you scroll daily? | `curious` → `proud` on pick | chip pop |
| 3 | Which apps should I watch? | eyes toward the selected app icons | small hop per toggle |
| 4 | When do you scroll, and when do you stop? | `sleepy` while picking bedtime | moon/timeline slide |
| 5 | How should I talk to you? (tone + humour + breaks) | crossfades tone per pick | mood morph 200 ms |
| 6 | Permissions (Accessibility, Usage Access) | `sleepy` → `happy` on grant | check draw per permission |
| 7 | Summary | `celebrate` + confetti + speech line | 900 ms, once |

- Progress: **7 dots**, not 11 (`StitchProgressDots` already exists — pass 7).
- `Skip` stays only on genuinely optional steps (2, 4, 5).
- Language moves to Profile → Mindy; it computes nothing.

### 7.7 System overlays

- **Reel pill:** keep draggable, keep long-press reset. Add a 300 ms mood morph as
  the count climbs, and a tiny ring that fills per 5 reels. Do not add buttons — it
  floats over another app.
- **Nudge (5 s block):** keep the block (it is the product's core intervention).
  Move Mindy to the centre, put the countdown **around** her as a ring, and replace
  the bare countdown with one calm line. Add a haptic at 0.
- **Break card:** keep the 15 s window. Slide up 280 ms, Mindy already animating,
  one activity, `Not now` as plain text. No confetti here — the user is in another
  app.

---

## 8. Design-system changes (small, deliberate)

**Add**
- `MindyRive` (internal) + `MindyMascot` re-implementation (public API unchanged).
- `MindScrollSegmentedPill` (Trends/Goals windows) — the 3-window control is used
  twice and hand-rolled both times (`INFERRED`).
- `MindScrollMetricRow` (label · value · delta) — used by Home today, Trends rhythm,
  Session Detail.
- `MindScrollSettingRow` (title · trailing chevron/switch) — replaces 3 hand-rolled
  row types in Profile/Goals.

**Delete**
- Nothing until its last caller is rewritten. `ui/Components.kt` (dev kit) stays
  untouched.

**Do not add**
- A second nav system, a settings framework, a theme switcher, or gamification
  objects (streaks, XP, levels). The product explicitly avoids guilt streaks.

---

## 9. Implementation plan (incremental, each step buildable)

| Step | Objective | Done when |
|---|---|---|
| 1 | **Design tokens + type** — one font family, two weights; card padding = `lg`; one accent per screen | All consumer screens render with the new type; no `SansSerif` fallback left |
| 2 | **Rive integration shell** — add `app.rive:rive-android`, one `mindy.riv` with only idle+blink, `MindyRive` wrapper inside `MindyMascot`, no screen changes | App builds; every existing Mindy call site animates idle with the same signature |
| 3 | **Mood + data binding** — `MindyVM` wired to `pickMascotExpressionForState`; remove the 5-PNG map | Every mood has a distinct pose; Profile no longer hardcodes `HAPPY` |
| 4 | **Home rewrite** — 3 zones, remove 5 sections | Home shows hero + today only; tests for removed sections confirmed by you |
| 5 | **Trends rewrite** — sticky pill, tall scrub curve, merged rhythm card, single score card, export removed | No duplicates across windows; scrub reads values |
| 6 | **Goals + Profile restructure** — Limits / Mindy / Breaks / Apps / Milestones; Profile single Personalization row and one Data group | Same settings reachable, fewer rows |
| 7 | **Onboarding 11 → 7** — merged steps, 7 dots, Rive reactions, celebrate on finish | Completing onboarding takes 7 screens |
| 8 | **Overlays + celebration** — pill mood morph, nudge ring, break slide | Overlays animate; no new overlay permissions |
| 9 | **Pass on states** — empty/loading/error/reduced motion on every new surface | Every new card has all four states; reduced motion verified by you |

Do not skip an earlier step to start a later one: steps 2–3 land the mascot engine
that steps 4–8 consume.

---

## 10. Risks, costs, and things I am not sure about

| Risk | Impact | Mitigation |
|---|---|---|
| **Rive Compose API is beta** | API changes between versions | Pin an exact version; isolate all Rive calls in one file (`MindyRive.kt`); never call Rive from screens |
| **Compose BOM `2024.06.00` is old** | The new Rive runtime may require a newer Compose (`NOT VERIFIED`) | Check the runtime's declared dependency before adding; upgrading Compose is a separate, approved change |
| **`.riv` file does not exist** | Steps 2–3 are blocked on design work | Ship step 2 with idle-only art; do not fake moods with PNG swaps in the meantime |
| **Overlay is a plain View** | Reel pill needs the legacy `RiveAnimationView` path | Use `RiveAnimationView` (legacy API) for the overlay only; keep the pill small (64×64 artboard) |
| **Battery / performance** | Accessibility service + OCR already run; a 60 fps mascot adds load | One instance per screen, `playing = false` off-screen, no loops under reduced motion |
| **Voice inconsistency** | Mindy says 3 different things per screen today | One `pickMindyLine()` source, one line per screen |
| **Flutter decision unresolved** | Steps 2–9 differ in cost | Decide before step 2. Motion design in §6 transfers as-is |
| **Copy changes** | Removing slogans/footnotes changes product voice | Legal/transparency text moves to Privacy Center; nothing is deleted, only relocated |

**Accessibility checklist for the redesign**
- Every Rive artboard keeps a `contentDescription` from `MindyExpression.accessibleLabel()`
  or is marked decorative when the text already says it.
- All motion respects `ANIMATOR_DURATION_SCALE == 0`.
- Touch targets ≥ 48 dp (the pill dock already uses `heightIn(min = 48.dp)`).
- Removed mono/debug counters improves screen-reader noise.
- No information may be conveyed by Mindy's face alone — every mood has a text line.

**Security:** this plan changes no permissions, no collectors, no schema, no
exports, and adds no network access. Rive renders from a bundled `res/raw` asset;
if a `.riv` is ever loaded from a remote URL, that would introduce a new network
surface and must be re-reviewed. It is not part of this plan.

---

## 11. What this plan deliberately does not do

- No gamification (streaks, XP, leagues, badges). Contradicts the product promise.
- No redesign of the 7 diagnostics screens or `ui/Components.kt`.
- No new permissions, no cloud, no accounts.
- No chart re-architecture. Charts stay Canvas.
- No dark/light theme switching. The app is dark by identity.
- No i18n framework. Language preference stays a setting.

---

## 12. Verification status

Everything above is **static reasoning** from files I read in this repo and Rive's
published documentation. Nothing was built, run, or rendered.

- Not verified: Rive runtime compatibility with this project's Compose BOM.
- Not verified: whether `RiveAnimationView` behaves correctly inside an
  accessibility overlay window.
- Not verified: real Rive file performance on a mid-range device.
- Testing remains the user's responsibility.

## 13. Suggested checks for you to run (not run by me)

```bash
./gradlew :app:assembleDebug        # after step 2
./gradlew :app:lintDebug            # after each step
```

Manual, on a device:
1. Home with 0 data, with data, and with tracking off.
2. Trends scrub across a peak; switch Daily → Weekly → Monthly twice.
3. Goals: drag the target to both ends; toggle every app; add a custom package.
4. Profile: reset baseline, export JSON, open Diagnostics and back.
5. Onboarding from scratch, then replay from Profile.
6. Android Settings → Developer options → Animator duration scale = 0, then repeat 1–5.
7. Overlay: open Instagram Reels, quick-skip 21 reels, confirm nudge + Mindy.

---

## 14. Open questions (blocking step 2)

1. **Rive or Flutter?** Native + Rive (recommended) or Flutter hybrid rewrite.
2. **Who authors `mindy.riv`?** An artist is needed for 9 moods + 4 artboards. Step 2
   can ship idle-only as a placeholder, but steps 3–8 need the real file.
3. **Approve moving export out of Trends.** It removes a visible feature from a
   consumer screen. Single home becomes Profile → Data.
4. **Approve merging onboarding 11 → 7 steps.** This changes first-run length.
5. **Approve one font family** (e.g. Plus Jakarta Sans) with two weights.
