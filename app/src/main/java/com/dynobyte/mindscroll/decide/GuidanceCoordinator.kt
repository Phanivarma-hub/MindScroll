package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.NudgeEventEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.learn.ModelTrainer
import com.dynobyte.mindscroll.overlay.GuidanceCardController
import com.dynobyte.mindscroll.reels.CurrentReel
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.understand.DigestBuilder
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.ReelDigest
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "MS_DECIDE"

/** Which system owns the card on screen, so dismissal handling never crosses over. */
private enum class CardKind { NUDGE, ACTIVITY }

/**
 * Runs the two guidance systems and keeps them apart.
 *
 * - **Nudge** — [FastScrollNudgeDetector]. Doomscrolling only. Fires after three reels
 *   flicked in under two seconds. The card is a plain interruption: "Stop. Wait 5
 *   seconds. Breathe." No action button, no URI, no LLM call.
 * - **Activity** — [ActivityRecommender]. Unrelated to doomscrolling. Fires every 20
 *   watched reels (>= 5 s dwell), asks the LLM for one actionable link, and opens it on tap.
 *
 * Timing follows each system's real data dependency: the nudge is raised from
 * [onCloseStarted] because dwell time alone decides it, while the activity is raised from
 * [onDigestReady] because the LLM needs the reel digest. The LLM network request runs
 * asynchronously off the digest channel so slow or failed network calls never block
 * fast-scroll nudge detection on subsequent reels.
 */
class GuidanceCoordinator(
    private val repository: Repository,
    private val filler: FillerScorer,
    private val detector: NudgeDetector,
    private val nudge: FastScrollNudgeDetector,
    private val activity: ActivityRecommender,
    private val trainer: ModelTrainer,
    private val card: GuidanceCardController,
    private val launcher: ActionLauncher
) : DigestBuilder.Handler, ReelLifecycleObserver {

    /** One closed reel, carried from the close step into the digest step. */
    private class Pending(
        val reel: CurrentReel,
        val dwellMs: Long,
        val atEpoch: Long,
        val facts: NudgeFacts,
        val nudgeDue: Boolean,
        val activityDue: Boolean,
        val activityReels: Int
    )

    private class ActiveCard(
        val kind: CardKind,
        val recommendation: Recommendation?,
        val reel: CurrentReel
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startMutex = Mutex()
    private val stateLock = Any()
    private val factsQueue = ArrayDeque<NudgeFacts>()
    private val activityInFlight = AtomicBoolean(false)

    @Volatile
    private var started = false

    @Volatile
    private var pending: Pending? = null

    @Volatile
    private var active: ActiveCard? = null

    override suspend fun onCloseStarted(
        reel: CurrentReel,
        dwellMs: Long,
        reason: String,
        atEpoch: Long
    ) {
        ensureStarted()
        val facts = takeFacts() ?: fallbackFacts(reel)
        trainer.onSessionSeen(facts.sessionId)

        // Driven for its baseline and the debug view; no longer the gate for a card.
        val model = detector.ingest(dwellMs, atEpoch, facts)
        val nudgeUpdate = nudge.ingest(dwellMs, atEpoch, facts)
        val activityUpdate = activity.ingest(facts, dwellMs, atEpoch)

        val entry = Pending(
            reel = reel,
            dwellMs = dwellMs,
            atEpoch = atEpoch,
            facts = facts,
            nudgeDue = nudgeUpdate.nudgeDue,
            activityDue = activityUpdate.activityDue,
            activityReels = activityUpdate.reelsSinceLast
        )
        pending = entry

        publishDebug(model = model, nudge = nudgeUpdate, activity = activityUpdate)
        trainer.afterReelClosed()

        if (nudgeUpdate.nudgeDue) {
            DebugLog.i(
                TAG,
                "NUDGE_DUE streak=${nudgeUpdate.streak} reels=${facts.sessionReelCount} " +
                    "shown=${nudge.nudgesShownThisSession}/" +
                    "${FastScrollNudgeDetector.MAX_NUDGES_PER_SESSION}"
            )
            showNudge(entry, atEpoch)
        } else {
            DebugLog.d(
                TAG,
                "IDLE streak=${nudgeUpdate.streak} " +
                    "activity ${activityUpdate.reelsSinceLast}/" +
                    "${ActivityRecommender.REELS_PER_ACTIVITY} p=${"%.3f".format(model.p)}"
            )
        }
    }

    override suspend fun onDigestReady(
        reel: CurrentReel,
        dwellMs: Long,
        digest: ReelDigest?,
        atEpoch: Long
    ) {
        val currentPending = pending ?: return
        if (currentPending.reel.key != reel.key) return
        if (!currentPending.activityDue) return
        if (active != null || card.isShowing) return

        launchActivityRecommendation(currentPending, digest)
    }

    private suspend fun showNudge(pending: Pending, atEpoch: Long) {
        val attached = withContext(Dispatchers.Main.immediate) {
            if (active != null || card.isShowing) return@withContext false
            val handle = ActiveCard(
                kind = CardKind.NUDGE,
                recommendation = null,
                reel = pending.reel
            )
            val shown = card.showNudge(
                message = FastScrollNudgeDetector.CARD_MESSAGE,
                onDismiss = { onNudgeDismissed(handle) }
            )
            if (!shown) return@withContext false
            active = handle
            true
        }
        if (!attached) {
            DebugLog.w(TAG, "NUDGE_SKIP reason=attach-failed")
            return
        }

        nudge.markCardShown()
        persistNudge()
        logNudgeEvent(pending, atEpoch)
        DebugLog.i(TAG, "NUDGE_SHOWN streak=${nudge.currentStreak}")
    }

    private fun onNudgeDismissed(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        nudge.resolveCard()
        persistNudge()
        publishDebug()
        DebugLog.i(TAG, "NUDGE_DISMISSED")
    }

    private fun logNudgeEvent(pending: Pending, atEpoch: Long) {
        val row = NudgeEventEntity(
            sessionId = pending.facts.sessionId,
            atEpoch = atEpoch,
            p = detector.lastP,
            shown = true,
            dismissed = false,
            acted = false,
            modelVersion = nudge.modelVersion
        )
        scope.launch {
            try {
                val id = repository.insertNudgeEvent(row)
                repository.updateNudgeOutcome(id, dismissed = false, acted = false)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to log nudge event", t)
            }
        }
    }

    private fun launchActivityRecommendation(pending: Pending, digest: ReelDigest?) {
        if (!activityInFlight.compareAndSet(false, true)) return

        scope.launch {
            try {
                val sessionStats = ReelTracker.stats.value
                val context = RecommendationContext(
                    authorFallback = pending.reel.author,
                    dwellMs = pending.dwellMs,
                    sessionDepth = sessionStats.sessionCount
                        .coerceAtLeast(pending.facts.sessionReelCount),
                    daypart = daypart()
                )
                val recommendation = activity.getRecommendation(digest, context) { msg, err ->
                    if (err != null) DebugLog.e(TAG, msg, err) else DebugLog.w(TAG, msg)
                }
                if (recommendation == null) {
                    DebugLog.d(TAG, "ACTIVITY_SKIP reason=llm")
                    return@launch
                }

                val attached = withContext(Dispatchers.Main.immediate) {
                    if (active != null || card.isShowing || !ReelTracker.inReelsMode.value) {
                        return@withContext false
                    }
                    val handle = ActiveCard(
                        kind = CardKind.ACTIVITY,
                        recommendation = recommendation,
                        reel = pending.reel
                    )
                    val shown = card.showActivity(
                        url = recommendation.url,
                        label = recommendation.label,
                        onAction = { onCardAction(handle) },
                        onDismiss = { onCardDismissed(handle) }
                    )
                    if (!shown) return@withContext false
                    active = handle
                    true
                }
                if (!attached) {
                    DebugLog.w(TAG, "ACTIVITY_SKIP reason=attach-failed")
                    return@launch
                }

                activity.markCardShown(System.currentTimeMillis())
                persistActivity()
                publishDebug(recommendation = recommendation)
                DebugLog.i(
                    TAG,
                    "ACTIVITY_SHOWN type=${recommendation.type.wireName} " +
                        "reels=${pending.activityReels}"
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Activity recommendation failed", t)
            } finally {
                activityInFlight.set(false)
            }
        }
    }

    private fun onCardAction(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        val recommendation = handle.recommendation ?: return
        // The only ACTION_VIEW call in the app. Reached only from this tap.
        launcher.launch(recommendation.url)
        publishDebug()
    }

    private fun onCardDismissed(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        // The counter resets here so a rejected suggestion does not reappear on the very next
        // reel; the cooldown inside ActivityRecommender keeps it away for longer.
        activity.resolveCard(System.currentTimeMillis())
        persistActivity()
        publishDebug()
    }

    fun shutdown() {
        active = null
        card.detach()
        scope.cancel()
    }

    // ReelLifecycleObserver: session facts have to be read synchronously, on the main
    // thread, before ReelTracker rolls into the next reel. The suspend steps read them back.

    override fun onReelStarted(reel: CurrentReel) = Unit

    override fun onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String) {
        val stats = ReelTracker.stats.value
        val facts = NudgeFacts(
            sessionId = stats.sessionId ?: reel.startEpoch,
            sessionReelCount = stats.sessionCount.coerceAtLeast(1),
            sessionAgeMs = stats.sessionElapsedMs,
            commentsOpen = reel.commentsOpen,
            watchedApp = WatchedApps.isWatched(reel.packageName)
        )
        synchronized(stateLock) {
            while (factsQueue.size >= MAX_PENDING_FACTS) factsQueue.removeFirst()
            factsQueue.addLast(facts)
        }
    }

    override fun onReelCommentsOpened(reel: CurrentReel) = Unit

    override fun onReelCommentsClosed(reel: CurrentReel) = Unit

    override fun updateStats(stats: ReelStats) = Unit

    private fun takeFacts(): NudgeFacts? =
        synchronized(stateLock) { factsQueue.removeFirstOrNull() }

    private fun fallbackFacts(reel: CurrentReel): NudgeFacts {
        val stats = ReelTracker.stats.value
        return NudgeFacts(
            sessionId = stats.sessionId ?: reel.startEpoch,
            sessionReelCount = stats.sessionCount.coerceAtLeast(1),
            sessionAgeMs = stats.sessionElapsedMs,
            commentsOpen = reel.commentsOpen,
            watchedApp = WatchedApps.isWatched(reel.packageName)
        )
    }

    private suspend fun ensureStarted() {
        if (started) return
        startMutex.withLock {
            if (started) return
            detector.restore(repository.getModelState(NudgeDetector.STATE_KEY)?.weightsJson)
            nudge.restore(repository.getModelState(FastScrollNudgeDetector.STATE_KEY)?.weightsJson)
            activity.restore(repository.getModelState(ActivityRecommender.STATE_KEY)?.weightsJson)
            trainer.ensureLoaded()
            started = true
            publishDebug()
            DebugLog.i(
                TAG,
                "INTELLIGENCE_READY detector=${detector.modelVersion} " +
                    "nudge=${nudge.modelVersion} activity=${activity.modelVersion} " +
                    "filler=${filler.version}"
            )
        }
    }

    private fun persistNudge() {
        val state = nudge.modelState()
        persist(state, "nudge")
    }

    private fun persistActivity() {
        val state = activity.modelState()
        persist(state, "activity")
    }

    private fun persist(state: com.dynobyte.mindscroll.data.ModelStateEntity, what: String) {
        scope.launch {
            try {
                repository.upsertModelState(state)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to persist $what state", t)
            }
        }
    }

    /**
     * Publishes one merged view. A call that carries fewer arguments keeps whatever the
     * last call put there, so a later stage cannot blank out an earlier one's numbers.
     */
    private fun publishDebug(
        model: NudgeUpdate? = null,
        nudge: FastNudgeUpdate? = null,
        activity: ActivityUpdate? = null,
        recommendation: Recommendation? = null
    ) {
        val entry = pending
        val streak = this.nudge.currentStreak
        IntelligenceState.update { debug ->
            debug.copy(
                p = model?.p ?: debug.p,
                state = nudge?.state ?: debug.state,
                contextLine = nudge?.contextLine ?: debug.contextLine,
                lastRecommendation = recommendation ?: debug.lastRecommendation,
                detectorVersion = detector.modelVersion,
                fillerVersion = filler.version,
                fillerSamples = filler.samples,
                sessionId = entry?.facts?.sessionId ?: debug.sessionId,
                sessionReels = entry?.facts?.sessionReelCount ?: debug.sessionReels,
                nudgesThisSession = this.nudge.nudgesShownThisSession,
                nudgeStreak = streak,
                reelsSinceActivity = activity?.reelsSinceLast ?: debug.reelsSinceActivity,
                activitiesThisSession = this.activity.shownThisSession,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    private fun daypart(): Int {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return (hour / 6).coerceIn(0, 3)
    }

    companion object {
        private const val MAX_PENDING_FACTS = 32
    }
}
