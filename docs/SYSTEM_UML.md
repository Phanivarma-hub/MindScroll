# MindScroll — UML

Date: 2026-12-10. Design only. Existing classes are marked **(exists)**. New classes are proposals.

If your viewer does not draw Mermaid, read the ASCII map in §1 first. It shows the same thing.

---

## 1. ASCII map (always readable)

```text
                    ┌─────────────────────────────┐
                    │   AccessibilityService      │
                    │   ScrollWatcherService      │
                    └──────────────┬──────────────┘
                                   │ scroll / node tree
                                   ▼
┌───────────────────────────────────────────────────────────────┐
│  reels                                                        │
│  ReelTracker (object)  ──emits──▶  ReelStats (StateFlow)      │
│        │                                                      │
│        ├── currentReel: CurrentReel                           │
│        └── observers: ReelLifecycleObserver                   │
│                     ├── OcrCheckpointScheduler (exists)       │
│                     ├── DigestBuilder (new)                   │
│                     └── GuidanceCoordinator (new)             │
└───────────────┬───────────────────────────┬───────────────────┘
                │ OCR lines                 │ dwell + clicks
                ▼                           ▼
┌───────────────────────────┐   ┌───────────────────────────────┐
│ understand                │   │ decide                          │
│ TextCleaner               │   │ NudgeDetector → NudgeState      │
│ FillerScorer              │   │ ActionRanker (LinUCB)           │
│ WordStatsStore            │   │ GuidanceCoordinator             │
│ DigestBuilder → ReelDigest│   │ ActionLauncher                  │
└──────────┬────────────────┘   └──────────┬────────────────────┘
           │ topic / author / place         │ one Action or none
           ▼                                ▼
┌───────────────────────────────────────────────────────────────┐
│  act                                                          │
│  GuidanceCardController (overlay, 1 action + 1 dismiss)       │
│  ActionLauncher (Intent.ACTION_VIEW, tap only)                │
└──────────────┬────────────────────────────────────────────────┘
               │ tap / return dwell
               ▼
┌───────────────────────────────────────────────────────────────┐
│  learn                                                        │
│  RewardTracker → ActionRanker.update()                        │
│  ModelTrainer (every 20 sessions / 200 reels / nightly)       │
│  MaintenanceRuntime (charging + idle gate)                    │
└──────────────┬────────────────────────────────────────────────┘
               ▼
┌───────────────────────────────────────────────────────────────┐
│  data (Room v4)                                               │
│  reel_digest · word_stat · word_author · word_pair            │
│  nudge_event · action_event · saved_reel · model_state        │
│  (existing: reel_views, ocr_snapshots, ...)                   │
└───────────────────────────────────────────────────────────────┘
```

---

## 2. Class diagram

```mermaid
classDiagram
    direction LR

    namespace reels {
        class ReelTracker {
            <<object, exists>>
            +stats: StateFlow~ReelStats~
            +currentReel: CurrentReel?
            +addObserver(o: ReelLifecycleObserver)
            +removeObserver(o: ReelLifecycleObserver)
            +resetSession()
        }
        class CurrentReel {
            <<exists>>
            +packageName: String
            +key: String
            +author: String
            +reelId: Long
            +startEpoch: Long
            +commentsOpen: Boolean
            +clickCount: Int
        }
        class ReelStats {
            <<exists>>
            +sessionCount: Int
            +medianDwellMs: Long?
            +reelsPerMinute: Int
            +mood: ReelMood
            +commentsOpen: Boolean
            +sessionId: Long?
            +sessionElapsedMs: Long
        }
        class ReelLifecycleObserver {
            <<interface, exists>>
            +onReelStarted(reel: CurrentReel)
            +onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String)
            +onReelCommentsOpened(reel: CurrentReel)
            +onReelCommentsClosed(reel: CurrentReel)
            +updateStats(stats: ReelStats)
        }
        class OcrCheckpointScheduler {
            <<exists>>
            -capturer: OcrCapturer
            -repository: Repository
        }
    }

    namespace understand {
        class DigestBuilder {
            +onReelClosed(reel, dwellMs, reason)
            +buildDigestFromLines(...): ReelDigest
            -persist(digest: ReelDigest)
        }
        class TextCleaner {
            +clean(raw: List~String~, author: String): CleanResult
            -stage1Lowercase(words)
            -stage2AuthorTokens(words, author)
            -stage3UiBlacklist(words)
            -stage4CorpusStop(words, userReels)
            -stage5Typos(words)
            -stage6LowDf(words)
            -stage7Filler(words)
        }
        class CleanResult {
            +words: List~String~
        }
        class FillerScorer {
            -weights: FloatArray
            -mu: FloatArray
            -sd: FloatArray
            -version: Int
            +score(features: FloatArray): Float
            +isFiller(word: String): Boolean
            +featureValues(word: String): FloatArray
            +applyModel(model: Model)
            +currentModel(): Model
        }
        class Model {
            +version: Int
            +weights: FloatArray
            +mu: FloatArray
            +sd: FloatArray
            +samples: Int
            +updatedAt: Long
        }
        class WordStatsStore {
            +recordReel(tokens, author, dwellMs, clickCount, user, atEpoch)
            +featureValues(word): FloatArray
            +isFiller(word): Boolean
            +trainingRows(): List~Pair~
            +persist()
            +prune()
        }
        class ReelDigest {
            +reelId: Long
            +author: String
            +topic: String?
            +topicConfidence: Float
            +place: String?
            +hashtags: List~String~
            +topPhrases: List~String~
            +wantedWeight: Float
            +cleanedWords: List~String~
        }
    }

    namespace decide {
        class NudgeDetector {
            -window: ArrayDeque~WindowItem~
            -mu: FloatArray
            -variance: FloatArray
            -baselineCount: Int
            -state: NudgeState
            -nudgesShown: Int
            -lastDismissEpoch: Long?
            +ingest(dwellMs, endEpoch, facts): NudgeUpdate
            +markCardShown()
            +resolveCard(atEpoch)
            +snapshot(): Snapshot
            +restore(json: String)
            +modelState(): ModelStateEntity
        }
        class NudgeUpdate {
            +p: Float
            +state: NudgeState
            +nudgeDue: Boolean
            +contextLine: String
            +features: NudgeFeatures
            +coldStart: Boolean
            +modelVersion: Int
        }
        class NudgeFeatures {
            +medianDwellS: Float
            +skipShare: Float
            +watchShare: Float
            +reelsPerMinute: Float
            +sessionReelCount: Int
            +windowSize: Int
        }
        class ActionRanker {
            -arms: Map~ActionArm, ArmState~
            -explored: Set~ActionArm~
            -lastShown: Map~String, Long~
            +rank(digest, context, canShow): RankResult
            +update(arm, x, reward)
            +markShown(arm, author, sessionId, atEpoch)
            +canShow(arm, author, sessionId, atEpoch): Boolean
            +onSession(sessionId)
            +snapshot(): Snapshot
            +restore(json: String)
            +modelState(): ModelStateEntity
        }
        class ArmState {
            +aInv: Array~FloatArray~
            +b: FloatArray
        }
        class RankResult {
            +chosen: ActionArm?
            +explore: Boolean
            +scores: Map~ActionArm, Float~
            +eligible: Set~ActionArm~
            +features: FloatArray
        }
        class ActionContext {
            +topicConfidence: Float
            +wantedWeight: Float
            +sessionDepth: Int
            +nudgeP: Float
            +doomFlag: Boolean
            +daypart: Int
        }
        class ActionArm {
            <<enumeration>>
            OPEN_AUTHOR
            SEARCH_TOPIC_YOUTUBE
            MAPS_PLACE
            OPEN_HASHTAG
            SAVE_LOCAL
            DO_NOTHING
        }
        class NudgeState {
            <<enumeration>>
            CALM
            WATCHING
            NUDGE_SHOWN
        }
        class GuidanceCoordinator {
            +onCloseStarted(reel, dwellMs, reason, atEpoch)
            +onDigestReady(reel, dwellMs, digest, atEpoch)
            +onReelClosed(reel, dwellMs, reason)
            -onCardAction(handle)
            -onCardDismiss(handle)
            -onRewardSettled(settlement)
            -saveLocal(handle)
        }
        class ActionLauncher {
            +launch(uri: String): Boolean
        }
    }

    namespace act {
        class GuidanceCardController {
            +show(contextLine, actionLabel, onAction, onDismiss): Boolean
            +hide()
            +detach()
        }
    }

    namespace learn {
        class RewardTracker {
            +onCardShown(actionEventId, arm, features, atEpoch)
            +onCardTapped(atEpoch, expectsReturn)
            +onCardResolvedWithoutTap()
            +onReelClosed(reelStartEpoch, dwellMs)
            +shutdown()
        }
        class RewardSettlement {
            +actionEventId: Long
            +arm: ActionArm
            +features: FloatArray
            +reward: Float
            +returnDwellMs: Long?
            +tapped: Boolean
        }
        class ModelTrainer {
            +onSessionSeen(sessionId)
            +afterReelClosed()
            +requestNightly()
            +ensureLoaded()
        }
        class MaintenanceRuntime {
            +attach(trainer: ModelTrainer)
            +detach(trainer: ModelTrainer)
            +onCollectionTick(context: Context)
        }
    }

    namespace data {
        class Repository {
            <<exists>>
            +insertReelDigest(digest)
            +insertActionEvent(event)
            +insertNudgeEvent(event)
            +insertSavedReel(reel)
            +upsertModelState(state)
            +getModelState(key): ModelStateEntity?
            +getAllModelStates(): List~ModelStateEntity~
            +observeRecentReelDigests(limit): Flow~List~
            +observeRecentActionEvents(limit): Flow~List~
            +observeRecentWordStats(limit): Flow~List~
            +observeRecentWordAuthors(limit): Flow~List~
            +observeRecentWordPairs(limit): Flow~List~
            +observeRecentSavedReels(limit): Flow~List~
        }
        class MindScrollDao {
            <<exists>>
        }
        class ReelDigestEntity {
            +reelId: Long
            +packageName: String
            +author: String
            +topic: String?
            +place: String?
            +hashtagsJson: String
            +topPhrasesJson: String
            +wantedWeight: Float
            +topicConfidence: Float
            +cleanedWordsJson: String
            +modelVersion: Int
            +createdAt: Long
        }
        class WordStatEntity {
            +word: String
            +df: Int
            +stayHits: Int
            +skipHits: Int
            +users: Int
            +firstSeen: Long
            +lastSeen: Long
            +score: Float
            +decision: String
            +modelVersion: Int
        }
        class WordAuthorEntity {
            +word: String
            +author: String
            +count: Int
        }
        class WordPairEntity {
            +word: String
            +pairWord: String
            +count: Int
        }
        class ActionEventEntity {
            +id: Long
            +reelId: Long
            +arm: String
            +shownAt: Long
            +tappedAt: Long?
            +returnDwellMs: Long?
            +reward: Float
            +modelVersion: Int
        }
        class NudgeEventEntity {
            +id: Long
            +sessionId: Long
            +atEpoch: Long
            +p: Float
            +shown: Boolean
            +dismissed: Boolean
            +acted: Boolean
            +modelVersion: Int
        }
        class SavedReelEntity {
            +id: Long
            +reelId: Long
            +packageName: String
            +author: String
            +topic: String?
            +topPhrasesJson: String
            +savedAt: Long
        }
        class ModelStateEntity {
            +key: String
            +version: Int
            +weightsJson: String
            +muJson: String
            +sdJson: String
            +banditJson: String
            +samples: Int
            +updatedAt: Long
            +prevWeightsJson: String?
        }
    }

    namespace debug {
        class IntelligenceState {
            <<object>>
            +debug: StateFlow~IntelligenceDebug~
            +update(fn)
        }
        class IntelligenceDebug {
            +p: Float
            +state: String
            +contextLine: String
            +armScores: Map~String, Float~
            +chosenArm: String?
            +exploredArms: Set~String~
            +detectorVersion: Int
            +fillerVersion: Int
            +fillerSamples: Int
            +sessionId: Long
            +sessionReels: Int
            +nudgesThisSession: Int
            +updatedAt: Long
        }
        class DatasetReplay {
            <<object>>
            +run(jsonl: String): ReplaySummary
        }
        class ReplaySummary {
            +rows: Int
            +skippedLines: Int
            +users: List~String~
            +topPhrasesByUser: Map~String, List~String~~
            +sessions: List~ReplaySession~
            +doomedWatching: Int
            +engagedWatching: Int
        }
        class ReplaySession {
            +file: String
            +user: String
            +label: String
            +reels: Int
            +reachedWatching: Boolean
            +maxP: Float
            +finalState: String
            +nudgesDue: Int
        }
    }

    ReelTracker --> CurrentReel
    ReelTracker --> ReelStats
    ReelTracker o-- ReelLifecycleObserver
    ReelLifecycleObserver <|.. OcrCheckpointScheduler
    ReelLifecycleObserver <|.. DigestBuilder
    ReelLifecycleObserver <|.. GuidanceCoordinator

    DigestBuilder --> TextCleaner
    TextCleaner --> FillerScorer
    DigestBuilder --> WordStatsStore
    DigestBuilder ..> ReelDigest

    NudgeDetector --> NudgeFeatures
    NudgeDetector --> NudgeState
    ActionRanker --> ArmState
    ActionRanker ..> RankResult
    ActionRanker ..> ActionContext
    RankResult --> ActionArm
    ActionContext --> ActionArm
    ReelDigest --> ActionRanker
    GuidanceCoordinator --> DigestBuilder
    GuidanceCoordinator --> NudgeDetector
    GuidanceCoordinator --> ActionRanker
    GuidanceCoordinator --> RewardTracker
    GuidanceCoordinator --> ModelTrainer
    GuidanceCoordinator --> GuidanceCardController
    GuidanceCoordinator --> ActionLauncher

    GuidanceCardController ..> ActionArm
    GuidanceCardController --> ActionLauncher

    RewardTracker ..> RewardSettlement
    RewardTracker --> ActionRanker
    ModelTrainer --> FillerScorer
    ModelTrainer --> NudgeDetector
    ModelTrainer --> ActionRanker
    MaintenanceRuntime ..> ModelTrainer

    DigestBuilder --> Repository
    GuidanceCoordinator --> Repository
    ModelTrainer --> Repository
    Repository --> MindScrollDao
    MindScrollDao --> ReelDigestEntity
    MindScrollDao --> WordStatEntity
    MindScrollDao --> WordAuthorEntity
    MindScrollDao --> WordPairEntity
    MindScrollDao --> ActionEventEntity
    MindScrollDao --> NudgeEventEntity
    MindScrollDao --> SavedReelEntity
    MindScrollDao --> ModelStateEntity

    IntelligenceState ..> IntelligenceDebug
    DatasetReplay --> NudgeDetector
    DatasetReplay ..> ReplaySummary
```

---

## 3. Nudge state machine

```mermaid
stateDiagram-v2
    [*] --> CALM
    CALM --> WATCHING: p >= 0.65 on 2 reels
    WATCHING --> CALM: p <= 0.45 on 3 reels
    WATCHING --> NUDGE_SHOWN: guards pass and cap < 3
    NUDGE_SHOWN --> CALM: dismiss or tap, cooldown 20 min
    NUDGE_SHOWN --> WATCHING: cooldown ends, p still high
    note right of WATCHING
        guards: session reels >= 8,
        session age >= 60 s,
        comments closed
    end note
```

---

## 4. Sequence — one reel, end to end

```mermaid
sequenceDiagram
    autonumber
    participant S as ScrollWatcherService
    participant T as ReelTracker
    participant O as OcrCheckpointScheduler
    participant D as DigestBuilder
    participant G as GuidanceCoordinator
    participant N as NudgeDetector
    participant R as ActionRanker
    participant C as GuidanceCardController
    participant L as ActionLauncher
    participant W as RewardTracker

    S->>T: node tree change
    T->>T: confirm reel, start dwell timer
    T-->>O: onReelStarted
    O->>O: OCR at 0.6 s / 15 s / 35 s
    S->>T: next reel
    T->>T: close reel, dwellMs
    T-->>D: onReelClosed
    T-->>G: onReelClosed (captures session facts)
    T-->>G: onCloseStarted

    G->>N: ingest(dwellMs, endEpoch, facts)
    N-->>G: NudgeUpdate (p, state, nudgeDue)

    alt nudgeDue
        D->>D: clean OCR, score filler, build digest
        D->>D: persist reel_digest
        D-->>G: onDigestReady(reel, dwellMs, digest, atEpoch)
        G->>R: rank(digest, context, canShow)
        R-->>G: RankResult (chosen arm, explore, scores)

        alt chosen != null
            G->>DB: insert action_event (shownAt, reward=0)
            G->>C: show(contextLine, actionLabel)
            C-->>G: shown = true
            G->>N: markCardShown()
            G->>R: markShown(arm, author, sessionId, atEpoch)
            G->>DB: insert nudge_event (shown=true)
            G->>W: onCardShown(actionEventId, arm, features, atEpoch)
        else no arm chosen
            G->>G: no card
        end
    else no nudge
        D->>D: clean OCR, score filler, build digest
        D->>D: persist reel_digest
    end

    C->>L: user taps action
    L->>L: ACTION_VIEW with uri (tap only)
    L-->>G: onCardAction
    G->>N: resolveCard(now)
    G->>W: onCardTapped(now, expectsReturn)
    G->>DB: update nudge_event (acted=true)

    W->>W: wait for return dwell (90 s max)
    W->>W: settle reward (raw)
    W-->>R: onRewardSettled(settlement)
    R->>R: Sherman-Morrison update (discounted 0.9)
    R->>DB: upsert model_state[bandit]

    G->>ModelTrainer: afterReelClosed()
    ModelTrainer->>ModelTrainer: check triggers (session/20, reels/200, nightly)
```

---

## 5. Component / deployment view

```mermaid
flowchart TD
    subgraph Device["Phone (no network permission)"]
        AS[AccessibilityService]
        TR[ReelTracker]
        OCR[OCR scheduler and ML Kit]
        UND[Digest, cleaner, word stats]
        DEC[Nudge detector, bandit, coordinator]
        UI[Overlay card]
        DB[(Room v4)]
        TRN[ModelTrainer]
        MNT[MaintenanceRuntime]
    end
    ACC[Other app: Instagram, YouTube] -->|screen nodes| AS
    AS --> TR
    TR --> OCR
    OCR --> UND
    TR --> DEC
    UND --> DEC
    DEC --> UI
    UI -->|tap only| EXT[External app via ACTION_VIEW]
    DEC --> DB
    UND --> DB
    UI --> DB
    DB --> TRN
    TRN -->|new weights, versioned| DEC
    DEC --> MNT
    MNT -->|nightly gate| TRN
```

---

## 6. Reading order for a new engineer

1. `ReelTracker` produces dwell, clicks, `reelId`. Everything else is downstream of it.
2. `OcrCheckpointScheduler` already gives text per `reelId`. Do not add a second OCR path.
3. `DigestBuilder` is the only new class on the hot path. It must be fast and must not throw.
4. `NudgeDetector` and `ActionRanker` are pure functions of numbers. No Android types inside them: that is what makes them testable on the JVM later.
5. `GuidanceCardController` and `ActionLauncher` are the only classes that touch the system UI or an `Intent`.
6. `GuidanceCoordinator` connects the hot path (digest/detector/ranker/card) to the learning loop.
7. `ModelTrainer` refits the filler model and persists versioned state; `MaintenanceRuntime` gates nightly runs.
8. `IntelligenceState` and `DatasetReplay` are debug-only and never persist.