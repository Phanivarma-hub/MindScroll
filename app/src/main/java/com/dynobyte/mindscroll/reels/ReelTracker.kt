package com.dynobyte.mindscroll.reels

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.overlay.MindyOverlayBus
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.util.AppPrefs
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "MS_R"

// Dwell thresholds in milliseconds. Tune these here.
private const val SKIP_MAX_MS = 2_000L
private const val GLANCE_MAX_MS = 5_000L
private const val WATCH_MAX_MS = 15_000L
private const val ENGAGED_MAX_MS = 60_000L

private const val QUICK_SKIP_MAX_MS = 3_000L
private const val CANDIDATE_STABLE_MS = 250L
private const val SCROLL_CHECK_DELAY_MS = 300L
private const val STABILITY_CHECK_DELAY_MS = 260L
private const val WINDOW_CHECK_DELAY_MS = 280L
private const val SESSION_GAP_MS = 60_000L
private const val METRIC_WINDOW_MS = 60_000L
private const val DWELL_HISTORY_SIZE = 10
private const val AMBER_REELS_PER_MIN = 6
private const val RED_REELS_PER_MIN = 10
private const val RED_STREAK = 3

/**
 * Process-wide reels state machine. The accessibility service drives it; the debug UI
 * and the floating overlay observe its StateFlows.
 */
object ReelTracker {

    private data class AuthorCandidate(val text: String, val distance: Int)

    private data class NodeTextCandidate(val text: String, val distance: Int)

    private data class PendingCandidate(
        val identity: String,
        val key: String,
        val author: String,
        val likeCountText: String,
        val firstSeenElapsed: Long,
        val firstSeenEpoch: Long,
        val firstSeenRawSeq: Long?,
        val index: Int?,
        var checks: Int = 1,
        var autoChecks: Int = 0
    )

    private var service: AccessibilityService? = null
    private var repository: Repository? = null
    private val handler = Handler(Looper.getMainLooper())

    private val _inReelsMode = MutableStateFlow(false)
    val inReelsMode: StateFlow<Boolean> = _inReelsMode.asStateFlow()

    private val _reelsPackage = MutableStateFlow<String?>(null)
    val reelsPackage: StateFlow<String?> = _reelsPackage.asStateFlow()

    private val _stats = MutableStateFlow(ReelStats())
    val stats: StateFlow<ReelStats> = _stats.asStateFlow()

    /** Last observed foreground package among watched apps + MindScroll itself. */
    private val _foregroundPackage = MutableStateFlow<String?>(null)
    val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

    private val _screenOn = MutableStateFlow(true)
    val screenOn: StateFlow<Boolean> = _screenOn.asStateFlow()

    /** Monotonically increasing unique reel ID for correlation. */
    private var nextReelId = 1L

    private var current: CurrentReel? = null
    private var pending: PendingCandidate? = null
    private var lastStatsPackage: String? = null
    private val lastSeqByPackage = HashMap<String, Long>()
    private val lastIndexByPackage = HashMap<String, Int>()
    private val lastFromIndexByPackage = HashMap<String, Int>()
    private val lastDirectionByPackage = HashMap<String, ReelDirection>()
    private val lastCreditedSeqByPackage = HashMap<String, Long>()
    /** Last raw scroll already turned into a generic (no-author) reel, per package. */
    private val genericReelSeqByPackage = HashMap<String, Long>()
    private val visitedHistoryByPackage = HashMap<String, VisitedReelHistory>()
    private val genericCursorByPackage = HashMap<String, GenericFeedCursor>()

    /** The reel currently being watched, or null when no reel is confirmed. */
    val currentReel: CurrentReel? get() = current

    /** Observers for reel lifecycle (e.g., OCR checkpoint scheduler). */
    private val lifecycleObservers = mutableListOf<ReelLifecycleObserver>()

    private var pendingScrollCheck: Runnable? = null
    private var pendingStabilityCheck: Runnable? = null
    private var pendingWindowCheck: Runnable? = null
    private var sessionEndCheck: Runnable? = null

    private var sessionId: Long? = null
    private var sessionActive = false
    private var sessionCount = 0
    private var sessionForward = 0
    private var sessionBack = 0
    private var sessionRawScrolls = 0
    private var sessionStartElapsed = 0L
    private var lastModeOffElapsed: Long? = null

    private val confirmedElapsed = ArrayDeque<Long>()
    private val dwellHistory = ArrayDeque<Long>()
    private var lastDwellMs: Long? = null
    private var lastDwellClass: String? = null
    private var quickSkipStreak = 0
    private var sessionSkipCount = 0

    fun attach(accessibilityService: AccessibilityService, repo: Repository) {
        if (service != null && service !== accessibilityService) {
            detachInternal(notifySessionEnd = true)
        }
        service = accessibilityService
        repository = repo
        DebugLog.i(TAG, "ATTACH package=${accessibilityService.packageName}")
    }

    fun detach() {
        detachInternal(notifySessionEnd = true)
    }

    fun onScroll(
        packageName: String,
        toIndex: Int?,
        rawScrollSeq: Long,
        eventElapsed: Long,
        fromIndex: Int? = null,
        scrollDeltaY: Float? = null
    ) {
        val fingerprint = ReelsFingerprints.forPackage(packageName) ?: return
        if (!fingerprint.hasDetection) return
        if (!AppPrefs.collectionEnabled.value) {
            onCollectionDisabled()
            return
        }

        val prevToIndex = lastIndexByPackage[packageName]
        val prevFromIndex = lastFromIndexByPackage[packageName]
        val direction = inferScrollDirection(
            fromIndex = fromIndex,
            prevFromIndex = prevFromIndex,
            toIndex = toIndex,
            prevToIndex = prevToIndex,
            scrollDeltaY = scrollDeltaY,
            fallback = lastDirectionByPackage[packageName] ?: ReelDirection.FORWARD
        )
        lastDirectionByPackage[packageName] = direction
        if (toIndex != null) {
            lastIndexByPackage[packageName] = toIndex
        }
        if (fromIndex != null) {
            lastFromIndexByPackage[packageName] = fromIndex
        }
        lastSeqByPackage[packageName] = rawScrollSeq

        if (_inReelsMode.value && _reelsPackage.value == packageName) {
            sessionRawScrolls++
        }

        evaluate(
            packageName = packageName,
            toIndex = toIndex,
            rawScrollSeq = rawScrollSeq,
            nowElapsed = eventElapsed,
            nowEpoch = System.currentTimeMillis(),
            trigger = "scroll",
            fromIndex = fromIndex,
            scrollDeltaY = scrollDeltaY
        )
        scheduleScrollRecheck(packageName, rawScrollSeq)
        publishStats()
    }

    fun onWindowChanged(packageName: String) {
        val fingerprint = ReelsFingerprints.forPackage(packageName) ?: return
        if (!fingerprint.hasDetection) return
        if (pendingWindowCheck != null) return

        // A window re-check may only credit a scroll from the active reels session,
        // and never one that was already credited. Entering Reels from the feed tab
        // (window state change, no swipe) must not mark the last feed scroll as a reel.
        val pendingSeq = lastSeqByPackage[packageName]?.takeIf { seq ->
            _inReelsMode.value &&
                _reelsPackage.value == packageName &&
                seq != lastCreditedSeqByPackage[packageName]
        }

        val runnable = Runnable {
            pendingWindowCheck = null
            evaluate(
                packageName,
                lastIndexByPackage[packageName],
                pendingSeq,
                SystemClock.elapsedRealtime(),
                System.currentTimeMillis(),
                "window-change"
            )
        }
        pendingWindowCheck = runnable
        handler.postDelayed(runnable, WINDOW_CHECK_DELAY_MS)
    }

    fun onForegroundChanged(packageName: String?) {
        _foregroundPackage.value = packageName
        publishStats()
        if (!_inReelsMode.value) return
        if (packageName == null || packageName != _reelsPackage.value) {
            exitMode("foreground-change", SystemClock.elapsedRealtime())
        }
    }

    fun onScreenOff() {
        _screenOn.value = false
        closeCurrent("screen-off")
        exitMode("screen-off")
        cancelPendingChecks()
        publishStats()
    }

    fun onScreenOn() {
        _screenOn.value = true
    }

    fun onCollectionDisabled() {
        closeCurrent("collection-off")
        exitMode("collection-off")
        cancelPendingChecks()
        publishStats()
    }

    fun resetSession() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowEpoch = System.currentTimeMillis()
        cancelSessionEndCheck()
        // Close the in-flight reel against the old session before starting the new one;
        // this keeps startEpoch >= reelSessionId for every stored row.
        closeCurrentAt(nowElapsed, "session-reset")
        sessionId = nowEpoch
        sessionActive = true
        sessionCount = 0
        sessionForward = 0
        sessionBack = 0
        sessionRawScrolls = 0
        sessionStartElapsed = nowElapsed
        confirmedElapsed.clear()
        dwellHistory.clear()
        lastDwellMs = null
        lastDwellClass = null
        quickSkipStreak = 0
        sessionSkipCount = 0
        MindyOverlayBus.resetSessionBaseline()
        clearSessionTrackingMaps(clearLatestScrollSignals = true)
        DebugLog.i(TAG, "SESSION_START id=$sessionId reason=manual-reset")
        if (!_inReelsMode.value) {
            // A reset outside Reels mode still expires like any other idle session.
            lastModeOffElapsed = nowElapsed
            scheduleSessionEnd()
        }
        publishStats()
    }

    fun tick() {
        // Collection can be switched off without any further accessibility event;
        // the 2 s tick closes Reels mode and lets the overlay hide.
        if (!AppPrefs.collectionEnabled.value && _inReelsMode.value) {
            onCollectionDisabled()
            return
        }
        if (sessionActive || _inReelsMode.value) {
            publishStats()
        }
    }

    /** Register a reel lifecycle observer (e.g., OCR checkpoint scheduler). */
    fun registerObserver(observer: ReelLifecycleObserver) {
        if (observer !in lifecycleObservers) {
            lifecycleObservers.add(observer)
        }
    }

    /** Unregister a reel lifecycle observer. */
    fun unregisterObserver(observer: ReelLifecycleObserver) {
        lifecycleObservers.remove(observer)
    }

    private fun detachInternal(notifySessionEnd: Boolean) {
        closeCurrent("detach")
        if (notifySessionEnd && sessionActive) {
            DebugLog.i(TAG, "SESSION_END id=$sessionId reason=detach")
        }
        sessionActive = false
        clearSessionTrackingMaps(clearLatestScrollSignals = true)
        _inReelsMode.value = false
        _reelsPackage.value = null
        current = null
        pending = null
        cancelPendingChecks()
        handler.removeCallbacksAndMessages(null)
        sessionEndCheck = null
        pendingWindowCheck = null
        service = null
        repository = null
        // Observers own their own lifetime: ScrollWatcherService and ScreenOcrService
        // unregister themselves. Clearing the list here silently dropped the OCR
        // scheduler every time the accessibility service reconnected.
        publishStats()
    }

    private fun scheduleScrollRecheck(
        packageName: String,
        rawScrollSeq: Long
    ) {
        pendingScrollCheck?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            pendingScrollCheck = null
            evaluate(
                packageName = packageName,
                toIndex = lastIndexByPackage[packageName],
                rawScrollSeq = rawScrollSeq,
                nowElapsed = SystemClock.elapsedRealtime(),
                nowEpoch = System.currentTimeMillis(),
                trigger = "scroll-delayed",
                fromIndex = lastFromIndexByPackage[packageName],
                scrollDeltaY = null
            )
        }
        pendingScrollCheck = runnable
        handler.postDelayed(runnable, SCROLL_CHECK_DELAY_MS)
    }

    private fun maybeScheduleStabilityCheck(
        packageName: String,
        rawScrollSeq: Long
    ) {
        val activePending = pending ?: return
        if (activePending.checks != 1 || activePending.autoChecks >= 2) return
        activePending.autoChecks++
        pendingStabilityCheck?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            pendingStabilityCheck = null
            evaluate(
                packageName = packageName,
                toIndex = lastIndexByPackage[packageName],
                rawScrollSeq = rawScrollSeq,
                nowElapsed = SystemClock.elapsedRealtime(),
                nowEpoch = System.currentTimeMillis(),
                trigger = "stability",
                fromIndex = lastFromIndexByPackage[packageName],
                scrollDeltaY = null
            )
        }
        pendingStabilityCheck = runnable
        handler.postDelayed(runnable, STABILITY_CHECK_DELAY_MS)
    }

    private fun evaluate(
        packageName: String,
        toIndex: Int?,
        rawScrollSeq: Long?,
        nowElapsed: Long,
        nowEpoch: Long,
        trigger: String,
        fromIndex: Int? = null,
        scrollDeltaY: Float? = null
    ) {
        val svc = service ?: return
        val fingerprint = ReelsFingerprints.forPackage(packageName) ?: return
        if (!fingerprint.hasDetection) return
        if (!_screenOn.value) return
        if (!AppPrefs.collectionEnabled.value) return

        val root = try {
            svc.rootInActiveWindow
        } catch (_: Throwable) {
            null
        }
        if (root == null) {
            DebugLog.d(TAG, "REEL_REJECT reason=no-root trigger=$trigger pkg=$packageName")
            return
        }

        try {
            val rootPackage = try {
                root.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
            if (rootPackage == null || rootPackage != packageName) {
                // Do not close a valid reel because the active window is transiently the
                // IME, our own overlay, or a system dialog.
                DebugLog.d(
                    TAG,
                    "REEL_REJECT reason=wrong-root trigger=$trigger pkg=$packageName " +
                        "root=${rootPackage ?: "-"}"
                )
                return
            }

            val commentsOpen = hasVisibleNode(root, fingerprint.commentsOpenId)
            val activeReel = current
            if (commentsOpen) {
                activeReel?.let { reel ->
                    if (!reel.commentsOpen) {
                        reel.commentsOpen = true
                        reel.commentsOpened = true
                        DebugLog.i(TAG, "REEL_COMMENTS_OPEN key=${reel.key}")
                        lifecycleObservers.forEach { it.onReelCommentsOpened(reel) }
                        publishStats()
                    }
                }
                return
            }
            // Comments closed: if we were tracking comments open, notify observers
            activeReel?.let { reel ->
                if (reel.commentsOpen) {
                    reel.commentsOpen = false
                    DebugLog.i(TAG, "REEL_COMMENTS_CLOSED key=${reel.key}")
                    lifecycleObservers.forEach { it.onReelCommentsClosed(reel) }
                    publishStats()
                }
            }

            // Generic fallbacks (YouTube Shorts / TikTok) list alternative version IDs, whereas
            // Instagram requires both its player container and like button together.
            val modeVisible = if (fingerprint.isGenericFallback) {
                fingerprint.modeIds.any { hasVisibleNode(root, it) }
            } else {
                fingerprint.modeIds.all { hasVisibleNode(root, it) }
            }
            if (!modeVisible) {
                if (_inReelsMode.value && _reelsPackage.value == packageName) {
                    exitMode("mode-ids-missing")
                } else {
                    DebugLog.d(
                        TAG,
                        "REEL_REJECT reason=not-in-reels trigger=$trigger pkg=$packageName"
                    )
                }
                return
            }

            enterModeIfNeeded(packageName, nowElapsed, nowEpoch, trigger)

            if (fingerprint.authorId.isBlank()) {
                handleGenericFeed(
                    packageName = packageName,
                    toIndex = toIndex,
                    fromIndex = fromIndex,
                    scrollDeltaY = scrollDeltaY,
                    rawScrollSeq = rawScrollSeq,
                    trigger = trigger,
                    nowElapsed = nowElapsed,
                    nowEpoch = nowEpoch
                )
                return
            }

            val author = findCenterAuthor(root, fingerprint.authorId)
            if (author == null) {
                DebugLog.d(TAG, "REEL_REJECT reason=not-in-reels trigger=$trigger missing-author")
                return
            }
            val likeText = findCenterText(root, fingerprint.likeCountId).orEmpty()
            val key = "${author.text}|$likeText"
            handleCandidate(
                packageName = packageName,
                key = key,
                author = author.text,
                likeCountText = likeText,
                toIndex = toIndex,
                rawScrollSeq = rawScrollSeq,
                nowElapsed = nowElapsed,
                nowEpoch = nowEpoch
            )
        } finally {
            recycle(root)
        }
    }

    private fun enterModeIfNeeded(
        packageName: String,
        nowElapsed: Long,
        nowEpoch: Long,
        trigger: String
    ) {
        if (_inReelsMode.value && _reelsPackage.value == packageName) return

        if (_inReelsMode.value) {
            exitMode("package-change")
        }

        _inReelsMode.value = true
        _reelsPackage.value = packageName
        lastStatsPackage = packageName
        cancelSessionEndCheck()
        lastModeOffElapsed = null

        if (!sessionActive) {
            startSession(nowElapsed, nowEpoch)
        }

        DebugLog.i(TAG, "MODE_ON pkg=$packageName trigger=$trigger")
        publishStats()
    }

    private fun startSession(nowElapsed: Long, nowEpoch: Long) {
        sessionId = nowEpoch
        sessionActive = true
        sessionCount = 0
        sessionForward = 0
        sessionBack = 0
        sessionRawScrolls = 0
        sessionStartElapsed = nowElapsed
        confirmedElapsed.clear()
        dwellHistory.clear()
        lastDwellMs = null
        lastDwellClass = null
        quickSkipStreak = 0
        sessionSkipCount = 0
        MindyOverlayBus.resetSessionBaseline()
        clearSessionTrackingMaps(clearLatestScrollSignals = false)
        DebugLog.i(TAG, "SESSION_START id=$sessionId")
    }

    private fun clearSessionTrackingMaps(clearLatestScrollSignals: Boolean) {
        visitedHistoryByPackage.clear()
        genericCursorByPackage.clear()
        genericReelSeqByPackage.clear()
        if (clearLatestScrollSignals) {
            lastIndexByPackage.clear()
            lastFromIndexByPackage.clear()
            lastDirectionByPackage.clear()
        }
    }

    /**
     * YouTube Shorts and TikTok expose no per-reel author or like-count IDs. Tracks logical
     * forward/back cursor steps (coalescing fling bursts) so scrolling back does not
     * double-count. These reels carry reelId = 0 and an empty author.
     */
    private fun handleGenericFeed(
        packageName: String,
        toIndex: Int?,
        fromIndex: Int?,
        scrollDeltaY: Float?,
        rawScrollSeq: Long?,
        trigger: String,
        nowElapsed: Long,
        nowEpoch: Long
    ) {
        val active = current
        val sameFeed = active != null && active.packageName == packageName && active.reelId == 0L
        val cursor = genericCursorByPackage.getOrPut(packageName) { GenericFeedCursor() }

        if (!sameFeed) {
            if (active != null) {
                closeCurrentAt(nowElapsed, "new-reel")
            }
            cursor.onEnter(toIndex, fromIndex, nowElapsed, fromScroll = trigger == "scroll")
            if (rawScrollSeq != null) {
                genericReelSeqByPackage[packageName] = rawScrollSeq
            }
            current = CurrentReel(
                packageName = packageName,
                key = "generic|$packageName|${toIndex ?: "-"}",
                author = "",
                startElapsed = nowElapsed,
                startEpoch = nowEpoch,
                likeCountText = "",
                indexAtStart = toIndex,
                direction = ReelDirection.FORWARD,
                reelId = 0,
                isRevisit = false
            )
            pending = null
            countConfirmed(ReelDirection.FORWARD, nowElapsed, isRevisit = false)
            DebugLog.i(TAG, "REEL_CONFIRMED generic pkg=$packageName idx=${toIndex ?: "-"} dir=FORWARD")
            publishStats()
            lifecycleObservers.forEach { it.onReelStarted(current!!) }
            return
        }

        if (trigger != "scroll" || rawScrollSeq == null || genericReelSeqByPackage[packageName] == rawScrollSeq) {
            return
        }
        genericReelSeqByPackage[packageName] = rawScrollSeq

        val step = cursor.onScroll(toIndex, fromIndex, scrollDeltaY, nowElapsed)
        if (!step.accepted) {
            DebugLog.d(
                TAG,
                "REEL_REJECT reason=generic-coalesce pkg=$packageName delta=${scrollDeltaY ?: "-"}"
            )
            return
        }

        closeCurrentAt(nowElapsed, "new-reel")
        current = CurrentReel(
            packageName = packageName,
            key = "generic|$packageName|${step.position}",
            author = "",
            startElapsed = nowElapsed,
            startEpoch = nowEpoch,
            likeCountText = "",
            indexAtStart = toIndex,
            direction = step.direction,
            reelId = 0,
            isRevisit = step.isRevisit
        )
        pending = null
        countConfirmed(step.direction, nowElapsed, isRevisit = step.isRevisit)
        DebugLog.i(
            TAG,
            "REEL_CONFIRMED generic pkg=$packageName pos=${step.position} " +
                "idx=${toIndex ?: "-"} dir=${step.direction} revisit=${step.isRevisit}"
        )
        publishStats()
        lifecycleObservers.forEach { it.onReelStarted(current!!) }
    }

    private fun handleCandidate(
        packageName: String,
        key: String,
        author: String,
        likeCountText: String,
        toIndex: Int?,
        rawScrollSeq: Long?,
        nowElapsed: Long,
        nowEpoch: Long
    ) {
        val active = current
        if (active == null) {
            val history = visitedHistoryByPackage.getOrPut(packageName) { VisitedReelHistory() }
            val isRevisit = history.isRevisit(
                key = key,
                author = author,
                likeCountText = likeCountText,
                index = toIndex,
                direction = ReelDirection.FORWARD
            )
            history.record(key, author, likeCountText, toIndex)
            val reelId = nextReelId++
            current = CurrentReel(
                packageName = packageName,
                key = key,
                author = author,
                startElapsed = nowElapsed,
                startEpoch = nowEpoch,
                likeCountText = likeCountText,
                indexAtStart = toIndex,
                direction = ReelDirection.FORWARD,
                reelId = reelId,
                isRevisit = isRevisit
            )
            pending = null
            if (toIndex != null) lastIndexByPackage[packageName] = toIndex
            countConfirmed(ReelDirection.FORWARD, nowElapsed, isRevisit = isRevisit)
            if (!isRevisit) {
                markCounted(packageName, rawScrollSeq, reelId)
            }
            DebugLog.i(TAG, "REEL_ENTER key=$key idx=${toIndex ?: "-"} revisit=$isRevisit")
            DebugLog.i(TAG, "REEL_CONFIRMED key=$key idx=${toIndex ?: "-"} dir=FORWARD revisit=$isRevisit")
            publishStats()
            // Notify observers (e.g., OCR checkpoint scheduler)
            lifecycleObservers.forEach { it.onReelStarted(current!!) }
            return
        }

        // The user's own Like (or another user's) moves the like count by one and changes
        // the key. That must not split the reel into a new one.
        val likeJitter = key != active.key && isLikeCountJitter(active, author, likeCountText)
        if (likeJitter) {
            active.likeCountText = likeCountText
            visitedHistoryByPackage[packageName]?.record(key, author, likeCountText, active.indexAtStart)
        }
        val keyChanged = key != active.key && !likeJitter
        val indexChanged = toIndex != null &&
            active.indexAtStart != null &&
            toIndex != active.indexAtStart

        if (!keyChanged && !indexChanged) {
            if (pending != null) {
                DebugLog.d(TAG, "REEL_REJECT reason=same-key key=$key")
                pending = null
            }
            return
        }

        val identity = if (keyChanged) {
            "$key@${toIndex ?: "-"}"
        } else {
            "$key@$toIndex"
        }
        val existing = pending
        if (existing == null || existing.identity != identity) {
            if (existing != null) {
                DebugLog.d(TAG, "REEL_REJECT reason=not-stable key=${existing.key}")
            }
            pending = PendingCandidate(
                identity = identity,
                key = key,
                author = author,
                likeCountText = likeCountText,
                firstSeenElapsed = nowElapsed,
                firstSeenEpoch = nowEpoch,
                firstSeenRawSeq = rawScrollSeq,
                index = toIndex
            )
            maybeScheduleStabilityCheck(packageName, rawScrollSeq ?: 0L)
            return
        }

        existing.checks++
        val stableFor = nowElapsed - existing.firstSeenElapsed
        if (existing.checks < 2 && stableFor < CANDIDATE_STABLE_MS) {
            return
        }

        confirmCandidate(existing)
    }

    private fun confirmCandidate(candidate: PendingCandidate) {
        val previous = current ?: return
        val direction = when {
            candidate.index != null &&
                previous.indexAtStart != null &&
                candidate.index != previous.indexAtStart -> {
                if (candidate.index < previous.indexAtStart) {
                    ReelDirection.BACK
                } else {
                    ReelDirection.FORWARD
                }
            }
            else -> lastDirectionByPackage[previous.packageName] ?: ReelDirection.FORWARD
        }

        val history = visitedHistoryByPackage.getOrPut(previous.packageName) { VisitedReelHistory() }
        val isRevisit = history.isRevisit(
            key = candidate.key,
            author = candidate.author,
            likeCountText = candidate.likeCountText,
            index = candidate.index,
            direction = direction
        )
        history.record(
            key = candidate.key,
            author = candidate.author,
            likeCountText = candidate.likeCountText,
            index = candidate.index
        )

        closeCurrentAt(candidate.firstSeenElapsed, "new-reel")
        val newReelId = nextReelId++
        current = CurrentReel(
            packageName = previous.packageName,
            key = candidate.key,
            author = candidate.author,
            startElapsed = candidate.firstSeenElapsed,
            startEpoch = candidate.firstSeenEpoch,
            likeCountText = candidate.likeCountText,
            indexAtStart = candidate.index ?: previous.indexAtStart,
            direction = direction,
            reelId = newReelId,
            isRevisit = isRevisit
        )
        pending = null
        pendingStabilityCheck?.let { handler.removeCallbacks(it) }
        pendingStabilityCheck = null
        if (candidate.index != null) {
            lastIndexByPackage[previous.packageName] = candidate.index
        }
        countConfirmed(direction, candidate.firstSeenElapsed, isRevisit = isRevisit)
        if (!isRevisit) {
            markCounted(previous.packageName, candidate.firstSeenRawSeq, newReelId)
        }
        DebugLog.i(
            TAG,
            "REEL_CONFIRMED key=${candidate.key} idx=${candidate.index ?: "-"} " +
                "dir=$direction revisit=$isRevisit"
        )
        publishStats()
        // Notify observers (e.g., OCR checkpoint scheduler)
        lifecycleObservers.forEach { it.onReelStarted(current!!) }
    }

    private fun countConfirmed(
        direction: ReelDirection,
        atElapsed: Long,
        isRevisit: Boolean
    ) {
        if (!sessionActive) {
            startSession(atElapsed, System.currentTimeMillis())
        }
        if (isRevisit) {
            if (direction == ReelDirection.BACK) {
                sessionBack++
            }
            return
        }
        sessionCount++
        when (direction) {
            ReelDirection.FORWARD -> sessionForward++
            ReelDirection.BACK -> sessionBack++
        }
        confirmedElapsed.addLast(atElapsed)
        pruneConfirmed()
    }

    private fun closeCurrent(reason: String) {
        closeCurrentAt(SystemClock.elapsedRealtime(), reason)
    }

    private fun closeCurrentAt(endElapsed: Long, reason: String) {
        val reel = current ?: return
        current = null
        pending = null
        pendingStabilityCheck?.let { handler.removeCallbacks(it) }
        pendingStabilityCheck = null

        val dwell = (endElapsed - reel.startElapsed).coerceAtLeast(0L)
        val dwellClass = classifyDwell(dwell)
        val endEpoch = reel.startEpoch + dwell
        lastDwellMs = dwell
        lastDwellClass = dwellClass
        dwellHistory.addLast(dwell)
        while (dwellHistory.size > DWELL_HISTORY_SIZE) {
            dwellHistory.removeFirst()
        }
        if (dwellClass == DwellClasses.SKIP) {
            sessionSkipCount++
        }
        if (dwell < QUICK_SKIP_MAX_MS) {
            quickSkipStreak++
        } else {
            quickSkipStreak = 0
        }

        repository?.insertReel(
            ReelView(
                packageName = reel.packageName,
                reelKey = reel.key,
                author = reel.author,
                startEpoch = reel.startEpoch,
                endEpoch = endEpoch,
                dwellMs = dwell,
                dwellClass = dwellClass,
                likeCountText = reel.likeCountText.ifBlank { null },
                indexAtStart = reel.indexAtStart,
                direction = reel.direction.name,
                commentsOpen = reel.commentsOpen,
                reelSessionId = sessionId ?: reel.startEpoch,
                reelId = reel.reelId
            )
        )
        DebugLog.i(
            TAG,
            "REEL_CLOSE key=${reel.key} dwell=${dwell}ms class=$dwellClass " +
                "reason=$reason comments=${reel.commentsOpen}"
        )
        // Notify observers (e.g., OCR checkpoint scheduler)
        lifecycleObservers.forEach { it.onReelClosed(reel, dwell, reason) }
        publishStats()
    }

    private fun exitMode(reason: String, endElapsed: Long = SystemClock.elapsedRealtime()) {
        if (!_inReelsMode.value) return
        closeCurrentAt(endElapsed, reason)
        _inReelsMode.value = false
        _reelsPackage.value = null
        lastModeOffElapsed = SystemClock.elapsedRealtime()
        cancelPendingChecks()
        DebugLog.i(TAG, "MODE_OFF reason=$reason")
        if (sessionActive) {
            scheduleSessionEnd()
        }
        publishStats()
    }

    private fun scheduleSessionEnd() {
        cancelSessionEndCheck()
        val runnable = Runnable {
            sessionEndCheck = null
            val offElapsed = lastModeOffElapsed
            if (
                !_inReelsMode.value &&
                sessionActive &&
                offElapsed != null &&
                SystemClock.elapsedRealtime() - offElapsed >= SESSION_GAP_MS
            ) {
                sessionActive = false
                clearSessionTrackingMaps(clearLatestScrollSignals = true)
                DebugLog.i(TAG, "SESSION_END id=$sessionId count=$sessionCount")
                publishStats()
            }
        }
        sessionEndCheck = runnable
        handler.postDelayed(runnable, SESSION_GAP_MS + 100L)
    }

    private fun cancelSessionEndCheck() {
        sessionEndCheck?.let { handler.removeCallbacks(it) }
        sessionEndCheck = null
    }

    private fun cancelPendingChecks() {
        pendingScrollCheck?.let { handler.removeCallbacks(it) }
        pendingScrollCheck = null
        pendingStabilityCheck?.let { handler.removeCallbacks(it) }
        pendingStabilityCheck = null
        pendingWindowCheck?.let { handler.removeCallbacks(it) }
        pendingWindowCheck = null
    }

    private fun markCounted(packageName: String, rawScrollSeq: Long?, reelId: Long) {
        if (rawScrollSeq == null || rawScrollSeq <= 0L) return
        // One raw scroll must never be credited twice, even when several window
        // re-checks observe the transition before the next swipe.
        if (lastCreditedSeqByPackage[packageName] == rawScrollSeq) return
        lastCreditedSeqByPackage[packageName] = rawScrollSeq
        repository?.markScrollCounted(packageName, rawScrollSeq, reelId)
    }

    private fun publishStats() {
        pruneConfirmed()
        val average = if (dwellHistory.isEmpty()) {
            null
        } else {
            dwellHistory.average().toLong()
        }
        val median = if (dwellHistory.isEmpty()) {
            null
        } else {
            val sorted = dwellHistory.sorted()
            val middle = sorted.size / 2
            if (sorted.size % 2 == 0) {
                (sorted[middle - 1] + sorted[middle]) / 2
            } else {
                sorted[middle]
            }
        }
        val reelsPerMinute = confirmedElapsed.size
        val mood = when {
            quickSkipStreak >= RED_STREAK || reelsPerMinute >= RED_REELS_PER_MIN ->
                ReelMood.RED
            reelsPerMinute >= AMBER_REELS_PER_MIN -> ReelMood.AMBER
            else -> ReelMood.CALM
        }
        val activeCurrent = current
        val elapsed = if (sessionActive) {
            (SystemClock.elapsedRealtime() - sessionStartElapsed).coerceAtLeast(0L)
        } else {
            0L
        }

        // Aggregate OCR stats from all observers (only OcrCheckpointScheduler implements non-defaults)
        var ocrAttached = false
        var ocrSavedCount = 0
        var ocrDedupedCount = 0
        var ocrEmptyCount = 0
        var ocrSkippedCount = 0
        var nextCheckpointIdx: Int? = null
        var nextCheckpointAtElapsed: Long? = null

        lifecycleObservers.forEach { observer ->
            if (observer.isOcrAttached()) {
                ocrAttached = true
                ocrSavedCount += observer.getOcrSavedCount()
                ocrDedupedCount += observer.getOcrDedupedCount()
                ocrEmptyCount += observer.getOcrEmptyCount()
                ocrSkippedCount += observer.getOcrSkippedCount()
                nextCheckpointIdx = observer.getNextCheckpointIndex()
                nextCheckpointAtElapsed = observer.getNextCheckpointAtElapsed()
            }
        }

        _stats.value = ReelStats(
            inReelsMode = _inReelsMode.value,
            packageName = _reelsPackage.value ?: lastStatsPackage,
            sessionId = sessionId,
            sessionActive = sessionActive,
            sessionCount = sessionCount,
            sessionRawScrolls = sessionRawScrolls,
            forwardCount = sessionForward,
            backCount = sessionBack,
            currentAuthor = activeCurrent?.author,
            currentIndex = activeCurrent?.indexAtStart,
            commentsOpen = activeCurrent?.commentsOpen ?: false,
            lastDwellMs = lastDwellMs,
            lastDwellClass = lastDwellClass,
            averageDwellMs = average,
            medianDwellMs = median,
            reelsPerMinute = reelsPerMinute,
            quickSkipStreak = quickSkipStreak,
            sessionElapsedMs = elapsed,
            mood = mood,
            currentReelId = activeCurrent?.reelId?.takeIf { it > 0 },
            nextCheckpointIndex = nextCheckpointIdx,
            nextCheckpointAtElapsed = nextCheckpointAtElapsed,
            ocrAttached = ocrAttached,
            ocrSavedCount = ocrSavedCount,
            ocrDedupedCount = ocrDedupedCount,
            ocrEmptyCount = ocrEmptyCount,
            ocrSkippedCount = ocrSkippedCount,
            sessionSkipCount = sessionSkipCount
        )
        // Notify observers of updated stats
        lifecycleObservers.forEach { it.updateStats(_stats.value) }
    }

    private fun pruneConfirmed() {
        val cutoff = SystemClock.elapsedRealtime() - METRIC_WINDOW_MS
        while (confirmedElapsed.isNotEmpty() && confirmedElapsed.first() < cutoff) {
            confirmedElapsed.removeFirst()
        }
    }

    private fun classifyDwell(dwellMs: Long): String = when {
        dwellMs < SKIP_MAX_MS -> DwellClasses.SKIP
        dwellMs < GLANCE_MAX_MS -> DwellClasses.GLANCE
        dwellMs < WATCH_MAX_MS -> DwellClasses.WATCH
        dwellMs <= ENGAGED_MAX_MS -> DwellClasses.ENGAGED
        else -> DwellClasses.LINGER
    }

    private fun isLikeCountJitter(
        active: CurrentReel,
        author: String,
        likeCountText: String
    ): Boolean = isLikeCountWithinJitter(
        previousAuthor = active.author,
        previousLikeCountText = active.likeCountText,
        author = author,
        likeCountText = likeCountText
    )

    private fun hasVisibleNode(root: AccessibilityNodeInfo, viewId: String): Boolean {
        if (viewId.isBlank()) return false
        val nodes = try {
            root.findAccessibilityNodeInfosByViewId(viewId)
        } catch (_: Throwable) {
            null
        } ?: return false
        var visible = false
        try {
            for (node in nodes) {
                try {
                    if (node.isVisibleToUser) {
                        visible = true
                        break
                    }
                } catch (_: Throwable) {
                    // Ignore a node that detached mid-read.
                }
            }
        } finally {
            nodes.forEach { recycle(it) }
        }
        return visible
    }

    private fun findCenterAuthor(root: AccessibilityNodeInfo, viewId: String): AuthorCandidate? {
        if (viewId.isBlank()) return null
        val nodes = try {
            root.findAccessibilityNodeInfosByViewId(viewId)
        } catch (_: Throwable) {
            null
        } ?: return null
        val centerY = screenCenterY()
        var best: AuthorCandidate? = null
        try {
            for (node in nodes) {
                try {
                    if (!node.isVisibleToUser) continue
                    val text = node.text?.toString()?.trim().orEmpty()
                    if (text.isBlank()) continue
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    if (rect.width() <= 0 || rect.height() <= 0) continue
                    val distance = if (centerY in rect.top..rect.bottom) {
                        0
                    } else {
                        abs(rect.centerY() - centerY)
                    }
                    val currentBest = best
                    if (currentBest == null || distance < currentBest.distance) {
                        best = AuthorCandidate(text, distance)
                    }
                } catch (_: Throwable) {
                    // Ignore a node that detached mid-read.
                }
            }
        } finally {
            nodes.forEach { recycle(it) }
        }
        return best
    }

    private fun findCenterText(root: AccessibilityNodeInfo, viewId: String): String? {
        if (viewId.isBlank()) return null
        val nodes = try {
            root.findAccessibilityNodeInfosByViewId(viewId)
        } catch (_: Throwable) {
            null
        } ?: return null
        val centerY = screenCenterY()
        var best: NodeTextCandidate? = null
        try {
            for (node in nodes) {
                try {
                    if (!node.isVisibleToUser) continue
                    val text = node.text?.toString()?.trim().orEmpty()
                    if (text.isBlank()) continue
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    if (rect.width() <= 0 || rect.height() <= 0) continue
                    val distance = if (centerY in rect.top..rect.bottom) {
                        0
                    } else {
                        abs(rect.centerY() - centerY)
                    }
                    val currentBest = best
                    if (currentBest == null || distance < currentBest.distance) {
                        best = NodeTextCandidate(text, distance)
                    }
                } catch (_: Throwable) {
                    // Ignore a node that detached mid-read.
                }
            }
        } finally {
            nodes.forEach { recycle(it) }
        }
        return best?.text
    }

    private fun screenCenterY(): Int {
        val height = service?.resources?.displayMetrics?.heightPixels ?: 0
        return height / 2
    }

    private fun recycle(node: AccessibilityNodeInfo?) {
        try {
            node?.recycle()
        } catch (_: Throwable) {
            // Already recycled or the platform ignores recycle().
        }
    }
}
