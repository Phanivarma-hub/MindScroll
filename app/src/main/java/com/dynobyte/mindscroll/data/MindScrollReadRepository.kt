package com.dynobyte.mindscroll.data

import android.content.Context
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.intelligence.BaselineStatus
import com.dynobyte.mindscroll.intelligence.ContentTopicClassifier
import com.dynobyte.mindscroll.intelligence.MindlessnessDetector
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.intelligence.PersonalBaselineEngine
import com.dynobyte.mindscroll.intelligence.TopicDistributionSummary
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import com.google.gson.Gson
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Read-only facade exposing MindScroll usage, reel, session, and readiness state to UI layers
 * without coupling screens to Room DAO details or collector internals.
 */
interface MindScrollReadRepository {
    fun observeTodayDashboard(): Flow<TodayDashboardSnapshot>

    fun observeRecentSessions(limit: Int = 100): Flow<List<SessionOverview>>

    fun observeSessionDetail(sessionId: Long): Flow<SessionDetailData?>

    fun observeLateNightSummary(): Flow<LateNightSummary>

    fun observeMultiDayTrends(): Flow<MultiDayTrendsSnapshot>

    fun observePersonalBaseline(): Flow<PersonalBaseline>

    fun observeMindlessScrollScore(): Flow<MssResult>

    fun observeTopicDistribution(): Flow<TopicDistributionSummary>

    fun observeCaptureReadiness(): Flow<CaptureReadiness>

    suspend fun refreshSnapshotSignals()
}

class LocalMindScrollReadRepository(
    context: Context,
    private val repository: Repository = Repository.get(context.applicationContext)
) : MindScrollReadRepository {

    private data class PermissionSnapshot(
        val accessibility: Boolean,
        val usageAccess: Boolean,
        val notifications: Boolean,
        val overlay: Boolean,
        val batteryUnrestricted: Boolean
    )

    private data class PrefsAndPermissions(
        val consentGiven: Boolean,
        val collectionEnabled: Boolean,
        val watchedPackages: Set<String>,
        val permissions: PermissionSnapshot
    )

    private val appContext = context.applicationContext
    private val gson = Gson()
    private val dayStartMs = MutableStateFlow(TimeFormat.todayStart())
    private val osUsageTotals = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val permissionSnapshot = MutableStateFlow(readPermissionSnapshot())

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTodayDashboard(): Flow<TodayDashboardSnapshot> {
        return dayStartMs.flatMapLatest { dayStart ->
            combine(
                repository.observeSessionsSince(dayStart),
                repository.observeReelsSince(dayStart),
                repository.observeScrollsSince(dayStart),
                repository.observeEngagementClicksSince(dayStart),
                osUsageTotals
            ) { sessions, reels, scrolls, clicks, osTotals ->
                buildTodayDashboardSnapshot(
                    dayStartEpochMs = dayStart,
                    sessions = sessions,
                    reels = reels,
                    scrolls = scrolls,
                    clicks = clicks,
                    osTotals = osTotals
                )
            }
        }
    }

    override fun observeRecentSessions(limit: Int): Flow<List<SessionOverview>> {
        val safeLimit = limit.coerceAtLeast(1)
        // Repository purges raw tables after 24h, so observing all retained reels avoids LIMIT loss.
        return combine(
            repository.observeRecentSessions(safeLimit),
            repository.observeReelsSince(0L)
        ) { sessions, reels ->
            val reelsByPackage = reels.groupBy { it.packageName }
            sessions.map { session ->
                val packageReels = reelsByPackage[session.packageName].orEmpty()
                val correlated = packageReels.count { reel ->
                    reel.startEpoch in session.startTime..session.endTime
                }
                session.toOverview(correlated)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSessionDetail(sessionId: Long): Flow<SessionDetailData?> {
        return repository.observeSessionById(sessionId).flatMapLatest { session ->
            if (session == null) {
                flowOf(null)
            } else {
                combine(
                    repository.observeReelsInWindow(
                        packageName = session.packageName,
                        startEpoch = session.startTime,
                        endEpoch = session.endTime
                    ),
                    repository.observeScrollCountInWindow(
                        packageName = session.packageName,
                        startTime = session.startTime,
                        endTime = session.endTime
                    ),
                    repository.observeEngagementClickCountInWindow(
                        packageName = session.packageName,
                        startTime = session.startTime,
                        endTime = session.endTime
                    )
                ) { reels, scrollCount, clickCount ->
                    SessionDetailData(
                        session = session.toOverview(reels.size),
                        reels = reels,
                        scrollCount = scrollCount,
                        engagementClickCount = clickCount
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLateNightSummary(): Flow<LateNightSummary> {
        return combine(dayStartMs, AppPrefs.bedtimeHour) { dayStart, bedtime ->
            dayStart to bedtime
        }.flatMapLatest { (dayStart, bedtime) ->
            val window = lateNightWindow(dayStart, bedtime)
            combine(
                repository.observeSessionsSince(window.startMs),
                repository.observeReelsSince(window.startMs)
            ) { sessions, reels ->
                buildLateNightSummary(bedtime, window, sessions, reels)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMultiDayTrends(): Flow<MultiDayTrendsSnapshot> {
        val zone = ZoneId.systemDefault()
        return dayStartMs.flatMapLatest { todayStart ->
            val since30Days = Instant.ofEpochMilli(todayStart)
                .atZone(zone)
                .toLocalDate()
                .minusDays(29)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()

            combine(
                repository.observeDailySummariesSince(since30Days),
                repository.observeSessionsSince(since30Days),
                repository.observeReelsSince(since30Days),
                observeTodayDashboard()
            ) { summaries, rawSessions, rawReels, todaySnapshot ->
                buildMultiDayTrendsSnapshot(
                    todayStartMs = todayStart,
                    summaries = summaries,
                    rawSessions = rawSessions,
                    rawReels = rawReels,
                    todaySnapshot = todaySnapshot,
                    zoneId = zone
                )
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePersonalBaseline(): Flow<PersonalBaseline> {
        val zone = ZoneId.systemDefault()
        return dayStartMs.flatMapLatest { todayStart ->
            val since30Days = Instant.ofEpochMilli(todayStart)
                .atZone(zone)
                .toLocalDate()
                .minusDays(29)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
            val since24h = todayStart - 24L * 60L * 60L * 1000L

            combine(
                repository.observeDailySummariesSince(since30Days),
                repository.observeRecentSessions(300),
                repository.observeRecentReelViews(300),
                repository.observeScrollsSince(since24h),
                AppPrefs.baselineResetAtMs
            ) { summaries, sessions, reels, scrolls, resetAtMs ->
                val nowMs = System.currentTimeMillis()
                val previous = decodeBaselineSnapshot(AppPrefs.baselineSnapshotJson.value)
                val computed = PersonalBaselineEngine.compute(
                    summaries = summaries,
                    sessions = sessions,
                    reels = reels,
                    scrolls = scrolls,
                    resetAtMs = resetAtMs,
                    nowMs = nowMs,
                    previous = previous,
                    zoneId = zone
                )
                val shouldPersist = previous == null ||
                    previous.resetAtMs != resetAtMs ||
                    previous.status != computed.status ||
                    (nowMs - previous.lastUpdatedAtMs >= BASELINE_PERSIST_INTERVAL_MS &&
                        computed.status != BaselineStatus.COLLECTING)
                if (shouldPersist) {
                    runCatching { AppPrefs.setBaselineSnapshotJson(gson.toJson(computed)) }
                }
                computed
            }
        }
    }

    private fun decodeBaselineSnapshot(json: String): PersonalBaseline? {
        if (json.isBlank()) return null
        return runCatching { gson.fromJson(json, PersonalBaseline::class.java) }.getOrNull()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMindlessScrollScore(): Flow<MssResult> {
        return dayStartMs.flatMapLatest { dayStart ->
            combine(
                observeTodayDashboard(),
                repository.observeSessionsSince(dayStart),
                repository.observeScrollsSince(dayStart),
                observeLateNightSummary(),
                observePersonalBaseline()
            ) { today, sessions, scrolls, lateNight, baseline ->
                MindlessnessDetector.evaluate(
                    today = today,
                    todaySessions = sessions,
                    todayScrolls = scrolls,
                    lateNight = lateNight,
                    baseline = baseline
                )
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTopicDistribution(): Flow<TopicDistributionSummary> {
        return dayStartMs.flatMapLatest { dayStart ->
            combine(
                repository.observeTextSnapshotsSince(dayStart),
                repository.observeOcrSnapshotsSince(dayStart)
            ) { textSnapshots, ocrSnapshots ->
                ContentTopicClassifier.summarize(
                    textSnapshots = textSnapshots,
                    ocrSnapshots = ocrSnapshots
                )
            }.flowOn(Dispatchers.Default)
        }
    }

    override fun observeCaptureReadiness(): Flow<CaptureReadiness> {
        val prefsAndPermissionsFlow = combine(
            AppPrefs.consentGiven,
            AppPrefs.collectionEnabled,
            WatchedApps.enabled,
            permissionSnapshot
        ) { consent, collection, watched, perms ->
            PrefsAndPermissions(
                consentGiven = consent,
                collectionEnabled = collection,
                watchedPackages = watched,
                permissions = perms
            )
        }

        val healthFlow = combine(
            HealthState.collectionServiceRunning,
            HealthState.accessibilityConnected,
            HealthState.screenCaptureRunning,
            HealthState.overlayAttached,
            ReelTracker.stats
        ) { serviceRunning, accessibilityConnected, screenCaptureRunning, overlayAttached, stats ->
            CaptureReadiness(
                consentGiven = false,
                collectionEnabled = false,
                accessibilityEnabled = false,
                usageAccessEnabled = false,
                notificationsEnabled = false,
                overlayEnabled = false,
                overlayAttached = overlayAttached,
                batteryUnrestricted = false,
                serviceRunning = serviceRunning,
                accessibilityConnected = accessibilityConnected,
                screenCaptureRunning = screenCaptureRunning,
                watchedPackages = emptySet(),
                activeReelStats = stats
            )
        }

        return combine(prefsAndPermissionsFlow, healthFlow) { prefs, health ->
            health.copy(
                consentGiven = prefs.consentGiven,
                collectionEnabled = prefs.collectionEnabled,
                accessibilityEnabled = prefs.permissions.accessibility,
                usageAccessEnabled = prefs.permissions.usageAccess,
                notificationsEnabled = prefs.permissions.notifications,
                overlayEnabled = prefs.permissions.overlay,
                batteryUnrestricted = prefs.permissions.batteryUnrestricted,
                watchedPackages = prefs.watchedPackages
            )
        }
    }

    override suspend fun refreshSnapshotSignals() {
        val currentDayStart = TimeFormat.todayStart()
        if (dayStartMs.value != currentDayStart) {
            dayStartMs.value = currentDayStart
        }
        permissionSnapshot.value = readPermissionSnapshot()
        osUsageTotals.value = withContext(Dispatchers.IO) {
            UsageCollector.todayForegroundTotals(appContext)
        }
    }

    private fun readPermissionSnapshot(): PermissionSnapshot = PermissionSnapshot(
        accessibility = Permissions.accessibilityEnabled(appContext),
        usageAccess = Permissions.usageAccessGranted(appContext),
        notifications = Permissions.notificationsGranted(appContext),
        overlay = Permissions.overlayGranted(appContext),
        batteryUnrestricted = Permissions.batteryOptimizationIgnored(appContext)
    )

    companion object {
        private const val BASELINE_PERSIST_INTERVAL_MS = 5L * 60L * 1000L

        @Volatile
        private var instance: MindScrollReadRepository? = null

        fun get(context: Context): MindScrollReadRepository {
            return instance ?: synchronized(this) {
                instance ?: LocalMindScrollReadRepository(context.applicationContext)
                    .also { instance = it }
            }
        }
    }
}

internal data class LateNightWindow(val startMs: Long, val endMs: Long)

/**
 * Late-night window is bedtime through 06:00 of the current local day. Bedtimes chosen
 * outside the evening/night range fall back to midnight so the window stays meaningful.
 */
internal fun lateNightWindow(dayStartMs: Long, bedtimeHour: Int): LateNightWindow {
    val hourMs = 60L * 60L * 1000L
    val effectiveBedtime = when (bedtimeHour) {
        in 18..23 -> bedtimeHour
        in 0..5 -> bedtimeHour
        else -> 0
    }
    val startMs = if (effectiveBedtime >= 18) {
        dayStartMs - (24 - effectiveBedtime).toLong() * hourMs
    } else {
        dayStartMs + effectiveBedtime.toLong() * hourMs
    }
    return LateNightWindow(startMs = startMs, endMs = dayStartMs + 6L * hourMs)
}

internal fun buildLateNightSummary(
    bedtimeHour: Int,
    window: LateNightWindow,
    sessions: List<AppSession>,
    reels: List<ReelView>
): LateNightSummary {
    val overlapping = sessions.filter { it.endTime > window.startMs && it.startTime < window.endMs }
    val durationByPackage = mutableMapOf<String, Long>()
    var totalDurationMs = 0L

    overlapping.forEach { session ->
        val overlapMs = (
            minOf(session.endTime, window.endMs) - maxOf(session.startTime, window.startMs)
            ).coerceAtLeast(0L)
        if (overlapMs > 0L) {
            totalDurationMs += overlapMs
            durationByPackage[session.packageName] =
                (durationByPackage[session.packageName] ?: 0L) + overlapMs
        }
    }

    val topPackage = durationByPackage.maxByOrNull { it.value }

    return LateNightSummary(
        bedtimeHour = bedtimeHour,
        windowStartMs = window.startMs,
        windowEndMs = window.endMs,
        sessionCount = overlapping.size,
        durationMs = totalDurationMs,
        reelCount = reels.count { it.startEpoch in window.startMs..window.endMs },
        topPackageName = topPackage?.key,
        topAppDurationMs = topPackage?.value ?: 0L
    )
}

private fun AppSession.toOverview(correlatedReelCount: Int): SessionOverview = SessionOverview(
    id = id,
    packageName = packageName,
    displayName = PackageLabels.label(packageName),
    startTime = startTime,
    endTime = endTime,
    durationMs = durationMs.coerceAtLeast(0L),
    isWatched = isWatched,
    correlatedReelCount = correlatedReelCount
)

internal fun buildTodayDashboardSnapshot(
    dayStartEpochMs: Long,
    sessions: List<AppSession>,
    reels: List<ReelView>,
    scrolls: List<ScrollEvent>,
    clicks: List<ClickEvent>,
    osTotals: Map<String, Long>
): TodayDashboardSnapshot {
    val sessionsByPkg = sessions.groupBy { it.packageName }
    val reelsByPkg = reels.groupBy { it.packageName }
    val scrollsByPkg = scrolls.groupBy { it.packageName }
    val clicksByPkg = clicks.groupBy { it.packageName }

    val packages = linkedSetOf<String>().apply {
        addAll(sessionsByPkg.keys)
        addAll(reelsByPkg.keys)
        addAll(scrollsByPkg.keys)
        addAll(clicksByPkg.keys)
        addAll(osTotals.keys)
    }

    val breakdowns = packages.map { pkg ->
        val pkgSessions = sessionsByPkg[pkg].orEmpty()
        val pkgReels = reelsByPkg[pkg].orEmpty()
        val pkgScrolls = scrollsByPkg[pkg].orEmpty()
        val pkgClicks = clicksByPkg[pkg].orEmpty()

        val sessionDuration = pkgSessions.sumOf { it.durationMs.coerceAtLeast(0L) }
        val osDuration = (osTotals[pkg] ?: 0L).coerceAtLeast(0L)
        // Use per-package max so active OS time is visible before session close without double-counting.
        val effectiveDuration = maxOf(sessionDuration, osDuration)

        AppUsageSummary(
            packageName = pkg,
            displayName = PackageLabels.label(pkg),
            sessionDurationMs = sessionDuration,
            osForegroundDurationMs = osDuration,
            effectiveDurationMs = effectiveDuration,
            sessionCount = pkgSessions.size,
            reelCount = pkgReels.size,
            reelDwellMs = pkgReels.sumOf { it.dwellMs.coerceAtLeast(0L) },
            scrollCount = pkgScrolls.size,
            engagementClickCount = pkgClicks.size
        )
    }.sortedWith(
        compareByDescending<AppUsageSummary> { it.effectiveDurationMs }
            .thenByDescending { it.reelCount }
            .thenBy { it.displayName }
    )

    return TodayDashboardSnapshot(
        dayStartEpochMs = dayStartEpochMs,
        closedSessionDurationMs = breakdowns.sumOf { it.sessionDurationMs },
        osForegroundDurationMs = breakdowns.sumOf { it.osForegroundDurationMs },
        effectiveTotalDurationMs = breakdowns.sumOf { it.effectiveDurationMs },
        sessionCount = sessions.size,
        reelCount = reels.size,
        reelDwellMs = reels.sumOf { it.dwellMs.coerceAtLeast(0L) },
        quickSkipCount = reels.count { it.dwellClass == DwellClasses.SKIP },
        scrollCount = scrolls.size,
        engagementClickCount = clicks.size,
        appBreakdowns = breakdowns
    )
}

internal fun buildMultiDayTrendsSnapshot(
    todayStartMs: Long,
    summaries: List<DailySummary>,
    rawSessions: List<AppSession>,
    rawReels: List<ReelView>,
    todaySnapshot: TodayDashboardSnapshot,
    zoneId: ZoneId = ZoneId.systemDefault()
): MultiDayTrendsSnapshot {
    val todayDate = Instant.ofEpochMilli(todayStartMs).atZone(zoneId).toLocalDate()
    val summariesByDay = summaries.groupBy { it.dayStartMs }
    val pastSessionsByDay = rawSessions
        .filter { it.startTime < todayStartMs }
        .groupBy { DailySummaryRollup.dayStartFor(it.startTime, zoneId) }
    val pastReelsByDay = rawReels
        .filter { it.startEpoch < todayStartMs }
        .groupBy { DailySummaryRollup.dayStartFor(it.startEpoch, zoneId) }

    val last30 = (29 downTo 0).map { offset ->
        val dayStart = todayDate.minusDays(offset.toLong())
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

        if (dayStart == todayStartMs) {
            DailyTrendPoint(
                dayStartMs = dayStart,
                durationMs = todaySnapshot.effectiveTotalDurationMs,
                reelCount = todaySnapshot.reelCount,
                sessionCount = todaySnapshot.sessionCount,
                scrollCount = todaySnapshot.scrollCount,
                engagementClickCount = todaySnapshot.engagementClickCount,
                lateNightDurationMs = 0L
            )
        } else {
            val daySummaries = summariesByDay[dayStart].orEmpty()
            val daySessions = pastSessionsByDay[dayStart].orEmpty()
            val dayReels = pastReelsByDay[dayStart].orEmpty()

            val summaryDuration = daySummaries.sumOf { it.sessionDurationMs.coerceAtLeast(0L) }
            val rawDuration = daySessions.sumOf {
                SessionValidator.validSessionDurationMs(it) ?: 0L
            }

            DailyTrendPoint(
                dayStartMs = dayStart,
                durationMs = summaryDuration + rawDuration,
                reelCount = daySummaries.sumOf { it.reelCount } + dayReels.size,
                sessionCount = daySummaries.sumOf { it.sessionCount } + daySessions.size,
                scrollCount = daySummaries.sumOf { it.scrollCount },
                engagementClickCount = daySummaries.sumOf { it.engagementClickCount },
                lateNightDurationMs = daySummaries.sumOf { it.lateNightDurationMs.coerceAtLeast(0L) }
            )
        }
    }

    val historicalDays = last30.dropLast(1).count {
        it.durationMs > 0L || it.reelCount > 0 || it.sessionCount > 0
    }

    return MultiDayTrendsSnapshot(
        last7Days = last30.takeLast(7),
        last30Days = last30,
        historicalDayCount = historicalDays
    )
}
