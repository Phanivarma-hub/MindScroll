package com.dynobyte.mindscroll.data

import android.content.Context
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.intelligence.BaselineStatus
import com.dynobyte.mindscroll.intelligence.ContentTopicClassifier
import com.dynobyte.mindscroll.intelligence.HabitBaselineEngine
import com.dynobyte.mindscroll.intelligence.HabitBaselinePersistedState
import com.dynobyte.mindscroll.intelligence.HabitBaselineUiState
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
import java.time.LocalTime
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

    fun observeHabitBaseline(): Flow<HabitBaselineUiState>

    fun observeMindlessScrollScore(): Flow<MssResult>

    fun observeTopicDistribution(): Flow<TopicDistributionSummary>

    fun observeCaptureReadiness(): Flow<CaptureReadiness>

    suspend fun refreshSnapshotSignals()

    suspend fun refreshLiveUsageTotals()

    fun updateHabitReductionPercentage(isShortForm: Boolean, pct: Int)

    fun startFreshHabitBaseline()
}

class LocalMindScrollReadRepository(
    context: Context,
    private val repository: Repository = Repository.get(context.applicationContext)
) : MindScrollReadRepository {

    private data class PermissionSnapshot(
        val accessibility: Boolean,
        val usageAccess: Boolean,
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
    private val activeSessionTotals = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val permissionSnapshot = MutableStateFlow(readPermissionSnapshot())
    @Volatile
    private var lastHabitPersistAtMs = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTodayDashboard(): Flow<TodayDashboardSnapshot> {
        return dayStartMs.flatMapLatest { dayStart ->
            combine(
                repository.observeSessionsSince(dayStart),
                repository.observeReelsSince(dayStart),
                repository.observeScrollsSince(dayStart),
                osUsageTotals,
                activeSessionTotals
            ) { sessions, reels, scrolls, osTotals, activeTotals ->
                buildTodayDashboardSnapshot(
                    dayStartEpochMs = dayStart,
                    sessions = sessions,
                    reels = reels,
                    scrolls = scrolls,
                    osTotals = osTotals,
                    activeTotals = activeTotals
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
                    )
                ) { reels, scrollCount ->
                    SessionDetailData(
                        session = session.toOverview(reels.size),
                        reels = reels,
                        scrollCount = scrollCount
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLateNightSummary(): Flow<LateNightSummary> {
        return combine(
            dayStartMs,
            AppPrefs.bedtimeMinutes,
            AppPrefs.wakeupMinutes
        ) { dayStart, bedtimeMin, wakeupMin ->
            Triple(dayStart, bedtimeMin, wakeupMin)
        }.flatMapLatest { (dayStart, bedtimeMin, wakeupMin) ->
            val window = lateNightWindow(dayStart, bedtimeMin, wakeupMin)
            combine(
                repository.observeSessionsSince(window.startMs),
                repository.observeReelsSince(window.startMs)
            ) { sessions, reels ->
                buildLateNightSummary(bedtimeMin, wakeupMin, window, sessions, reels)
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

    private data class HabitTrackingInputs(
        val summaries: List<DailySummary>,
        val rawSessions: List<AppSession>,
        val rawReels: List<ReelView>,
        val todaySnapshot: TodayDashboardSnapshot,
        val watchedPackages: Set<String>
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeHabitBaseline(): Flow<HabitBaselineUiState> {
        val zone = ZoneId.systemDefault()
        return dayStartMs.flatMapLatest { todayStart ->
            val since30Days = Instant.ofEpochMilli(todayStart)
                .atZone(zone)
                .toLocalDate()
                .minusDays(29)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()

            val inputsFlow = combine(
                repository.observeDailySummariesSince(since30Days),
                repository.observeSessionsSince(since30Days),
                repository.observeReelsSince(since30Days),
                observeTodayDashboard(),
                WatchedApps.enabled
            ) { summaries, sessions, reels, todaySnapshot, enabledPkgs ->
                HabitTrackingInputs(
                    summaries = summaries,
                    rawSessions = sessions,
                    rawReels = reels,
                    todaySnapshot = todaySnapshot,
                    watchedPackages = enabledPkgs + WatchedApps.allKnownPackages()
                )
            }

            combine(inputsFlow, AppPrefs.habitBaselineStateJson) { inputs, rawJson ->
                val nowMs = System.currentTimeMillis()
                val persisted = decodeHabitBaselineState(rawJson)
                val eval = HabitBaselineEngine.evaluate(
                    persisted = persisted,
                    todayStartMs = todayStart,
                    nowMs = nowMs,
                    summaries = inputs.summaries,
                    rawSessions = inputs.rawSessions,
                    rawReels = inputs.rawReels,
                    todaySnapshot = inputs.todaySnapshot,
                    watchedPackages = inputs.watchedPackages,
                    zoneId = zone
                )
                val updated = eval.updatedPersisted
                if (updated != null) {
                    val becameEstablished = persisted.established == null && updated.established != null
                    val startChanged = persisted.collectionStartDayMs != updated.collectionStartDayMs
                    val daysSetChanged = persisted.activeCollectedDays.map { it.dayStartMs } !=
                        updated.activeCollectedDays.map { it.dayStartMs }
                    val intervalElapsed = nowMs - lastHabitPersistAtMs >= BASELINE_PERSIST_INTERVAL_MS
                    if (becameEstablished || startChanged || daysSetChanged || intervalElapsed) {
                        val serialized = runCatching { gson.toJson(updated) }.getOrNull()
                        if (serialized != null && serialized != rawJson) {
                            lastHabitPersistAtMs = nowMs
                            AppPrefs.setHabitBaselineStateJson(serialized)
                        }
                    }
                }
                eval.uiState
            }
        }
    }

    override fun updateHabitReductionPercentage(isShortForm: Boolean, pct: Int) {
        if (pct !in HabitBaselineEngine.ALLOWED_REDUCTION_PERCENTAGES) return
        val persisted = decodeHabitBaselineState(AppPrefs.habitBaselineStateJson.value)
        val established = persisted.established ?: return
        val updated = HabitBaselineEngine.withReductionPct(persisted, isShortForm, pct)
        runCatching {
            val serialized = gson.toJson(updated)
            lastHabitPersistAtMs = System.currentTimeMillis()
            AppPrefs.setHabitBaselineStateJson(serialized)
        }
        if (!isShortForm) {
            val syncedMinutes = HabitBaselineEngine.targetMinutesFor(established.appUsageDailyMs, pct)
            AppPrefs.setDailyUsageTargetMinutes(syncedMinutes)
        }
    }

    override fun startFreshHabitBaseline() {
        val persisted = decodeHabitBaselineState(AppPrefs.habitBaselineStateJson.value)
        val nowMs = System.currentTimeMillis()
        val updated = HabitBaselineEngine.startFresh(
            persisted = persisted,
            nowMs = nowMs,
            zoneId = ZoneId.systemDefault()
        )
        runCatching {
            val serialized = gson.toJson(updated)
            lastHabitPersistAtMs = nowMs
            AppPrefs.setHabitBaselineStateJson(serialized)
        }
    }

    private fun decodeHabitBaselineState(json: String): HabitBaselinePersistedState {
        if (json.isBlank()) return HabitBaselinePersistedState()
        return runCatching { gson.fromJson(json, HabitBaselinePersistedState::class.java) }
            .getOrNull()
            ?: HabitBaselinePersistedState()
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
            HealthState.accessibilityConnected,
            HealthState.screenCaptureRunning,
            HealthState.overlayAttached,
            ReelTracker.stats
        ) { accessibilityConnected, screenCaptureRunning, overlayAttached, stats ->
            CaptureReadiness(
                consentGiven = false,
                collectionEnabled = false,
                accessibilityEnabled = false,
                usageAccessEnabled = false,
                overlayEnabled = false,
                overlayAttached = overlayAttached,
                batteryUnrestricted = false,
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
                overlayEnabled = prefs.permissions.overlay,
                batteryUnrestricted = prefs.permissions.batteryUnrestricted,
                watchedPackages = prefs.watchedPackages
            )
        }
    }

    override suspend fun refreshSnapshotSignals() {
        val currentDayStart = refreshDayStart()
        permissionSnapshot.value = readPermissionSnapshot()
        withContext(Dispatchers.IO) {
            syncUsageTotalsLocked(currentDayStart)
            repository.runRetentionIfDue()
        }
    }

    override suspend fun refreshLiveUsageTotals() {
        val currentDayStart = refreshDayStart()
        withContext(Dispatchers.IO) {
            syncUsageTotalsLocked(currentDayStart)
        }
    }

    private fun refreshDayStart(): Long {
        val currentDayStart = TimeFormat.todayStart()
        if (dayStartMs.value != currentDayStart) {
            dayStartMs.value = currentDayStart
        }
        return currentDayStart
    }

    private fun syncUsageTotalsLocked(currentDayStart: Long) {
        UsageCollector.syncRecentEvents(appContext, repository)
        osUsageTotals.value = UsageCollector.todayForegroundTotals(appContext)
        activeSessionTotals.value = UsageCollector.activeSessionTotals(currentDayStart)
    }

    private fun readPermissionSnapshot(): PermissionSnapshot = PermissionSnapshot(
        accessibility = Permissions.accessibilityEnabled(appContext),
        usageAccess = Permissions.usageAccessGranted(appContext),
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

private const val MAX_MINUTE_OF_DAY = 24 * 60 - 1

/**
 * Returns whether [minuteOfDay] (0..1439) falls inside the user's configured sleep schedule
 * `[bedtimeMinutes, wakeupMinutes)`. Handles overnight schedules (e.g., 23:00 -> 06:00) as well
 * as same-day schedules (e.g., 01:00 -> 08:30).
 */
internal fun isMinuteInSleepWindow(
    minuteOfDay: Int,
    bedtimeMinutes: Int,
    wakeupMinutes: Int
): Boolean {
    val minute = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
    val bed = bedtimeMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
    val wake = wakeupMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
    return when {
        bed == wake -> false
        bed > wake -> minute >= bed || minute < wake
        else -> minute in bed until wake
    }
}

internal fun isEpochInSleepWindow(
    epochMs: Long,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    zoneId: ZoneId = ZoneId.systemDefault()
): Boolean {
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zoneId)
    val minuteOfDay = zoned.hour * 60 + zoned.minute
    return isMinuteInSleepWindow(minuteOfDay, bedtimeMinutes, wakeupMinutes)
}

/**
 * Computes the most recent sleep window anchored to [dayStartMs] (local 00:00 of the target day).
 * When [bedtimeMinutes] > [wakeupMinutes] the window crosses midnight (yesterday's bedtime to
 * today's wake-up time); when [bedtimeMinutes] < [wakeupMinutes] both fall on the same day.
 */
internal fun lateNightWindow(
    dayStartMs: Long,
    bedtimeMinutes: Int,
    wakeupMinutes: Int = AppPrefs.DEFAULT_WAKEUP_MINUTES,
    zoneId: ZoneId = ZoneId.systemDefault()
): LateNightWindow {
    val bed = bedtimeMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
    val wake = wakeupMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
    if (bed == wake) {
        return LateNightWindow(startMs = dayStartMs, endMs = dayStartMs)
    }
    val todayDate = Instant.ofEpochMilli(dayStartMs).atZone(zoneId).toLocalDate()
    val bedTime = LocalTime.of(bed / 60, bed % 60)
    val wakeTime = LocalTime.of(wake / 60, wake % 60)
    val startDate = if (bed > wake) todayDate.minusDays(1) else todayDate
    val startMs = startDate.atTime(bedTime).atZone(zoneId).toInstant().toEpochMilli()
    val endMs = todayDate.atTime(wakeTime).atZone(zoneId).toInstant().toEpochMilli()
    return LateNightWindow(startMs = startMs, endMs = endMs)
}

internal fun buildLateNightSummary(
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    window: LateNightWindow,
    sessions: List<AppSession>,
    reels: List<ReelView>
): LateNightSummary {
    val bed = bedtimeMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
    val wake = wakeupMinutes.coerceIn(0, MAX_MINUTE_OF_DAY)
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
        bedtimeHour = bed / 60,
        windowStartMs = window.startMs,
        windowEndMs = window.endMs,
        sessionCount = overlapping.size,
        durationMs = totalDurationMs,
        reelCount = if (window.endMs > window.startMs) {
            reels.count { it.startEpoch >= window.startMs && it.startEpoch < window.endMs }
        } else {
            0
        },
        topPackageName = topPackage?.key,
        topAppDurationMs = topPackage?.value ?: 0L,
        bedtimeMinutes = bed,
        wakeupMinutes = wake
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
    osTotals: Map<String, Long>,
    activeTotals: Map<String, Long> = emptyMap()
): TodayDashboardSnapshot {
    val sessionsByPkg = sessions.groupBy { it.packageName }
    val reelsByPkg = reels.groupBy { it.packageName }
    val scrollsByPkg = scrolls.groupBy { it.packageName }

    val packages = linkedSetOf<String>().apply {
        addAll(sessionsByPkg.keys)
        addAll(reelsByPkg.keys)
        addAll(scrollsByPkg.keys)
        addAll(osTotals.keys)
        addAll(activeTotals.keys)
    }

    val breakdowns = packages.map { pkg ->
        val pkgSessions = sessionsByPkg[pkg].orEmpty()
        val pkgReels = reelsByPkg[pkg].orEmpty()
        val pkgScrolls = scrollsByPkg[pkg].orEmpty()

        val sessionDuration = pkgSessions.sumOf { it.durationMs.coerceAtLeast(0L) } +
            (activeTotals[pkg] ?: 0L).coerceAtLeast(0L)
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
            scrollCount = pkgScrolls.size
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
