# Build Prompt — MindScroll nudge + recommendation system

Copy this whole file into a new chat with another AI or hand it to another engineer.
It is self-contained. It assumes the repo `MindScroll` as it exists on 2026-12-10.

---

## PROMPT START

You are the engineer who will implement the nudge and recommendation system in the
MindScroll Android app. Read this entire brief before you touch a file. Follow it
exactly. Where it says "do not", do not.

### 0. Project facts you must respect

- Android app, Kotlin, Jetpack Compose UI, Room database (currently version 3).
- The app is **local-only**. It must never gain the `INTERNET` permission. The manifest
  already says this. Do not add it, not even for analytics.
- The app has no backend. All learning happens on the device.
- Existing packages:
  `com.dynobyte.mindscroll.reels`, `.data`, `.overlay`, `.collectors`, `.debug`, `.ui`, `.util`.
- Existing classes you will build on, do not rewrite:
  - `reels/ReelTracker.kt` — object, StateFlows, reel state machine, `reelId`
  - `reels/ReelModels.kt` — `CurrentReel`, `ReelStats`, `ReelLifecycleObserver`, `DwellClasses`
  - `reels/OcrCheckpointScheduler.kt` — OCR at 0.6 s, 15 s, 35 s, then every 20 s, max 10
  - `data/Entities.kt` — `ReelView`, `OcrSnapshot`, `JsonCodec.decodeLines`
  - `data/MindScrollDao.kt`, `data/MindScrollDatabase.kt`, `data/Repository.kt`
  - `overlay/ReelOverlayController.kt` — floating card pattern to copy
  - `collectors/ScrollWatcherService.kt` — hosts the observers
  - `debug/Exporter.kt` — export format
- Dependencies: do **not** add any. Use the Kotlin standard library, Room, coroutines
  and the Android framework. No ML runtime, no ONNX, no TensorFlow.
- Do not run or claim tests. The user tests. You may write test cases as text.
- `graphify-out/GRAPH_REPORT.MD` is append-only. Add one entry at the end when done.

### 1. Goal

For every reel the user sees:

1. **Understand it** from the OCR text that already exists for that `reelId`.
2. **Decide if the user is doomscrolling** from dwell behaviour only.
3. **Offer exactly one tap** that does something useful, or nothing.

"Useful" means an action that opens something (`ACTION_VIEW`) or saves it locally.
Not advice. Not a lecture. Not a score.

### 2. Measured facts behind the design

These come from 620 labelled reels, 3 users, 6 exports:

| Fact | Value | Consequence for you |
|---|---|---|
| Reels with an author | 100% | author is the safe default action |
| Reels with a topic word | 36% | never require a topic to show a card |
| Words per reel after cleaning | 4.4 | keep the cleaner cheap |
| Learned filler F1 | 0.62 at threshold 0.5 | reproduce these weights, do not retune blindly |
| Nudge detector LOUO accuracy | 91.7% | use the shipped coefficients |
| Baseline (always doom) | 80.3% | do not report accuracy without this baseline |
| Clean + filler cost | 24.1 µs/reel | budget is generous; keep it simple |
| Nudge decision cost | 0.60 µs | do not optimise it |

Full plan: `docs/NUDGE_PLAN.md`. UML: `docs/SYSTEM_UML.md`. Read both.

### 3. What to build, in five separate changes

Do not merge these into one commit. Each must leave the app buildable.

#### Step 1 — Digest and cleaner (no UI)

New package `com.dynobyte.mindscroll.understand`.

```kotlin
data class ReelDigest(
    val reelId: Long,
    val author: String,
    val topic: String?,
    val topicConfidence: Float,
    val place: String?,
    val hashtags: List<String>,
    val topPhrases: List<String>,
    val wantedWeight: Float,
    val rawWordCount: Int,
    val keptWordCount: Int
)

data class CleanResult(
    val words: List<String>,
    val dropped: Map<String, Int>
)
```

`TextCleaner.clean(raw: List<String>, author: String): CleanResult` applies, in order:

1. lowercase, keep letters only, length ≥ 3
2. drop tokens present in the author string
3. drop `UI_BLACKLIST` (port from `tools/mslib.py`, including the Telugu/Hindi grammar list
   and the generic list — this is the one-time seed)
4. drop a word that appears on ≥ 25% of **this user's** reels and is not in `LEXICON`
5. repair OCR typos: edit distance ≤ 1 against a `LEXICON` word of length ≥ 6
6. drop words seen on only one reel (`df < 2`)
7. drop words where `FillerScorer.score(word) < 0.5f`

Port `LEXICON`, `UI_BLACKLIST`, `WORD_TO_CATEGORIES` from `tools/mslib.py` unchanged.

`FillerScorer` holds 10 floats (bias + 9 weights), mean and std. Features, in this order:
`spread_reels, spread_users, author_spread, stay_lift, skip_lift, pair_pmi, pair_repeat,
partner_breadth, log_len`.

Initialisation: read `analysis/learn_report.json` from the repo and hardcode its
`weights` and `norm` values as defaults. If those values are absent, ship the honest
fallback: classify nothing as filler (return 1.0) until the first on-device refit.
Never ship a guessed weight.

`DigestBuilder : ReelLifecycleObserver`:
- on `onReelClosed`, load `ocr_snapshots` where `reelId = reel.reelId`
- decode with `JsonCodec.decodeLines`, de-duplicate identical lines (the Python cleaner
  does this; a line repeated across checkpoints must count once)
- clean, then pick `topic` = most frequent `LEXICON` word, with confidence
  `keptWordCount / rawWordCount` clipped to 0.1..1.0
- `place` = first token in the `PLACES` set from `tools/02_mine.py`
- `wantedWeight` = 0 if `dwellMs < 2000 && clicks == 0`, else
  `1 + ln(1 + dwellMs/5000) + 2*clicks`, plus 1 when comments were opened
- persist to `reel_digest`

Room: add `reel_digest(id, reelId, packageName, topic, topicConfidence, author, place,
hashtags, topPhrases, wantedWeight, rawWords, keptWords, createdAt)`. Version 3 → 4,
additive only, no `fallbackToDestructiveMigration`.

Completion condition: for the 6 exports, digests built on device match the phrases in
`analysis/report.md` (`avengers doomsday`, `linux architecture`, `winter choir`,
`burgerguy woodman`, `bhimavaram chicken`, `spotify twin`, `dress nice`).

#### Step 2 — Nudge detector and card

New package `com.dynobyte.mindscroll.decide`, file `NudgeDetector.kt`.

Features per closed reel, over a 15-reel rolling window:
`median dwell (s)`, `share dwell < 2000 ms`, `share dwell ≥ 5000 ms`,
`rpm = 15 / windowMinutes`.

Per-user baseline: EWMA mean and variance, `alpha = 0.05`, needs 40 reels.
Before 40 reels use:

```text
mu = [1.325, 0.413, 0.267, 20.65]
sd = [0.496, 0.242, 0.208, 21.19]
```

Model (do not change these numbers):

```text
z = 6.569 - 0.431*zMed - 5.637*zSkip - 4.988*zWatch + 2.485*zRpm
p = 1 / (1 + exp(-z))
```

State machine:

- `CALM` → `WATCHING` when `p ≥ 0.65` on 2 consecutive reels
- `WATCHING` → `CALM` when `p ≤ 0.45` on 3 consecutive reels
- `WATCHING` → `NUDGE_SHOWN` only when guards pass
- guards: ≥ 8 reels this session, session age ≥ 60 s, comments closed,
  ≤ 3 nudges this session, ≥ 20 min since the last dismiss, app is a watched app

`GuidanceCardController` in `overlay`:
- reuse the `TYPE_ACCESSIBILITY_OVERLAY` window pattern from `ReelOverlayController`
- one line of context, one primary button, one dismiss
- never show a nudge card and an action card at the same time
- auto-dismiss after 8 s, no sound, no vibration

Persist `nudge_event(id, sessionId, atEpoch, p, shown, dismissed, acted, modelVersion)`.

Completion condition: replay the 6 exports' dwell sequences through the detector. All
3 DOOMED sessions reach `WATCHING`; all 3 ENGAGED sessions do not. This is an
in-sample check; say so in the report.

#### Step 3 — Action ranker and launcher

`ActionRanker` in `decide`, LinUCB, 6 arms:
`OPEN_AUTHOR, SEARCH_TOPIC_YOUTUBE, MAPS_PLACE, OPEN_HASHTAG, SAVE_LOCAL, DO_NOTHING`.

Context `x` (8 floats): `[1, topicConfidence, wantedWeight/3, sessionDepth/15,
nudgeP, doomFlag, eligibleCount/5, daypart/4]`.
`daypart` = hour/6 (0..3).

Per arm: `A = 1.0*I`, `b = 0`, `score = theta·x + 0.6*sqrt(xᵀ A⁻¹ x)`.

Eligibility before scoring:
- `OPEN_AUTHOR` needs a non-blank author
- `SEARCH_TOPIC_YOUTUBE` needs a topic
- `MAPS_PLACE` needs a place
- `OPEN_HASHTAG` needs a hashtag
- `SAVE_LOCAL` always eligible
- `DO_NOTHING` always eligible

Show the best arm only if it beats `DO_NOTHING` by ≥ 0.15. Otherwise show nothing.

URI templates (build them, do not hardcode user data into a URL you log):
- author: `https://www.instagram.com/{author}/`
- topic: `https://www.youtube.com/results?search_query={topic}`
- place: `geo:0,0?q={place}`
- hashtag: `https://www.instagram.com/explore/tags/{tag}/`

`ActionLauncher.launch(uri)` uses `Intent(Intent.ACTION_VIEW, Uri.parse(uri))` with
`FLAG_ACTIVITY_NEW_TASK`. It must be called **only** from the card's tap listener.
No automatic open, no auto-open after a delay, no open on dwell. Encode with
`Uri.encode`. Catch `ActivityNotFoundException` and show a Toast.

Update with Sherman–Morrison:

```text
A⁻¹ ← A⁻¹ − (A⁻¹ x xᵀ A⁻¹) / (1 + xᵀ A⁻¹ x)
b   ← b + r*x
```

Persist `action_event(id, reelId, arm, shownAt, tappedAt, returnDwellMs, reward,
modelVersion)`.

Completion condition: no code path reaches `ActionLauncher` without a tap. Check by
searching every call site.

#### Step 4 — Learning loop

`RewardTracker`: tap = +0.3; return dwell ≥ 8 s = +1.0; return dwell < 2 s = −0.5;
no tap within 15 s = 0; discount 0.9.

`ModelTrainer`:
- runs every 20 sessions or 200 reels, and nightly when charging + idle
- refits `FillerScorer` with logistic regression, 300 mini-batch steps, learning rate 0.6,
  class weights balanced, labels = seed list only (weak labels)
- updates detector EWMA and variance; never changes the 4 coefficients on device
- **floor rule:** a word with `df < 5` is never given the `filler` decision
- writes a new `model_state` version and keeps the previous one
- rollback if the local tap rate drops 20% over 14 days

`word_stat(word PK, df, stayHits, skipHits, users, firstSeen, lastSeen, score,
decision, modelVersion)`, updated per reel, pruned after 90 days unused.

No network call anywhere. No upload. Export only through the existing user-triggered
`Exporter`.

#### Step 5 — Debug screen and export

Add a calibration section to the existing debug UI: current `p`, state, per-arm scores,
last 10 `action_event` rewards, model version, samples. Extend `Exporter` with
`reel_digest`, `action_event`, `model_state`.

### 4. Constants you must not "improve"

| Name | Value |
|---|---|
| SKIP threshold | 2000 ms |
| WATCH threshold | 5000 ms |
| Window | 15 reels |
| EWMA alpha | 0.05 |
| Cold-start reels | 40 |
| Nudge enter | 0.65 × 2 reels |
| Nudge exit | 0.45 × 3 reels |
| Nudge cap | 3 per session |
| Cooldown | 20 min |
| Filler threshold | 0.5 |
| Filler refit steps | 300 |
| Bandit alpha | 0.6 |
| Bandit ridge | 1.0 |
| Quiet margin | 0.15 |
| Reward | +0.3 tap, +1.0 stay, −0.5 bounce |
| Card caps | 5 per session, 30 min per author+arm |

If you believe a constant is wrong, stop and ask. Do not tune it to make a demo look good.

### 5. Non-goals

- No cloud, no account, no sync, no analytics.
- No new dependency.
- No change to OCR scheduling or screenshot capture.
- No change to the existing overlay counter, except sharing its window pattern.
- No ML model file. 10 floats and 6 arms are enough.
- No new screens beyond the calibration section.

### 6. Definition of done

- `./gradlew :app:assembleDebug` passes (user runs it; you do not claim it passed).
- No `INTERNET` permission in the merged manifest.
- One tap maximum per card; every URL behind `ACTION_VIEW` and a user tap.
- Room migration 3 → 4 compiles and is additive.
- The 7 clean phrases from Step 1 appear in the debug screen.
- `docs/SYSTEM_UML.md` still matches the code; update it if a name changed.
- `graphify-out/GRAPH_REPORT.MD` has one appended entry (date, type, files, status,
  testing note, security note).

### 7. Suggested test cases for the user (write them, do not run them)

1. Cleaner: a word repeated on 3 checkpoints of one reel counts once.
2. Cleaner: Telugu grammar word `anthey` is dropped.
3. Cleaner: `avngers` (typo) repairs to `avengers`.
4. Filler: a word with `df = 3` is never returned as filler.
5. Detector: 10 reels of 1.5 s each → `p ≥ 0.65`.
6. Detector: 10 reels of 20 s each → `p ≤ 0.45`.
7. Detector: 4 reels only → no nudge (session minimum).
8. Ranker: no author, no topic, no place, no tag → best eligible is `SAVE_LOCAL` or
   `DO_NOTHING`; if quiet margin wins, no card.
9. Launcher: called without a tap → cannot happen; verify by call-site search.
10. Reward: tap then 1 s return → −0.5, not +1.0.

### 8. Report format when you finish

For each of the five steps: DONE / PARTIAL / NOT DONE, and why. Then:

- files changed
- what you verified by reading code only
- what you could not verify
- suggested commit message (do not commit)
- suggested test command (do not run)

## PROMPT END
