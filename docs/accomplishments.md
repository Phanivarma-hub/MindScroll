# MindScroll — Stage Accomplishments

Chronological record of each development stage: **what was observed** in the codebase and **what was implemented/completed**. Updated at the completion of every stage.

---

## Stage 0 — Planning & Architecture Alignment (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `MindScroll_Development_Plan_Flutter_v1.2.md` described a Flutter/Dart roadmap (`lib/`, `flutter analyze`), whereas the repository (`graphify-out/GRAPH_REPORT.MD`, `settings.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`) is an existing native **Android Kotlin / Jetpack Compose** app (`com.dynobyte.mindscroll`, AGP `8.11.2`, Kotlin `2.0.21`, Room `2.6.1` v3, Navigation Compose `2.7.7`, Material 3, ML Kit Text Recognition `16.0.1`, Gson `2.11.0`).
* `ui/theme/Color.kt` and `ui/theme/Theme.kt` currently use starter Material 3 purple colors with `dynamicColor = true`.
* `ui/MindScrollRoot.kt` gates on `AppPrefs.consentGiven` → `OnboardingScreen` and renders a 7-tab debug `NavigationBar` (`status`, `reels`, `feed`, `text`, `sessions`, `matrix`, `logs`).
* `GRAPH_REPORT.MD` confirmed `INTERNET` and `AD_ID` are removed, backups/cleartext are disabled, and Instagram is currently the only package with per-reel identity (`YouTube` and `TikTok` use generic fallback `reelId = 0`).

### What Was Done
* Aligned with user decisions to adapt the 14-phase plan natively to **Kotlin / Jetpack Compose** without adding a Flutter layer.
* Structured Sprint 1 into incremental chunks (`1.1`, `1.2`, `2.1`, `2.2`, `3.1`) that preserve all collectors, `ReelOverlayController`, Room v3 schema, and JSON/CSV exports while keeping the 7 existing debug screens under **Profile → Developer Diagnostics**.

### Files Touched
* None (planning and alignment stage).

### Verification Status
* Not applicable (no code changes).

---

## Stage 1.1 — Inspect Existing Project, Data Contracts, Exports & Permissions (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* **Room DB (`data/MindScrollDatabase.kt`, `data/Entities.kt`, `data/MindScrollDao.kt`):** `mindscroll.db` at version 3 with `fallbackToDestructiveMigration()` and 6 entities: `scroll_events`, `reel_views`, `click_events`, `text_snapshots`, `app_sessions`, and `ocr_snapshots`.
* **Retention (`data/Repository.kt`):** `retentionLoop()` runs every 15 minutes and deletes rows older than **24 hours** across all 6 tables (`deleteOlderThan`), limiting historical queries to 24h until multi-day summaries are added in later phases.
* **Usage Collector (`collectors/UsageCollector.kt`):** Polls `UsageEvents` every 5 seconds to emit `AppSession` rows on foreground exit/switch, and provides `todayForegroundTotals(context)` via `UsageStatsManager.queryUsageStats(INTERVAL_DAILY, ...)` filtered by `WatchedApps.isWatched`.
* **Preferences & Watched Apps (`util/AppPrefs.kt`, `data/WatchedApps.kt`):** `mindscroll_prefs` stores consent, collection, overlay, discovery, and verbose flags; `mindscroll_watched_apps` defaults to `com.google.android.youtube` and `com.instagram.android` plus validated custom packages.
* **Exports (`debug/Exporter.kt`):** `exportJson` builds `ExportBundle` (metadata + `WatchedApps.enabled` + all 6 Room tables + `DebugLog.lines`); `exportCsv` writes 7 CSVs (`scroll_events.csv`, `click_events.csv`, `text_snapshots.csv`, `app_sessions.csv`, `ocr_snapshots.csv`, `reel_views.csv`, `logs.csv`) under `cacheDir/exports/` shared via `FileProvider`.
* **Permissions (`util/Permissions.kt`):** Checks and opens Settings for Accessibility (`ScrollWatcherService`), Usage Access (`OPSTR_GET_USAGE_STATS`), Notifications (`POST_NOTIFICATIONS` / `NotificationManagerCompat`), optional System Overlay (`Settings.canDrawOverlays`), and Battery Optimization exemption.
* **Gaps spotted:**
  1. `ui/MindScrollViewModel.kt` captures `since24h` and `todayStart` once at ViewModel creation time (stale across midnight).
  2. `MindScrollDao` lacked an unbounded `observeReelsSince(since)` flow returning `List<ReelView>`.
  3. UI summaries must keep closed `AppSession` durations separate from live `UsageStatsManager` daily totals to avoid double-counting.

### What Was Done
* Audited and documented all collected signals, storage schemas, export bundles, permission gates, and readiness gaps to guide Stage 1.2 without altering existing collectors or exports.

### Files Touched
* `docs/accomplishments.md` (created under new `docs/` folder).
* `graphify-out/GRAPH_REPORT.MD` (appended execution entry).

### Verification Status
* Not tested (documentation-only stage).

---

## Stage 1.2 — UI-Facing Read Facade (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `MindScrollApp.kt` initializes `AppPrefs`, `WatchedApps`, `PackageLabels`, `NotificationChannels`, and `Repository.get(this)` at startup.
* `util/PackageLabels.kt` resolves and caches app display names safely (falling back to package name on error).
* `debug/HealthState.kt` and `reels/ReelTracker.kt` expose live service, accessibility, OCR, overlay, and active reel `StateFlow`s.
* `reels/ReelModels.kt` defines `ReelStats` and `DwellClasses` (`SKIP`, `GLANCE`, `WATCH`, `ENGAGED`, `LINGER`).
* `kotlinx.coroutines.flow.combine` in this project's `1.8.1` dependency supports typed overloads up to 5 flows; >5 flows require nested `combine` calls (consistent with `GRAPH_REPORT.MD`).

### What Was Done
* Added 5 parameterized read-only Room `@Query` methods to `data/MindScrollDao.kt` and exposed them on `data/Repository.kt` without changing the Room v3 schema, write queue, 24h retention loop, or `Exporter`:
  * `observeSessionById(sessionId)`
  * `observeReelsSince(since)`
  * `observeReelsInWindow(packageName, startEpoch, endEpoch)`
  * `observeScrollCountInWindow(packageName, startTime, endTime)`
  * `observeEngagementClickCountInWindow(packageName, startTime, endTime)`
* Created `data/DashboardModels.kt` containing `AppUsageSummary`, `SessionOverview`, `TodayDashboardSnapshot`, `SessionDetailData`, and `CaptureReadiness`.
* Created `data/MindScrollReadRepository.kt` (`MindScrollReadRepository` interface + `LocalMindScrollReadRepository` + `buildTodayDashboardSnapshot` pure helper):
  * Uses a refreshable `dayStartMs` updated in `refreshSnapshotSignals()` so midnight rollovers work without restarting the app.
  * Computes per-package `effectiveDurationMs = maxOf(sessionDurationMs, osForegroundDurationMs)` so live OS foreground time is shown without double-counting closed `AppSession` rows.
  * Groups retained reels by package in O(N) for `observeRecentSessions(limit)` and delegates session-window queries cleanly in `observeSessionDetail(sessionId)`.
  * Explicitly flags `isRetentionWindowLimited = true` for the 24h raw retention window.
* Left existing `MindScrollViewModel.kt` debug flows and all 7 debug screens untouched.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDao.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/Repository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/DashboardModels.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt` (new)
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Build, lint, and runtime testing were not performed (testing is the user's responsibility).

---

## Stage 2.1 — MindScroll Color, Typography & Shape Tokens (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/theme/Color.kt` and `ui/theme/Theme.kt` previously used default Material 3 purple tokens (`Purple80`/`Purple40`) with `dynamicColor = true` enabled by default.
* `ui/theme/Type.kt` only defined `bodyLarge` with default `FontFamily.Default`.
* `app/src/main/res/values/themes.xml` used `android:Theme.Material.Light.NoActionBar` with `#FF6750A4` accent, and `MainActivity.kt` called `enableEdgeToEdge()` without explicit dark system bar styling.
* `app/src/main/res/font/` does not exist yet (no `Plus Jakarta Sans` or `Inter` `.ttf` files present), while `res/drawable/` already holds `ic_brain_amber.xml`, `ic_brain_calm.xml`, and `ic_brain_red.xml`.
* Existing debug UI files (`Components.kt`, `LogsExportScreen.kt`, `OnboardingScreen.kt`, `ReelsScreen.kt`, `TestMatrixScreen.kt`) import `StatusGreen`, `StatusAmber`, `StatusRed`, and `StatusGrey` from `Color.kt` as foreground/badge colors.

### What Was Done
* Replaced `ui/theme/Color.kt` starter purple tokens with the MindScroll dark-charcoal palette (`#10110F` background, `#191A17` surface, `#24251F` elevated surface, `#36372F` border, `#F3F0E7` primary text, `#A4A398` secondary text, `#F2B56B` amber, `#F28F9B` coral, `#C6E477` lime) plus contrasting container slots, and mapped `StatusGreen`/`StatusAmber`/`StatusRed`/`StatusGrey` to high-contrast MindScroll palette tokens so all existing debug screens remain unbroken and readable on dark surfaces.
* Updated `ui/theme/Type.kt` with a complete Material 3 typography scale (`displaySmall` through `labelSmall`) separating `MindScrollHeadingFont` and `MindScrollBodyFont` (`FontFamily.SansSerif` until `Plus Jakarta Sans` / `Inter` `.ttf` files are placed in `res/font/`).
* Added `ui/theme/Spacing.kt` defining `MindScrollSpacing`, `MindScrollRadii`, and `MindScrollShapes`.
* Updated `ui/theme/Theme.kt` (`MindScrollTheme`) to enforce the fixed dark-charcoal `MindScrollDarkColorScheme` (disabling `dynamicColor` and setting `surfaceTint = Color.Transparent` so charcoal cards keep exact surface tones) and expose `LocalMindScrollColors` / `MindScrollThemeTokens.colors`.
* Updated `res/values/themes.xml` (`Theme.Material.NoActionBar`, `#FF10110F` window background, `#FFF2B56B` accent) and `MainActivity.kt` (`SystemBarStyle.dark`) to prevent light/purple flashes and keep status/nav bar icons readable on dark surfaces.
* Verified via static search across `app/src` that no external callers pass removed `darkTheme`/`dynamicColor` parameters or `Purple*`/`Pink*` tokens.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Color.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Type.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Spacing.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Theme.kt`
* `app/src/main/res/values/themes.xml`
* `app/src/main/java/com/dynobyte/mindscroll/MainActivity.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, Compose preview rendering, lint, and device testing were not performed (testing is the user's responsibility).

---

## Stage 2.2 — Shared Design System Components, Mindy Mascot & Motion Helpers (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/Components.kt` hosts diagnostic composables (`StatusGlyph`, `StatusRow`, `SectionCard`, `MetricChip`, `TrackingIndicator`, `EmptyState`, `CodeText`, `TypeBadge`, `ScreenScaffold`) used by the 7 existing debug screens.
* `res/drawable/ic_brain_calm.xml` defines MindScroll's existing 2D pink brain mascot style (`#F3A7B8` fill, `#D97C94` folds, `#5A3A1E` eyes, `#B85E76` smile), giving a clear visual baseline for `MindyMascot`.
* `gradle/libs.versions.toml` pins `composeBom = "2024.06.00"` (Compose UI `1.6.x`), where `Path.quadraticBezierTo` is the active API rather than `1.7+`'s `quadraticTo`.

### What Was Done
* Created `ui/designsystem/MindScrollMotion.kt` providing `MindScrollDurations`, `rememberReducedMotion()` (reading `Settings.Global.ANIMATOR_DURATION_SCALE` with inspection-mode safety), and `Modifier.mindScrollPressScale(...)`.
* Created `ui/designsystem/MindScrollComponents.kt` with reusable MindScroll UI primitives built on the Stage 2.1 tokens:
  * `MindScrollCard` (warm charcoal surface/elevated card with `1.dp` border and optional press feedback)
  * `MindScrollPrimaryButton` and `MindScrollSecondaryButton` (48dp min height, loading indicator support, press scaling)
  * `MindScrollChip` (pill toggle chip)
  * `MindScrollProgressBar` and `MindScrollScoreRing` (`Canvas` circular ring supporting `null` prototype/uncomputed progress)
  * `MindScrollStateCard` (`EMPTY`, `LOADING`, `ERROR`, `PROTOTYPE` states paired with `MindyMascot`)
  * `MindScrollConfirmDialog` (charcoal `AlertDialog` with optional destructive coral confirmation)
* Created `ui/designsystem/MindyMascot.kt` defining `MindyExpression` (all 10 expressions: `HAPPY`, `CURIOUS`, `SLEEPY`, `UNIMPRESSED`, `PROUD`, `EXCITED`, `SAD`, `VERY_SAD`, `DRAINED`, `SHOCKED`), `MindyMascot` (`Canvas` placeholder matching `ic_brain_calm.xml` proportions), and `MindyMessageCard`.
* Left `ui/Components.kt` and all 7 debug screens untouched.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollMotion.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollComponents.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyMascot.kt` (new)
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, Compose preview rendering, lint, and device testing were not performed (testing is the user's responsibility).

---

## Stage 3.1 — 4-Tab Main Navigation & Developer Diagnostics Shell (2026-12-11)

**Status:** DONE *(Completes Sprint 1)*

### What Was Seen (Observed)
* `ui/MindScrollRoot.kt` previously hosted a 7-tab `NavigationBar` (`status`, `reels`, `feed`, `text`, `sessions`, `matrix`, `logs`) after `OnboardingScreen` consent.
* All 7 debug screens (`StatusScreen`, `ReelsScreen`, `LiveFeedScreen`, `TextInspectorScreen`, `SessionsScreen`, `TestMatrixScreen`, `LogsExportScreen`) share the signature `(viewModel: MindScrollViewModel)` and wrap their content in `ScreenScaffold`, relying on `NavHost`'s `.padding(padding).consumeWindowInsets(padding)` to avoid double-insets.
* `app/build.gradle.kts` includes `material-icons-core` (not `material-icons-extended`), so main navigation tabs use guaranteed core icons (`Home`, `DateRange`, `CheckCircle`, `Person`) and diagnostics retain their existing icons.

### What Was Done
* Wired the Stage 1.2 `MindScrollReadRepository` (`todayDashboard`, `captureReadiness`, `refreshSnapshotSignals()`) into `ui/MindScrollViewModel.kt` without modifying any existing debug flows or collector/export logic.
* Created the 4 main consumer shell screens using the Stage 2.1 theme and Stage 2.2 design-system components:
  * `ui/screens/HomeScreen.kt`: header with tracking/setup pill, reactive `MindyMessageCard`, today's real usage/reel summary card (`TodayDashboardSnapshot`) with honest empty state when no usage is recorded yet, and prototype Mindless Scroll Score ring (`progress = null` pending Phase 11).
  * `ui/screens/TrendsScreen.kt`: Phase 5 prototype state noting 24h raw retention and active apps count, plus direct shortcut to `dev/sessions` and `dev/logs` for JSON/CSV exports.
  * `ui/screens/GoalsScreen.kt`: Phase 6 prototype state with current `WatchedApps` summary and shortcut to `dev/status`.
  * `ui/screens/ProfileScreen.kt`: privacy summary (`MindyMessageCard`), live `CaptureReadiness` status card, and **Developer Diagnostics** list (`DevDiagnosticEntries`) linking all 7 existing debug screens.
* Refactored `ui/MindScrollRoot.kt` to launch into the 4-tab `NavigationBar` (`home`, `trends`, `goals`, `profile`), refresh consumer signals on route change, and render a compact `DevDiagnosticsBar` (`← Profile` + quick debug screen switcher) whenever a `dev/*` route is open.
* Updated `docs/accomplishments.md` and `graphify-out/GRAPH_REPORT.MD`.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/GoalsScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, and device testing were not performed (testing is the user's responsibility).

---

## Stage 3.2 — Multi-Step Onboarding & Personalization Flow (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/screens/OnboardingScreen.kt` previously held a single-page consent gate (`understood` checkbox + `I consent — continue to setup` button) documenting local-only privacy guardrails (`No INTERNET`, `No AD_ID`, 24h retention, collection starts OFF).
* `util/AppPrefs.kt` persisted `consent_given`, `collection_enabled`, overlay settings, `discovery_mode`, and `verbose_logging`, with no personalization or onboarding step persistence.
* `util/Permissions.kt` already exposes `accessibilityEnabled`, `usageAccessGranted`, `notificationsGranted`, and `safeStart(...)` intents for Android Settings.

### What Was Done
* Extended `util/AppPrefs.kt` with bounded local preferences (`onboarding_step`, `user_display_name` capped at 32 chars, `self_reported_daily_habit`, `content_interests`, `typical_scroll_times`, `bedtime_hour` 0..23, `alternative_activities`, `reminder_personality`, `reminder_frequency`, `preferred_language`).
* Replaced `ui/screens/OnboardingScreen.kt` with the 11-step animated flow:
  1. Welcome (Mindy excited + local-first summary)
  2. Local profile setup (optional nickname, Mindy reacts)
  3. Daily scrolling habits (Mindy reacts per estimate, skippable)
  4. Frequently used apps (wired to `WatchedApps`, supports toggling defaults & adding custom packages)
  5. Content interests (multi-select chips, skippable)
  6. Typical scrolling times & target bedtime (Mindy turns sleepy on late-night choices, skippable)
  7. Preferred alternative activities (multi-select chips, skippable)
  8. Reminder personality (`Supportive` / `Sarcastic` / `Minimal`) & frequency (`Gentle` / `Balanced` / `Proactive`) with live Mindy preview
  9. Language preference (English + regional options, skippable)
  10. Privacy guardrails, permission explanations before opening Android Settings (`Accessibility`, `Usage Access`, `Notifications`, auto-refreshing on `ON_RESUME`), and required consent checkbox
  11. Completion summary & Enter MindScroll CTA
* Added onboarding preference `StateFlow`s, setters, and `replayOnboarding()` (non-destructive re-entry without clearing Room data) to `ui/MindScrollViewModel.kt`.
* Updated `ui/MindScrollRoot.kt` to pass `viewModel` to `OnboardingScreen`, and added a **Replay Onboarding & Personalization** card on `ui/screens/ProfileScreen.kt`.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/OnboardingScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, animations, and Settings permission return flow were not executed (testing is the user's responsibility).

---

## Stage 1.3 — Multi-day Retention Design (2026-12-11)

**Status:** DONE (design only; implementation deferred to Phase 9)

### What Was Seen (Observed)
* `data/Repository.kt` `retentionLoop()` runs every 15 minutes and deletes rows older than 24 hours from all six raw tables through `MindScrollDao.deleteOlderThan(cutoff)`.
* `data/MindScrollDatabase.kt` is at Room version 3 with `fallbackToDestructiveMigration()`.
* No daily aggregate table exists yet, so weekly/monthly screens cannot read history past 24 hours.

### What Was Decided (Design)
* Add a new Room entity `daily_summary` in Room v4 with a composite primary key `(dayStartMs, packageName)`: one row per local calendar day per watched package. Local calendar days come from `TimeFormat.todayStart()`, not a rolling 24-hour window.
* Row fields: `dayStartMs`, `packageName`, `sessionCount`, `sessionDurationMs`, `reelCount`, `reelDwellMs`, `scrollCount`, `engagementClickCount`, `lateNightDurationMs`, `updatedAtMs`. No raw text, captions, OCR lines, or reel identities are stored in the aggregate; daily rows keep counts and durations only.
* Rollup runs before purge: `retentionLoop()` upserts `daily_summary` for every closed local day older than the 24-hour raw cutoff, then deletes raw rows. Upsert is idempotent per `(dayStartMs, packageName)` so a repeated run cannot double count.
* `lateNightDurationMs` uses the Stage 4 bedtime window (bedtime hour through 06:00 next day) computed at rollup time. Bedtime changes after a day has rolled up do not rewrite that day; this is a stated limitation.
* Room v4 migration must be non-destructive: an explicit `Migration(3, 4)` with `CREATE TABLE daily_summary ...` and `fallbackToDestructiveMigration()` removed or retained only for older-than-v3 paths, as reviewed in Phase 9. Existing raw rows must survive the upgrade.
* `Repository.clearAll()`, the privacy reset, and any future selective delete must also clear `daily_summary`.
* `Exporter` gains `dailySummaries` in the JSON bundle and a `daily_summary.csv` file; both are introduced with the Phase 9/14 export review so the current export schema is not changed early.
* Consumer UI keeps today on raw Room rows (as now). Weekly/monthly Trends and the Home 7-day chart read `daily_summary` after Phase 9; until then they show an explicit unavailable state.

### Files Touched
* `docs/accomplishments.md` (design record only)
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Design only. No code, schema, migration, or export file was changed in this stage. Testing is the user's responsibility.

---

## Stage 4 — Home Dashboard (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* Stage 3.1 `HomeScreen.kt` already had a header, reactive `MindyMessageCard`, today usage card, MSS prototype ring, and an empty state.
* `LocalMindScrollReadRepository` exposed only today, recent sessions, session detail, and capture readiness flows. `TodayDashboardSnapshot` had per-app breakdowns with `reelCount`, `scrollCount`, and `engagementClickCount`.
* `AppPrefs.bedtimeHour` (default 23, clamped 0..23) was stored but not used by any consumer screen.
* Raw rows are still purged after 24 hours, and no daily aggregate table exists.

### What Was Done
* Added `LateNightSummary` to `data/DashboardModels.kt` and `observeLateNightSummary()` to `MindScrollReadRepository` / `LocalMindScrollReadRepository`, computed from retained closed `AppSession` rows and reels inside the bedtime-to-06:00 window. Bedtimes outside 18..23 and 0..5 fall back to midnight. The pure helpers `lateNightWindow(...)` and `buildLateNightSummary(...)` expose the window and overlap calculation for review.
* Exposed `lateNightSummary` as a `StateFlow` on `MindScrollViewModel`.
* Rebuilt the Home screen in strict order with real data and honest states:
  1. Time-of-day greeting header (with the saved local nickname) and the setup/tracking pill.
  2. Mindy welcome banner that reacts to collection, empty data, and quick skips.
  3. Daily usage card: watched time, reels, quick skips, session/scroll/engagement totals, plus the top three apps with their reel and scroll counts.
  4. Mindless Scroll Score card kept explicitly as a Phase 11 prototype placeholder.
  5. Late-night usage card from real bedtime overlap, with an empty state showing the active bedtime window.
  6. 7-day trend card in a Pending state that names the 24-hour retention limit and the Stage 1.3 aggregate plan.
  7. Topic distribution card in a Pending state until Phase 12 validation.
  8. Daily insight card that states today's real totals, top app, quick skips, and late-night overlap only.
* Added the Stage 1.3 retention design above before any Phase 5 consumption of multi-day data.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/DashboardModels.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Compose rendering, and device behavior were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 4** below.

---

## Stage 5 — Trends & Session Details (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* Following the prior session's Stage 1.3 (`daily_summary` design), Stage 4 (`observeLateNightSummary` + `lateNightSummary`), and `docs/phases.md`, `TrendsScreen.kt` remained a Stage 3.1 placeholder and `MindScrollViewModel` did not yet expose `observeRecentSessions` or `observeSessionDetail` from Stage 1.2's `MindScrollReadRepository`.
* A partial mid-turn overlap had left a duplicate `LateNightSummary` declaration in `DashboardModels.kt` and duplicate `computeLateNightSummary` code in `MindScrollReadRepository.kt`; both were reconciled cleanly to use the unified Stage 4 `observeLateNightSummary` contract before Phase 5 was added.
* `LogsExportScreen.kt` uses `viewModel.exportJson()`, `viewModel.exportCsv()`, and `Exporter.shareIntent(...)` with `Intent.createChooser`.

### What Was Done
* Reconciled `data/DashboardModels.kt`, `data/MindScrollReadRepository.kt`, and `ui/screens/HomeScreen.kt` so `LateNightSummary` and `MindScrollViewModel.lateNightSummary` match cleanly with zero duplicate class declarations and `ON_RESUME` refresh active in `ui/MindScrollRoot.kt`.
* Exposed `recentSessionOverviews: StateFlow<List<SessionOverview>>` and `sessionDetail(sessionId: Long)` on `ui/MindScrollViewModel.kt`.
* Implemented `ui/screens/TrendsScreen.kt`:
  * `Daily` / `Weekly` / `Monthly` selector chips (`Weekly` and `Monthly` display honest Phase 9 / 24-hour retention unavailable states with zero fake charts).
  * `Daily` view with today's summary tiles, animated 3-hour time-of-day bar chart (`animateFloatAsState` respecting `rememberReducedMotion()`), app-wise breakdown with progress bars, real `LateNightPatternCard`, Phase 11 MSS unavailable notice, and clickable 24-hour session history rows.
  * Integrated `Export JSON` and `Export CSV` buttons reusing `Exporter.shareIntent` plus a shortcut to `dev/logs`.
* Created `ui/screens/SessionDetailScreen.kt` (`Loading` / `Ready` / missing state, header metrics for duration/reels/scrolls/clicks, and `ReelView` list colored by `DwellClasses`).
* Added `session_detail/{sessionId}` (`NavType.LongType`) route to `ui/MindScrollRoot.kt` with double-tap-safe back navigation and hidden main bottom bar on detail view.
* Updated `docs/phases.md` (Phase 5 → `DONE`) and added Stage 5 manual checks below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/DashboardModels.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/SessionDetailScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Compose animations, JSON/CSV share chooser, and session-detail navigation were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 5** below.

---

## Stage 6 — Goals, Preferences & Profile (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `GoalsScreen.kt` was a Stage 3.1 placeholder pointing users to `dev/status` for `WatchedApps`.
* `AppPrefs.kt` already held `bedtime_hour`, `alternative_activities`, `reminder_personality`, `reminder_frequency`, and `preferred_language`, but had no persisted daily usage target or playful humor toggle.
* `ProfileScreen.kt` showed read-only readiness booleans without direct Android Settings buttons, inline nickname editing, or a collection toggle.

### What Was Done
* Extended `util/AppPrefs.kt` and `ui/MindScrollViewModel.kt` with:
  * `daily_usage_target_minutes` (default `90`, clamped `15..480`)
  * `humor_enabled` (default `true`)
  * `addAlternativeActivity(activity)` (trimmed, capped at 40 chars, case-insensitive deduplication, max 20 saved activities)
* Implemented `ui/screens/GoalsScreen.kt`:
  * Non-punitive Goals overview card pairing `MindyMessageCard` with real today progress vs `dailyUsageTargetMinutes` (zero shame streaks).
  * Interactive daily usage target (`30m`/`60m`/`90m`/`120m`/`180m` presets + `-15m`/`+15m` steppers) and animated progress bar.
  * Bedtime target selector (`9:00 PM`–`2:00 AM`) synced with `HomeScreen` and `TrendsScreen`.
  * Tracked-app manager wired to `WatchedApps` (toggle defaults, add/remove validated custom packages).
  * Preferred redirection activities (`FlowRow` chips + custom redirection input).
  * Nudge personality, frequency, content language, and `Playful humor` toggle.
* Upgraded `ui/screens/ProfileScreen.kt` with inline nickname editor, preferences summary + shortcut to `Goals`, master `Collection enabled` switch, direct Android Settings shortcuts (`Accessibility`, `Usage access`, `Notifications`, `Battery unrestricted`), `Replay Onboarding`, and all 7 intact **Developer Diagnostics** cards.
* Updated `ui/MindScrollRoot.kt` (`GoalsScreen` / `ProfileScreen` parameters), marked Phase 6 **DONE** in `docs/phases.md`, and added Stage 6 manual test checks below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/GoalsScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Compose rendering, custom package/activity validation, and Settings launches were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 6** below.

---

## Stage 7 — Exit Moments (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `AppPrefs.kt` already persisted `preferred_language`, `reminder_personality`, `humor_enabled`, and `alternative_activities`, with no offline Exit Moment content library or frequency/mute preferences.
* The project has no `INTERNET` permission and requires offline-first Exit Moments using original/non-copyrighted local content.

### What Was Done
* Created `data/ExitMomentLibrary.kt` (`ExitMomentKind`, `ExitMomentMood`, `ExitMomentItem`, `ExitMomentSelector`) decoupled from Compose UI imports:
  * Curated offline meme, quote, and dynamic saved-redirection cards across `English`, `English + Hinglish`, `Hindi`, `Telugu`, and `Tamil`.
  * `ExitMomentSelector.pickNext(...)` filters by `preferredLanguage`, respects `humorEnabled` (excluding humorous cards when false), prioritizes `reminderPersonality`, blends saved `alternativeActivities`, and avoids immediate back-to-back repeats via `excludeId`.
* Extended `util/AppPrefs.kt` and `ui/MindScrollViewModel.kt` with `exitMomentsEnabled`, `exitMomentFrequency` (`Every break` / `Balanced` / `Occasional`), `exitMomentsMutedUntilMs` (`muteExitMomentsFor24Hours()` / `unmuteExitMoments()`), and `exitMomentsDismissedCount` (`recordExitMomentCompleted()`).
* Created `ui/screens/ExitMomentsScreen.kt` with reveal-animated `ExitMomentRevealCard` (respecting `rememberReducedMotion()`), `MindyMascot` mood mapping, `"I'll take a break"` / `"Another card"` actions, live language switcher chips, and frequency/mute controls.
* Wired the `"exit_moments"` full-focus route into `ui/MindScrollRoot.kt` and added an `"Open Exit Moment"` card on `ui/screens/HomeScreen.kt`.
* Marked Phase 7 **DONE** in `docs/phases.md` and added Stage 7 manual checks below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/ExitMomentLibrary.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ExitMomentsScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, regional Unicode rendering, card reveal animations, and mute/frequency persistence were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 7** below.

---

## Profile Logout & Full Local Wipe (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* MindScroll is local-only (no `INTERNET` permission, backend auth, or user accounts); `ProfileScreen.kt` had `Replay Onboarding` (non-destructive) and `LogsExportScreen` had `Clear all data`, with no single Profile action to stop capture, wipe local data, reset preferences, and return to Onboarding.
* `AppPrefs.kt`, `WatchedApps.kt`, and `Exporter.kt` had no full-reset/cache-wipe helpers (`clearExports` was missing for `cacheDir/exports`).

### What Was Done
* Added `AppPrefs.resetAll()` (clears `mindscroll_prefs` and restores all 24 preference `StateFlow`s to defaults, setting `consentGiven = false` last), `WatchedApps.resetToDefaults()`, and `Exporter.clearExports(context)` (deletes `cacheDir/exports` on `Dispatchers.IO`).
* Added `logoutInProgress: StateFlow<Boolean>` and `logoutAndClearLocalData()` to `ui/MindScrollViewModel.kt`, sharing `wipeLocalStoreAndLogs()` with `clearAllData()`. On logout it stops collection & OCR (`setCollectionEnabled(false)`), resets `ReelTracker` session state, clears Room tables, cached exports, counters, and logs, resets `WatchedApps` and `AppPrefs`, and refreshes read facade signals.
* Added a **Log out & reset** card and destructive `MindScrollConfirmDialog` confirmation to `ui/screens/ProfileScreen.kt`.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/WatchedApps.kt`
* `app/src/main/java/com/dynobyte/mindscroll/debug/Exporter.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Room wipe, export-cache deletion, and Onboarding return flow were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Profile Logout** below.

---

## Stage 8 — Live Interventions (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `NotificationChannels.kt` and `strings.xml` defined channels for `mindscroll_collection` and `mindscroll_screen_capture`, with no nudge channel.
* `CollectionService.kt` ran `UsageCollector` on `Dispatchers.IO` and a 2-second `tickerLoop()`, while `UsageCollector.currentSession` tracked active watched foreground sessions privately without exposing a read snapshot.
* `ReelTracker.stats` already published `sessionActive`, `sessionElapsedMs`, `inReelsMode`, `reelsPerMinute`, and `quickSkipStreak`.
* `MindScrollDatabase.kt` was at Room version 3; adding `nudge_history` required an explicit non-destructive `Migration(3, 4)` to preserve existing user rows.

### What Was Done
* Added `NudgeEvent` (`tableName = "nudge_history"`) to `data/Entities.kt`, added DAO insert/outcome/count/observe/retention queries to `data/MindScrollDao.kt`, bumped `data/MindScrollDatabase.kt` to version 4 with non-destructive `MIGRATION_3_4`, and exposed `observeRecentNudges`, `observePendingNudge`, `insertNudge`, `updateNudgeOutcome`, and `countNudgesSince` on `data/Repository.kt` (leaving `Exporter` schemas unchanged).
* Added 8 intervention preferences (`interventionsEnabled`, `nudgeThresholdMinutes`, `nudgeCooldownMinutes`, `quietHoursEnabled`, `quietHoursStartHour`, `quietHoursEndHour`, `nudgeSnoozedUntilMs`, `lastNudgeTriggeredAtMs`) to `util/AppPrefs.kt` and included all of them in `AppPrefs.resetAll()`.
* Created `interventions/InterventionPolicy.kt` (`InterventionPolicy`, `InterventionPolicyConfig`, `NudgeOutcomes`, `NudgeReasons`) for pure rate-limiting, daily caps, quiet-hours checking, session-duration & rapid-reel-pace trigger evaluation, and non-shaming copy generation using the user's personality/humor/redirections.
* Added `INTERVENTIONS_CHANNEL_ID` (`NotificationChannels.kt`, `strings.xml`), `UsageCollector.activeSessionSnapshot()`, `interventions/InterventionCoordinator.kt`, and internal `interventions/InterventionActionReceiver.kt` (`android:exported="false"` in `AndroidManifest.xml`), wired into `CollectionService.tickerLoop()` and `MainActivity.kt` deep-link handling.
* Created `ui/screens/InterventionsScreen.kt` (`LiveNudgeCard`, preview button, trigger/cooldown/quiet-hours controls, snooze resume, and Room-backed nudge history with Helpful / Too frequent feedback chips).
* Wired `pendingNudge`, `nudgeHistory`, intervention actions into `MindScrollViewModel.kt`, added `"interventions"` route in `MindScrollRoot.kt`, and surfaced active `LiveNudgeCard` + `"Nudge Controls"` button on `HomeScreen.kt`.
* Marked Phase 8 **DONE** in `docs/phases.md` and added Stage 8 manual test checks below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/Entities.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDao.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDatabase.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/Repository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/util/NotificationChannels.kt`
* `app/src/main/res/values/strings.xml`
* `app/src/main/java/com/dynobyte/mindscroll/collectors/UsageCollector.kt`
* `app/src/main/java/com/dynobyte/mindscroll/collectors/CollectionService.kt`
* `app/src/main/java/com/dynobyte/mindscroll/interventions/InterventionPolicy.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/interventions/InterventionCoordinator.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/interventions/InterventionActionReceiver.kt` (new)
* `app/src/main/AndroidManifest.xml`
* `app/src/main/java/com/dynobyte/mindscroll/MainActivity.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/InterventionsScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, Room `MIGRATION_3_4` schema verification, notification actions, quiet hours, and live triggers were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 8** below.

---

## Stage 9 — Session Data Validation & Multi-day Storage (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `Repository.retentionLoop()` deleted rows older than 24h directly without rolling up multi-day counts/durations, leaving Home's 7-day chart and Trends' Weekly/Monthly tabs without historical data.
* `UsageCollector.poll()` did not filter blank packages or malformed future timestamps, and `closeCurrent()` did not cap multi-day clock-skew session spans.
* `MainActivity.onResume()` did not restart `CollectionService` if `AppPrefs.collectionEnabled` was `true` after an OS process kill/restart.

### What Was Done
* Created `data/SessionValidator.kt` (`isValidPackage`, `validSessionDurationMs` capped at 12h, `validReelDwellMs`) and applied it in `collectors/UsageCollector.kt` (alongside future-timestamp filtering in `poll()`).
* Added `MainActivity.onResume()` restart recovery (`if (AppPrefs.collectionEnabled.value && !HealthState.collectionServiceRunning.value) CollectionService.start(this)`), safe on Android 12+ because `onResume` runs in foreground.
* Implemented Stage 1.3's `DailySummary` (`tableName = "daily_summary"`, composite PK `(dayStartMs, packageName)`):
  * Added `DailySummary` to `data/Entities.kt` and `AllData.dailySummaries` + `daily_summary.csv` to `debug/Exporter.kt` while keeping all existing JSON/CSV fields intact.
  * Bumped `data/MindScrollDatabase.kt` to version 5 with non-destructive `MIGRATION_4_5`.
  * Created `data/DailySummaryRollup.kt` (`dayStartFor`, `aggregateExpiredRows`, `mergeDailySummary`) and atomic `@Transaction` `MindScrollDao.rollupAndPurgeOlderThan(...)` called by `Repository.retentionLoop()` and cleared in `clearAll()`.
* Added `DailyTrendPoint`, `MultiDayTrendsSnapshot`, and `observeMultiDayTrends()` in `data/DashboardModels.kt`, `data/MindScrollReadRepository.kt`, and `ui/MindScrollViewModel.kt`, combining rolled-up `daily_summary` rows with unexpired past-day raw rows and today's live snapshot without double-counting.
* Updated `HomeScreen.kt` (`SevenDayPreviewCard`) and `TrendsScreen.kt` (`Weekly` / `Monthly` tabs) to display real multi-day charts and totals.
* Marked Phase 9 **DONE** in `docs/phases.md` and added Stage 9 manual test steps below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/data/Entities.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/SessionValidator.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/data/DailySummaryRollup.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDao.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDatabase.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/Repository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/collectors/UsageCollector.kt`
* `app/src/main/java/com/dynobyte/mindscroll/MainActivity.kt`
* `app/src/main/java/com/dynobyte/mindscroll/debug/Exporter.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/DashboardModels.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, Room `MIGRATION_4_5` schema validation, 24h rollup-before-purge execution, and process-restart recovery were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 9** below.

---

## Stage 10 — Personal Baseline (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `DailySummary` (Room v5) and retained `AppSession`, `ReelView`, and `ScrollEvent` records were available in `Repository`, with no calibration or baseline model yet.
* `AppPrefs.kt` had no baseline reset timestamp or persisted EMA snapshot state.

### What Was Done
* Created `intelligence/BaselineModels.kt` (`BaselineStatus`, `AppBaseline`, `PersonalBaseline`) and `intelligence/PersonalBaselineEngine.kt`:
  * Defines an explicit observation threshold (`3` distinct days or `5` closed sessions before switching from `COLLECTING` / `CALIBRATING` to `READY`).
  * Computes median typical session duration, median typical daily duration, top 1–3 peak local hours, median active scroll gap (`50ms..30s`), and per-app `AppBaseline` profiles.
  * Applies gradual EMA smoothing (`alpha = 0.25`) against the previously persisted baseline snapshot when `resetAtMs` matches.
* Added `baseline_reset_at_ms` and `baseline_snapshot_json` to `util/AppPrefs.kt` (also reset in `AppPrefs.resetAll()`).
* Added `observePersonalBaseline()` to `MindScrollReadRepository` / `LocalMindScrollReadRepository` (persisting updated snapshots every >= 5 minutes or on status transitions) and `personalBaseline`, `resetPersonalBaseline()`, and `deleteBaselineAndUsageData()` to `MindScrollViewModel.kt`.
* Surfaced baseline calibration progress on `HomeScreen.kt` (inside the prototype MSS card), added `PersonalBaselineCard` on `TrendsScreen.kt`, and added **Personal baseline** (`Reset baseline` + `Delete usage data` dialogs) on `ProfileScreen.kt`.
* Marked Phase 10 **DONE** in `docs/phases.md` and added Stage 10 manual test steps below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/BaselineModels.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/PersonalBaselineEngine.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/util/AppPrefs.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, EMA smoothing across sessions, and baseline reset/delete flows were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 10** below.

---

## Stage 11 — Mindlessness Detector (MSS) (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `HomeScreen.kt` and `TrendsScreen.kt` previously showed placeholder MSS notices waiting on Phase 10's personal baseline and Phase 11's scoring model.
* Measurable signals available in Room/ReadRepository today are scroll-gap & quick-skip pace (`S`), late-night overlap (`L`), and repeated session switching (`R`), while passive engagement proxies (`E`) and content sentiment (`N`) are not reliably measurable across feeds.

### What Was Done
* Created `intelligence/MssModels.kt` (`MssBand`, `MssFactor`, `MssResult`) and `intelligence/MindlessnessDetector.kt`:
  * Implements `MSS = w1*S + w2*E + w3*L + w4*R + w5*N` normalized to `0..100` across measurable signals (`w_S = 0.35`, `w_L = 0.35`, `w_R = 0.30`), keeping `E` and `N` explicitly disabled (`weight = 0.0`) and re-normalizing across available factors when a signal is absent today.
  * Returns `score = null` (`No data`) when zero today activity exists, sets `isEstimate = true` while `PersonalBaseline` is calibrating, assigns non-clinical bands (`Calm`, `Moderate`, `High drift`), and includes explicit limitations & non-clinical disclaimer.
* Added `observeMindlessScrollScore()` to `MindScrollReadRepository` / `LocalMindScrollReadRepository` and `mindlessScore: StateFlow<MssResult>` to `MindScrollViewModel.kt`.
* Updated `HomeScreen.kt` (`MindlessScoreCard` with animated `MindScrollScoreRing`, band badge, factor readout, and disclaimer) and `TrendsScreen.kt` (`MindlessScoreBreakdownCard` listing all 5 factors `S`, `E`, `L`, `R`, `N` with weights and details).
* Marked Phase 11 **DONE** in `docs/phases.md` and added Stage 11 manual test steps below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/MssModels.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/MindlessnessDetector.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, MSS factor normalization edge cases, and ring rendering were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 11** below.

---

## Stage 12 — Content Understanding (Conditional) (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `TextSnapshot` (`hashtags`, `caption`, `itemsJson`) and `OcrSnapshot` (`linesJson`, `lineCount`) already capture available accessibility/OCR metadata for watched apps, with quality varying by target app and user OCR consent.
* `HomeScreen.kt` showed a placeholder `TopicDistributionUnavailableCard` waiting on Phase 12.
* `MindScrollDao.kt` lacked bounded `SINCE` flow queries for `text_snapshots` and `ocr_snapshots`.

### What Was Done
* Created `intelligence/TopicModels.kt` (`TopicSlice`, `TopicDistributionSummary`) and `intelligence/ContentTopicClassifier.kt`:
  * Extracts only supported fields (`hashtags`, `caption`, filtered `itemsJson` excluding UI noise like `"Comment number is"` / `"Followed by"`, and optional `OcrSnapshot` lines).
  * Implements a zero-dependency rule-based keyword classifier across 8 topic categories (`Tech & Coding`, `Comedy & Memes`, `Fitness`, `Music`, `Gaming`, `News & World`, `Study & Career`, `Art & Design`) with confidence scoring (`>= 0.35f` threshold) and an explicit `"Unknown"` fallback.
  * Keeps sentiment classification explicitly disabled (`sentimentNote`) and returns `available = false` when no readable captions/hashtags/OCR lines exist today.
* Added bounded (`LIMIT 200`) `observeTextSnapshotsSince` and `observeOcrSnapshotsSince` queries to `MindScrollDao.kt` and `Repository.kt`.
* Added `observeTopicDistribution()` (running on `Dispatchers.Default`) to `MindScrollReadRepository.kt` and `topicDistribution` to `MindScrollViewModel.kt`.
* Updated `HomeScreen.kt` (`TopicDistributionCard`) and `TrendsScreen.kt` (`TopicBreakdownCard`) to display real topic shares/confidence when available or an explicit unavailable state when no readable metadata was captured.
* Marked Phase 12 **DONE** in `docs/phases.md` and added Stage 12 manual checks below.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/TopicModels.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/intelligence/ContentTopicClassifier.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollDao.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/Repository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/data/MindScrollReadRepository.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollViewModel.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `docs/phases.md`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, rule-based classifier accuracy on real Instagram/YouTube snapshots, and `Dispatchers.Default` JSON decoding were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stage 12** below.

---

## Stitch Design Tokens, 5 Mascot Assets & Onboarding Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `public/images/` contained 5 transparent PNG mascot illustrations (`normal.png` `212x186`, `exicited.png` `190x187`, `overexicited.png` `193x197`, `sad.png` `210x210`, `depressed.png` `210x187`), whereas `ui/designsystem/MindyMascot.kt` rendered geometric Canvas placeholders.
* The Google Stitch HTML/Tailwind design for Onboarding specified MindScroll's editorial dark palette (`#10110F` background, `#191A17` surface, `#24251F` elevated surface, `#30312D` highest surface, `#F2B56B` amber primary, `#F28F9B` coral secondary, `#C6E477` lime tertiary, and matching container/on-colors), corner radii (`sm = 6dp`..`xxl = 32dp`, `pill = 9999dp`), typography scale (`displaySmall = 32.sp ExtraBold`, `headlineLarge = 26.sp`, `headlineMedium = 22.sp`, `headlineSmall = 18.sp`, `titleLarge = 17.sp`, `titleMedium = 15.sp`, `bodyLarge = 16.sp`), motion easings (`TapFeedback` `120ms`, `SurfaceEnter` `280ms`, `MascotPop` `320ms`, `ChartDraw` `500ms`), and Step 0 editorial Welcome layout.
* `gradle/libs.versions.toml` uses `androidx.compose.material:material-icons-core` without `material-icons-extended` and has no custom font assets in `res/font/` yet.

### What Was Done
* Copied all 5 transparent mascot illustrations into Android drawable resources (`mascot_normal.png`, `mascot_excited.png`, `mascot_overexcited.png`, `mascot_sad.png`, `mascot_depressed.png`) with `public/images/` preserved untouched.
* Updated `ui/theme/Color.kt` and `ui/theme/Theme.kt` to match the Google Stitch palette, Material 3 `secondary` (Coral) / `tertiary` (Lime) mappings, `surfaceContainerHighest`, container/on-color tokens, and expanded `MindScrollColorTokens`.
* Updated `ui/theme/Spacing.kt`, `ui/theme/Type.kt`, `ui/designsystem/MindScrollMotion.kt`, and `ui/designsystem/MindScrollComponents.kt` to align spacing (`xxs = 4dp`..`section = 40dp`), radii (`sm = 6dp`..`xxl = 32dp`, `pill = 9999dp`), Stitch font scale (keeping `FontFamily.SansSerif`), cubic-bezier easings, pill primary/secondary buttons, and configurable `MindScrollCard` shape while keeping all existing screen calls compatible.
* Replaced `MindyMascot.kt` Canvas placeholders with real `painterResource` rendering of the 5 PNG drawables (`EXCITED -> mascot_overexcited`, `HAPPY/PROUD -> mascot_excited`, `CURIOUS/SLEEPY -> mascot_normal`, `SAD/UNIMPRESSED/DRAINED -> mascot_sad`, `VERY_SAD/SHOCKED -> mascot_depressed`), optional Stitch `ambientFloat` animation (disabled under reduced motion), and Stitch speech-bubble styling for `MindyMessageCard`.
* Redesigned `ui/screens/OnboardingScreen.kt` around the Google Stitch design: editorial `OnboardingTopBar` (Coral `"M"` badge, `"MindScroll"` wordmark, `"Back"` / `"Skip"` actions, and pill step indicator dots), Step 0 `StitchWelcomeStep` (`32.dp` hero card with `"100% Local-First"` badge, `v<version> · ANDROID` tag, animated `192.dp` Mindy circle, speech bubble highlighting `Mindy`, `"Your brain called. It wants its attention back."` headline, 3 promise pills, `56.dp` `"Meet Mindy & set up profile  →"` CTA, and `"How local-first privacy works"` dialog), and Stitch-styled editorial cards/pills across Steps 1–10.

### Files Touched
* `app/src/main/res/drawable/mascot_normal.png` (new)
* `app/src/main/res/drawable/mascot_excited.png` (new)
* `app/src/main/res/drawable/mascot_overexcited.png` (new)
* `app/src/main/res/drawable/mascot_sad.png` (new)
* `app/src/main/res/drawable/mascot_depressed.png` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Color.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Theme.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Spacing.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/theme/Type.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollMotion.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindScrollComponents.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/designsystem/MindyMascot.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/OnboardingScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, Android resource merging, lint, Compose previews/runtime layout, and `ambientFloat` animation behavior were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stitch Mascots & Onboarding** below.

---

## Stitch Home Dashboard & Floating Navigation Bar (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/screens/HomeScreen.kt` previously stacked uniform `MindScrollCard` items (separate welcome box, today summary box, MSS box, late-night box, 7-day preview box, topic box, daily insight box, and Exit Moment buttons) on top of a standard docked `NavigationBar` in `ui/MindScrollRoot.kt`.
* The Google Stitch HTML/Tailwind design for Home Dashboard (`HomeDashboard.html`) uses:
  * An uppercase monospace date label + large `"Hey <name>"` greeting with right-side status pill and circular Exit Moments trigger button.
  * An asymmetric `32.dp` hero card pairing `"Mindless Scroll Score"` + big score display on the left with a `128.dp` animated `MindScrollScoreRing` framing a gently floating `MindyMascot` (`ambientFloat = true`) on the right, plus an embedded `"total today"` vs `"GOAL ..."` progress bar card.
  * A staggered `5 : 7` asymmetric telemetry row pairing a `MindScrollCoralContainer` late-night scroll card with a `7-Day Total` / `vs. Last Week` summary card (`last30Days` real delta when `>= 14` days exist, honest baseline/day badge otherwise).
  * An expressive `"7-day scroll rhythm"` arch-bar chart (`rounded-t-full` bars animated with `MindScrollDurations.CHART_DRAW_MS` and `MindScrollEasings.ChartDraw`) with clickable `"Deep dive"` navigation to Trends.
  * A `"Mindy's observation"` elevated `32.dp` card pairing a circular Mindy avatar with real behavior insights and pill CTA buttons (`"Tune daily goal"` / `"Open Status & Setup"` + `"Preview Exit Moment"`).
  * A shared floating rounded-full pill bottom navigation dock (`MindScrollSurfaceElevated`, `MindScrollBorder` outline, active `MindScrollAmber` pill with dark icon/label).
* `HomeScreen` previously lacked an `onOpenGoals` callback in `MindScrollRoot.kt`, and `material-icons-core` remains the icon dependency (without `material-icons-extended`).

### What Was Done
* Updated `ui/MindScrollRoot.kt`:
  * Redesigned `MainNavigationBar` into a floating rounded-full pill dock (`MindScrollSurfaceElevated`, `1.dp` `MindScrollBorder`, `MindScrollRadii.pill`, active `MindScrollAmber` pill button) inside `Scaffold(bottomBar = ...)` with `navigationBarsPadding()` so scrollable screens keep full bottom clearance.
  * Wired `onOpenGoals = { navigateMainTab("goals") }` into `HomeScreen(...)`.
* Redesigned `ui/screens/HomeScreen.kt` following Stitch visual hierarchy while keeping all live ViewModel data and honest zero/unavailable states intact (zero fabricated metrics):
  * `StitchHomeHeader`: Live uppercase monospace date (`EEE · MMM d`), personalized greeting (`"Hey <displayName>"`), live `"Setup"` / `"Nudges on"` / `"Nudges off"` status dot pill, and `44.dp` circular Exit Moments button (`Icons.Filled.Star`).
  * `StitchHeroScoreCard`: Real MSS score/band + real factor summary (`S / L / R`) or honest baseline prompt alongside `128.dp` `MindScrollScoreRing` containing `MindyMascot(..., ambientFloat = true)`, plus embedded today screen time vs `dailyUsageTargetMinutes` progress bar and reel/quick-skip counts.
  * `StitchAsymmetricTelemetryRow`: `weight(5f)` Coral Container late-night card (`bedtimeHour`) + `weight(7f)` 7-day total / real week-over-week card (`multiDayTrends.last7Days` / `last30Days` / `personalBaseline`).
  * `StitchSevenDayChartCard`: Animated `rounded-t-full` 7-day bars with `"Deep dive"` shortcut to Trends and Day 1 rollup honesty note when `historicalDayCount == 0`.
  * `StitchObservationCard`: Dynamic Mindy expression and insight derived strictly from live `readiness`, `dashboard`, `lateNight`, `mindlessScore`, `personality`, and `alternatives`, with pill CTAs to Goals/Status and Exit Moments.
  * Preserved `LiveNudgeCard`, `TodayAppsOrEmptyCard` (top watched apps + Status/Trends/Nudge actions), `TopicDistributionCard` (real classified topics or `"Unavailable"`), and the non-clinical MSS disclaimer footnote.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/HomeScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Jetpack Compose runtime layout/scrolling, `IntrinsicSize.Max` row sizing, and floating bottom navigation insets were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stitch Home Dashboard & Floating Navigation Bar** below.

---

## Stitch Trends & Analytics Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/screens/TrendsScreen.kt` previously used flat `MindScrollChip` period selectors (`Daily`, `Weekly`, `Monthly`) and separate basic bar/progress cards.
* The Google Stitch `TrendsAnalytics.html` design specifies:
  * An editorial header (`"Trends"` + `"LOCAL TELEMETRY"` monospace label) and a pill-shaped 3-tab segmented switcher (`Daily`, `Weekly`, `Monthly`) with solid `MindScrollAmber` active highlight.
  * A `32.dp` rounded hero card pairing real trend totals, delta/active badges, and a swaying/floating `MindyMascot` (`64.dp`) above a smoothed Amber Bezier area curve (`Canvas` path + vertical Amber gradient fill + Coral peak marker + Lime current/latest marker + monospace axis labels) and a `MindScrollSurfaceElevated` Mindy commentary speech bubble.
  * Colored per-app breakdown cards (Coral/Amber/Lime dot + rounded bar + monospace duration), `"ON-DEVICE"` rounded pill topic tags (plus confidence/limitation notes when metadata exists or honest `"Unavailable"` state), and pill-badged `"Recent sessions"` cards linking to `SessionDetailScreen`.

### What Was Done
* Updated `ui/screens/TrendsScreen.kt` while keeping 100% of real data, honest unavailable/Day-1 states, and FileProvider exports intact:
  * `StitchTrendsHeader`: `"Trends"`, `"LOCAL TELEMETRY"`, and segmented pill switcher (`Daily`, `Weekly`, `Monthly`).
  * `StitchTrendCurveHeroCard` + `TrendAreaCanvas`: Animated smooth cubic Bezier area curve (`MindScrollDurations.CHART_DRAW_MS` / `MindScrollEasings.ChartDraw`, respecting `rememberReducedMotion()`), rendering today's 3-hour buckets (`Daily`), 7-day trend (`Weekly`), or 30-day trend (`Monthly`), highlighting the real peak in Coral and current point in Lime, or drawing a flat subtle baseline when zero data exists, paired with real Mindy commentary.
  * `DailyTotalsRowCard`, colored Stitch `AppUsageBreakdownCard`, Stitch `TopicBreakdownCard` (`FlowRow` pill tags with real percentages/confidence & unavailable state), `LateNightPatternCard`, `PersonalBaselineCard`, `MindlessScoreBreakdownCard`, `SessionRowCard` (Coral late-night / high-reel duration pills), `MultiDayTrendsSection` (arch-top bars), and `ExportEntryCard` (`Export JSON`, `Export CSV`, `Open Logs & Export Tools`).
  * Updated `TrendsScreen.kt` again with the refined Stitch v2 layout: `AppProportionBreakdownCard` (segmented Coral/Amber/Lime proportion ribbon + borderless divider-separated monogram list), `LateNightAndBaselinePair` (5:7 Coral late-night card + 3-day step bar `Personal baseline` with `MindyMascot`), `MindlessScoreMeterCard` (color-coded `S/L/R` meters + compact `"E/N OFF"` strip), `TopicPillClusterSection`, and `SessionTimelineRow` (vertical timeline rail with colored node dots & duration pills).
  * Fixed the `MindlessScoreMeterCard` layout bug visible in testing (3 disabled factors `S`/`E`/`N` inside an un-wrapped `Row` squeezed `N` vertically into a tall blank box): pinned all 3 core `S`, `L`, and `R` meters in `SLR` order with their true weights (`0.35`, `0.35`, `0.30`) and `Pending` detail when awaiting scroll samples, and moved `E` & `N` into a 2-row `Column` strip.
  * Added shared `pickMascotExpressionForState(...)` in `ui/designsystem/MindyMascot.kt` and wired it across `HomeScreen.kt` and `TrendsScreen.kt` so all 5 PNG mascot assets (`overexcited`, `excited`, `normal`, `sad`, `depressed`) respond dynamically to live MSS band/score, improvement delta, daily cap, late-night scroll, and quick-skip count.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/TrendsScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Compose `Canvas` cubic Bezier rendering, segmented switcher animation, and FileProvider export intents were not executed (testing is the user's responsibility).
* Manual test steps: see **Manual Test Checklist — Stitch Trends & Analytics** below.

---

## Stitch Goals Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/screens/GoalsScreen.kt` previously used flat preset chips and clickable cards for daily target, bedtime, tracked apps, redirections, and nudge preferences.
* The Google Stitch `Goals.html` design specifies:
  * A header (`"Goals"`, `"Flexible targets. Zero guilt streaks."`) paired with a Lime goal-met badge.
  * An interactive daily target card (`displaySmall` formatted hours/minutes + 15-min slider `30m`–`5h 00m`) where Mindy dynamically changes expressions (`mascot_overexcited` `<=120m` `"Ambitious! Love it"`, `mascot_excited` `<=210m` `"Sweet spot!"`, `mascot_normal` `>210m` `"Chill & realistic"`).
  * A compact Coral-accented `Preferred bedtime` card (tapping toggles the bedtime selector options), pill `Switch` rows for tracked apps showing today's real per-app usage + custom package add/remove, solid Amber selected pills for `Offline swap ideas`, nudge tone/frequency/language/humor controls, and a bottom gentle milestone/progress card.

### What Was Done
* Rebuilt `ui/screens/GoalsScreen.kt` matching Stitch's layout while keeping zero fake numbers and all real `MindScrollViewModel` / `AppPrefs` / `WatchedApps` bindings:
  * Live goal-met header badge (`last7Days` met vs target, or `"Day 1 ready"` when empty).
  * `StitchDailyTargetSliderCard` with 15-minute `Slider` (`30m..300m`), `-15m`/`+15m` steppers (`15m..480m`), real today progress bar, and live 3-tier Mindy reaction matching Stitch.
  * `StitchBedtimeCard` with tap-to-expand `GoalBedtimeOptions`, Stitch `Switch` rows with today's per-app usage & custom package validation/removal, solid Amber `Offline swap ideas` pill selector + custom input, tone/frequency/language/playful-humor controls, and `StitchMilestoneProgressCard` driven by real `exitMomentsDismissedCount` & late-night status.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/GoalsScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Jetpack Compose `Slider` step snapping, `Switch` toggles, and persistence were not executed (testing is the user's responsibility).

---

## Stitch Interventions Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ui/screens/InterventionsScreen.kt` previously showed a basic `← Back` chip, active `LiveNudgeCard` or empty `MindScrollStateCard`, rate-limit/quiet-hour switches, and 24h nudge history rows.
* The Google Stitch `Interventions.html` design specifies:
  * A contextual top bar with circular Back & Close icon buttons framing a monospace Coral label (`<APP> · LIVE NUDGE` / `NUDGE STATE`) and a 3-state Coral pill switcher (`Gentle` → `mascot_normal`, `Prolonged` → `mascot_sad`, `Late-night` → `mascot_depressed`).
  * A `32.dp` rounded hero card featuring a `144.dp` Mindy circular stage and a speech-bubble card (`MindScrollSurfaceElevated`) displaying either the live pending nudge or state-preview copy.
  * A 2-column compact telemetry strip (`Today's MSS` + `Cap remaining`), thumb-friendly pill CTAs (`Take a 5-min break`, `Switch to <saved break activity>`, `Snooze 15m` / `Dismiss` or `Preview Live Nudge`), followed by live nudge/quiet-hours settings and 24h Room nudge history.

### What Was Done
* Rebuilt `ui/screens/InterventionsScreen.kt` while keeping `LiveNudgeCard(...)` intact for `HomeScreen.kt` and connecting telemetry strictly to real ViewModel state (`pendingNudge`, `mindlessScore`, `dailyUsageTargetMinutes`, `todayDashboard`, `lateNightSummary`, `bedtimeHour`, `alternativeActivities`, `nudgeHistory`):
  * Built circular `CircleNavButton` header actions and Coral 3-tab preview selector (`Gentle` / `Prolonged` / `Late-night`).
  * Added live telemetry strip (`Today's MSS` colored by `MssBand`, `Cap remaining` / `Over daily cap` formatted from `dailyUsageTargetMinutes - usedMs`).
  * Wired full-pill Amber `"Take a 5-min break"` and Lime `"Switch to <activity>"` CTAs, plus live `Snooze 15m`, `Dismiss`, `Preview Live Nudge`, rate-limit/cooldown/quiet-hour settings, and `Helpful` / `Too frequent` feedback chips.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/InterventionsScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Compose full-screen intervention layout, nudge notification/actions, and feedback updates were not executed (testing is the user's responsibility).

---

## Stitch Exit Moments Redesign & Home-Screen Roast Popup (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `ExitMomentLibrary.kt` previously offered gentle jokes/quotes; `ExitMomentsScreen.kt` was strictly an in-app screen with no home-screen popup trigger when closing MindScroll or watched apps to the device launcher.
* `AndroidManifest.xml` `<queries>` did not declare `ACTION_MAIN` + `CATEGORY_HOME`, which is required on Android 11+ to query installed Home Launcher packages via `PackageManager`.

### What Was Done
* Updated `data/ExitMomentLibrary.kt`:
  * Added `ExitMomentMood.ROAST` and `ExitMomentMood.DISAPPOINTED` and authored no-mercy existential roasts across all 5 languages (`English`, `English + Hinglish`, `Hindi`, `Telugu` including `"నిన్ను చూసి disappoint అయ్యా"`, and `Tamil`), prioritizing roast cards whenever `humorEnabled = true`.
* Rebuilt `ui/screens/ExitMomentsScreen.kt` matching Stitch `ExitMoments.html`:
  * Pill status header + circular Close button, regional language selector pills (`English`, `Hinglish`, `తెలుగు`, `हिंदी`, `தமிழ்`), `32.dp` `StitchExitPosterCard` with `148.dp` Mindy roast circle stage and `"Roast me again"` shuffle button, full-width Lime `"Back to <activity>"` CTA, `"Dismiss to Home"`, and `Home-screen Exit Popup` live status + frequency/24h mute settings.
* Created `overlay/ExitMomentOverlayController.kt` + updated `collectors/ScrollWatcherService.kt` + `AndroidManifest.xml`:
  * Added `<intent><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.HOME" /></intent>` to `<queries>`.
  * Added `ExitMomentOverlayController` (`TYPE_ACCESSIBILITY_OVERLAY` with `TYPE_APPLICATION_OVERLAY` opt-in compatibility), displaying a centered modal roast popup directly over the device Home screen with overlapping top `[Mascot] count` badge, `132.dp` Mindy roast/disappointed illustration, centered headline/roast copy, clickable inline language selector pill (`తెలుగు ⌄` etc.), glowing Amber pill dismiss/break CTA, `"Roast me again"`, and `"Back to MindScroll"`.
  * Wired `ScrollWatcherService` to detect launcher transitions from `this.packageName` (closing MindScroll to Home) or watched apps (`WatchedApps.isWatched`) when `consentGiven && collectionEnabled && exitMomentsEnabled` and unmuted, with launcher debounce and frequency rate-limiting.

### Files Touched
* `app/src/main/AndroidManifest.xml`
* `app/src/main/java/com/dynobyte/mindscroll/data/ExitMomentLibrary.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ExitMomentsScreen.kt`
* `app/src/main/java/com/dynobyte/mindscroll/overlay/ExitMomentOverlayController.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/collectors/ScrollWatcherService.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, Android 11+ `CATEGORY_HOME` query behavior, `ExitMomentOverlayController` `WindowManager` layout, and Home launcher return transitions were not executed (testing is the user's responsibility).

---

## Exit Moment Home Popup Fix & Stitch Profile Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* Closing MindScroll to the Android Home Screen failed to show the Exit Moment popup when:
  * The OEM launcher missed a `TYPE_WINDOW_STATE_CHANGED` event right after `MainActivity` backgrounded, `collectionEnabled` was temporarily off, or Accessibility Service had not yet been re-enabled after reinstall (even when `Display over other apps` was granted).
  * `ExitMomentOverlayController` used a fullscreen `MATCH_PARENT x MATCH_PARENT` clickable window under `TYPE_ACCESSIBILITY_OVERLAY`, which Android OEMs can suppress or reject.
* `ui/screens/ProfileScreen.kt` previously stacked uniform box cards rather than matching Stitch `ProfileSettings.html`.

### What Was Done
* Hardened Home-Screen Exit Moment popup reliability across `overlay/ExitMomentOverlayController.kt` (`ExitMomentOverlayHost`), `MainActivity.kt`, and `collectors/ScrollWatcherService.kt`:
  * Converted overlay manager to shared `ExitMomentOverlayHost` using centered `WRAP_CONTENT x WRAP_CONTENT` (`FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`) plus an explicit top-right `✕` button, supporting both `TYPE_ACCESSIBILITY_OVERLAY` (from `ScrollWatcherService`) and `TYPE_APPLICATION_OVERLAY` (fallback via `MainActivity.onStop()` after `450ms` if `Display over other apps` is granted and no non-home app opened).
  * Updated `ScrollWatcherService.refreshHomePackages()` to resolve default + queried `CATEGORY_HOME` launchers and trigger self-close popups cleanly whenever `consentGiven && exitMomentsEnabled` (and `wasMindScrollClosedRecently()`), even if `collectionEnabled` is paused.
* Redesigned `ui/screens/ProfileScreen.kt` to match Stitch `ProfileSettings.html`:
  * Local Profile identity hero (`64.dp` Mindy circle, display name, language summary, expandable inline nickname editor).
  * Grouped `Mindy & personalization` card (Amber personality pill, Exit Moment language, tracked app preview/count linking to Goals) and `App behavior` switch rows (`Local capture`, `Intervention nudges`, `Home-screen Exit Popups`).
  * Highlighted Lime `Privacy Center & Permissions` expandable card (`Accessibility`, `Display over other apps`, `Usage access`, `Notifications`, `Battery`, baseline reset/delete, `Replay Onboarding`), 2-column `Export JSON` / `Export CSV` pills with local status banner, isolated `Delete all local data & log out` pill CTA, version footer, and collapsible 7-tool **Developer Diagnostics**.

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/overlay/ExitMomentOverlayController.kt`
* `app/src/main/java/com/dynobyte/mindscroll/MainActivity.kt`
* `app/src/main/java/com/dynobyte/mindscroll/collectors/ScrollWatcherService.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, OEM overlay fallback timing (`450ms`), and Stitch Profile layout/exports were not executed (testing is the user's responsibility).

---

## Stitch Privacy Center Redesign (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* `MindScrollDatabase.kt` uses the local Room database file `"mindscroll.db"`, and `ProfileScreen.kt` previously held permissions inline rather than routing to a standalone **Privacy Center** destination.
* The Google Stitch `PrivacyCenter.html` design specifies a dedicated Privacy Center view reachable from Profile (keeping the Profile tab highlighted in the floating bottom navigation bar): Back circle button, `"Privacy Center"`, `"Offline"` Lime pill, Mindy transparent guide card, `"What / Why / Where"` cards, Android permission status rows, and `Export JSON` / `Export CSV` / `Delete all data` controls.

### What Was Done
* Created `ui/screens/PrivacyCenterScreen.kt`:
  * Stitch contextual header (`←` Back button, `"Privacy Center"`, `"Offline"` Lime badge) and `"Zero cloud. Zero trackers."` Mindy guide card with honest app-private Android storage phrasing.
  * Three transparency cards (`What MindScroll collects`, `Why data is collected`, and `Where data is stored` measuring real `"mindscroll.db"` / `-wal` / `-shm` bytes on `Dispatchers.IO` alongside real Room session/reel counts).
  * Interactive 5-row Android `Permission status` card (`Usage Access`, `Accessibility Service`, `Display Over Apps`, `Notifications`, `Battery Unrestricted`) launching each Android Settings screen via `Permissions.safeStart`.
  * Real FileProvider `Export JSON` / `Export CSV` buttons + local status toast and `Delete all data` confirmation dialog (`viewModel.deleteBaselineAndUsageData()`).
* Wired `"privacy_center"` route into `ui/MindScrollRoot.kt` (keeping `"profile"` active in the floating bottom nav bar) and connected `ProfileScreen.kt`'s Lime Privacy Center banner to open it cleanly (removing unused `PermissionActionRow`/`Permissions` from Profile while keeping an inline `Baseline & Onboarding` card).

### Files Touched
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/PrivacyCenterScreen.kt` (new)
* `app/src/main/java/com/dynobyte/mindscroll/ui/MindScrollRoot.kt`
* `app/src/main/java/com/dynobyte/mindscroll/ui/screens/ProfileScreen.kt`
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Static review only. Gradle build, lint, `context.getDatabasePath("mindscroll.db")` size lookup, FileProvider exports, and `"privacy_center"` navigation back stack were not executed (testing is the user's responsibility).

---

## Reference — Phase Plan File (2026-12-11)

**Status:** DONE

### What Was Seen (Observed)
* The 14-phase development plan existed only outside the project. `docs/` held one file, `accomplishments.md`.
* Stages 2.3 (Mindy mascot) and 2.4 (motion and accessibility) were built inside Stage 2.2, but had no separate record.

### What Was Done
* Created `docs/phases.md` with all 14 phases, the sub-stages, and a status label for each one: `DONE`, `DESIGN`, `TODO`, or `BLOCKED`.
* Marked 1.1, 1.2, 2.1, 2.2 (with 2.3 and 2.4), 3.1, 3.2, and 4 as `DONE`, and 1.3 as `DESIGN`.
* No code, schema, resource, or build file changed.

### Files Touched
* `docs/phases.md` (new)
* `docs/accomplishments.md`
* `graphify-out/GRAPH_REPORT.MD`

### Verification Status
* Documentation only. Nothing to test on the device.

---

## Manual Test Checklist (Run After Each Stage)

Build first: `./gradlew :app:assembleDebug`, then install the APK on the device.

### Stage 0 — Planning
* Nothing to test. No code changed.

### Stage 1.1 — Inspect Project
* Nothing to test. No code changed.
* Check only that the app still opens and the debug screens load.

### Stage 1.2 — Read Facade
* Open **Home**. Today's usage card must show real values, or an honest empty state.
* Open **Profile**. The capture readiness card must show the real permission states.
* Check that no debug screen changed.

### Stage 2.1 — Theme Tokens
* Start the app. The background must be dark charcoal, not white or purple.
* Check the status bar and nav bar icons. They must be readable.
* Open each debug screen. Badge colors must be readable on dark cards.

### Stage 2.2 — Design System
* No screen uses these parts yet. A successful build is enough.

### Stage 3.1 — 4-Tab Shell
* Check the 4 tabs: Home, Trends, Goals, Profile. Each must open.
* Open **Profile → Developer Diagnostics**. All 7 debug screens must open.
* On a debug screen, use **← Profile** to go back.

### Stage 3.2 — Onboarding
* Open **Profile → Replay Onboarding & Personalization**.
* Go through all 11 steps. Check that a nickname is saved and shown on Home.
* Check the permission steps. Return from Android Settings. The state must refresh.
* Add a custom package in the app step. Confirm the app does not crash.

### Stage 1.3 — Retention Design
* Nothing to test. Design only. No code or schema changed.
* Keep your current data. No data must be lost.

### Stage 4 — Home Dashboard
* Set the bedtime in onboarding, then open **Home**.
* Check the greeting. It must use the saved nickname and the current time of day.
* Use a watched app for about 5 minutes. Return to **Home**.
* Check the usage card: watched time, reels, quick skips, and the top 3 apps.
* Check the late-night card. It must show the real bedtime window, or the empty state with the window.
* Scroll down. The 7-day trend card and topic card must say **Pending**, not fake charts.
* Use a watched app after the bedtime hour. Return to **Home**. The late-night card must count that usage only after the session closes.

### Stage 5 — Trends & Session Details
* Open **Trends**. Confirm **Daily** shows today's totals, animated time-of-day bars, app-wise breakdown, and late-night pattern (or honest empty states).
* Tap **Weekly** and **Monthly**. Confirm both show the Phase 9 / 24-hour retention unavailable notice with no fake charts.
* Tap a session in **Session history** to open **Session Detail**. Verify duration, reels, scrolls, clicks, and individual reel dwell tags match, and tap **← Trends** to return.
* Test **Export JSON** and **Export CSV** directly from **Trends** and confirm Android's share sheet opens with valid files.

### Stage 6 — Goals, Preferences & Profile
* Open **Goals**. Change the daily target (`-15m`/`+15m` and preset chips) and bedtime target; verify Home's late-night window reflects the new bedtime.
* Toggle a watched app and add/remove a custom package; verify invalid packages show an inline validation message.
* Toggle redirection chips, add a custom break idea, and change tone/frequency/language/humor; restart the app and verify selections persist.
* Open **Profile**. Edit and save your nickname, verify **Collection enabled** switch and permission Settings shortcuts work, and confirm all 7 **Developer Diagnostics** screens still open.

### Stage 7 — Exit Moments
* Open **Home** and tap **Open Exit Moment**. Verify the card animates in with Mindy and matches your selected language/tone.
* Tap **Another card** repeatedly and confirm cards cycle without immediate duplicates, including saved redirection activities from **Goals**.
* Switch languages (`English`, `English + Hinglish`, `Hindi`, `Telugu`, `Tamil`) and confirm cards update immediately in that language.
* Toggle **Exit Moments enabled**, change **Frequency**, test **Mute for 24 hours** / **Resume**, and tap **I'll take a break** to confirm the break counter increments and returns to **Home**.

### Profile Logout & Full Local Wipe
* Open **Profile → Log out & reset** and tap **Log out**. Confirm cancelling the dialog keeps all data and stays on Profile.
* Confirm **Log out** in the dialog. Verify active collection stops, the app returns to Onboarding Step 1 (empty nickname), and after completing onboarding again **Home** and **Trends** show zero prior sessions/reels/logs and default watched apps (`YouTube`, `Instagram`).

### Stage 8 — Live Interventions
* Upgrade from an existing v3 install (or fresh install) and verify the app opens without a Room migration crash and preserves existing sessions/reels.
* Open **Home → Nudge Controls** and tap **Preview Nudge Card**. Confirm a notification appears (when Notifications permission is granted) and the active **LiveNudgeCard** renders on both **Interventions** and **Home**.
* Test **Accept break** (opens Exit Moment, logs `ACCEPTED` in Nudge history), **Snooze 15m** (updates to `SNOOZED` and pauses nudges for 15m), **Dismiss**, and notification action buttons (**Snooze 15m** / **Dismiss**).
* Adjust **Trigger after**, **Cooldown**, and **Quiet hours**, and verify feedback chips (**Helpful** / **Too frequent**) persist in **Nudge history**.
* With **Collection ON**, stay in a watched app past the configured trigger threshold (e.g. `5m`) outside quiet hours and confirm a gentle notification triggers once per cooldown window.

### Stage 9 — Session Data Validation & Multi-day Storage
* Upgrade from v4 to v5 and verify existing sessions, reels, and nudge history survive without destructive reset.
* Force-stop/reopen MindScroll while **Collection** was ON and confirm `CollectionService` resumes automatically on app reopen.
* Check **Home → 7-day overview** and **Trends → Weekly / Monthly** to confirm real today totals appear (and rolled-up days appear after >24h retention runs).
* Run **Export JSON** and **Export CSV** and confirm `dailySummaries` / `daily_summary.csv` are present alongside all existing tables/files.

### Stage 10 — Personal Baseline
* Open **Trends → Daily** and confirm **Personal baseline** shows `Collecting`, `Calibrating`, or `Ready` with observation days/sessions, typical session/daily time, peak hours, scroll gap, and per-app lines.
* Check **Home**'s MSS card and confirm it shows your live baseline calibration progress (`X/3 days, Y sessions`).
* Open **Profile → Personal baseline**, tap **Reset baseline**, and confirm calibration resets to `Collecting` (`0/3 days`) while keeping your existing session history in **Trends**.
* Test **Delete usage data** and confirm it wipes Room usage tables and resets the baseline while keeping your onboarding consent and preferences intact.

### Stage 11 — Mindlessness Detector (MSS)
* With zero usage today (or after deleting usage data), verify **Home**'s MSS ring shows `—` (`No data`) and no synthetic score.
* Browse a watched app for a few minutes (generating `AppSession` and `ScrollEvent` / `ReelView` rows), then return to **Home**: verify the MSS ring animates to a `0–100` score with `Calm` / `Moderate` / `High drift` (and `Est.` while baseline is still calibrating).
* Open **Trends → Daily → Mindless Scroll Score (MSS)** and confirm factors `S`, `L`, and `R` show real normalized percentages while `E` and `N` explicitly show `Disabled` (`w=0.00`) alongside the non-clinical disclaimer.

### Stage 12 — Content Understanding (Conditional)
* With zero captured text/OCR snapshots today, confirm **Home → Topic distribution** and **Trends → Content topics (conditional)** show `Unavailable` with no fake topic percentages.
* Browse Instagram Reels or YouTube with **Collection ON** (or tap **Status → Simulate events**), then return to **Home** and **Trends → Daily**: confirm real sample counts, classified topic bars, `Unknown` fallback, confidence scores, and the sentiment-disabled limitation note appear.

### Stitch Mascots & Onboarding
* Open Onboarding (fresh install or **Profile → Replay Onboarding & Personalization**): verify Step 1 matches the Stitch dark editorial Welcome card (`M` coral badge, `"100% Local-First"` lime badge, floating Mindy PNG inside the hero circle, speech bubble, `"Your brain called. It wants its attention back."`, 3 promise pills, full-width amber pill CTA `"Meet Mindy & set up profile  →"`, and `"How local-first privacy works"` dialog).
* Step through all 11 Onboarding screens and confirm all 5 transparent mascot illustrations (`normal`, `excited`, `overexcited`, `sad`, `depressed`) render crisply with no jagged corners or background boxes, and check **Home** / **Exit Moments** / **Live Nudge** cards show the updated Mindy PNGs too.
* Verify `Replay Onboarding` and live permission refresh (`Accessibility`, `Usage access`, `Notifications`, `Battery`) still work cleanly when returning from Android Settings.

### Stitch Home Dashboard & Floating Navigation Bar
* Open **Home** and verify the custom floating rounded-full pill bottom navigation dock renders at the bottom with an amber pill highlight on the active tab, switches smoothly across **Home**, **Trends**, **Goals**, and **Profile**, and never clips the bottom-most card when scrolled to the end.
* Check the **Home** header: today's uppercase date (`FRI · DEC 11` style), `"Hey <nickname>"`, `"Setup"` / `"Nudges on"` pill tapping to Status or Interventions, and circular amber ★ button opening **Exit Moments**.
* Check the asymmetric Hero card: real Mindless Scroll Score (`— / 100` when zero usage today, or live `0–100` score + band + `S/L/R` factors after browsing a watched app), floating Mindy PNG inside the animated circular score ring, and embedded today time vs **GOAL** bar + reels/quick skips.
* Check the `5:7` Coral Late-Night & 7-Day Total cards side by side, animated arch-top bars in **7-day scroll rhythm** (`Deep dive` opens **Trends**), **Mindy's observation** CTAs (`Tune daily goal` / `Open Status & Setup` + `Preview Exit Moment`), **Watched apps today**, and **Topic distribution**.

### Stitch Trends & Analytics
* Open **Trends** and verify the `"LOCAL TELEMETRY"` header and the `Daily / Weekly / Monthly` segmented pill switcher (solid amber active tab).
* Switch across **Daily**, **Weekly**, and **Monthly** and confirm the Trend Curve hero updates cleanly (flat baseline when zero usage, smooth amber Bezier curve with Coral peak dot & Lime current dot when activity exists) alongside honest Mindy commentary.
* In **Daily**, check **Today's totals**, **App-wise breakdown** (Coral/Amber/Lime progress bars), **Topic distribution** (`Unavailable` when no metadata, or colored `ON-DEVICE` pill tags + confidence notes when captions/OCR exist), **Personal baseline**, **MSS factors**, **Recent sessions** (tap one to open **Session Detail**), and **Export JSON / Export CSV**.

### Overall Checks (Every Stage)
* No crash and no ANR.
* No network traffic. The app must stay offline.
* Debug exports from **Profile → Developer Diagnostics → Logs/Export** still work.
