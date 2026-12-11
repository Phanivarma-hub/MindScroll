package com.dynobyte.mindscroll.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.collectors.CollectionService
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.data.ActionEventEntity
import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.ClickEvent
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.OcrSnapshot
import com.dynobyte.mindscroll.data.PackageCount
import com.dynobyte.mindscroll.data.ReelDigestEntity
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.TextItem
import com.dynobyte.mindscroll.data.TextSnapshot
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DatasetReplay
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.debug.LogLevel
import com.dynobyte.mindscroll.debug.ReplaySummary
import com.dynobyte.mindscroll.decide.IntelligenceDebug
import com.dynobyte.mindscroll.decide.IntelligenceState
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.TimeFormat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MindScrollViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val repository = Repository.get(application)
    private val since24h = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
    private val todayStart = TimeFormat.todayStart()

    val consentGiven: StateFlow<Boolean> = AppPrefs.consentGiven
    val collectionEnabled: StateFlow<Boolean> = AppPrefs.collectionEnabled
    val overlayEnabled: StateFlow<Boolean> = AppPrefs.overlayEnabled
    val overlayDetailed: StateFlow<Boolean> = AppPrefs.overlayDetailed
    val overlayUseSystemWindow: StateFlow<Boolean> = AppPrefs.overlayUseSystemWindow
    val overlayShowAlways: StateFlow<Boolean> = AppPrefs.overlayShowAlways
    val discoveryMode: StateFlow<Boolean> = AppPrefs.discoveryMode
    val verboseLogging: StateFlow<Boolean> = AppPrefs.verboseLogging
    val autoOcrEnabled: StateFlow<Boolean> = AppPrefs.autoOcrEnabled

    val overlayAttached: StateFlow<Boolean> = HealthState.overlayAttached
    val reelsStats: StateFlow<com.dynobyte.mindscroll.reels.ReelStats> = ReelTracker.stats
    val reelsInMode: StateFlow<Boolean> = ReelTracker.inReelsMode
    val recentReelViews: StateFlow<List<com.dynobyte.mindscroll.data.ReelView>> =
        repository.observeRecentReelViews(60)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val intelligence: StateFlow<IntelligenceDebug> = IntelligenceState.debug
    val recentActionEvents: StateFlow<List<ActionEventEntity>> =
        repository.observeRecentActionEvents(10)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentReelDigests: StateFlow<List<ReelDigestEntity>> =
        repository.observeRecentReelDigests(30)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _manualGroundTruth = MutableStateFlow(0)
    val manualGroundTruth: StateFlow<Int> = _manualGroundTruth.asStateFlow()

    // Live Feed grouping toggle
    private val _groupByReel = MutableStateFlow(false)
    val groupByReel: StateFlow<Boolean> = _groupByReel.asStateFlow()

    fun setOverlayDetailed(detailed: Boolean) {
        AppPrefs.setOverlayDetailed(detailed)
        DebugLog.i("MS_UI", "Overlay style ${if (detailed) "Detailed" else "Compact"}")
    }

    fun setOverlayUseSystemWindow(useSystem: Boolean) {
        AppPrefs.setOverlayUseSystemWindow(useSystem)
        DebugLog.i("MS_UI", "Overlay window mode system=$useSystem")
    }

    fun setOverlayShowAlways(showAlways: Boolean) {
        AppPrefs.setOverlayShowAlways(showAlways)
        DebugLog.i("MS_UI", "Overlay show-always=$showAlways")
    }

    fun setDiscoveryMode(enabled: Boolean) {
        AppPrefs.setDiscoveryMode(enabled)
        DebugLog.i("MS_R", "DISCOVERY ${if (enabled) "ON" else "OFF"}")
    }

    fun bumpGroundTruth() {
        _manualGroundTruth.value += 1
    }

    fun resetGroundTruth() {
        _manualGroundTruth.value = 0
    }

    fun resetReelSession() {
        ReelTracker.resetSession()
    }

    fun toggleGroupByReel() {
        _groupByReel.value = !_groupByReel.value
    }

    val watchedEnabled: StateFlow<Set<String>> = WatchedApps.enabled
    val customPackages: StateFlow<Set<String>> = WatchedApps.custom

    val counters: StateFlow<com.dynobyte.mindscroll.debug.CounterSnapshot> = Counters.state
    val logs: StateFlow<List<com.dynobyte.mindscroll.debug.LogLine>> = DebugLog.lines
    val foreground: StateFlow<com.dynobyte.mindscroll.collectors.ForegroundInfo?> =
        com.dynobyte.mindscroll.collectors.ForegroundTracker.current
    val accessibilityConnected: StateFlow<Boolean> = HealthState.accessibilityConnected
    val screenCaptureRunning: StateFlow<Boolean> = HealthState.screenCaptureRunning
    val lastOcrAt: StateFlow<Long?> = HealthState.lastOcrAt
    val collectionServiceRunning: StateFlow<Boolean> = HealthState.collectionServiceRunning

    private val recentScrolls = repository.observeRecentScrolls(120)
    private val recentClicks = repository.observeRecentClicks(120)
    private val recentTexts = repository.observeRecentTextSnapshots(60)
    private val recentSessionRows = repository.observeRecentSessions(60)
    private val recentOcr = repository.observeRecentOcrSnapshots(60)
    private val recentReels = repository.observeRecentReelViews(60)

    val tableCounts: StateFlow<TableCounts> = combine(
        combine(
            repository.observeScrollTotal(),
            repository.observeClickTotal(),
            repository.observeTextTotal(),
            repository.observeSessionTotal(),
            repository.observeOcrTotal()
        ) { scrolls, clicks, texts, sessions, ocr ->
            TableCounts(scrolls, clicks, texts, sessions, ocr)
        },
        repository.observeReelCountSince(0) // total reel count
    ) { partial, reels ->
        partial.copy(reels = reels)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TableCounts())

    val liveFeed: StateFlow<List<FeedItem>> = combine(
        combine(
            recentScrolls,
            recentClicks,
            recentTexts,
            recentSessionRows,
            recentOcr
        ) { scrolls, clicks, texts, sessions, ocr ->
            buildList {
                scrolls.forEach { add(it.toFeedItem()) }
                clicks.forEach { add(it.toFeedItem()) }
                texts.forEach { add(it.toFeedItem()) }
                sessions.forEach { add(it.toFeedItem()) }
                ocr.forEach { add(it.toFeedItem()) }
            }
        },
        recentReels
    ) { base, reels ->
        base + reels.map { it.toFeedItem() }
    }.combine(DebugLog.lines) { base, logLines ->
        val errors = logLines
            .filter { it.level == LogLevel.E }
            .takeLast(100)
            .mapIndexed { index, line ->
                FeedItem(
                    id = "log-${line.timestamp}-$index",
                    type = FeedType.ERROR,
                    timestamp = line.timestamp,
                    packageName = "",
                    summary = "ERROR ${line.message.lineSequence().first().take(140)}",
                    detail = "${line.tag}: ${line.message}"
                )
            }
        (base + errors)
            .sortedByDescending { it.timestamp }
            .take(300)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val matrixCounts: StateFlow<MatrixCounts> = combine(
        listOf(
            repository.observeAnyEventCountsByPackage(since24h),
            repository.observeScrollCountsByPackage(since24h),
            repository.observeTextCountsByPackage(since24h),
            repository.observeTextCaptionCountsByPackage(since24h),
            repository.observeTextHashtagCountsByPackage(since24h),
            repository.observeEngagementClickCountsByPackage(since24h),
            repository.observeOcrCountsByPackage(since24h),
            repository.observeReelCountsByPackage(since24h),
            repository.observeOcrCheckpointCountsByPackage(since24h)
        )
    ) { arrays ->
        MatrixCounts(
            anyEvent = arrays[0].toMap(),
            scroll = arrays[1].toMap(),
            text = arrays[2].toMap(),
            caption = arrays[3].toMap(),
            hashtags = arrays[4].toMap(),
            engagement = arrays[5].toMap(),
            ocr = arrays[6].toMap(),
            reels = arrays[7].toMap(),
            ocrCheckpoints = arrays[8].toMap()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MatrixCounts())

    val recentSessions: StateFlow<List<AppSession>> =
        repository.observeRecentSessions(200)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todaySessions: StateFlow<List<AppSession>> =
        repository.observeSessionsSince(todayStart)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayScrolls: StateFlow<List<ScrollEvent>> =
        repository.observeScrollsSince(todayStart)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayEngagementClicks: StateFlow<List<ClickEvent>> =
        repository.observeEngagementClicksSince(todayStart)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun latestText(packageName: String): Flow<TextSnapshot?> =
        repository.observeLatestTextSnapshot(packageName)

    fun latestOcr(packageName: String): Flow<OcrSnapshot?> =
        repository.observeLatestOcrSnapshot(packageName)

    fun giveConsent() {
        AppPrefs.setConsentGiven(true)
        if (AppPrefs.collectionEnabled.value) {
            CollectionService.start(app)
        }
        DebugLog.i("MS_UI", "Onboarding consent accepted")
    }

    fun setCollectionEnabled(enabled: Boolean) {
        AppPrefs.setCollectionEnabled(enabled)
        if (enabled) {
            CollectionService.start(app)
        } else {
            CollectionService.stop(app)
        }
        DebugLog.i("MS_UI", "Collection ${if (enabled) "ON" else "OFF"}")
    }

    fun setAutoOcrEnabled(enabled: Boolean) {
        AppPrefs.setAutoOcrEnabled(enabled)
        DebugLog.i("MS_B", "Auto-OCR ${if (enabled) "ON" else "OFF"}")
    }

    fun setOverlayEnabled(enabled: Boolean) {
        AppPrefs.setOverlayEnabled(enabled)
        DebugLog.i("MS_UI", "Reel overlay ${if (enabled) "enabled" else "disabled"}")
    }

    fun setVerboseLogging(enabled: Boolean) {
        val effective = enabled && BuildConfig.DEBUG
        AppPrefs.setVerboseLogging(enabled)
        DebugLog.verbose = effective
        DebugLog.i("MS_UI", "Verbose per-node logging=$effective")
    }

    fun toggleWatched(packageName: String) {
        WatchedApps.toggle(packageName)
        DebugLog.i(
            "MS_UI",
            "Watched app $packageName -> ${WatchedApps.isWatched(packageName)}"
        )
    }

    fun addCustomPackage(packageName: String): String? {
        val trimmed = packageName.trim()
        if (!WatchedApps.isValidPackageName(trimmed)) {
            return "Invalid package name (expected e.g. com.example.app)"
        }
        if (trimmed == app.packageName) {
            return "MindScroll itself is never captured"
        }
        if (!WatchedApps.addCustom(trimmed)) {
            return "Package is already in the list"
        }
        DebugLog.i("MS_UI", "Added custom watched package $trimmed")
        return null
    }

    fun removeCustomPackage(packageName: String) {
        WatchedApps.removeCustom(packageName)
        DebugLog.i("MS_UI", "Removed custom watched package $packageName")
    }

    fun refreshCounters() {
        Counters.refresh()
    }

    suspend fun usageTotals(): Map<String, Long> = withContext(Dispatchers.IO) {
        UsageCollector.todayForegroundTotals(app)
    }

    suspend fun exportJson(): File = Exporter.exportJson(app, repository)

    suspend fun exportCsv(): List<File> = Exporter.exportCsv(app, repository)

    suspend fun shareLogsFile(): File = Exporter.writeLogsTxt(app)

    /**
     * Runs the local dataset replay against a user-picked `reels.jsonl`. The SAF grant
     * is read-only and temporary; the file is not copied into the app's storage.
     */
    suspend fun replayDataset(uri: Uri): ReplaySummary = withContext(Dispatchers.IO) {
        val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalArgumentException("Could not open the selected file.")
        DatasetReplay.run(text)
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
            Counters.reset()
            DebugLog.clear()
            DebugLog.i("MS_DB", "All local data and logs cleared by user")
        }
    }

    fun simulateEvents() {
        val now = System.currentTimeMillis()
        val pkg = "com.google.android.youtube"
        val items = listOf(
            TextItem(
                "Simulated Shorts caption with #roblox #shorts",
                "android.widget.TextView",
                "com.google.android.youtube:id/caption"
            ),
            TextItem(
                "Like",
                "android.widget.ImageView",
                "com.google.android.youtube:id/like_button"
            )
        )
        repository.insertScroll(
            ScrollEvent(
                timestamp = now - 3_000,
                packageName = pkg,
                gapMs = 842,
                scrollDeltaY = 120.5f,
                fromIndex = 0,
                toIndex = 1,
                itemCount = 10
            )
        )
        repository.insertClick(
            ClickEvent(
                timestamp = now - 2_000,
                packageName = pkg,
                contentDescription = "Like this video",
                text = "Like",
                viewId = "com.google.android.youtube:id/like_button",
                isEngagement = true
            )
        )
        repository.insertText(
            TextSnapshot(
                timestamp = now - 1_000,
                packageName = pkg,
                itemsJson = JsonCodec.encodeTextItems(items),
                itemCount = items.size,
                hash = "simulated-hash",
                hashtags = "#roblox #shorts",
                caption = "Simulated Shorts caption with #roblox #shorts"
            )
        )
        repository.insertSession(
            AppSession(
                packageName = pkg,
                startTime = now - 60_000,
                endTime = now,
                durationMs = 60_000,
                isWatched = true
            )
        )
        repository.insertOcr(
            OcrSnapshot(
                timestamp = now,
                packageName = pkg,
                linesJson = JsonCodec.encodeLines(
                    listOf("Simulated OCR line 1", "Simulated OCR line 2 #shorts")
                ),
                lineCount = 2,
                processingMs = 145,
                bitmapWidth = 540,
                bitmapHeight = 1200
            )
        )
        DebugLog.i("MS_UI", "Simulated one row of each event type")
    }

    private fun ScrollEvent.toFeedItem(): FeedItem = FeedItem(
        id = "scroll-$id",
        type = FeedType.SCROLL,
        timestamp = timestamp,
        packageName = packageName,
        summary = "SCROLL gap=${TimeFormat.formatGap(gapMs)} " +
            "delta=${TimeFormat.formatDelta(scrollDeltaY)} " +
            "from=${fromIndex ?: "-"} to=${toIndex ?: "-"}",
        detail = "timestamp=$timestamp\npackage=$packageName\ngapMs=$gapMs\n" +
            "scrollDeltaY=$scrollDeltaY\nfromIndex=$fromIndex\ntoIndex=$toIndex\n" +
            "itemCount=$itemCount"
    )

    private fun ClickEvent.toFeedItem(): FeedItem {
        val label = text ?: contentDescription ?: ""
        return FeedItem(
            id = "click-$id",
            type = FeedType.CLICK,
            timestamp = timestamp,
            packageName = packageName,
            summary = "CLICK engagement=$isEngagement ${label.take(90)}",
            detail = "timestamp=$timestamp\npackage=$packageName\n" +
                "isEngagement=$isEngagement\nviewId=${viewId ?: "-"}\n" +
                "text=${text ?: "-"}\ncontentDescription=${contentDescription ?: "-"}"
        )
    }

    private fun TextSnapshot.toFeedItem(): FeedItem {
        val items = JsonCodec.decodeTextItems(itemsJson)
        val firstText = items.firstOrNull()?.text
        val preview = caption ?: firstText ?: ""
        return FeedItem(
            id = "text-$id",
            type = FeedType.TEXT,
            timestamp = timestamp,
            packageName = packageName,
            summary = "TEXT $itemCount items: '${preview.take(90)}' $hashtags".trim(),
            detail = "timestamp=$timestamp\npackage=$packageName\nitemCount=$itemCount\n" +
                "hash=$hash\nhashtags=$hashtags\ncaption=${caption ?: "-"}\n\n" +
                items.joinToString("\n") {
                    "• ${it.text} [${it.className ?: "-"} / ${it.viewId ?: "-"}]"
                }
        )
    }

    private fun AppSession.toFeedItem(): FeedItem = FeedItem(
        id = "session-$id",
        type = FeedType.SESSION,
        timestamp = startTime,
        packageName = packageName,
        summary = "SESSION ${TimeFormat.formatDuration(durationMs)} watched=$isWatched",
        detail = "package=$packageName\nstart=${TimeFormat.formatDateTime(startTime)}\n" +
            "end=${TimeFormat.formatDateTime(endTime)}\ndurationMs=$durationMs\n" +
            "isWatched=$isWatched"
    )

    private fun OcrSnapshot.toFeedItem(): FeedItem {
        val lines = JsonCodec.decodeLines(linesJson)
        return FeedItem(
            id = "ocr-$id",
            type = FeedType.OCR,
            timestamp = timestamp,
            packageName = packageName,
            summary = "OCR ${lineCount} lines ${processingMs}ms " +
                "${bitmapWidth}x${bitmapHeight}",
            detail = "timestamp=$timestamp\npackage=$packageName\nlineCount=$lineCount\n" +
                "processingMs=$processingMs\nbitmap=${bitmapWidth}x$bitmapHeight\n" +
                "reelId=${reelId ?: "-"}\ncheckpoint=${checkpointIndex ?: "-"}\n" +
                "elapsedMs=${checkpointElapsedMs ?: "-"}\n\n" +
                lines.joinToString("\n")
        )
    }

    private fun ReelView.toFeedItem(): FeedItem {
        return FeedItem(
            id = "reel-$id",
            type = FeedType.REEL,
            timestamp = startEpoch,
            packageName = packageName,
            summary = "REEL @$author ${dwellClass} ${TimeFormat.formatDuration(dwellMs)} reelId=$reelId",
            detail = "package=$packageName\nauthor=$author\nstart=${TimeFormat.formatDateTime(startEpoch)}\n" +
                "end=${TimeFormat.formatDateTime(endEpoch)}\ndwellMs=$dwellMs\ndwellClass=$dwellClass\n" +
                "reelKey=$reelKey\nlikeCount=${likeCountText ?: "-"}\nindex=$indexAtStart\n" +
                "direction=$direction\ncommentsOpen=$commentsOpen\nengaged=$engaged\n" +
                "reelSessionId=$reelSessionId\nreelId=$reelId"
        )
    }

    private fun List<PackageCount>.toMap(): Map<String, Int> =
        associate { it.packageName to it.count }
}
