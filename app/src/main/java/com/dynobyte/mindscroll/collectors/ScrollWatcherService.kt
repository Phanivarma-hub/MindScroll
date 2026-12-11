package com.dynobyte.mindscroll.collectors

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.dynobyte.mindscroll.data.ClickEvent
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.TextItem
import com.dynobyte.mindscroll.data.TextSnapshot
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.decide.ActionLauncher
import com.dynobyte.mindscroll.decide.ActivityRecommender
import com.dynobyte.mindscroll.decide.FastScrollNudgeDetector
import com.dynobyte.mindscroll.decide.GuidanceCoordinator
import com.dynobyte.mindscroll.decide.LlmClient
import com.dynobyte.mindscroll.decide.NudgeDetector
import com.dynobyte.mindscroll.learn.MaintenanceRuntime
import com.dynobyte.mindscroll.learn.ModelTrainer
import com.dynobyte.mindscroll.overlay.ExitMomentOverlayHost
import com.dynobyte.mindscroll.overlay.GuidanceCardController
import com.dynobyte.mindscroll.overlay.ReelOverlayController
import com.dynobyte.mindscroll.reels.CurrentReel
import com.dynobyte.mindscroll.reels.OcrCheckpointScheduler
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.reels.ReelsFingerprints
import com.dynobyte.mindscroll.understand.DigestBuilder
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.TextCleaner
import com.dynobyte.mindscroll.understand.WordStatsStore
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.Permissions
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.HashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private const val TAG = "MS_R"

class ScrollWatcherService : AccessibilityService(), ReelLifecycleObserver {

    private data class TreeResult(
        val items: List<TextItem>,
        val nodesVisited: Int,
        val hash: String
    )

    private val lastScrollAt = HashMap<String, Long>()
    private val lastDumpAt = HashMap<String, Long>()
    private val lastDumpHash = HashMap<String, String>()

    private var imePackages: Set<String> = emptySet()
    private var lastImeRefresh = 0L
    private var homePackages: Set<String> = emptySet()
    private var lastHomeRefresh = 0L
    private lateinit var repository: Repository
    private var overlayController: ReelOverlayController? = null
    private var ocrScheduler: OcrCheckpointScheduler? = null
    private var screenshotOcr: AccessibilityScreenshotOcr? = null

    private var intelligenceScope: CoroutineScope? = null
    private var modelTrainer: ModelTrainer? = null
    private var guidanceCoordinator: GuidanceCoordinator? = null
    private var digestBuilder: DigestBuilder? = null

    private val handler = Handler(Looper.getMainLooper())
    private val rawScrollSeq = AtomicLong(System.currentTimeMillis())
    private var discoveryScheduled = false
    private var receiverRegistered = false

    // Track if we've already emitted the forced t=0 snapshot for the current reel
    private var forcedTSnapshotForReelId: Long? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    ReelTracker.onScreenOff()
                    DebugLog.i(TAG, "SCREEN_OFF")
                }

                Intent.ACTION_SCREEN_ON -> {
                    ReelTracker.onScreenOn()
                    DebugLog.i(TAG, "SCREEN_ON")
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = Repository.get(this)
        refreshImePackages()
        refreshHomePackages()
        HealthState.setAccessibilityConnected(true)
        ReelTracker.attach(this, repository)
        ReelTracker.registerObserver(this)
        startAutoCapture()
        startIntelligence()
        // The receiver only reports future transitions; seed the current screen state.
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (power.isInteractive) {
            ReelTracker.onScreenOn()
        } else {
            ReelTracker.onScreenOff()
        }
        overlayController?.detach()
        overlayController = ReelOverlayController(this).also { it.attach() }
        ExitMomentOverlayHost.detach()
        registerScreenReceiver()
        scheduleDiscovery()
        DebugLog.i("MS_A", "Accessibility service connected")
        DebugLog.i(
            "MS_PERM",
            "Accessibility connected; enabled=${Permissions.accessibilityEnabled(this)}"
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        HealthState.setAccessibilityConnected(false)
        teardown()
        DebugLog.i("MS_A", "Accessibility service unbound")
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        HealthState.setAccessibilityConnected(false)
        DebugLog.w("MS_A", "Accessibility service interrupted")
    }

    override fun onDestroy() {
        HealthState.setAccessibilityConnected(false)
        teardown()
        DebugLog.i("MS_A", "Accessibility service destroyed")
        super.onDestroy()
    }

    private fun teardown() {
        handler.removeCallbacksAndMessages(null)
        discoveryScheduled = false
        unregisterScreenReceiver()
        overlayController?.detach()
        overlayController = null
        stopAutoCapture()
        stopIntelligence()
        ExitMomentOverlayHost.detach()
        ReelTracker.unregisterObserver(this)
        ReelTracker.detach()
    }

    /**
     * Arms the app when Android binds the accessibility service, including after a reboot.
     * A user pause is stored in preferences and is respected here.
     */
    private fun startAutoCapture() {
        if (AppPrefs.consentGiven.value && AppPrefs.collectionEnabled.value) {
            CollectionService.start(this)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            DebugLog.w("MS_B", "Auto-OCR needs Android 11 (API 30); OCR stays off")
            HealthState.setScreenCaptureRunning(false)
            return
        }

        if (ocrScheduler == null) {
            val capturer = AccessibilityScreenshotOcr(this)
            val scheduler = OcrCheckpointScheduler(repository, capturer)
            screenshotOcr = capturer
            ocrScheduler = scheduler
            ReelTracker.registerObserver(scheduler)
            DebugLog.i("MS_B", "Auto-OCR scheduler registered (accessibility screenshots)")
        }
        HealthState.setScreenCaptureRunning(true)
    }

    private fun stopAutoCapture() {
        ocrScheduler?.let { scheduler ->
            scheduler.shutdown()
            ReelTracker.unregisterObserver(scheduler)
            DebugLog.i("MS_B", "Auto-OCR scheduler unregistered")
        }
        ocrScheduler = null
        screenshotOcr?.release()
        screenshotOcr = null
        HealthState.setScreenCaptureRunning(false)
    }

    /**
     * Builds the understand/decide/learn loop. DigestBuilder and the coordinator are
     * registered as reel observers only after the service's own observer, so the OCR
     * snapshot for a closed reel is already requested before the digest barrier runs.
     */
    private fun startIntelligence() {
        if (digestBuilder != null || guidanceCoordinator != null) return

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val filler = FillerScorer()
        val stats = WordStatsStore(repository, filler)
        val cleaner = TextCleaner(stats)
        val detector = NudgeDetector()
        val fastNudge = FastScrollNudgeDetector()
        val llmClient = LlmClient()
        val activityRecommender = ActivityRecommender(llmClient)
        val trainer = ModelTrainer(repository, stats, filler, detector, scope)
        val cardController = GuidanceCardController(this)
        val coordinator = GuidanceCoordinator(
            repository = repository,
            filler = filler,
            detector = detector,
            nudge = fastNudge,
            activity = activityRecommender,
            trainer = trainer,
            card = cardController,
            launcher = ActionLauncher(this)
        )
        val digest = DigestBuilder(repository, stats, cleaner, coordinator)

        ReelTracker.registerObserver(coordinator)
        ReelTracker.registerObserver(digest)

        intelligenceScope = scope
        modelTrainer = trainer
        guidanceCoordinator = coordinator
        digestBuilder = digest
        MaintenanceRuntime.attach(trainer)
        DebugLog.i("MS_DECIDE", "Intelligence loop attached")
    }

    private fun stopIntelligence() {
        digestBuilder?.let {
            ReelTracker.unregisterObserver(it)
            it.shutdown()
        }
        guidanceCoordinator?.let {
            ReelTracker.unregisterObserver(it)
            it.shutdown()
        }
        modelTrainer?.let { MaintenanceRuntime.detach(it) }
        intelligenceScope?.cancel()
        intelligenceScope = null
        modelTrainer = null
        guidanceCoordinator = null
        digestBuilder = null
        DebugLog.i("MS_DECIDE", "Intelligence loop detached")
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        try {
            registerReceiver(screenReceiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            })
            receiverRegistered = true
        } catch (t: Throwable) {
            DebugLog.e("MS_A", "Failed to register screen receiver", t)
        }
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Throwable) {
            // Already unregistered.
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        try {
            handleEvent(event)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_A", "Unhandled accessibility event error", t)
        }
    }

    private fun handleEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (packageName == this.packageName) return
        if (isIme(packageName)) return

        // Archived timestamps are always wall-clock epoch milliseconds. Durations
        // that stay inside the process use SystemClock.elapsedRealtime() instead.
        val timestamp = System.currentTimeMillis()

        val watched = WatchedApps.isWatched(packageName)
        val homeLauncher = isHomeLauncher(packageName)
        val foregroundEvent = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            // A watched app or home launcher emitting content changes confirms foreground state.
            ((watched || homeLauncher) && event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        if (foregroundEvent && !isSystemUiPackage(packageName)) {
            val previousPkg = ForegroundTracker.current.value?.packageName
            ForegroundTracker.update(packageName, timestamp)
            // Any real foreground app change matters: an unwatched app also ends Reels
            // mode and should hide the overlay even though its events are not captured.
            ReelTracker.onForegroundChanged(packageName)

            val selfClosedRecently = ExitMomentOverlayHost.wasMindScrollClosedRecently()
            val exitedTrackedOrSelf = previousPkg != null &&
                !isHomeLauncher(previousPkg) &&
                (previousPkg == this.packageName || WatchedApps.isWatched(previousPkg))

            if (homeLauncher && (exitedTrackedOrSelf || selfClosedRecently)) {
                val sourcePkg = when {
                    selfClosedRecently -> this.packageName
                    previousPkg != null -> previousPkg
                    else -> this.packageName
                }
                ExitMomentOverlayHost.maybeShowFromService(
                    context = this,
                    exitedPackage = sourcePkg,
                    useAccessibilityWindow = true
                )
            }
        }

        if (!AppPrefs.collectionEnabled.value) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (watched) {
                    recordScroll(event, packageName, timestamp)
                }
            }

            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (watched) {
                    recordClick(event, packageName, timestamp)
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (watched) {
                    dumpTreeIfAllowed(packageName, timestamp)
                    ReelTracker.onWindowChanged(packageName)
                }
            }
        }
    }

    private fun recordScroll(event: AccessibilityEvent, packageName: String, timestamp: Long) {
        val previous = lastScrollAt[packageName]
        val gapMs = previous?.let { (timestamp - it).coerceAtLeast(0) }
        lastScrollAt[packageName] = timestamp

        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            event.scrollDeltaY.toFloat()
        } else {
            null
        }
        val fromIndex = event.fromIndex.takeIf { it >= 0 }
        val toIndex = event.toIndex.takeIf { it >= 0 }
        val itemCount = event.itemCount.takeIf { it >= 0 }
        val seq = rawScrollSeq.incrementAndGet()

        // Attach current reelId if we're in an active confirmed reel
        val reelId = ReelTracker.currentReel?.reelId?.takeIf { it > 0 }

        repository.insertScroll(
            ScrollEvent(
                timestamp = timestamp,
                packageName = packageName,
                gapMs = gapMs,
                scrollDeltaY = deltaY,
                fromIndex = fromIndex,
                toIndex = toIndex,
                itemCount = itemCount,
                countedAsReel = false,
                rawScrollSeq = seq,
                reelId = reelId
            )
        )
        Counters.recordScroll(packageName, timestamp)
        ReelTracker.onScroll(
            packageName = packageName,
            toIndex = toIndex,
            rawScrollSeq = seq,
            eventElapsed = SystemClock.elapsedRealtime()
        )
        DebugLog.d(
            "MS_A",
            "SCROLL pkg=$packageName gap=${gapMs ?: "-"} delta=${deltaY ?: "-"} " +
                "from=${fromIndex ?: "-"} to=${toIndex ?: "-"} count=${itemCount ?: "-"} " +
                "seq=$seq reelId=${reelId ?: "-"}"
        )
    }

    private fun recordClick(event: AccessibilityEvent, packageName: String, timestamp: Long) {
        val description = event.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val text = event.text.joinToString(" ").trim().takeIf { it.isNotEmpty() }
        val source = event.source
        val viewId = try {
            source?.viewIdResourceName
        } finally {
            try {
                source?.recycle()
            } catch (_: Throwable) {
                // Node was already recycled by the framework.
            }
        }
        val searchable = listOfNotNull(description, text).joinToString(" ")
        val isEngagement = ENGAGEMENT_REGEX.containsMatchIn(searchable)

        // Attach current reelId if we're in an active confirmed reel
        val reelId = ReelTracker.currentReel?.reelId?.takeIf { it > 0 }

        repository.insertClick(
            ClickEvent(
                timestamp = timestamp,
                packageName = packageName,
                contentDescription = description,
                text = text,
                viewId = viewId,
                isEngagement = isEngagement,
                reelId = reelId
            )
        )
        Counters.recordClick(packageName, timestamp)
        ReelTracker.onClick(
            packageName = packageName,
            viewId = viewId,
            text = text,
            contentDescription = description,
            timestampEpoch = timestamp
        )
        DebugLog.d(
            "MS_A",
            "CLICK pkg=$packageName engagement=$isEngagement " +
                "viewId=${viewId ?: "-"} text=${(text ?: description ?: "").take(120)} reelId=${reelId ?: "-"}"
        )
    }

    private fun dumpTreeIfAllowed(packageName: String, timestamp: Long) {
        val now = SystemClock.elapsedRealtime()
        val last = lastDumpAt[packageName]
        if (last != null && now - last < DUMP_THROTTLE_MS) {
            Counters.recordThrottled()
            DebugLog.v("MS_A", "TEXT throttled pkg=$packageName reason=min-interval")
            return
        }
        lastDumpAt[packageName] = now

        val root = rootInActiveWindow ?: run {
            DebugLog.v("MS_A", "TEXT dump skipped pkg=$packageName reason=null-root")
            return
        }

        val rootPackage = try {
            root.packageName?.toString()
        } catch (_: Throwable) {
            null
        }
        if (rootPackage != null && (rootPackage == this.packageName || isIme(rootPackage))) {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
            DebugLog.v("MS_A", "TEXT dump skipped pkg=$packageName reason=own-or-ime-root")
            return
        }

        val started = SystemClock.elapsedRealtime()
        val result = try {
            walkTree(root, packageName)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_A", "Tree walk failed pkg=$packageName", t)
            return
        } finally {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
        val elapsed = SystemClock.elapsedRealtime() - started
        DebugLog.d(
            "MS_A",
            "TEXT dump pkg=$packageName nodes=${result.nodesVisited} " +
                "texts=${result.items.size} ms=$elapsed"
        )

        if (result.items.isEmpty()) return

        if (lastDumpHash[packageName] == result.hash) {
            Counters.recordDeduped()
            DebugLog.v("MS_A", "TEXT unchanged pkg=$packageName hash=${result.hash.take(12)}")
            return
        }
        lastDumpHash[packageName] = result.hash

        val hashtags = result.items
            .flatMap { item -> HASHTAG_REGEX.findAll(item.text).map { it.value }.toList() }
            .distinct()
            .joinToString(" ")
        val caption = captionCandidate(result.items)

        // Attach current reelId if we're in an active confirmed reel
        val reelId = ReelTracker.currentReel?.reelId?.takeIf { it > 0 }

        repository.insertText(
            TextSnapshot(
                timestamp = timestamp,
                packageName = packageName,
                itemsJson = JsonCodec.encodeTextItems(result.items),
                itemCount = result.items.size,
                hash = result.hash,
                hashtags = hashtags,
                caption = caption,
                reelId = reelId
            )
        )
        Counters.recordText(packageName, timestamp)
        DebugLog.d(
            "MS_A",
            "TEXT stored pkg=$packageName items=${result.items.size} " +
                "hashtags=${hashtags.ifBlank { "-" }} caption=${caption?.take(80) ?: "-"} reelId=${reelId ?: "-"}"
        )
    }

    // ReelLifecycleObserver implementation
    override fun onReelStarted(reel: CurrentReel) {
        // Force a t=0 accessibility text snapshot, bypassing the 1 s throttle once per reel
        if (forcedTSnapshotForReelId != reel.reelId) {
            forcedTSnapshotForReelId = reel.reelId
            val root = try {
                rootInActiveWindow
            } catch (_: Throwable) {
                null
            }
            if (root != null) {
                try {
                    val result = walkTree(root, reel.packageName)
                    if (result.items.isNotEmpty()) {
                        val hashtags = result.items
                            .flatMap { item -> HASHTAG_REGEX.findAll(item.text).map { it.value }.toList() }
                            .distinct()
                            .joinToString(" ")
                        val caption = captionCandidate(result.items)

                        repository.insertText(
                            TextSnapshot(
                                timestamp = reel.startEpoch, // timestamped at reel start
                                packageName = reel.packageName,
                                itemsJson = JsonCodec.encodeTextItems(result.items),
                                itemCount = result.items.size,
                                hash = result.hash,
                                hashtags = hashtags,
                                caption = caption,
                                reelId = reel.reelId
                            )
                        )
                        Counters.recordText(reel.packageName, reel.startEpoch)
                        DebugLog.i(TAG, "REEL_T0_SNAPSHOT reelId=${reel.reelId} items=${result.items.size}")
                    }
                } catch (t: Throwable) {
                    DebugLog.e(TAG, "Failed forced t=0 snapshot", t)
                } finally {
                    try {
                        root.recycle()
                    } catch (_: Throwable) {
                        // Already recycled.
                    }
                }
            }
        }
        DebugLog.i(TAG, "REEL_STARTED reelId=${reel.reelId} author=${reel.author}")
    }

    override fun onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String) {
        forcedTSnapshotForReelId = null
        DebugLog.i(TAG, "REEL_CLOSED reelId=${reel.reelId} dwell=${dwellMs}ms reason=$reason")
    }

    override fun onReelCommentsOpened(reel: CurrentReel) {
        DebugLog.i(TAG, "REEL_COMMENTS_OPENED reelId=${reel.reelId}")
    }

    override fun onReelCommentsClosed(reel: CurrentReel) {
        DebugLog.i(TAG, "REEL_COMMENTS_CLOSED reelId=${reel.reelId}")
    }

    override fun updateStats(stats: ReelStats) {
        // No-op: overlay and UI observe ReelTracker.stats directly.
    }

    private fun scheduleDiscovery() {
        if (discoveryScheduled) return
        discoveryScheduled = true
        handler.postDelayed(discoveryRunnable, DISCOVERY_INTERVAL_MS)
    }

    private val discoveryRunnable = object : Runnable {
        override fun run() {
            if (!discoveryScheduled) return
            try {
                // Keeps per-minute metrics fresh even when nothing scrolls.
                ReelTracker.tick()
                if (AppPrefs.discoveryMode.value && AppPrefs.collectionEnabled.value) {
                    runDiscoveryDump()
                }
            } catch (t: Throwable) {
                DebugLog.e(TAG, "Discovery dump failed", t)
            }
            handler.postDelayed(this, DISCOVERY_INTERVAL_MS)
        }
    }

    private fun runDiscoveryDump() {
        val foreground = ForegroundTracker.current.value?.packageName
        if (foreground == null || foreground == this.packageName || isIme(foreground)) {
            DebugLog.d(TAG, "DISCOVERY skipped reason=no-watched-foreground")
            return
        }
        if (!WatchedApps.isWatched(foreground)) {
            DebugLog.d(TAG, "DISCOVERY skipped reason=not-watched pkg=$foreground")
            return
        }

        val root = rootInActiveWindow ?: run {
            DebugLog.d(TAG, "DISCOVERY skipped reason=no-root")
            return
        }
        try {
            val rootPackage = try {
                root.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
            if (rootPackage != null && rootPackage != foreground) {
                DebugLog.d(
                    TAG,
                    "DISCOVERY skipped reason=root-mismatch pkg=$foreground root=$rootPackage"
                )
                return
            }
            val lines = StringBuilder()
            lines.append("DISCOVERY pkg=$foreground\n")
            val visited = intArrayOf(0)
            walkDiscovery(root, 0, lines, visited)
            lines.append("DISCOVERY end nodes=${visited[0]}")
            DebugLog.i(TAG, lines.toString())
        } finally {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
    }

    private fun walkDiscovery(
        node: AccessibilityNodeInfo,
        depth: Int,
        out: StringBuilder,
        visited: IntArray
    ) {
        if (depth > DISCOVERY_MAX_DEPTH || visited[0] >= DISCOVERY_MAX_NODES) return
        try {
            visited[0]++
            val viewId = node.viewIdResourceName ?: "-"
            val className = node.className?.toString() ?: "-"
            val text = (node.text?.toString() ?: node.contentDescription?.toString() ?: "")
                .trim()
                .replace('\n', ' ')
                .take(CONTENT_PREVIEW_CHARS)
                .ifBlank { "-" }
            if (node.isVisibleToUser) {
                val rect = android.graphics.Rect()
                node.getBoundsInScreen(rect)
                out.append("  [").append(depth).append("] ")
                out.append("id=").append(viewId).append(' ')
                out.append("cls=").append(className).append(' ')
                out.append("text=").append(text).append(' ')
                out.append("bounds=").append(rect.toShortString()).append('\n')
            }
            if (depth < DISCOVERY_MAX_DEPTH) {
                for (index in 0 until node.childCount) {
                    val child = try {
                        node.getChild(index)
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    try {
                        walkDiscovery(child, depth + 1, out, visited)
                    } finally {
                        try {
                            child.recycle()
                        } catch (_: Throwable) {
                            // Already recycled.
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Ignore detached nodes during discovery.
        }
    }

    private fun walkTree(root: AccessibilityNodeInfo, packageName: String): TreeResult {
        // Instagram keeps the Home feed and the DM inbox mounted behind the Reels player.
        // While Reels mode is active, walk only the clips media component so those
        // background windows do not leak into the snapshot.
        val scope = findTreeScope(root, packageName)
        if (scope == null) return walkFrom(root, packageName)
        val scoped = try {
            walkFrom(scope, packageName)
        } finally {
            try {
                scope.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
        // If the scoped container holds no text at all, fall back to the whole tree.
        // A layout change must never stop text capture completely.
        return if (scoped.items.isEmpty()) walkFrom(root, packageName) else scoped
    }

    private fun findTreeScope(
        root: AccessibilityNodeInfo,
        packageName: String
    ): AccessibilityNodeInfo? {
        if (!ReelTracker.inReelsMode.value) return null
        if (ReelTracker.reelsPackage.value != packageName) return null
        val scopeId = ReelsFingerprints.forPackage(packageName)?.treeScopeId.orEmpty()
        if (scopeId.isBlank()) return null
        val nodes = try {
            root.findAccessibilityNodeInfosByViewId(scopeId)
        } catch (_: Throwable) {
            null
        } ?: return null
        var chosen: AccessibilityNodeInfo? = null
        for (node in nodes) {
            if (chosen == null) {
                val visible = try {
                    node.isVisibleToUser
                } catch (_: Throwable) {
                    false
                }
                if (visible) {
                    chosen = node
                    continue
                }
            }
            try {
                node.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
        return chosen
    }

    private fun walkFrom(start: AccessibilityNodeInfo, packageName: String): TreeResult {
        val items = ArrayList<TextItem>(64)
        val seen = HashSet<String>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(start to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            try {
                if (node.isPassword) {
                    DebugLog.v("MS_A", "Skipping password node pkg=$packageName")
                    continue
                }

                val text = node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                val description = node.contentDescription?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val className = node.className?.toString()
                val viewId = node.viewIdResourceName
                val combined = listOfNotNull(text, description).joinToString(" ").trim()

                if (combined.isNotEmpty()) {
                    val key = "$combined|$className|$viewId"
                    if (seen.add(key)) {
                        items.add(TextItem(combined, className, viewId))
                        if (DebugLog.verbose) {
                            DebugLog.v(
                                "MS_A",
                                "node pkg=$packageName depth=$depth class=$className " +
                                    "viewId=$viewId text=${combined.take(80)}"
                            )
                        }
                    }
                }

                if (depth < MAX_DEPTH) {
                    for (index in 0 until node.childCount) {
                        val child = try {
                            node.getChild(index)
                        } catch (t: Throwable) {
                            Counters.recordError()
                            DebugLog.e("MS_A", "getChild failed pkg=$packageName index=$index", t)
                            null
                        }
                        if (child != null) {
                            queue.addLast(child to depth + 1)
                        }
                    }
                }
            } catch (t: Throwable) {
                Counters.recordError()
                DebugLog.e("MS_A", "Node read failed pkg=$packageName", t)
            } finally {
                if (node !== start) {
                    try {
                        node.recycle()
                    } catch (_: Throwable) {
                        // Already recycled.
                    }
                }
            }
        }

        while (queue.isNotEmpty()) {
            val (node, _) = queue.removeFirst()
            if (node !== start) {
                try {
                    node.recycle()
                } catch (_: Throwable) {
                    // Already recycled.
                }
            }
        }

        val hash = sha256(
            items.joinToString("\n") { "${it.className}|${it.viewId}|${it.text}" }
        )
        return TreeResult(items, visited, hash)
    }

    /**
     * The caption candidate is the longest text longer than 15 characters, ignoring
     * accessibility strings that describe counts or follow state instead of content.
     */
    private fun captionCandidate(items: List<TextItem>): String? =
        items
            .map { it.text }
            .filter { it.length > CAPTION_MIN_CHARS }
            .filterNot { text ->
                CAPTION_EXCLUDED_PREFIXES.any { prefix ->
                    text.startsWith(prefix, ignoreCase = true)
                }
            }
            .maxByOrNull { it.length }

    private fun refreshImePackages() {
        imePackages = try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.map { it.packageName }.toSet()
        } catch (t: Throwable) {
            DebugLog.e("MS_A", "Failed to read enabled IME list", t)
            emptySet()
        }
        lastImeRefresh = SystemClock.elapsedRealtime()
    }

    private fun isIme(packageName: String): Boolean {
        if (SystemClock.elapsedRealtime() - lastImeRefresh > 60_000L) {
            refreshImePackages()
        }
        return imePackages.contains(packageName)
    }

    private fun refreshHomePackages() {
        homePackages = try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolvedDefault = packageManager
                .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
            val queried = packageManager.queryIntentActivities(homeIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
            buildSet {
                if (!resolvedDefault.isNullOrBlank()) add(resolvedDefault)
                addAll(queried)
            }
        } catch (t: Throwable) {
            DebugLog.e("MS_A", "Failed to query home launcher packages", t)
            emptySet()
        }
        lastHomeRefresh = SystemClock.elapsedRealtime()
    }

    private fun isHomeLauncher(packageName: String): Boolean {
        if (homePackages.isEmpty() || SystemClock.elapsedRealtime() - lastHomeRefresh > 60_000L) {
            refreshHomePackages()
        }
        return homePackages.contains(packageName)
    }

    /**
     * System panels (status bar clock updates, permission dialogs, the notification shade)
     * must not be treated as a foreground app switch. The IME is handled separately.
     */
    private fun isSystemUiPackage(packageName: String): Boolean =
        packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName.contains("permissioncontroller")

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    companion object {
        private const val MAX_DEPTH = 40
        private const val MAX_NODES = 600
        private const val CAPTION_MIN_CHARS = 15
        private val CAPTION_EXCLUDED_PREFIXES = listOf("Comment number is", "Followed by")
        private const val DUMP_THROTTLE_MS = 1000L
        private const val DISCOVERY_INTERVAL_MS = 2_000L
        private const val DISCOVERY_MAX_DEPTH = 30
        private const val DISCOVERY_MAX_NODES = 250
        private const val CONTENT_PREVIEW_CHARS = 40
        private val ENGAGEMENT_REGEX =
            Regex("(like|comment|share|save|follow|subscribe|repost)", RegexOption.IGNORE_CASE)
        private val HASHTAG_REGEX = Regex("#[\\p{L}\\p{N}_]+")
    }
}
