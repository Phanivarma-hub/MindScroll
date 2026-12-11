# MindScroll Base

MindScroll Base is a **local-only Android feasibility prototype** for observing short-form
scroll behaviour. It combines three collectors behind one master switch:

| Collector | Mechanism | What it records |
| --- | --- | --- |
| **A — Accessibility** | `AccessibilityService` | Scroll events, clicks, visible text snapshots, hashtags, caption candidates |
| **C — UsageStats** | `UsageStatsManager` polled every 5 s | Foreground sessions for watched apps, today's foreground totals |
| **B — Screen OCR** | `AccessibilityService.takeScreenshot()` + bundled ML Kit | On-device OCR lines from silent in-memory screenshots; frames are never saved |

Everything stays on the device. The app deliberately has **no `INTERNET` permission**, no
accounts, no analytics, and no cloud sync.

> **Status:** source-complete prototype. No Gradle build, lint run, unit test, or device run
> was performed while generating this project. See [Verification](#verification).

---

## Requirements

- Android Studio (Ladybug or newer recommended) with **JDK 17**
- Android SDK **34** (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`)
- Gradle **8.13** (the wrapper is committed)
- A physical device is strongly recommended. Emulators often have incomplete UsageStats
  and accessibility behaviour.
- Android 13+ needs the notification runtime permission. Auto-OCR needs Android 11 (API 30)
  or newer.

The project uses the committed Gradle wrapper, so a separate Gradle installation is not
required.

---

## Build and install

1. Open the project folder in Android Studio and let it sync, **or** create
   `local.properties` with your SDK path:

   ```properties
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```

   `local.properties` is machine-specific and must not be committed.

2. Build the debug APK:

   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```

   macOS/Linux:

   ```bash
   ./gradlew :app:assembleDebug
   ```

3. Install it:

   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

   Or press **Run** in Android Studio.

No signing configuration, Play Store listing, or network configuration is included.

---

## First-run setup

Tracking is **armed automatically** once consent is given and the accessibility service is
enabled. A master switch on **Status** pauses or resumes it.

1. **Onboarding consent** — read the summary, tick the checkbox, tap
   *I consent — continue to setup*.
2. **Accessibility service** — Status → *Accessibility service* → **Open** →
   *Downloaded apps* → **MindScroll Base collector** → enable. The Status row should turn
   green and say the service is connected.
3. **Usage access** — Status → *Usage access* → **Open** → find **MindScroll Base** and
   allow usage access. This is required for foreground sessions and today's totals.
4. **Notifications** — Status → *Notifications* → **Allow** on Android 13+. This is needed
   for the persistent collection notification.
5. **Display over other apps** *(optional fallback)* — the reel overlay uses the
   accessibility overlay window and needs no permission. Enable this only if you turn on the
   *System-window fallback* toggle on Status.
6. **Battery optimization** *(optional, recommended on OEM devices)* — set the app to
   **Unrestricted** so Android does not kill the collectors.
7. **Auto-OCR** — on by default. It uses silent accessibility screenshots, so there is no
   consent dialog and no screen-recording indicator.
8. **Nothing else to toggle** — tracking arms itself when the accessibility service binds.
   The persistent notification appears within about two seconds.

Watched apps are listed on Status. The defaults are **YouTube** and **Instagram**. TikTok,
X, and Chrome were removed from the defaults; custom packages can still be added, and their
labels fall back to the package name because Android 11+ package visibility only exposes the
defaults declared in `<queries>`.

---

## Screens

| Screen | Purpose |
| --- | --- |
| **Status** | Master switch, permission health, foreground app, counters, watched apps, reels engine state, overlay settings, OCR controls, capture pipeline status, debug actions |
| **Reels** | Current reel session card (count, dwell, reels/min, quick-skips, mood), manual ground-truth counter, raw-vs-counted ratio, latest reel views with per-reel `reelId` |
| **Live Feed** | Newest scroll/click/text/session/OCR/reel rows plus in-app errors; filter by type, expand a row, **Group by reel** toggle to see correlated events per session |
| **Text Inspector** | Latest accessibility snapshot and latest OCR snapshot for a selected watched app, now showing `reelId`, checkpoint index, and elapsed ms |
| **Sessions** | Today's UsageStats totals, per-app session/scroll/engagement counts, captured session rows |
| **Test Matrix** | 24-hour coverage table (Any, Scroll, Text, Caption, Hashtag, Engagement, OCR, Reels, OCR checkpoints) and the manual test checklist |
| **Logs & Export** | In-app log with tag filters, verbose toggle, Discovery Mode, JSON/CSV export, log sharing, clear actions |
| **Onboarding** | One-time consent gate before the main navigation is shown |

A persistent notification shows live counters while collection is on. The optional reel
overlay is a draggable cream pill with a small brain mascot and the session reel count;
tap it to expand dwell/rate details, long-press to reset the current session, and it hides
when the watched app leaves the foreground or the screen turns off.

---

## Architecture

```
Accessibility events ──► ScrollWatcherService (Director) ──► ReelTracker (stopwatch + reelId)
                                                │
                                                ├─► forced t=0 accessibility TextSnapshot
                                                │
                                                ├─► scroll/click/text tagged with reelId
                                                │
                                                └─► OcrCheckpointScheduler (Photographer)
                                                      │
                                                      └─► AccessibilityScreenshotOcr (one-shot capture)
                                                            │
                                                            └─► ML Kit → normalize/dedup → Repository

UsageStats events ─────► UsageCollector ──────────────────► Repository
                                                                    │
                                                                    ▼
                                                          Room (buffered channel)
                                                                    │
                                                                    ▼
                                                ViewModel StateFlows ──► Compose UI
```

### Package layout

```
com.dynobyte.mindscroll
├── MainActivity.kt              Single activity, edge-to-edge Compose host
├── MindScrollApp.kt             Initializes prefs, watched apps, labels, channels
├── collectors/
│   ├── ScrollWatcherService.kt  Accessibility collector (A), reel tracker host, overlay host
│   ├── UsageCollector.kt        UsageStats poller and session builder (C)
│   ├── AccessibilityScreenshotOcr.kt  takeScreenshot() + ML Kit OCR (B) — one-shot, checkpoint-driven
│   ├── CollectionService.kt     Foreground service + notification + UsageCollector host
│   └── ForegroundTracker.kt     Shared last-foreground package
├── reels/
│   ├── ReelsFingerprint.kt      Per-package view-id fingerprints (Instagram filled, YouTube/TikTok generic fallback)
│   ├── ReelModels.kt            CurrentReel, ReelStats, ReelLifecycleObserver, dwell classes
│   ├── ReelTracker.kt           Counting, dwell, sessions, engagement, metrics, Like guard
│   └── OcrCheckpointScheduler.kt Checkpoint schedule (600 ms / 15 s / 35 s / +20 s, max 10), fuzzy dedup
├── overlay/
│   └── ReelOverlayController.kt Accessibility/system floating cream pill (plain Views)
├── data/
│   ├── Entities.kt              Room entities, TextItem, JsonCodec (now with reelId, checkpointIndex, checkpointElapsedMs)
│   ├── MindScrollDao.kt         Queries and retention/clear transactions
│   ├── MindScrollDatabase.kt    Room database singleton (version 3, destructive upgrade)
│   ├── Repository.kt            Buffered writes, flows, retention loop
│   └── WatchedApps.kt           Default/custom watched package state
├── debug/
│   ├── DebugLog.kt              Logcat + 1,000-line in-app ring buffer
│   ├── Counters.kt              Live totals and per-minute counters (now with OCR dedup/empty/checkpoint)
│   ├── HealthState.kt           Service/OCR/overlay health flows
│   └── Exporter.kt              JSON/CSV/log files and share intents (now with correlation columns)
├── ui/
│   ├── MindScrollRoot.kt        Consent gate, bottom navigation, NavHost
│   ├── MindScrollViewModel.kt   State orchestration and simulated events
│   ├── Components.kt            Shared cards, badges, scaffolding
│   ├── FeedModels.kt            Feed/matrix UI models (now with REEL type)
│   ├── screens/                 Seven debug screens + onboarding
│   └── theme/                   Material 3 theme
└── util/
    ├── AppPrefs.kt              Consent, collection, overlay, discovery, verbose (OCR interval removed)
    ├── Permissions.kt           Permission checks and settings intents
    ├── PackageLabels.kt         Cached app labels with package-name fallback
    ├── NotificationChannels.kt  Collection and screen-capture channels
    └── TimeFormat.kt            Clock, duration, relative time helpers
```

### Room tables

| Table | Key fields |
| --- | --- |
| `scroll_events` | timestamp (epoch ms), package, gap since previous scroll, delta Y, from/to index, item count, `countedAsReel`, `rawScrollSeq`, **`reelId`** |
| `click_events` | timestamp, package, text/content description, view id, engagement flag, **`reelId`** |
| `text_snapshots` | timestamp, package, JSON text items, item count, SHA-256 hash, hashtags, caption, **`reelId`** |
| `app_sessions` | package, start/end, duration, `isWatched` |
| `ocr_snapshots` | timestamp, package, JSON lines, line count, processing time, bitmap size, **`reelId`**, **`checkpointIndex`**, **`checkpointElapsedMs`** |
| `reel_views` | package, reel key, author, epoch start/end, dwell ms + class, like count, index, direction, comments/engaged flags, session id, **`reelId`** |

Rows older than **24 hours** are deleted at startup and every 15 minutes. All writes go
through a 512-slot channel and are inserted in batches; a full queue drops the write and
increments the dropped counter.

**Upgrading to schema version 3 clears all existing local rows.** Version 1 stored
`AccessibilityEvent.eventTime`, which is uptime-based and cannot be translated to epoch time
after the fact; new rows use `System.currentTimeMillis()`. Exports keep working and now
include `reel_views` and the new correlation columns.

### Collector A details

- Only watched packages are recorded; MindScroll itself and enabled IME packages are skipped.
- Every persisted timestamp uses wall-clock epoch milliseconds
  (`System.currentTimeMillis()`). `SystemClock.elapsedRealtime()` is used only for in-process
  durations: scroll gaps, throttles, reel dwell, and session timers.
- Tree dumps are throttled to **one per package per second**, capped at **40 levels** and
  **600 nodes**.
- While Reels mode is active, the dump is scoped to the subtree of
  `clips_media_component`, so the Home feed and DM inbox that Instagram keeps mounted
  behind the player are not captured. Outside Reels mode the whole tree is dumped.
  If the scoped subtree yields no text at all, the dump falls back to the whole tree,
  so a layout change cannot stop text capture completely.
- Identical dumps are deduplicated by hash.
- Password nodes are skipped.
- Hashtags are extracted with `#[\p{L}\p{N}_]+`; the caption candidate is the longest text
  longer than 15 characters, ignoring strings that start with `Comment number is` or
  `Followed by`.
- A `TYPE_VIEW_SCROLLED` event records the gap since the previous scroll in the same package.

### Reels engine details

- Instagram Reels is detected only from **visible** accessibility nodes:
  `clips_media_component` + `like_button` must both be visible; the author comes from
  `clips_author_username` closest to the vertical screen centre, and the like count from
  `like_count`. Comments open when `layout_comment_thread_edittext_multiline` is visible.
- YouTube Shorts and both TikTok packages have **generic fallback fingerprints** with broad
  container IDs (e.g., `shorts_player_view`, `video_view`). Detection enables OCR checkpoint
  sessions but without per-reel author/like-count identity; these sessions use a synthetic
  `reelId = 0` and correlate OCR by time window only.
- A new reel is confirmed only when its `author|likeCountText` key changes and is stable for
  two checks or 250 ms; the start time is backdated to the first sighting.
- **Like jitter guard**: a like-count change of at most one for the same author does **not**
  split the reel. The existing reel's like count is updated in place, so
  `140947 → 140948 → 140947` stays one reel.
- Dwell classes: `SKIP < 2 s`, `GLANCE 2–5 s`, `WATCH 5–15 s`, `ENGAGED 15–60 s`,
  `LINGER > 60 s`. Quick-skip streak counts consecutive reels under 3 s.
- Reels mode ends when the fingerprint disappears, the foreground app changes, the screen
  turns off, collection is disabled, or the service unbinds. The current reel is closed and
  a reel session ends after 60 s outside Reels mode.
- Exactly one raw `ScrollEvent` per confirmed reel is marked `countedAsReel`; the UI shows
  raw scrolls vs counted reels.
- Discovery Mode dumps visible nodes every 2 s to Logcat tag `MS_R` (view id, class, first
  40 chars of text/description, bounds). It can expose on-screen text, so keep it off outside
  debugging.

### Capture pipeline (Collector A → Collector B)

1. **Reel confirmed** (`ReelTracker.onReelStarted`) — unique `reelId` assigned, stopwatch starts at first sighting (`startElapsed`).
2. **Forced t=0 accessibility snapshot** — bypasses the 1 s throttle once, timestamped at `reel.startEpoch`, tagged with `reelId`.
3. **OcrCheckpointScheduler attaches** — schedules checkpoints at 600 ms, 15 s, 35 s, then every 20 s (capped at 10 per reel).
4. **Comments sheet open** — stopwatch keeps running, but OCR checkpoints are skipped while open.
5. **Reel closed** (`ReelTracker.onReelClosed`) — all pending checkpoints cancelled immediately.
6. **AccessibilityScreenshotOcr.captureOneShot()** — takes one silent accessibility screenshot, crops status/nav bars, runs ML Kit, returns lines.
7. **Normalize & dedup** — lowercase, punctuation → space, collapse whitespace; token Jaccard ≥ 0.85 vs previous checkpoint for same `reelId` skips insert; empty lines skip insert.
8. **Insert `OcrSnapshot`** — with `reelId`, `checkpointIndex`, actual `checkpointElapsedMs`.
9. **Reel switch / app switch / screen off / tracking paused / auto-OCR off / service teardown** — all cancel pending checkpoints; in-flight ML Kit tasks re-validate state before insert.

### Collector B details

- Frames come from `AccessibilityService.takeScreenshot()` (API 30+), so no consent dialog
  and no screen-recording indicator appear.
- OCR runs **only at checkpoints** driven by `OcrCheckpointScheduler`; no blind interval timer.
- Status/navigation bar areas are cropped out, then the frame is downscaled to at most 720 px
  wide before recognition.
- The `HardwareBuffer` is closed and every bitmap is recycled after each frame. No image is
  written to disk.
- Android allows about one screenshot per second. A rate-limited frame
  (`ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT`) is skipped without an error.
- Below Android 11 the engine stays off and the Status row says so.

### Logging

Logcat tags: `MS_A`, `MS_C`, `MS_B`, `MS_DB`, `MS_UI`, `MS_PERM`, `MS_R`, `MS_OCR_SCHED`.

The same lines are mirrored into an in-app ring buffer (1,000 lines), visible on
**Logs & Export** with per-tag filters. Verbose per-node accessibility logging is available
in debug builds only. `MS_R` carries reel lifecycle lines: `MODE_ON/OFF`, `SESSION_START/END`,
`REEL_ENTER`, `REEL_CONFIRMED`, `REEL_CLOSE`, `REEL_REJECT`, `REEL_LIKE_GUARD`,
`REEL_COMMENTS_OPEN/CLOSED`, and `OVERLAY_SHOWN/HIDDEN/UPDATE`. `MS_OCR_SCHED` carries
checkpoint scheduling and capture lines.

---

## 20-reel counting test script (user-run)

Use a physical device with Instagram installed and Collection ON. Reels mode is detected
from visible node IDs, so the app must be showing the Reels player, not the Instagram feed.

| # | Action | Expected result |
| --- | --- | --- |
| 1 | Fresh install/upgrade. Grant Accessibility and Usage Access, enable Collection, enable the overlay on Status, open **Instagram Reels**. | Status shows **In reels mode: yes**; log shows `MODE_ON`, `SESSION_START`, `REEL_ENTER`, `REEL_CONFIRMED`. |
| 2 | Reset the ground-truth counter on the **Reels** screen. Wait for the first reel. | Overlay shows `1`; Reels card shows 1 reel, current author, session id, and **reelId**. |
| 3 | Swipe through 20 reels. Tap the manual **+1** once per reel you personally count. | Manual 20 vs app 20 ±1. Raw scroll events are visibly higher (roughly 40–60), not counted as reels. |
| 4 | Watch one reel for ~10 s, then swipe. | Expanded overlay shows `Last 9–11s` with a `WATCH` or `ENGAGED` class; the matching `reel_views` row shows the same dwell and class. |
| 5 | Open the comments sheet for several seconds, then close it. Then leave Instagram or turn the screen off. | Reel count does not change while comments are open (comments tag shows); `REEL_CLOSE` appears without a giant dwell, and `MODE_OFF` is logged. |
| 6 | Swipe up then back down once. Export JSON and CSV. | One FORWARD + one BACK transition, no duplicate rows; `reel_views` rows have epoch timestamps inside `app_sessions` ranges; CSV includes `reelId`, `checkpointIndex`, `checkpointElapsedMs`; overlay drag/tap/long-press/hide works; no `INTERNET` permission. |
| 7 | Tap Like on a reel, then swipe. | Like count increments but **no new reelId** is created (phantom-reel guard). |
| 8 | Keep Auto-OCR enabled on Status, stay in Instagram Reels for 30 s. | OCR checkpoints fire at ~0.6 s, 15 s, 35 s; Live Feed shows REEL + OCR rows grouped by reel; Text Inspector shows `reelId` and checkpoint metadata. |

If Reels mode never turns on, enable **Discovery Mode** on **Logs & Export**, open Instagram
Reels, and read the `MS_R` discovery dump: confirm the two mode IDs, author ID, like-count ID,
and comments ID are actually visible. YouTube and TikTok fingerprints are generic fallbacks
that enable OCR checkpoint sessions without per-reel identity.

---

## Troubleshooting

| Symptom | Likely cause | What to try |
| --- | --- | --- |
| Accessibility row is green but the service is "not connected" | Service enabled in settings but not bound, or killed by the OEM | Toggle the accessibility service off/on; reopen the app; check Logcat tag `MS_A`. |
| No scroll/click/text rows | Collection off, app not watched, or accessibility off | Confirm the master switch, the per-app toggle, and the accessibility service. Use **Simulate event** to test the pipeline. |
| Text snapshots are empty | The app exposes no text nodes (canvas/WebView/game), or the 1 s throttle suppressed the dump | Try a different screen in the app; check `MS_A` verbose logs in a debug build. |
| UsageStats totals are zero | Usage access not granted, or the OEM restricts usage stats | Re-grant usage access; open the watched app after granting; press **Refresh** on Sessions. |
| Sessions are missing or too long | UsageStats events are delayed, the app was not watched, or the screen was off | Sessions are only stored for watched apps; treat durations as approximate. |
| OCR is black or returns no text | `FLAG_SECURE` window, screen off, foreground app not watched, or non-Latin text | Try a non-secure app; keep the screen on; check the OCR status row; ML Kit's bundled model is Latin-only. |
| OCR stops by itself | Tracking was paused, the accessibility service was turned off, or the phone is below Android 11 | Resume tracking; re-enable the accessibility service; auto-OCR needs Android 11+. |
| Notification is missing on Android 13+ | `POST_NOTIFICATIONS` denied | Grant it on Status; the foreground service can still run while hidden, but Android may be less stable. |
| Collectors stop after a while | OEM battery optimisation or task removal | Set battery usage to **Unrestricted**; keep the persistent notification; reopen the app. |
| Custom package shows its package name | Android 11+ package visibility hides non-default apps | Expected. Only the packages declared in `<queries>` are visible; capture still works when the app is accessible. |
| Export/share fails | No share target, or the cache file was cleaned | Install a file manager/share target; export again; check FileProvider authority. |
| Build fails immediately | Wrong JDK, missing SDK 34, or no network for first dependency resolution | Use JDK 17, install SDK 34, and let Gradle sync with network access. |
| App installs but collectors do nothing on an emulator | Emulators often lack real UsageStats/accessibility behaviour | Use a physical device. |

---

## Privacy and security notes

- The manifest **removes** `android.permission.INTERNET` and the AD_ID permission, sets
  `usesCleartextTraffic="false"`, and disables backups/data transfer.
- OCR frames live only in memory. Outside the app's private database and preferences, the
  only files written are user-requested exports in the app cache, shared through a
  `FileProvider` with a temporary read grant.
- MindScroll's own package, enabled IME packages, and password nodes are skipped.
- Data is stored in a local Room database and `SharedPreferences`; it is deleted after 24
  hours. **Clear all data** deletes rows and the in-app log immediately.
- The accessibility and usage-access permissions are powerful. This is a feasibility
  prototype for sideloading/debug use, not a Play Store-ready product; accessibility and
  special-use foreground-service policies would need review before distribution.
- Exported files can contain sensitive on-screen text. Treat them accordingly; the share
  sheet hands a copy to whichever app you choose.

---

## Known limitations

- Accessibility tree quality varies by app; Compose, WebView, canvas, and game surfaces may
  expose little or no text.
- OCR uses the bundled ML Kit Latin recognizer on downscaled frames; small text and
  non-Latin scripts will be missed.
- `FLAG_SECURE` windows produce black frames by design.
- UsageStats session boundaries are approximate, and sessions are stored only for watched
  apps. Screen-off transitions may inflate a session.
- Reels detection is Instagram-only for per-reel identity; YouTube Shorts and TikTok use
  generic fallback fingerprints that enable OCR checkpoint sessions without author/like-count
  correlation.
- `toIndex` is not always present or unique, so direction falls back to FORWARD and a rapid
  index bounce can still produce a temporary pending candidate; the 2-check/250 ms rule
  suppresses most of it.
- If Accessibility cannot read the app's active window (some dialogs/IMEs), comments-open may
  only be noticed on the next window or scroll event rather than instantly.
- Switching the overlay window mode while it is visible takes effect on the next attach; the
  current window is not recreated in place.
- In-app counters are process-lifetime totals; the database totals and the 24-hour matrix
  are separate.
- The 24-hour and "today" windows are computed when the ViewModel is created. If the app
  stays open across midnight, restart it (or use the Refresh action on Sessions).
- Launcher icons are still the starter Android assets.
- No automated tests, baseline profiles, CI, or release signing are included.

---

## Verification

**No Gradle build, lint run, unit test, instrumentation test, or device run was performed
while generating this project.** The code was reviewed statically only, and compile/runtime
correctness is not claimed.

Testing is the user's responsibility. Suggested commands:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:lintDebug
```

Then run the 20-reel counting script above on a physical device.