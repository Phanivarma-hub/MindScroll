# MindScroll Base — Graph Report

This file is an append-only execution ledger. Each entry records what happened during an
execution; previous entries must never be rewritten or removed.

---

## Execution — 2026-12-08

### Type
NEW IMPLEMENTATION

### Change
The MindScroll Base feasibility prototype has been implemented as a single-activity
Kotlin/Jetpack Compose application. It includes an accessibility collector for scroll,
click, and text snapshots; a UsageStats collector for foreground sessions and today's
totals; an optional MediaProjection + ML Kit screen OCR collector; a foreground
`CollectionService` hosting the persistent notification, optional overlay chip, and
UsageStats polling; a buffered Room data layer with 24-hour retention; a debug log and
counter layer; six debug screens plus onboarding; and JSON/CSV/log export through a
FileProvider.

A `README.md` with permission steps, a 5-minute test script, architecture notes, and a
troubleshooting table has been added.

### Scope
- Gradle Kotlin DSL project, version catalog, wrapper, manifest, resources, and privacy
  guardrails.
- Data layer: `ScrollEvent`, `ClickEvent`, `TextSnapshot`, `AppSession`, `OcrSnapshot`,
  DAO, database, buffered `Repository`, `WatchedApps`, `JsonCodec`.
- Collector A: `ScrollWatcherService` with 1-second per-package tree-dump throttling,
  40-depth/600-node limits, deduplication, hashtag/caption extraction, and IME/password
  skips.
- Collector C: `UsageCollector` with 5-second polling and watched-app session building.
- Collector B: `ScreenOcrService` with half-resolution VirtualDisplay/ImageReader, 2/3/5
  second OCR intervals, in-memory frames, and clean shutdown.
- Foreground service: `CollectionService` with 2-second notification updates, optional
  draggable overlay, and UsageStats host.
- UI: Status, Live Feed, Text Inspector, Sessions, Test Matrix, Logs & Export, onboarding,
  tracking indicator, simulate-event action, and verbose toggle.
- Debug/export: `DebugLog`, `Counters`, `HealthState`, `Exporter`, FileProvider paths.
- Documentation: `README.md` and this ledger entry.

### Status
Implementation completed statically. The project has not been built, linted, or run.
Compile and runtime correctness are inferred, not verified.

### Testing
Not performed. Testing is the user's responsibility.

### Security
The manifest removes the INTERNET and AD_ID permissions, disables backups and cleartext
traffic, and keeps all data local. OCR frames are never persisted. MindScroll's own
package, enabled IME packages, and password nodes are skipped. Exports use a
non-exported FileProvider with a temporary read grant. A dedicated security reasoning pass
was performed during static review; remaining risks include the power of the accessibility
and usage-access permissions, sensitive text in user-requested exports, and the absence of
a runtime verification pass.

### Notes
- Collection starts OFF after onboarding consent.
- Watched apps default to YouTube, Instagram, TikTok (both packages), X, and Chrome;
  custom packages fall back to their package name because only the defaults are declared
  in `<queries>`.
- In-app counters are process-lifetime totals; Room rows are retained for 24 hours.
- The `CollectionService` uses `FOREGROUND_SERVICE_SPECIAL_USE` and the `ScreenOcrService`
  uses `FOREGROUND_SERVICE_MEDIA_PROJECTION`.
- Launcher icons remain the starter Android assets and were left untouched as out of scope.
- Known runtime risks: app-specific accessibility tree quality, `FLAG_SECURE` black OCR
  frames, OEM battery killers, Android 14 per-session capture consent, and delayed or
  missing UsageStats events.

---

## Execution — 2026-12-08 (static review follow-up)

### Type
FIX

### Change
Small static-review corrections were applied after the initial implementation entry. The
bottom navigation host now consumes the scaffold's window insets so screen content is not
double-inset; the ML Kit `Task` bridge in `ScreenOcrService` no longer attempts to resume
an already-cancelled continuation; a leftover unused constant was removed from
`DebugLog`; permission states are logged once at application start under `MS_PERM`; and
the root `.gitignore` now also ignores `app/build` and `.kotlin`.

### Scope
- `ui/MindScrollRoot.kt` — `consumeWindowInsets(padding)` on the `NavHost`.
- `collectors/ScreenOcrService.kt` — `isActive` guard in `awaitResult()`.
- `debug/DebugLog.kt` — removed unused `LOGCAT_PREFIX`.
- `MindScrollApp.kt` — call `Permissions.logPermissionStates(this)` at startup.
- `.gitignore` — added `app/build` and `.kotlin`.
- `README.md` — clarified the clear-data behavior and where export files are written.

### Status
Corrections completed statically. No build, lint, or runtime verification was performed.

### Testing
Not performed. Testing is the user's responsibility.

### Security
No security controls were weakened. The permission-state log line records granted/denied
booleans only, not tokens or user data.

### Notes
These edits are part of the same overall implementation effort; the previous entry was
preserved unchanged.

---

## Execution — 2026-12-08 (compile fixes)

### Type
FIX

### Change
Two Kotlin compilation errors reported by the first `:app:assembleDebug` run were fixed.
`ScreenOcrService.processLatestFrame` is now a `suspend` function so it can call the
`Task.awaitResult()` bridge; it is only invoked from the existing `serviceScope.launch`
capture loop. `ScrollWatcherService.recordScroll` now converts the platform's `Int`
scroll delta to `Float` before constructing `ScrollEvent`, matching the entity's
`scrollDeltaY: Float?` field.

### Scope
- `collectors/ScreenOcrService.kt` — `processLatestFrame` marked `suspend`.
- `collectors/ScrollWatcherService.kt` — `event.scrollDeltaY.toFloat()`.

### Status
Fixes applied statically. The build was not rerun by the agent.

### Testing
Not performed. Testing is the user's responsibility.

### Security
No behavior or security control changed; the edits are type/suspend-correctness only.

### Notes
The remaining build output (ML Kit symbol strip notice and the AD_ID removal warning) is
non-fatal and was not changed.

---

## Execution — 2026-12-09 (reels engine v0.2)

### Type
NEW FEATURE (with FIX follow-ups from static review)

### Change
The reels counting and dwell tracking feature described by the v0.2 specification has been
implemented. Stored timestamps now use wall-clock epoch milliseconds; in-process durations
use `SystemClock.elapsedRealtime()`. Instagram Reels mode is detected from visible
accessibility node IDs (`clips_media_component` and `like_button`), the nearest-to-centre
visible author is read from `clips_author_username`, and the reel identity key is
`author|likeCountText` with the raw like-count text (no normalisation). A new reel is
confirmed only when the key or scroll index changes and the candidate is stable for two
checks or 250 ms; the reel start is backdated to its first sighting. Comments sheets,
bounce-backs, and raw scroll events do not add reel counts, and exactly one raw
`ScrollEvent` is marked `countedAsReel` per confirmed reel (duplicate credits are
suppressed). Reels mode is exited and the current reel closed on mode-ID loss, foreground
loss, screen off, collection off, and service teardown. Sessions start on the first reel
after a gap of at least 60 s outside Reels mode and end after 60 s off; a long-press reset
starts a new in-memory session while keeping existing rows.

The floating overlay has moved out of `CollectionService` into a new plain-View
`ReelOverlayController` hosted by `ScrollWatcherService`. It defaults to
`TYPE_ACCESSIBILITY_OVERLAY` (no permission), optionally falls back to
`TYPE_APPLICATION_OVERLAY` only when the user enables it and holds the permission, uses
`FLAG_NOT_FOCUSABLE`, `FLAG_NOT_TOUCH_MODAL`, and `FLAG_LAYOUT_NO_LIMITS`, and supports
dragging with persisted position, tap expand/collapse with a 4 s auto-collapse, long-press
session reset with a toast, mood-based mascot/border colours, a 150 ms count pop, and a
Compact/Detailed setting. It is visible only while a watched app is foreground with Reels
mode active, or with the explicit "show always while a watched app is open" setting, and it
is removed on screen off, collection off, service unbind/destroy, or app change.

The data layer adds `ScrollEvent.countedAsReel`/`rawScrollSeq` and a `reel_views` entity
with the specified fields, plus insert, latest-N, session-count, today-count, retention,
and clear methods. JSON and CSV exports include reel rows and the new scroll columns. Room
was bumped to version 2 with an intentional destructive migration because version 1 stored
uptime-based `eventTime`; the data-loss behavior is documented.

A debug Reels bottom-navigation screen shows the session card, dwell/rate/quick-skip
metrics, mood, raw-events-to-reels ratio, manual ground-truth counter, and recent
`ReelView` rows. Status shows reels/overlay/session state and the overlay controls. Logs &
Export exposes Discovery Mode, which dumps visible nodes to `MS_R` every 2 s while
collection is on and a watched app is foreground. Reel lifecycle and overlay events are
logged under `MS_R`.

Static review follow-ups applied in this execution: the overlay's seven-flow `combine`
was split into nested typed combines; the raw-scroll ratio now reads
`ReelStats.sessionRawScrolls` instead of a package-filtered DB combine; `tick()` closes
Reels mode when collection is switched off without a further event; `resetSession()`
closes the in-flight reel against the old session and schedules session expiry when
outside Reels mode; window-content re-checks no longer credit a stale or already-credited
scroll sequence; system-UI windows are excluded from foreground changes; the overlay
position is clamped to the screen on drag; the class chip now has a tinted background;
border width and dwell formatting match the spec; and the overlay paint cache resets on
reattach.

### Scope
- `data/Entities.kt`, `data/MindScrollDao.kt`, `data/Repository.kt`,
  `data/MindScrollDatabase.kt` — epoch timestamps, reel entity/queries, Room v2.
- `data/WatchedApps.kt` — defaults are now YouTube and Instagram; stale TikTok/X/Chrome
  stored defaults are dropped.
- `reels/ReelModels.kt`, `reels/ReelsFingerprint.kt`, `reels/ReelTracker.kt` — new reels
  engine.
- `overlay/ReelOverlayController.kt` and brain drawables — new accessibility-hosted
  overlay.
- `collectors/ScrollWatcherService.kt` — epoch event storage, tracker/overlay hosting,
  screen receiver, Discovery Mode, foreground filtering.
- `collectors/CollectionService.kt` — overlay code removed.
- `MainActivity.kt` — foreground notification on resume.
- `ui/MindScrollViewModel.kt`, `ui/screens/ReelsScreen.kt`, `ui/screens/StatusScreen.kt`,
  `ui/screens/LogsExportScreen.kt`, `ui/MindScrollRoot.kt` — Reels screen, state exposure,
  overlay controls, Discovery toggle, `MS_R` filter.
- `debug/HealthState.kt`, `debug/Exporter.kt`, `util/AppPrefs.kt` — overlay health, reel
  exports, overlay/discovery preferences.
- `README.md` — setup, architecture, schema, test script, limitations.

### Status
Implementation and static-review corrections completed. No build, lint, type-check, or
runtime verification was performed by the agent.

### Testing
Not performed. Testing is the user's responsibility.

### Security
Reviewed the changed surfaces: accessibility overlay window flags and permission gating,
foreground/system-UI filtering, package allow-listing, Room parameterized queries, export
containment under the app cache plus FileProvider read grants, absence of `INTERNET`, and
the optional `SYSTEM_ALERT_WINDOW` fallback. No security controls were weakened and no new
network permission was added. The overlay is non-focusable, limited to watched-app
foregrounds, and removed on teardown. Discovery Mode intentionally writes visible screen
text (first 40 characters) to the local log under `MS_R`; it remains opt-in with an in-app
warning. Reel logs include public author/like-count text. These are local-only debug
surfaces; no credentials or secrets are logged.

### Notes
Instagram is the only package with a filled-in Reels fingerprint; YouTube Shorts and both
TikTok packages intentionally use empty placeholders and are not detected yet. Static
reasoning only: the exact Instagram accessibility tree, comments-sheet window behaviour,
and OEM power policies must be validated on a physical device with the 20-reel script in
the README. The destructive Room upgrade clears existing local rows by design. The overlay
rate displays an integer count per rolling 60 s window, not the fractional example in the
specification.



## Execution � 2026-12-09 08:12

### Type
UPDATE

### Change
Project subagent definitions were fixed so OpenCode discovers them: the three agent
files were moved from `.opencode/.agents/` to `.opencode/agents/` (the documented
discovery directory), the deprecated V1 `temperature` frontmatter field was removed
from each, and the permission action `bash` was renamed to the V2 action `shell`.
The `git-manager` agent keeps its explicit `edit`/`shell` allow rules; `reviewer` and
`explainer` keep their deny rules.

### Scope
- `.opencode/agents/reviewer.md` (moved + frontmatter fixed)
- `.opencode/agents/explainer.md` (moved + frontmatter fixed)
- `.opencode/agents/git-manager.md` (moved + frontmatter fixed)
- `.opencode/.agents/` directory removed (now empty)

### Status
Completed. Verified via `GET /api/agent?location[directory]=...` that `reviewer`,
`explainer`, and `git-manager` register as visible `subagent` agents with the expected
permission rules; server log confirmed `temperature` had been silently ignored as an
unsupported field before removal.

### Testing
Not performed. Testing is the user's responsibility.

### Security
The read-only reviewer keeps deny rules for `edit` and `shell`. No secrets or
credentials involved.

### Notes
No `opencode.json(c)` exists in this project or globally; all agent configuration is
file-based. If agent `temperature` sampling is required, it must be set on a model
variant instead, since V2 does not send per-agent request bodies to the model.

---

## Execution - 2026-12-09 (compile fix: StatusScreen import)

### Type
FIX

### Change
The first device build after the reels implementation reported four unresolved references
to `StatusRow` in `StatusScreen.kt`. `StatusRow` is a shared composable declared in
`com.dynobyte.mindscroll.ui.Components.kt` (package `com.dynobyte.mindscroll.ui`), while
`StatusScreen.kt` lives in `com.dynobyte.mindscroll.ui.screens`. Kotlin does not import
across packages automatically, and the screen's import list contained the other shared
components but not `StatusRow`. The missing import
`com.dynobyte.mindscroll.ui.StatusRow` was added.

### Scope
- `ui/screens/StatusScreen.kt` - added the missing `StatusRow` import.

### Status
Fix applied statically. No other shared-composable import gaps were found by a static scan
of the screen files.

### Testing
Not performed. Testing is the user's responsibility.

### Security
No behavior or security control changed; this is an import-only fix.

---

## Execution - 2026-12-09 (GitHub base app published)

### Type
UPDATE

### Change
The MindScroll base app has been published to the GitHub repository
`Phanivarma-hub/MindScroll`. The local project folder was initialized as its own Git
repository, the remote `origin` was added, and the application sources were committed on a
`feat/base-app` branch. Pull request #1 was opened against `main`, merged successfully
(merge commit `b549fc0`), and the merged feature branch was deleted from the remote. Build
outputs, IDE state, `local.properties`, and keystore material were confirmed to be excluded
before the commit.

### Scope
- Git repository initialized at the project root with `origin` pointing to
  `https://github.com/Phanivarma-hub/MindScroll.git`.
- Base app committed (83 files): `app/` sources, Gradle build files/wrapper, `README.md`,
  `AGENTS.md`, `.opencode/agents/`, and `graphify-out/`.
- Pull request #1 (`feat/base-app` to `main`) created and merged.
- This ledger entry added on `main` after the merge.

### Status
Completed. The repository now contains the base app on `main`; the local working tree is
clean and tracks `origin/main`.

### Testing
Not performed. Testing is the user's responsibility; no build, lint, test, or device run was
executed as part of this repository setup.

### Security
The staged file list was scanned before committing: no keystore files, `google-services.json`,
`.env` files, API keys, or tokens were present, and no match for common secret patterns was
found in the committed sources. `local.properties` (SDK path) and all build artifacts remain
gitignored. The GitHub token used for the pull request came from the local Git credential
manager and was never written to the repository or logs.

### Notes
The published GitHub repository already contained an Android `.gitignore`; that file is the
one now tracked on `main` and it covers Gradle, IDE, APK, and keystore artifacts. No source
files were modified for the publish step.