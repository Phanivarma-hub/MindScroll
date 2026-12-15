package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.NudgeEventEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.learn.ModelTrainer
import com.dynobyte.mindscroll.overlay.GuidanceCardController
import com.dynobyte.mindscroll.overlay.MindyOverlayBus
import com.dynobyte.mindscroll.reels.CurrentReel
import com.dynobyte.mindscroll.reels.ReelDirection
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.understand.DigestBuilder
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.ReelDigest
import com.dynobyte.mindscroll.util.AppPrefs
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
 * - **Activity** — [ActivityRecommender]. Unrelated to doomscrolling. Fires every 10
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
        val reel: CurrentReel,
        val isTest: Boolean = false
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

    init {
        activeInstance = this
    }

    override suspend fun onCloseStarted(
        reel: CurrentReel,
        dwellMs: Long,
        reason: String,
        atEpoch: Long
    ) {
        ensureStarted()
        val facts = takeFacts() ?: fallbackFacts(reel)
        trainer.onSessionSeen(facts.sessionId)
        if (reel.isRevisit) {
            pending = null
            DebugLog.i(
                TAG,
                "REVISIT_SKIP pkg=${reel.packageName} key=${reel.key} " +
                    "dwell=${dwellMs}ms dir=${reel.direction} reason=$reason"
            )
            return
        }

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

        val blockedStatus = if (
            activityUpdate.reelsSinceLast >= ActivityRecommender.REELS_PER_ACTIVITY &&
            !activityUpdate.activityDue
        ) {
            when {
                !facts.watchedApp -> "Skipped: app not watched"
                facts.commentsOpen -> "Deferred: comments open"
                activityUpdate.activitiesShown >= ActivityRecommender.MAX_ACTIVITIES_PER_SESSION ->
                    "Session limit ${ActivityRecommender.MAX_ACTIVITIES_PER_SESSION}/${ActivityRecommender.MAX_ACTIVITIES_PER_SESSION} reached"
                else -> "Cooldown active (${activityUpdate.reason})"
            }
        } else {
            null
        }

        publishDebug(
            model = model,
            nudge = nudgeUpdate,
            activity = activityUpdate,
            recommendationStatus = blockedStatus ?: progressStatusIfIdle(activityUpdate)
        )
        trainer.afterReelClosed()

        DebugLog.i(
            TAG,
            "ACTIVITY_CHECK pkg=${reel.packageName} dwell=${dwellMs}ms " +
                "watched=${activityUpdate.reelsSinceLast}/${ActivityRecommender.REELS_PER_ACTIVITY} " +
                "due=${activityUpdate.activityDue} why=${activityUpdate.reason}"
        )

        if (nudgeUpdate.nudgeDue) {
            DebugLog.i(
                TAG,
                "NUDGE_DUE streak=${nudgeUpdate.streak} reels=${facts.sessionReelCount} " +
                    "shown=${nudge.nudgesShownThisSession}/" +
                    "${FastScrollNudgeDetector.MAX_NUDGES_PER_SESSION}"
            )
            showNudge(entry, reason, atEpoch)
        } else {
            DebugLog.d(
                TAG,
                "IDLE streak=${nudgeUpdate.streak} dwell=${dwellMs}ms " +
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
        if (reel.isRevisit) return
        val currentPending = pending
        if (currentPending == null) {
            DebugLog.w(TAG, "DIGEST_READY_SKIP reason=pending-null reel=${reel.key}")
            return
        }
        if (currentPending.reel.key != reel.key) {
            DebugLog.w(
                TAG,
                "DIGEST_READY_SKIP reason=key-mismatch pending=${currentPending.reel.key} got=${reel.key}"
            )
            return
        }
        if (!currentPending.activityDue) {
            DebugLog.d(TAG, "DIGEST_READY_SKIP reason=not-due reel=${reel.key}")
            return
        }
        if (active != null || card.isShowing) {
            publishDebug(
                recommendationStatus = "Skipped: another card is visible",
                recommendationAttemptAt = System.currentTimeMillis()
            )
            DebugLog.i(
                TAG,
                "ACTIVITY_SKIP reason=card-showing activeKind=${active?.kind} showingType=${card.showingType}"
            )
            return
        }

        DebugLog.i(
            TAG,
            "ACTIVITY_DUE_LAUNCH author=${reel.author.ifBlank { "-" }} " +
                "topic=${digest?.topic ?: "-"} dwell=${dwellMs}ms"
        )
        launchActivityRecommendation(currentPending, digest)
    }

    private suspend fun showNudge(pending: Pending, reason: String, atEpoch: Long) {
        if (reason != "new-reel") {
            nudge.resolveCard()
            publishDebug()
            DebugLog.d(TAG, "NUDGE_SKIP reason=reel-exit($reason)")
            return
        }
        val attached = withContext(Dispatchers.Main.immediate) {
            if (active != null || card.isShowing) return@withContext false
            if (!ReelTracker.inReelsMode.value ||
                !ReelTracker.screenOn.value ||
                !AppPrefs.collectionEnabled.value
            ) {
                return@withContext false
            }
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
            if (!ReelTracker.inReelsMode.value) {
                nudge.resolveCard()
                publishDebug()
            }
            DebugLog.w(TAG, "NUDGE_SKIP reason=attach-failed")
            return
        }

        nudge.markCardShown()
        MindyOverlayBus.emitFastSkipBurst()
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
        if (!activityInFlight.compareAndSet(false, true)) {
            DebugLog.w(TAG, "ACTIVITY_SKIP reason=in-flight")
            return
        }

        scope.launch {
            try {
                val attemptAt = System.currentTimeMillis()
                publishDebug(
                    recommendationStatus = "Requesting Groq recommendation...",
                    recommendationAttemptAt = attemptAt
                )
                val sessionStats = ReelTracker.stats.value
                val sessionViews = repository.getReelViewsForSession(pending.facts.sessionId)
                val samples = if (sessionViews.isNotEmpty()) {
                    val sinceEpoch = sessionViews.minOf { it.startEpoch } - 5_000L
                    val digests = repository.getReelDigestsSince(
                        sinceEpoch = sinceEpoch,
                        limit = ActivityRecommender.MAX_SESSION_DIGESTS * 2
                    )
                    ActivityRecommender.pairSessionDigests(
                        views = sessionViews,
                        digests = digests,
                        limit = ActivityRecommender.MAX_SESSION_DIGESTS
                    )
                } else {
                    emptyList()
                }.ifEmpty {
                    if (digest != null) {
                        listOf(
                            SessionReelSample(
                                topic = digest.topic,
                                place = digest.place,
                                topPhrases = digest.topPhrases,
                                dwellMs = pending.dwellMs
                            )
                        )
                    } else {
                        emptyList()
                    }
                }
                val sessionReels = maxOf(
                    sessionStats.sessionCount,
                    pending.facts.sessionReelCount,
                    sessionViews.size
                )
                val totalSessionMs = maxOf(
                    sessionStats.sessionElapsedMs,
                    sessionViews.sumOf { it.dwellMs }
                )
                val sessionMinutes = if (totalSessionMs <= 0L) {
                    0
                } else {
                    ((totalSessionMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                }
                val context = RecommendationContext(
                    daypart = daypartName(),
                    sessionReels = sessionReels,
                    sessionMinutes = sessionMinutes,
                    samples = samples
                )
                val aggregated = ActivityRecommender.aggregateSession(samples)
                DebugLog.i(
                    TAG,
                    "ACTIVITY_LLM_REQUEST daypart=${context.daypart} reels=${context.sessionReels} " +
                        "min=${context.sessionMinutes} topics=${aggregated.topTopics.map { it.topic }}"
                )
                val result = activity.getRecommendationWithResult(context)
                val finalRecommendation = if (result.recommendation != null) {
                    result.recommendation
                } else {
                    val reason = result.errorReason ?: "unknown"
                    DebugLog.w(TAG, "ACTIVITY_LLM_FALLBACK reason=$reason")
                    activity.pickFallback(aggregated.topTopics.firstOrNull()?.topic)
                }

                var attachSkipReason: String? = null
                val attached = withContext(Dispatchers.Main.immediate) {
                    when {
                        active != null || card.isShowing -> {
                            attachSkipReason = "another card is visible"
                            return@withContext false
                        }
                        !ReelTracker.inReelsMode.value -> {
                            attachSkipReason = "left Reels mode before reply"
                            return@withContext false
                        }
                    }
                    val handle = ActiveCard(
                        kind = CardKind.ACTIVITY,
                        recommendation = finalRecommendation,
                        reel = pending.reel
                    )
                    val statsSnap = ReelTracker.stats.value
                    val shown = card.showActivity(
                        recommendation = finalRecommendation,
                        sessionReels = statsSnap.sessionCount.coerceAtLeast(pending.activityReels),
                        sessionElapsedMs = statsSnap.sessionElapsedMs,
                        onAction = { onCardAction(handle) },
                        onNotNow = { onCardNotNow(handle) },
                        onTimeout = { onCardTimeout(handle) },
                        onBreakCompleted = { mins ->
                            AppPrefs.addReclaimedMinutes(mins)
                            AppPrefs.enqueuePendingReward(kind = 0, value = mins, tier = 3)
                        }
                    )
                    if (!shown) {
                        attachSkipReason = "window attach failed"
                        return@withContext false
                    }
                    active = handle
                    true
                }
                if (!attached) {
                    publishDebug(
                        recommendation = finalRecommendation,
                        recommendationStatus = "Skipped: ${attachSkipReason ?: "attach failed"}",
                        recommendationAttemptAt = System.currentTimeMillis(),
                        llmRequest = result.rawRequest,
                        llmResponse = result.rawResponse.ifBlank { result.errorReason.orEmpty() }
                    )
                    DebugLog.w(TAG, "ACTIVITY_SKIP reason=${attachSkipReason ?: "attach-failed"}")
                    return@launch
                }

                activity.markCardShown(System.currentTimeMillis())
                persistActivity()
                val shownStatus = if (finalRecommendation.isFallback) {
                    "fallback"
                } else {
                    "Shown: ${finalRecommendation.activity}"
                }
                publishDebug(
                    recommendation = finalRecommendation,
                    recommendationStatus = shownStatus,
                    recommendationAttemptAt = System.currentTimeMillis(),
                    llmRequest = result.rawRequest,
                    llmResponse = result.rawResponse.ifBlank { result.errorReason.orEmpty() }
                )
                DebugLog.i(
                    TAG,
                    "ACTIVITY_SHOWN type=${finalRecommendation.type.wireName} " +
                        "fallback=${finalRecommendation.isFallback} reels=${pending.activityReels}"
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                publishDebug(
                    recommendationStatus = "Error: ${t.message ?: t.javaClass.simpleName}",
                    recommendationAttemptAt = System.currentTimeMillis()
                )
                DebugLog.e(TAG, "Activity recommendation failed", t)
            } finally {
                activityInFlight.set(false)
            }
        }
    }

    suspend fun testRecommendation(
        context: RecommendationContext
    ): Pair<Recommendation?, String> {
        if (!activityInFlight.compareAndSet(false, true)) {
            return null to "Recommendation request already in flight"
        }
        return try {
            publishDebug(
                recommendationStatus = "Testing Groq request...",
                recommendationAttemptAt = System.currentTimeMillis()
            )
            val result = activity.getRecommendationWithResult(context)
            val rawResponseForDebug = result.rawResponse.ifBlank { result.errorReason.orEmpty() }
            val recommendation = result.recommendation
            if (recommendation == null) {
                val status = "Test failed: ${result.errorReason ?: "LLM returned invalid response"}"
                DebugLog.w(TAG, "ACTIVITY_TEST_FAIL reason=${result.errorReason}")
                publishDebug(
                    recommendationStatus = status,
                    recommendationAttemptAt = System.currentTimeMillis(),
                    llmRequest = result.rawRequest,
                    llmResponse = rawResponseForDebug
                )
                return null to status
            }

            val attached = withContext(Dispatchers.Main.immediate) {
                if (active != null || card.isShowing) {
                    return@withContext false
                }
                val handle = ActiveCard(
                    kind = CardKind.ACTIVITY,
                    recommendation = recommendation,
                    reel = CurrentReel(
                        packageName = WatchedApps.INSTAGRAM,
                        key = "test|${System.currentTimeMillis()}",
                        author = "",
                        startElapsed = 0L,
                        startEpoch = System.currentTimeMillis(),
                        likeCountText = "",
                        indexAtStart = null,
                        direction = ReelDirection.FORWARD
                    ),
                    isTest = true
                )
                val shown = card.showActivity(
                    recommendation = recommendation,
                    onAction = { onCardAction(handle) },
                    onNotNow = { onCardNotNow(handle) },
                    onTimeout = { onCardTimeout(handle) }
                )
                if (!shown) return@withContext false
                active = handle
                true
            }
            val status = if (attached) {
                "Test OK (overlay shown): ${recommendation.activity}"
            } else {
                "Test OK: ${recommendation.activity}"
            }
            publishDebug(
                recommendation = recommendation,
                recommendationStatus = status,
                recommendationAttemptAt = System.currentTimeMillis(),
                llmRequest = result.rawRequest,
                llmResponse = rawResponseForDebug
            )
            DebugLog.i(TAG, "ACTIVITY_TEST_OK type=${recommendation.type.wireName} attached=$attached")
            recommendation to status
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val status = "Test error: ${t.message ?: t.javaClass.simpleName}"
            publishDebug(
                recommendationStatus = status,
                recommendationAttemptAt = System.currentTimeMillis()
            )
            DebugLog.e(TAG, "Activity recommendation test failed", t)
            null to status
        } finally {
            activityInFlight.set(false)
        }
    }

    private fun onCardAction(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        val recommendation = handle.recommendation ?: return
        val targetUrl = recommendation.url
        if (targetUrl != null) {
            // The only ACTION_VIEW call in the app. Reached only from this tap.
            launcher.launch(targetUrl)
        }
        if (!handle.isTest) {
            val now = System.currentTimeMillis()
            activity.recordOutcome(
                activity = recommendation.activity,
                topic = recommendation.topic,
                outcome = ActivityOutcome.TAPPED,
                epoch = now
            )
            activity.resolveCard(now)
            persistActivity()
            publishDebug()
        }
    }

    private fun onCardNotNow(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        if (!handle.isTest) {
            val recommendation = handle.recommendation
            val now = System.currentTimeMillis()
            if (recommendation != null) {
                activity.recordOutcome(
                    activity = recommendation.activity,
                    topic = recommendation.topic,
                    outcome = ActivityOutcome.NOT_NOW,
                    epoch = now
                )
            }
            // The counter resets here so a rejected suggestion does not reappear on the very next
            // reel; the cooldown inside ActivityRecommender keeps it away for longer.
            activity.resolveCard(now)
            persistActivity()
            publishDebug()
        }
    }

    private fun onCardTimeout(handle: ActiveCard) {
        if (active !== handle) return
        active = null
        if (!handle.isTest) {
            val recommendation = handle.recommendation
            val now = System.currentTimeMillis()
            if (recommendation != null) {
                activity.recordOutcome(
                    activity = recommendation.activity,
                    topic = recommendation.topic,
                    outcome = ActivityOutcome.TIMEOUT,
                    epoch = now
                )
            }
            activity.resolveCard(now)
            persistActivity()
            publishDebug()
        }
    }

    fun shutdown() {
        if (activeInstance === this) activeInstance = null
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
        DebugLog.d(
            TAG,
            "COORDINATOR_REEL_CLOSED pkg=${reel.packageName} dwell=${dwellMs}ms " +
                "reason=$reason watchedApp=${facts.watchedApp} sessionId=${facts.sessionId} " +
                "reels=${facts.sessionReelCount}"
        )
        synchronized(stateLock) {
            while (factsQueue.size >= MAX_PENDING_FACTS) factsQueue.removeFirst()
            factsQueue.addLast(facts)
        }
    }

    override fun onReelCommentsOpened(reel: CurrentReel) = Unit

    override fun onReelCommentsClosed(reel: CurrentReel) = Unit

    override fun updateStats(stats: ReelStats) {
        val currentActive = active ?: return
        if (currentActive.kind == CardKind.NUDGE &&
            (!stats.inReelsMode || !ReelTracker.screenOn.value || !AppPrefs.collectionEnabled.value)
        ) {
            active = null
            card.hide("state-lost")
            nudge.resolveCard()
            persistNudge()
            publishDebug()
            DebugLog.i(TAG, "NUDGE_HIDDEN reason=state-lost")
        }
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
        recommendation: Recommendation? = null,
        recommendationStatus: String? = null,
        recommendationAttemptAt: Long? = null,
        llmRequest: String? = null,
        llmResponse: String? = null
    ) {
        val entry = pending
        val streak = this.nudge.currentStreak
        IntelligenceState.update { debug ->
            debug.copy(
                p = model?.p ?: debug.p,
                state = nudge?.state ?: debug.state,
                contextLine = nudge?.contextLine ?: debug.contextLine,
                lastRecommendation = recommendation ?: debug.lastRecommendation,
                lastRecommendationStatus = recommendationStatus ?: debug.lastRecommendationStatus,
                lastRecommendationAttemptAt = recommendationAttemptAt ?: debug.lastRecommendationAttemptAt,
                lastLlmRequest = llmRequest ?: debug.lastLlmRequest,
                lastLlmResponse = llmResponse ?: debug.lastLlmResponse,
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

    private fun progressStatusIfIdle(update: ActivityUpdate): String? {
        val current = IntelligenceState.debug.value.lastRecommendationStatus
        if (current.isNotBlank() && !current.startsWith("Progress:")) return null
        return "Progress: ${update.reelsSinceLast}/${ActivityRecommender.REELS_PER_ACTIVITY} (${update.reason})"
    }

    private fun daypartName(): String =
        daypartForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

    companion object {
        private const val MAX_PENDING_FACTS = 32

        @Volatile
        private var activeInstance: GuidanceCoordinator? = null

        fun current(): GuidanceCoordinator? = activeInstance
    }
}
