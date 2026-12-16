package com.dynobyte.mindscroll.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.CaptureReadiness
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.LocalMindScrollReadRepository
import com.dynobyte.mindscroll.data.MindScrollReadRepository
import com.dynobyte.mindscroll.data.MultiDayTrendsSnapshot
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
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.debug.ReplaySummary
import com.dynobyte.mindscroll.decide.ActionLauncher
import com.dynobyte.mindscroll.decide.ActivityRecommender
import com.dynobyte.mindscroll.decide.GuidanceCoordinator
import com.dynobyte.mindscroll.decide.IntelligenceDebug
import com.dynobyte.mindscroll.decide.IntelligenceState
import com.dynobyte.mindscroll.decide.LlmClient
import com.dynobyte.mindscroll.decide.RecommendationContext
import com.dynobyte.mindscroll.decide.SessionReelSample
import com.dynobyte.mindscroll.decide.daypartForHour
import com.dynobyte.mindscroll.intelligence.BaselineStatus
import com.dynobyte.mindscroll.intelligence.HabitBaselineUiState
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.intelligence.SparkStreakCalculator
import com.dynobyte.mindscroll.intelligence.SparkStreakSummary
import com.dynobyte.mindscroll.intelligence.TopicDistributionSummary
import com.dynobyte.mindscroll.intelligence.WeeklyRecapData
import com.dynobyte.mindscroll.logo.DynamicIconManager
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.TimeFormat
import com.dynobyte.mindscroll.widget.WidgetUpdateDispatcher
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
                topAppDurationMs = 0L,
                bedtimeMinutes = AppPrefs.bedtimeMinutes.value,
                wakeupMinutes = AppPrefs.wakeupMinutes.value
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
                overlayEnabled = false,
                overlayAttached = HealthState.overlayAttached.value,
                batteryUnrestricted = false,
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

    val habitBaseline: StateFlow<HabitBaselineUiState> =
        readRepository.observeHabitBaseline().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            HabitBaselineUiState()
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

    val totalSparks: StateFlow<Int> =
        repository.observeTotalSparks().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            0
        )

    val sparkStreakSummary: StateFlow<SparkStreakSummary> =
        combine(
            multiDayTrends,
            AppPrefs.dailyUsageTargetMinutes,
            repository.observeSparkLedger()
        ) { trends, targetMinutes, sparks ->
            SparkStreakCalculator.evaluateStreak(
                days30 = trends.last30Days,
                targetMinutes = targetMinutes,
                sparkEntries = sparks
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            SparkStreakSummary()
        )

    private val _rewardQueue = MutableStateFlow<List<AppPrefs.PendingRewardEntry>>(emptyList())
    val activeReward: StateFlow<AppPrefs.PendingRewardEntry?> =
        _rewardQueue.map { it.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _dismissedRecapWeek = MutableStateFlow(AppPrefs.lastRecapWeekKey())
    val weeklyRecap: StateFlow<WeeklyRecapData?> = combine(
        multiDayTrends,
        repository.observeSparkLedger(),
        _dismissedRecapWeek
    ) { trends, sparks, dismissedKey ->
        val (windowOpen, weekKey) = SparkStreakCalculator.isSundayRecapWindowOpen()
        if (!windowOpen || dismissedKey == weekKey) {
            null
        } else {
            val breakCount = sparks.count { it.kind == SparkStreakCalculator.SPARK_KIND_BREAK }
            SparkStreakCalculator.buildWeeklyRecap(
                days30 = trends.last30Days,
                reclaimedMinutesTotal = AppPrefs.totalReclaimedMinutes(),
                breakSparkCount = breakCount,
                weekKey = weekKey
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun dismissWeeklyRecap() {
        val current = weeklyRecap.value ?: return
        AppPrefs.setLastRecapWeekKey(current.weekKey)
        _dismissedRecapWeek.value = current.weekKey
    }

    init {
        viewModelScope.launch {
            combine(
                multiDayTrends,
                lateNightSummary,
                AppPrefs.dailyUsageTargetMinutes,
                personalBaseline,
                captureReadiness
            ) { trends, lateNight, targetMinutes, baseline, readiness ->
                Tuple5(trends, lateNight, targetMinutes, baseline, readiness)
            }.collectLatest { (trends, lateNight, targetMinutes, baseline, readiness) ->
                val hasActivity = trends.last30Days.any { it.durationMs > 0L }
                val setupAllReady = readiness.usageAccessEnabled &&
                    readiness.accessibilityEnabled &&
                    readiness.overlayEnabled &&
                    readiness.batteryUnrestricted
                if (hasActivity || baseline.status == BaselineStatus.READY || setupAllReady) {
                    evaluatePassiveRewards(trends, lateNight, targetMinutes, baseline, setupAllReady)
                }
            }
        }
    }

    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    fun dismissActiveReward() {
        _rewardQueue.update { queue ->
            if (queue.isEmpty()) queue else queue.drop(1)
        }
    }

    fun enqueueRewardForTestOrEvent(entry: AppPrefs.PendingRewardEntry) {
        _rewardQueue.update { current ->
            val duplicate = current.any { it.kind == entry.kind && it.tier == entry.tier && it.value == entry.value }
            if (duplicate) current else current + entry
        }
    }

    private suspend fun evaluatePassiveRewards(
        trends: MultiDayTrendsSnapshot,
        lateNight: LateNightSummary,
        targetMinutes: Int,
        baseline: PersonalBaseline,
        setupAllReady: Boolean
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayIso = SparkStreakCalculator.todayIso(now)
        val hasActivity = trends.last30Days.any { it.durationMs > 0L }
        if (SparkStreakCalculator.isEveningKeptEligible(lateNight, hasActivity, now)) {
            val inserted = repository.recordSparkIfAbsent(
                date = todayIso,
                kind = SparkStreakCalculator.SPARK_KIND_EVENING,
                value = 1,
                uniqueGlobally = false
            )
            if (inserted) {
                enqueueRewardForTestOrEvent(
                    AppPrefs.PendingRewardEntry(kind = 1, value = 1, tier = 3, epochMs = now)
                )
            }
        }
        val goalDateIso = SparkStreakCalculator.eligibleCompletedGoalDateIso(
            days30 = trends.last30Days,
            targetMinutes = targetMinutes
        )
        if (goalDateIso != null) {
            val inserted = repository.recordSparkIfAbsent(
                date = goalDateIso,
                kind = SparkStreakCalculator.SPARK_KIND_GOAL,
                value = 1,
                uniqueGlobally = false
            )
            if (inserted) {
                enqueueRewardForTestOrEvent(
                    AppPrefs.PendingRewardEntry(kind = 2, value = 1, tier = 3, epochMs = now + 1L)
                )
            }
        }
        val streakEval = SparkStreakCalculator.evaluateStreak(trends.last30Days, targetMinutes)
        val milestone = streakEval.milestoneReachedNow
        if (milestone != null) {
            val inserted = repository.recordSparkIfAbsent(
                date = todayIso,
                kind = "${SparkStreakCalculator.SPARK_KIND_STREAK_PREFIX}$milestone",
                value = 1,
                uniqueGlobally = true
            )
            if (inserted) {
                enqueueRewardForTestOrEvent(
                    AppPrefs.PendingRewardEntry(kind = 3, value = milestone, tier = milestone, epochMs = now + 2L)
                )
            }
        }
        if (baseline.status == BaselineStatus.READY) {
            val inserted = repository.recordSparkIfAbsent(
                date = todayIso,
                kind = SparkStreakCalculator.SPARK_KIND_BASELINE,
                value = 1,
                uniqueGlobally = true
            )
            if (inserted) {
                enqueueRewardForTestOrEvent(
                    AppPrefs.PendingRewardEntry(kind = 4, value = 3, tier = 3, epochMs = now + 3L)
                )
            }
        }
        if (setupAllReady) {
            val inserted = repository.recordSparkIfAbsent(
                date = todayIso,
                kind = SparkStreakCalculator.SPARK_KIND_SETUP,
                value = 1,
                uniqueGlobally = true
            )
            if (inserted) {
                enqueueRewardForTestOrEvent(
                    AppPrefs.PendingRewardEntry(kind = 5, value = 4, tier = 3, epochMs = now + 4L)
                )
            }
        }
    }

    fun sessionDetail(sessionId: Long): Flow<SessionDetailData?> =
        readRepository.observeSessionDetail(sessionId)

    fun refreshConsumerSignals() {
        viewModelScope.launch {
            readRepository.refreshSnapshotSignals()
            val pending = withContext(Dispatchers.IO) {
                val list = AppPrefs.consumePendingRewards()
                val todayIso = SparkStreakCalculator.todayIso()
                list.forEach { entry ->
                    if (entry.kind == 0) {
                        repository.recordSpark(todayIso, SparkStreakCalculator.SPARK_KIND_BREAK, 1)
                    }
                }
                list
            }
            if (pending.isNotEmpty()) {
                _rewardQueue.update { it + pending }
            }
        }
    }

    suspend fun refreshLiveUsageTotals() {
        readRepository.refreshLiveUsageTotals()
    }

    val consentGiven: StateFlow<Boolean> = AppPrefs.consentGiven
    val onboardingStep: StateFlow<Int> = AppPrefs.onboardingStep
    val userDisplayName: StateFlow<String> = AppPrefs.userDisplayName
    val selfReportedDailyHabit: StateFlow<String> = AppPrefs.selfReportedDailyHabit
    val contentInterests: StateFlow<Set<String>> = AppPrefs.contentInterests
    val typicalScrollTimes: StateFlow<Set<String>> = AppPrefs.typicalScrollTimes
    val bedtimeHour: StateFlow<Int> = AppPrefs.bedtimeHour
    val bedtimeMinutes: StateFlow<Int> = AppPrefs.bedtimeMinutes
    val wakeupMinutes: StateFlow<Int> = AppPrefs.wakeupMinutes
    val alternativeActivities: StateFlow<Set<String>> = AppPrefs.alternativeActivities
    val reminderPersonality: StateFlow<String> = AppPrefs.reminderPersonality
    val reminderFrequency: StateFlow<String> = AppPrefs.reminderFrequency
    val preferredLanguage: StateFlow<String> = AppPrefs.preferredLanguage
    val dailyUsageTargetMinutes: StateFlow<Int> = AppPrefs.dailyUsageTargetMinutes
    val humorEnabled: StateFlow<Boolean> = AppPrefs.humorEnabled
    val collectionEnabled: StateFlow<Boolean> = AppPrefs.collectionEnabled
    val overlayEnabled: StateFlow<Boolean> = AppPrefs.overlayEnabled
    val takeHomeOnBreakStart: StateFlow<Boolean> = AppPrefs.takeHomeOnBreakStart
    val soundEffectsEnabled: StateFlow<Boolean> = AppPrefs.soundEffectsEnabled
    val dynamicIconEnabled: StateFlow<Boolean> = DynamicIconManager.enabled
    val dynamicIconBand: StateFlow<MindyMoodBand> = DynamicIconManager.displayBand
    val overlayDetailed: StateFlow<Boolean> = AppPrefs.overlayDetailed
    val overlayUseSystemWindow: StateFlow<Boolean> = AppPrefs.overlayUseSystemWindow
    val overlayShowAlways: StateFlow<Boolean> = AppPrefs.overlayShowAlways
    val discoveryMode: StateFlow<Boolean> = AppPrefs.discoveryMode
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

    private val _activityTestBusy = MutableStateFlow(false)
    val activityTestBusy: StateFlow<Boolean> = _activityTestBusy.asStateFlow()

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

    fun testActivityRecommendation() {
        if (_activityTestBusy.value) {
            DebugLog.w("MS_DECIDE", "TEST_LLM_IGNORED reason=already-busy")
            return
        }
        _activityTestBusy.value = true
        val coordinatorAtClick = GuidanceCoordinator.current()
        DebugLog.i(
            "MS_DECIDE",
            "TEST_LLM_CLICKED coordinatorAttached=${coordinatorAtClick != null}"
        )
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val recentDigests = repository.getRecentReelDigests(ActivityRecommender.MAX_SESSION_DIGESTS)
                val rawSamples = if (recentDigests.isNotEmpty()) {
                    val recentViews = repository.getRecentReelViews(30)
                    val paired = ActivityRecommender.pairSessionDigests(
                        views = recentViews,
                        digests = recentDigests,
                        limit = ActivityRecommender.MAX_SESSION_DIGESTS
                    )
                    paired.ifEmpty {
                        recentDigests.map {
                            SessionReelSample(
                                topic = it.topic,
                                place = it.place,
                                topPhrases = JsonCodec.decodeLines(it.topPhrases),
                                dwellMs = 12_000L
                            )
                        }
                    }
                } else {
                    emptyList()
                }
                val samples = if (ActivityRecommender.aggregateSession(rawSamples).topTopics.isNotEmpty()) {
                    rawSamples
                } else {
                    sampleTestReels()
                }
                val totalMs = samples.sumOf { it.dwellMs }
                val sessionReels = maxOf(ReelTracker.stats.value.sessionCount, samples.size)
                val sessionMinutes = if (totalMs <= 0L) {
                    1
                } else {
                    ((totalMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                }
                val context = RecommendationContext(
                    daypart = daypartForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)),
                    sessionReels = sessionReels,
                    sessionMinutes = sessionMinutes,
                    samples = samples
                )
                val coordinator = GuidanceCoordinator.current()
                DebugLog.i(
                    "MS_DECIDE",
                    "TEST_LLM_DISPATCH coordinator=${coordinator != null} " +
                        "digests=${recentDigests.size} samples=${samples.size}"
                )
                if (coordinator != null) {
                    coordinator.testRecommendation(context)
                } else {
                    IntelligenceState.update {
                        it.copy(
                            lastRecommendationStatus = "Testing Groq request...",
                            lastRecommendationAttemptAt = System.currentTimeMillis()
                        )
                    }
                    val recommender = ActivityRecommender(LlmClient())
                    recommender.restore(
                        repository.getModelState(ActivityRecommender.STATE_KEY)?.weightsJson
                    )
                    val result = recommender.getRecommendationWithResult(context)
                    val rec = result.recommendation
                    DebugLog.i(
                        "MS_DECIDE",
                        "TEST_LLM_DONE success=${rec != null} type=${rec?.type?.wireName ?: "-"} " +
                            "activity=${rec?.activity ?: "-"}"
                    )
                    IntelligenceState.update { debug ->
                        debug.copy(
                            lastRecommendation = rec ?: debug.lastRecommendation,
                            lastRecommendationStatus = if (rec != null) {
                                "Test OK (accessibility off): ${rec.activity}"
                            } else {
                                "Test failed: ${result.errorReason ?: "LLM returned invalid response"}"
                            },
                            lastRecommendationAttemptAt = System.currentTimeMillis(),
                            lastLlmRequest = result.rawRequest,
                            lastLlmResponse = result.rawResponse.ifBlank {
                                result.errorReason.orEmpty()
                            },
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                val msg = "Test error: ${t.message ?: t.javaClass.simpleName}"
                DebugLog.e("MS_DECIDE", msg, t)
                IntelligenceState.update {
                    it.copy(
                        lastRecommendationStatus = msg,
                        lastRecommendationAttemptAt = System.currentTimeMillis()
                    )
                }
            } finally {
                _activityTestBusy.value = false
            }
        }
    }

    fun openRecommendationLink(url: String) {
        ActionLauncher(app).launch(url)
    }

    private fun sampleTestReels(): List<SessionReelSample> = listOf(
        SessionReelSample("cooking", "hyderabad", listOf("dum biryani", "slow cook"), 95_000L),
        SessionReelSample("cooking", "hyderabad", listOf("dum biryani", "masala tea"), 80_000L),
        SessionReelSample("cooking", null, listOf("crispy dosa", "quick chutney"), 75_000L),
        SessionReelSample("cooking", null, listOf("slow cook", "spice blend"), 60_000L),
        SessionReelSample("fitness", null, listOf("mobility flow", "core workout"), 45_000L),
        SessionReelSample("fitness", null, listOf("pushup form", "stretch routine"), 40_000L),
        SessionReelSample("tech", null, listOf("kotlin tips", "android ui"), 35_000L),
        SessionReelSample("tech", null, listOf("clean code", "kotlin tips"), 25_000L),
        SessionReelSample("music", null, listOf("acoustic guitar", "lofi beat"), 20_000L),
        SessionReelSample("comedy", null, listOf("quick skit"), 2_000L)
    )

    val watchedEnabled: StateFlow<Set<String>> = WatchedApps.enabled

    val counters: StateFlow<com.dynobyte.mindscroll.debug.CounterSnapshot> = Counters.state
    val foreground: StateFlow<com.dynobyte.mindscroll.collectors.ForegroundInfo?> =
        com.dynobyte.mindscroll.collectors.ForegroundTracker.current
    val accessibilityConnected: StateFlow<Boolean> = HealthState.accessibilityConnected
    val screenCaptureRunning: StateFlow<Boolean> = HealthState.screenCaptureRunning
    val lastOcrAt: StateFlow<Long?> = HealthState.lastOcrAt

    private val recentScrolls = repository.observeRecentScrolls(120)
    private val recentTexts = repository.observeRecentTextSnapshots(60)
    private val recentSessionRows = repository.observeRecentSessions(60)
    private val recentOcr = repository.observeRecentOcrSnapshots(60)
    private val recentReels = repository.observeRecentReelViews(60)

    val tableCounts: StateFlow<TableCounts> = combine(
        combine(
            repository.observeScrollTotal(),
            repository.observeTextTotal(),
            repository.observeSessionTotal(),
            repository.observeOcrTotal()
        ) { scrolls, texts, sessions, ocr ->
            TableCounts(scrolls = scrolls, texts = texts, sessions = sessions, ocr = ocr)
        },
        repository.observeReelCountSince(0) // total reel count
    ) { partial, reels ->
        partial.copy(reels = reels)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TableCounts())

    val liveFeed: StateFlow<List<FeedItem>> = combine(
        recentScrolls,
        recentTexts,
        recentSessionRows,
        recentOcr,
        recentReels
    ) { scrolls, texts, sessions, ocr, reels ->
        buildList {
            scrolls.forEach { add(it.toFeedItem()) }
            texts.forEach { add(it.toFeedItem()) }
            sessions.forEach { add(it.toFeedItem()) }
            ocr.forEach { add(it.toFeedItem()) }
            reels.forEach { add(it.toFeedItem()) }
        }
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
            ocr = arrays[5].toMap(),
            reels = arrays[6].toMap(),
            ocrCheckpoints = arrays[7].toMap()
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

    fun latestText(packageName: String): Flow<TextSnapshot?> =
        repository.observeLatestTextSnapshot(packageName)

    fun latestOcr(packageName: String): Flow<OcrSnapshot?> =
        repository.observeLatestOcrSnapshot(packageName)

    fun giveConsent() {
        AppPrefs.setConsentGiven(true)
        AppPrefs.setOnboardingStep(10)
        WidgetUpdateDispatcher.refreshAll(app)
        DebugLog.i("MS_UI", "Onboarding consent accepted")
    }

    fun replayOnboarding() {
        AppPrefs.setOnboardingStep(0)
        AppPrefs.setConsentGiven(false)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun setOnboardingStep(step: Int) = AppPrefs.setOnboardingStep(step)

    fun setUserDisplayName(name: String) = AppPrefs.setUserDisplayName(name)

    fun setSelfReportedDailyHabit(habit: String) = AppPrefs.setSelfReportedDailyHabit(habit)

    fun toggleContentInterest(interest: String) = AppPrefs.toggleContentInterest(interest)

    fun toggleScrollTime(slot: String) = AppPrefs.toggleScrollTime(slot)

    fun setBedtimeHour(hour24: Int) {
        AppPrefs.setBedtimeHour(hour24)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun setBedtimeMinutes(minuteOfDay: Int) {
        AppPrefs.setBedtimeMinutes(minuteOfDay)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun setWakeupMinutes(minuteOfDay: Int) {
        AppPrefs.setWakeupMinutes(minuteOfDay)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun toggleAlternativeActivity(activity: String) = AppPrefs.toggleAlternativeActivity(activity)

    fun setReminderPersonality(personality: String) {
        AppPrefs.setReminderPersonality(personality)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun setReminderFrequency(frequency: String) = AppPrefs.setReminderFrequency(frequency)

    fun setPreferredLanguage(language: String) = AppPrefs.setPreferredLanguage(language)

    fun setDailyUsageTargetMinutes(minutes: Int) {
        AppPrefs.setDailyUsageTargetMinutes(minutes)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun setHumorEnabled(enabled: Boolean) {
        AppPrefs.setHumorEnabled(enabled)
        WidgetUpdateDispatcher.refreshAll(app)
    }

    fun addAlternativeActivity(activity: String): String? = AppPrefs.addAlternativeActivity(activity)

    fun setCollectionEnabled(enabled: Boolean) {
        AppPrefs.setCollectionEnabled(enabled)
        if (!enabled) {
            ReelTracker.onCollectionDisabled()
            viewModelScope.launch(Dispatchers.IO) {
                UsageCollector.stop(repository)
                WidgetUpdateDispatcher.refreshAll(app)
            }
        } else {
            WidgetUpdateDispatcher.refreshAll(app)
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

    fun setTakeHomeOnBreakStart(enabled: Boolean) {
        AppPrefs.setTakeHomeOnBreakStart(enabled)
        DebugLog.i("MS_UI", "Take home on break start=${enabled}")
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        AppPrefs.setSoundEffectsEnabled(enabled)
        DebugLog.i("MS_UI", "Sound effects ${if (enabled) "enabled" else "disabled"}")
    }

    fun setDynamicIconEnabled(enabled: Boolean) {
        DynamicIconManager.setEnabled(enabled)
        DebugLog.i("MS_UI", "Dynamic app icon ${if (enabled) "enabled" else "disabled"}")
    }

    fun toggleWatched(packageName: String) {
        WatchedApps.toggle(packageName)
        WidgetUpdateDispatcher.refreshAll(app)
        DebugLog.i(
            "MS_UI",
            "Watched app $packageName -> ${WatchedApps.isWatched(packageName)}"
        )
    }

    fun refreshCounters() {
        Counters.refresh()
    }

    suspend fun usageTotals(): Map<String, Long> = withContext(Dispatchers.IO) {
        UsageCollector.todayForegroundTotals(app)
    }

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
            WidgetUpdateDispatcher.refreshAll(app)
            DebugLog.i("MS_DB", "All local data and logs cleared by user")
        }
    }

    fun selectAppReductionPercentage(pct: Int) {
        readRepository.updateHabitReductionPercentage(isShortForm = false, pct = pct)
        WidgetUpdateDispatcher.refreshAll(app)
        DebugLog.i("MS_UI", "Habit baseline app-usage reduction set to $pct%")
    }

    fun selectShortFormReductionPercentage(pct: Int) {
        readRepository.updateHabitReductionPercentage(isShortForm = true, pct = pct)
        DebugLog.i("MS_UI", "Habit baseline short-form reduction set to $pct%")
    }

    fun startFreshHabitBaseline() {
        readRepository.startFreshHabitBaseline()
        DebugLog.i("MS_UI", "Started fresh 7-day habit baseline collection")
    }

    fun resetPersonalBaseline() {
        AppPrefs.resetBaseline()
        readRepository.startFreshHabitBaseline()
        DebugLog.i("MS_UI", "Personal baseline reset by user")
    }

    fun deleteBaselineAndUsageData() {
        viewModelScope.launch {
            wipeLocalStoreAndLogs()
            AppPrefs.resetBaseline()
            AppPrefs.clearHabitBaseline()
            readRepository.refreshSnapshotSignals()
            WidgetUpdateDispatcher.refreshAll(app)
            DebugLog.i("MS_DB", "Personal baseline and usage data deleted by user")
        }
    }

    /**
     * Stops active capture, deletes all local Room tables, counters,
     * logs, and resets preferences and watched apps back to Onboarding.
     */
    fun logoutAndClearLocalData() {
        if (_logoutInProgress.value) return
        _logoutInProgress.value = true
        viewModelScope.launch {
            try {
                setCollectionEnabled(false)
                ReelTracker.resetSession()
                _manualGroundTruth.value = 0
                _groupByReel.value = false
                DebugLog.verbose = false
                wipeLocalStoreAndLogs()
                WatchedApps.resetToDefaults()
                AppPrefs.resetAll()
                DynamicIconManager.resetAll()
                readRepository.refreshSnapshotSignals()
                WidgetUpdateDispatcher.refreshAll(app)
            } finally {
                _logoutInProgress.value = false
            }
        }
    }

    private suspend fun wipeLocalStoreAndLogs() {
        _rewardQueue.value = emptyList()
        repository.clearAll()
        Counters.reset()
    }

    fun simulateEvents() {
        val now = System.currentTimeMillis()
        val pkg = "com.google.android.youtube"
        val items = listOf(
            TextItem(
                "Simulated Shorts caption with #roblox #shorts",
                "android.widget.TextView",
                "com.google.android.youtube:id/caption"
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
                "direction=$direction\ncommentsOpen=$commentsOpen\n" +
                "reelSessionId=$reelSessionId\nreelId=$reelId"
        )
    }

    private fun List<PackageCount>.toMap(): Map<String, Int> =
        associate { it.packageName to it.count }
}
