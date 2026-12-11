package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ActionEventEntity
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.NudgeEventEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.SavedReelEntity
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.learn.ModelTrainer
import com.dynobyte.mindscroll.learn.RewardSettlement
import com.dynobyte.mindscroll.learn.RewardTracker
import com.dynobyte.mindscroll.overlay.GuidanceCardController
import com.dynobyte.mindscroll.reels.CurrentReel
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.understand.DigestBuilder
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.ReelDigest
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "MS_DECIDE"

/** Which system owns the card on screen, so dismissal handling never crosses over. */
private enum class CardKind { NUDGE, ACTIVITY }

/**
 * Runs the two guidance systems and keeps them apart.
 *
 * - **Nudge** — [FastScrollNudgeDetector]. Doomscrolling only. Fires after three reels
 *   flicked in under two seconds. The card is a plain interruption: "Stop. Wait 5
 *   seconds. Breathe." No action button, no URI, no bandit, no reward.
 * - **Activity** — [ActivityRecommender]. Unrelated to doomscrolling. Fires on a reel
 *   counter, so a session the detector never flags still gets suggestions. The card
 *   offers one tap chosen by [ActionRanker] and scored by [RewardTracker].
 *
 * Both used to hang off the same `nudgeDue` flag, so the recommendation only ever
 * appeared while the user was doomscrolling, and the nudge arrived with an action button
 * bolted onto it. They are gated on separate counters here and share only the overlay,
 * which holds one card at a time.
 *
 * Timing follows each system's real data dependency: the nudge is raised from
 * [onCloseStarted] because dwell time alone decides it, while the activity is raised from
 * [onDigestReady] because choosing an arm needs the digest. An interruption therefore
 * lands during the scroll instead of after the OCR round trip.
 *
 * [NudgeDetector] is still driven on every reel, still persisted by [ModelTrainer], and
 * its `p` is still surfaced to the debug view, but it no longer gates a card. Its features
 * are standardised against an EWMA of the user's own recent reels, so a long fast session
 * drags the baseline with it and `p` falls back below the enter threshold; on the shipped
 * data a reel flicked in under two seconds pushes `p` toward zero, which is exactly when an
 * interruption is wanted. A streak counter cannot drift that way.
 *
 * A card consumes a per-session slot only after it was attached to the window, so a failed
 * overlay never burns the quota.
 */
class GuidanceCoordinator(
    private val repository: Repository,
    private val filler: FillerScorer,
    private val detector: NudgeDetector,
    private val nudge: FastScrollNudgeDetector,
    private val activity: ActivityRecommender,
    private val ranker: ActionRanker,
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
        val actionEventId: Long,
        val nudgeEventId: Long,
        val arm: ActionArm,
        val digest: ReelDigest?,
        val reel: CurrentReel,
        val features: FloatArray
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startMutex = Mutex()
    private val stateLock = Any()
    private val factsQueue = ArrayDeque<NudgeFacts>()

    private val rewardTracker = RewardTracker(repository, scope, ::onRewardSettled)

    @Volatile
    private var started = false

    @Volatile
    private var pending: Pending? = null

    @Volatile
    private var active: ActiveCard? = null

    /**
     * Close step for one reel. Advances every counter, then raises the interruption card
     * immediately if the streak is through. Each stage is order-independent so a failure in
     * one cannot silence the others.
     */
    override suspend fun onCloseStarted(
        reel: CurrentReel,
        dwellMs: Long,
        reason: String,
        atEpoch: Long
    ) {
        ensureStarted()
        val facts = takeFacts() ?: fallbackFacts(reel)
        trainer.onSessionSeen(facts.sessionId)
        ranker.onSession(facts.sessionId)
        rewardTracker.onReelClosed(reel.startEpoch, dwellMs)

        // Driven for its baseline and the debug view; no longer the gate for a card.
        val model = detector.ingest(dwellMs, atEpoch, facts)
        val nudgeUpdate = nudge.ingest(dwellMs, atEpoch, facts)
        val activityUpdate = activity.ingest(facts, atEpoch)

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

    /**
     * Digest step for the same reel. Only the activity card needs this stage, because the
     * ranker reads the digest to pick an arm.
     */
    override suspend fun onDigestReady(
        reel: CurrentReel,
        dwellMs: Long,
        digest: ReelDigest?,
        atEpoch: Long
    ) {
        val pending = pending ?: return
        if (pending.reel.key != reel.key) return
        if (!pending.activityDue) return
        // One overlay, one card. An interruption in flight is never replaced by a suggestion,
        // and the counter stays armed, so the next digest that finds it free shows the card.
        if (active != null || card.isShowing) return

        showActivity(pending, digest, atEpoch)
    }

    /** Interruption card: fixed message, dismiss only. No arm, no intent, no bandit. */
    private fun showNudge(pending: Pending, atEpoch: Long) {
        if (active != null || card.isShowing) return
        val handle = ActiveCard(
            kind = CardKind.NUDGE,
            actionEventId = 0L,
            nudgeEventId = 0L,
            arm = ActionArm.DO_NOTHING,
            digest = null,
            reel = pending.reel,
            features = FloatArray(0)
        )
        val shown = card.showNudge(
            message = FastScrollNudgeDetector.CARD_MESSAGE,
            onDismiss = { onNudgeDismissed(handle) }
        )
        if (!shown) {
            DebugLog.w(TAG, "NUDGE_SKIP reason=attach-failed")
            return
        }

        active = handle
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

    /** The interruption is recorded, never as an action: there was nothing to act on. */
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

    /** Suggestion card: one action chosen by the bandit. */
    private suspend fun showActivity(pending: Pending, digest: ReelDigest?, atEpoch: Long) {
        val sessionStats = ReelTracker.stats.value
        val context = ActionContext(
            topicConfidence = digest?.topicConfidence ?: 0f,
            wantedWeight = digest?.wantedWeight ?: 0f,
            sessionDepth = sessionStats.sessionCount.coerceAtLeast(pending.facts.sessionReelCount),
            nudgeP = detector.lastP,
            doomFlag = nudge.state != NudgeState.CALM,
            daypart = daypart()
        )
        val result = ranker.rank(digest, context) { arm ->
            ranker.canShow(arm, pending.reel.author, pending.facts.sessionId, atEpoch)
        }
        publishDebug(result = result)

        val chosen = result.chosen
        if (chosen == null) {
            val top = result.scores.entries
                .sortedByDescending { it.value }
                .take(3)
                .joinToString { "${it.key}=${"%.2f".format(it.value)}" }
            DebugLog.d(TAG, "ACTIVITY_SKIP reason=rank scores=$top")
            return
        }
        val uri = if (chosen == ActionArm.SAVE_LOCAL) null else ActionUris.forArm(chosen, digest)
        if (chosen != ActionArm.SAVE_LOCAL && uri == null) {
            DebugLog.d(TAG, "ACTIVITY_SKIP reason=no-uri arm=$chosen")
            return
        }

        val actionId = repository.insertActionEvent(
            ActionEventEntity(
                reelId = pending.reel.reelId,
                arm = chosen.name,
                shownAt = atEpoch,
                tappedAt = null,
                returnDwellMs = null,
                reward = 0f,
                modelVersion = ranker.modelVersion
            )
        )
        val handle = ActiveCard(
            kind = CardKind.ACTIVITY,
            actionEventId = actionId,
            nudgeEventId = 0L,
            arm = chosen,
            digest = digest,
            reel = pending.reel,
            features = result.features
        )
        val shown = card.showActivity(
            contextLine = null,
            actionLabel = actionLabel(chosen, digest),
            onAction = { onCardAction(handle) },
            onDismiss = { onCardDismissed(handle) }
        )
        if (!shown) {
            settleAction(actionId, dwellMs = null, reward = 0f)
            DebugLog.w(TAG, "ACTIVITY_SKIP reason=attach-failed arm=$chosen")
            return
        }

        active = handle
        activity.markCardShown(atEpoch)
        ranker.markShown(chosen, pending.reel.author, pending.facts.sessionId, atEpoch)
        rewardTracker.onCardShown(actionId, chosen, result.features, atEpoch)
        persistActivity()
        persistRanker()
        DebugLog.i(
            TAG,
            "ACTIVITY_SHOWN arm=$chosen explore=${result.explore} " +
                "reels=${pending.activityReels}"
        )
    }

    private fun onCardAction(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        val now = System.currentTimeMillis()
        rewardTracker.onCardTapped(now, expectsReturn = handle.arm != ActionArm.SAVE_LOCAL)

        if (handle.arm == ActionArm.SAVE_LOCAL) {
            saveLocal(handle)
        } else {
            val uri = ActionUris.forArm(handle.arm, handle.digest)
            if (uri != null) {
                // The only ACTION_VIEW call in the app. Reached only from this tap.
                launcher.launch(uri)
            }
        }
        persistRanker()
        publishDebug()
    }

    private fun onCardDismissed(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        rewardTracker.onCardResolvedWithoutTap()
        // The counter resets here so a rejected suggestion does not reappear on the very next
        // reel; the cooldown inside ActivityRecommender keeps it away for longer.
        activity.resolveCard(System.currentTimeMillis())
        persistActivity()
        publishDebug()
    }

    fun shutdown() {
        rewardTracker.shutdown()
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

    private fun onRewardSettled(settlement: RewardSettlement) {
        ranker.update(
            settlement.arm,
            settlement.features,
            settlement.reward * REWARD_DISCOUNT
        )
        persistRanker()
        publishDebug()
    }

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

    /** A rejected attempt still has to close its row, or the ledger stays open forever. */
    private fun settleAction(id: Long, dwellMs: Long?, reward: Float) {
        if (id <= 0L) return
        scope.launch {
            try {
                repository.updateActionEventSettlement(id, dwellMs, reward)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to settle action=$id", t)
            }
        }
    }

    private fun saveLocal(handle: ActiveCard) {
        scope.launch {
            try {
                repository.insertSavedReel(
                    SavedReelEntity(
                        reelId = handle.reel.reelId,
                        packageName = handle.reel.packageName,
                        author = handle.reel.author,
                        topic = handle.digest?.topic,
                        topPhrases = JsonCodec.encodeLines(handle.digest?.topPhrases.orEmpty()),
                        savedAt = System.currentTimeMillis()
                    )
                )
                DebugLog.i(TAG, "SAVED_LOCAL reelId=${handle.reel.reelId}")
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to save local reel", t)
            }
        }
    }

    private suspend fun ensureStarted() {
        if (started) return
        startMutex.withLock {
            if (started) return
            detector.restore(repository.getModelState(NudgeDetector.STATE_KEY)?.weightsJson)
            nudge.restore(repository.getModelState(FastScrollNudgeDetector.STATE_KEY)?.weightsJson)
            activity.restore(repository.getModelState(ActivityRecommender.STATE_KEY)?.weightsJson)
            ranker.restore(repository.getModelState(ActionRanker.STATE_KEY)?.banditJson)
            trainer.ensureLoaded()
            started = true
            publishDebug()
            DebugLog.i(
                TAG,
                "INTELLIGENCE_READY detector=${detector.modelVersion} " +
                    "nudge=${nudge.modelVersion} activity=${activity.modelVersion} " +
                    "filler=${filler.version} arms=${ranker.exploredArms.size}"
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

    private fun persistRanker() {
        val state = ranker.modelState()
        persist(state, "bandit")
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
        result: RankResult? = null
    ) {
        val entry = pending
        val streak = this.nudge.currentStreak
        IntelligenceState.update { debug ->
            debug.copy(
                p = model?.p ?: debug.p,
                // The streak drives the badge: this is the system that decides whether the
                // user is doomscrolling right now.
                state = nudge?.state ?: debug.state,
                contextLine = nudge?.contextLine ?: debug.contextLine,
                armScores = result?.scores ?: debug.armScores,
                // Keep the arm from the last card actually offered, so a later update with no
                // rank result does not make the view say "none yet" again.
                chosenArm = result?.chosen ?: debug.chosenArm,
                exploredArms = ranker.exploredArms,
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

    private fun actionLabel(arm: ActionArm, digest: ReelDigest?): String = when (arm) {
        ActionArm.OPEN_AUTHOR -> "See more from ${digest?.author?.take(28) ?: "creator"}"
        ActionArm.SEARCH_TOPIC_YOUTUBE -> "Watch ${digest?.topic ?: "this"} on YouTube"
        ActionArm.MAPS_PLACE -> "Find ${digest?.place ?: "this place"} on Maps"
        ActionArm.OPEN_HASHTAG -> "Browse #${digest?.hashtags?.firstOrNull() ?: "topic"}"
        ActionArm.SAVE_LOCAL -> "Save this reel"
        ActionArm.DO_NOTHING -> "Nothing"
    }

    companion object {
        private const val REWARD_DISCOUNT = 0.9f
        private const val MAX_PENDING_FACTS = 32
    }
}
