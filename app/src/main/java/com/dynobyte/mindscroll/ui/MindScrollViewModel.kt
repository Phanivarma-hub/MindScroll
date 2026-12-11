package com.dynobyte.mindscroll.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.collectors.CollectionService
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.CaptureReadiness
import com.dynobyte.mindscroll.data.ClickEvent
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.LocalMindScrollReadRepository
import com.dynobyte.mindscroll.data.MindScrollReadRepository
import com.dynobyte.mindscroll.data.MultiDayTrendsSnapshot
import com.dynobyte.mindscroll.data.NudgeEvent
import com.dynobyte.mindscroll.data.OcrSnapshot
import com.dynobyte.mindscroll.data.PackageCount
import com.dynobyte.mindscroll.data.ReelDigestEntity
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.SessionDetailData
import com.dynobyte.mindscroll.data.SessionOverview
import com.dynobyte.mindscroll.data.TextItem
import com.dynobyte.mindscroll.data.TextSnapshot
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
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
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.intelligence.TopicDistributionSummary
import com.dynobyte.mindscroll.interventions.InterventionCoordinator
import com.dynobyte.mindscroll.interventions.NudgeOutcomes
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
    private val readRepository: MindScrollReadRepository = LocalMindScrollReadRepository.get(application)
    private val since24h = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
    private val todayStart = TimeFormat.todayStart()

    val todayDashboard: StateFlow<TodayDashboardSnapshot> =
        readRepository.observeTodayDashboard().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TodayDashboardSnapshot(
                dayStartEpochMs = todayStart,
                closedSessionDurationMs = 0L,
                osForegroundDurationMs = 0L,
                effectiveTotalDurationMs = 0L,
                sessionCount = 0,
                reelCount = 0,
                reelDwellMs = 0L,
                quickSkipCount = 0,
                scrollCount = 0,
                engagementClickCount = 0,
                appBreakdowns = emptyList()
            )
        )

    val lateNightSummary: StateFlow<LateNightSummary> =
        readRepository.observeLateNightSummary().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LateNightSummary(
                bedtimeHour = AppPrefs.bedtimeHour.value,
                windowStartMs = 0L,
                windowEndMs = 0L,
                sessionCount = 0,
                durationMs = 0L,
                reelCount = 0,
                topPackageName = null,
                topAppDurationMs = 0L
            )
        )

    val captureReadiness: StateFlow<CaptureReadiness> =
        readRepository.observeCaptureReadiness().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CaptureReadiness(
                consentGiven = AppPrefs.consentGiven.value,
                collectionEnabled = AppPrefs.collectionEnabled.value,
                accessibilityEnabled = false,
                usageAccessEnabled = false,
                notificationsEnabled = false,
                overlayEnabled = false,
                overlayAttached = HealthState.overlayAttached.value,
                batteryUnrestricted = false,
                serviceRunning = HealthState.collectionServiceRunning.value,
                accessibilityConnected = HealthState.accessibilityConnected.value,
                screenCaptureRunning = HealthState.screenCaptureRunning.value,
                watchedPackages = WatchedApps.enabled.value,
                activeReelStats = ReelTracker.stats.value
            )
        )

    val recentSessionOverviews: StateFlow<List<SessionOverview>> =
        readRepository.observeRecentSessions(100).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    val multiDayTrends: StateFlow<MultiDayTrendsSnapshot> =
        readRepository.observeMultiDayTrends().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            MultiDayTrendsSnapshot(
                last7Days = emptyList(),
                last30Days = emptyList(),
                historicalDayCount = 0
            )
        )

    val personalBaseline: StateFlow<PersonalBaseline> =
        readRepository.observePersonalBaseline().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PersonalBaseline()
        )

    val mindlessScore: StateFlow<MssResult> =
        readRepository.observeMindlessScrollScore().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            MssResult()
        )

    val topicDistribution: StateFlow<TopicDistributionSummary> =
        readRepository.observeTopicDistribution().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TopicDistributionSummary()
        )

    fun sessionDetail(sessionId: Long): Flow<SessionDetailData?> =
        readRepository.observeSessionDetail(sessionId)

    fun refreshConsumerSignals() {
        viewModelScope.launch {
            readRepository.refreshSnapshotSignals()
        }
    }

    val consentGiven: StateFlow<Boolean> = AppPrefs.consentGiven
    val onboardingStep: StateFlow<Int> = AppPrefs.onboardingStep
    val userDisplayName: StateFlow<String> = AppPrefs.userDisplayName
    val selfReportedDailyHabit: StateFlow<String> = AppPrefs.selfReportedDailyHabit
    val contentInterests: StateFlow<Set<String>> = AppPrefs.contentInterests
    val typicalScrollTimes: StateFlow<Set<String>> = AppPrefs.typicalScrollTimes
    val bedtimeHour: StateFlow<Int> = AppPrefs.bedtimeHour
    val alternativeActivities: StateFlow<Set<String>> = AppPrefs.alternativeActivities
    val reminderPersonality: StateFlow<String> = AppPrefs.reminderPersonality
    val reminderFrequency: StateFlow<String> = AppPrefs.reminderFrequency
    val preferredLanguage: StateFlow<String> = AppPrefs.preferredLanguage
    val dailyUsageTargetMinutes: StateFlow<Int> = AppPrefs.dailyUsageTargetMinutes
    val humorEnabled: StateFlow<Boolean> = AppPrefs.humorEnabled
    val exitMomentsEnabled: StateFlow<Boolean> = AppPrefs.exitMomentsEnabled
    val exitMomentFrequency: StateFlow<String> = AppPrefs.exitMomentFrequency
    val exitMomentsMutedUntilMs: StateFlow<Long> = AppPrefs.exitMomentsMutedUntilMs
    val exitMomentsDismissedCount: StateFlow<Int> = AppPrefs.exitMomentsDismissedCount
    val interventionsEnabled: StateFlow<Boolean> = AppPrefs.interventionsEnabled
    val nudgeThresholdMinutes: StateFlow<Int> = AppPrefs.nudgeThresholdMinutes
    val nudgeCooldownMinutes: StateFlow<Int> = AppPrefs.nudgeCooldownMinutes
    val quietHoursEnabled: StateFlow<Boolean> = AppPrefs.quietHoursEnabled
    val quietHoursStartHour: StateFlow<Int> = AppPrefs.quietHoursStartHour
    val quietHoursEndHour: StateFlow<Int> = AppPrefs.quietHoursEndHour
    val nudgeSnoozedUntilMs: StateFlow<Long> = AppPrefs.nudgeSnoozedUntilMs

    val pendingNudge: StateFlow<NudgeEvent?> =
        repository.observePendingNudge()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val nudgeHistory: StateFlow<List<NudgeEvent>> =
        repository.observeRecentNudges(50)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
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
    val recentReelDigests: StateFlow<List<ReelDigestEntity>> =
        repository.observeRecentReelDigests(30)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _manualGroundTruth = MutableStateFlow(0)
    val manualGroundTruth: StateFlow<Int> = _manualGroundTruth.asStateFlow()

    // Live Feed grouping toggle
    private val _groupByReel = MutableStateFlow(false)
    val groupByReel: StateFlow<Boolean> = _groupByReel.asStateFlow()

    private val _logoutInProgress = MutableStateFlow(false)
    val logoutInProgress: StateFlow<Boolean> = _logoutInProgress.asStateFlow()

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
        AppPrefs.setOnboardingStep(10)
        if (AppPrefs.collectionEnabled.value) {
            CollectionService.start(app)
        }
        DebugLog.i("MS_UI", "Onboarding consent accepted")
    }

    fun replayOnboarding() {
        AppPrefs.setOnboardingStep(0)
        AppPrefs.setConsentGiven(false)
    }

    fun setOnboardingStep(step: Int) = AppPrefs.setOnboardingStep(step)

    fun setUserDisplayName(name: String) = AppPrefs.setUserDisplayName(name)

    fun setSelfReportedDailyHabit(habit: String) = AppPrefs.setSelfReportedDailyHabit(habit)

    fun toggleContentInterest(interest: String) = AppPrefs.toggleContentInterest(interest)

    fun toggleScrollTime(slot: String) = AppPrefs.toggleScrollTime(slot)

    fun setBedtimeHour(hour24: Int) = AppPrefs.setBedtimeHour(hour24)

    fun toggleAlternativeActivity(activity: String) = AppPrefs.toggleAlternativeActivity(activity)

    fun setReminderPersonality(personality: String) = AppPrefs.setReminderPersonality(personality)

    fun setReminderFrequency(frequency: String) = AppPrefs.setReminderFrequency(frequency)

    fun setPreferredLanguage(language: String) = AppPrefs.setPreferredLanguage(language)

    fun setDailyUsageTargetMinutes(minutes: Int) = AppPrefs.setDailyUsageTargetMinutes(minutes)

    fun setHumorEnabled(enabled: Boolean) = AppPrefs.setHumorEnabled(enabled)

    fun addAlternativeActivity(activity: String): String? = AppPrefs.addAlternativeActivity(activity)

    fun setExitMomentsEnabled(enabled: Boolean) = AppPrefs.setExitMomentsEnabled(enabled)

    fun setExitMomentFrequency(frequency: String) = AppPrefs.setExitMomentFrequency(frequency)

    fun muteExitMomentsFor24Hours() {
        val until = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        AppPrefs.setExitMomentsMutedUntilMs(until)
    }

    fun unmuteExitMoments() = AppPrefs.setExitMomentsMutedUntilMs(0L)

    fun recordExitMomentCompleted() = AppPrefs.incrementExitMomentsDismissed()

    fun setInterventionsEnabled(enabled: Boolean) = AppPrefs.setInterventionsEnabled(enabled)

    fun setNudgeThresholdMinutes(minutes: Int) = AppPrefs.setNudgeThresholdMinutes(minutes)

    fun setNudgeCooldownMinutes(minutes: Int) = AppPrefs.setNudgeCooldownMinutes(minutes)

    fun setQuietHoursEnabled(enabled: Boolean) = AppPrefs.setQuietHoursEnabled(enabled)

    fun setQuietHoursStartHour(hour24: Int) = AppPrefs.setQuietHoursStartHour(hour24)

    fun setQuietHoursEndHour(hour24: Int) = AppPrefs.setQuietHoursEndHour(hour24)

    fun clearNudgeSnooze() = AppPrefs.setNudgeSnoozedUntilMs(0L)

    fun acceptNudge(nudgeId: Long) {
        viewModelScope.launch {
            repository.updateNudgeOutcome(nudgeId, NudgeOutcomes.ACCEPTED)
            InterventionCoordinator.cancelNotification(app)
        }
    }

    fun snoozeNudge(nudgeId: Long, minutes: Int = 15) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
            AppPrefs.setNudgeSnoozedUntilMs(until)
            repository.updateNudgeOutcome(nudgeId, NudgeOutcomes.SNOOZED)
            InterventionCoordinator.cancelNotification(app)
        }
    }

    fun dismissNudge(nudgeId: Long) {
        viewModelScope.launch {
            repository.updateNudgeOutcome(nudgeId, NudgeOutcomes.DISMISSED)
            InterventionCoordinator.cancelNotification(app)
        }
    }

    fun markNudgeFeedback(nudgeId: Long, helpful: Boolean) {
        val outcome = if (helpful) NudgeOutcomes.HELPFUL else NudgeOutcomes.NOT_HELPFUL
        viewModelScope.launch {
            repository.updateNudgeOutcome(nudgeId, outcome)
        }
    }

    fun triggerPreviewNudge() {
        viewModelScope.launch {
            val pkg = WatchedApps.enabled.value.firstOrNull() ?: WatchedApps.INSTAGRAM
            InterventionCoordinator(app, repository).triggerManualPreview(pkg)
        }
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
            wipeLocalStoreAndLogs()
            DebugLog.i("MS_DB", "All local data and logs cleared by user")
        }
    }

    fun resetPersonalBaseline() {
        AppPrefs.resetBaseline()
        DebugLog.i("MS_UI", "Personal baseline reset by user")
    }

    fun deleteBaselineAndUsageData() {
        viewModelScope.launch {
            wipeLocalStoreAndLogs()
            AppPrefs.resetBaseline()
            readRepository.refreshSnapshotSignals()
            DebugLog.i("MS_DB", "Personal baseline and usage data deleted by user")
        }
    }

    /**
     * Stops active capture, deletes all local Room tables, cached exports, counters,
     * logs, and resets preferences and watched apps back to Onboarding.
     */
    fun logoutAndClearLocalData() {
        if (_logoutInProgress.value) return
        _logoutInProgress.value = true
        viewModelScope.launch {
            try {
                setCollectionEnabled(false)
                InterventionCoordinator.cancelNotification(app)
                ReelTracker.resetSession()
                _manualGroundTruth.value = 0
                _groupByReel.value = false
                DebugLog.verbose = false
                wipeLocalStoreAndLogs()
                WatchedApps.resetToDefaults()
                AppPrefs.resetAll()
                readRepository.refreshSnapshotSignals()
            } finally {
                _logoutInProgress.value = false
            }
        }
    }

    private suspend fun wipeLocalStoreAndLogs() {
        repository.clearAll()
        Exporter.clearExports(app)
        Counters.reset()
        DebugLog.clear()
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
