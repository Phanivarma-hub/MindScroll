# MindScroll — Development Phases

Reference plan for the native Android build (Kotlin / Jetpack Compose).
Status is a snapshot. The detailed change record lives in `docs/accomplishments.md`.

Status: **DONE** = implemented, **DESIGN** = specified only, **TODO** = not started, **BLOCKED** = waits on a later phase.

---

## Phase 1 — Inspect & Prepare the Existing Project

### 1.1 Deep collector & export audit — DONE
Inspect `MindScrollViewModel.kt`, `Exporter.kt`, `UsageCollector.kt`, `WatchedApps.kt`, and `Permissions.kt`. Document the exact signals, export schemas, and permission checks.

### 1.2 UI-facing repository facade — DONE
Add read-only consumer query models and StateFlow mappers (`TodaySummary`, `AppUsageSummary`, `SessionOverview`) over `Repository.kt` and `AppPrefs.kt`. Do not change collector write paths or `Exporter`.

### 1.3 Multi-day retention design — DESIGN
Specify, before Phase 5 and Phase 10, how daily aggregates (`DailySummary`) survive past the 24-hour raw-event purge through a non-destructive Room migration.

---

## Phase 2 — Design System & Reusable UI (`ui/theme/`, `ui/designsystem/`)

### 2.1 Tokens & Theme — DONE
MindScroll charcoal, amber, coral, and lime tokens in `Color.kt` and `Theme.kt`. `Type.kt` uses Plus Jakarta Sans / Inter once `.ttf` files are placed in `res/font/`, with a clean sans-serif fallback until then. Spacing and corner-radius tokens are defined.

### 2.2 Shared Components — DONE
Reusable MindScroll buttons, surface and elevated cards, filter chips, confirmation dialogs, animated progress bars, a Canvas score ring, and standard loading, empty, and error state cards. Kept separate from the existing debug components.

### 2.3 Mindy Mascot Widget — DONE
`MindyExpression` (`HAPPY`, `CURIOUS`, `SLEEPY`, `UNIMPRESSED`, `PROUD`, `EXCITED`, `SAD`, `VERY_SAD`, `DRAINED`, `SHOCKED`) and the `MindyMascot` composable. Canvas placeholders that can be swapped for final artwork later. Built together with 2.2.

### 2.4 Motion & Accessibility — DONE
Reusable transitions (`AnimatedContent`, count-up `animateFloatAsState`, press feedback) that respect `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`, 48dp minimum touch targets, and `contentDescription` labels. Built together with 2.2.

---

## Phase 3 — Navigation Shell & Onboarding

### 3.1 Main Navigation & Dev Entry — DONE
`MindScrollRoot.kt` hosts the 4-tab `NavigationBar` (Home, Trends, Goals, Profile), placeholder destination screens, and a `dev/*` sub-graph that keeps all 7 existing debug screens working.

### 3.2–3.11 Multi-Step Onboarding — 3.2 DONE
Replace the single consent screen step by step with the 11-step flow:

1. Welcome
2. Local profile
3. Daily habits
4. Frequent apps
5. Content interests
6. Scroll times and bedtime
7. Alternative activities
8. Reminder style and frequency
9. Language
10. Privacy and the existing permission setup (Accessibility, Usage Access, Notifications)
11. Completion

Save step progress in `AppPrefs`. Allow optional skips. Update `MindyMascot` expressions for each selection. Request only the permissions the current collectors use.

Stage 3.2 built all 11 steps. Later 3.x stages stay open until the plan for each one is defined.

---

## Phase 4 — Home Dashboard — DONE

Build in strict order, with real Repository data and honest empty or prototype states:

1. Header and time-of-day greeting
2. Mindy welcome banner (reactive to today's usage and reel data)
3. Daily usage summary card (`AppSession` total, `ReelView` count for Instagram, scroll and click counts)
4. Mindless Scroll Score card (explicit "Prototype / Unavailable until Phase 11" state)
5. Late-night usage summary (real overlap with the user's bedtime when data exists, empty state otherwise)
6. 7-day trend chart (empty state that names the 24-hour retention limit until daily aggregates exist)
7. Topic distribution card (hidden or empty until Phase 12)
8. Personalized daily insight card (factual summary from real today totals)

---

## Phase 5 — Trends & Session Details — DONE

* Daily, Weekly, and Monthly tabs. Daily uses real 24-hour Room rows. Weekly and Monthly use `DailySummary` once it exists, otherwise clear empty states.
* App-wise usage breakdown (`PackageLabels` + `AppSession` + `ReelView`).
* Mindless-scrolling trend and late-night pattern charts, gated on real data.
* Session history list, opening a Session Detail Screen that drills into one `AppSession` and its correlated `ReelView`, `ScrollEvent`, and `ClickEvent` counts.
* Prominent Export JSON / CSV action that calls the existing `Exporter`.

---

## Phase 6 — Goals, Preferences & Profile — DONE

* Goals overview, daily usage target, bedtime target, tracked-app selector (wired to `WatchedApps`), preferred redirection activities, nudge preferences, language and humor preferences.
* Profile and Settings screen with preferences, permission status shortcuts, and the Developer Diagnostics entry to the 7 debug screens.
* Non-punitive UX. No shame streaks.

---

## Phase 7 — Exit Moments — DONE

* Offline-first local libraries: curated memes and motivational quotes in English and the selected regional language. Zero network or LLM calls.
* Reveal-animated Exit Card composable, random and preference-aware selector, language switcher, frequency and dismissal controls.

---

## Phase 8 — Live Interventions — DONE

* Non-shaming, dismissible, rate-limited nudge cards with Accept, Snooze, and Dismiss. Quiet hours. Nudge history stored in Room.
* Triggers tied to `ReelTracker` session duration and `UsageCollector` foreground state. Surface through notifications or the existing `ReelOverlayController` (`TYPE_ACCESSIBILITY_OVERLAY` / opt-in `TYPE_APPLICATION_OVERLAY`) without breaking foreground service rules.

---

## Phases 9–14 — Intelligence & Privacy Hardening

Start only after Phases 1–8 consume existing data reliably.

### Phase 9 — Session Data Validation & Multi-day Storage — DONE
Validate `AppSession` boundaries, permission revocation, app restarts, and export compatibility. Implement the `DailySummary` Room migration (v4 → v5).

### Phase 10 — Personal Baseline — DONE
Observation period, typical session duration, normal usage windows, per-app baselines, gradual updates, reset and delete baseline.

### Phase 11 — Mindlessness Detector (MSS) — DONE
Transparent weighted rule model `MSS = w1*S + w2*E + w3*L + w4*R + w5*N`, built strictly on measurable signals: S = scroll rate and gaps, L = late-night overlap, R = session and reel switching. E and N stay disabled or zeroed unless reliable signals exist. Non-clinical framing.

### Phase 12 — Content Understanding (Conditional) — DONE
Evaluate the real `TextSnapshot` / `OcrSnapshot` quality first. Rule-based topic classifier with a confidence score and an "unknown" fallback. Explicit unavailable state for unsupported feeds.

### Phase 13 — Suggestions & Insights — TODO
Goal-matched redirection picker with cooldowns. Accept, dismiss, and snooze feedback loop. Factual daily and weekly comparisons with no unsupported causal claims.

### Phase 14 — Privacy & Data Controls — TODO
Privacy Center screen, stored-field audit, data minimization, selective and full delete, JSON and CSV export, graceful degradation after permission revocation, and local-only disclosure.
