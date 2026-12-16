package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.DailySummary
import com.dynobyte.mindscroll.data.DailySummaryRollup
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.SessionValidator
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.util.PackageLabels
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure computation engine for MindScroll's 7-day Personal Baseline ("Your starting point").
 *
 * Maintains two independent measurements without double-counting:
 * - Total App Usage across tracked apps
 * - Short-form Consumption (Reels / Shorts dwell time and count, a subset of app usage)
 */
object HabitBaselineEngine {

    const val REQUIRED_CALENDAR_DAYS = 7
    const val REQUIRED_VALID_DAYS = 5
    const val PROVISIONAL_MIN_VALID_DAYS = 3
    private const val SIGNIFICANT_SETBACK_PCT = -25
    private const val CONSISTENT_IMPROVEMENT_MIN_PCT = 10
    private const val MAX_HISTORY_ENTRIES = 20

    val ALLOWED_REDUCTION_PERCENTAGES = setOf(10, 20, 30, 40)

    data class EvaluationResult(
        val uiState: HabitBaselineUiState,
        val updatedPersisted: HabitBaselinePersistedState?
    )

    fun evaluate(
        persisted: HabitBaselinePersistedState,
        todayStartMs: Long,
        nowMs: Long,
        summaries: List<DailySummary>,
        rawSessions: List<AppSession>,
        rawReels: List<ReelView>,
        todaySnapshot: TodayDashboardSnapshot,
        watchedPackages: Set<String>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): EvaluationResult {
        val resetAtMs = persisted.activeResetAtMs.coerceAtLeast(0L)
        val resetDayStartMs = if (resetAtMs > 0L) {
            DailySummaryRollup.dayStartFor(resetAtMs, zoneId)
        } else {
            0L
        }

        val liveDaysByStart = buildDailyRecordsMap(
            todayStartMs = todayStartMs,
            resetAtMs = resetAtMs,
            summaries = summaries,
            rawSessions = rawSessions,
            rawReels = rawReels,
            todaySnapshot = todaySnapshot,
            zoneId = zoneId
        )

        val established = persisted.established
        if (established == null) {
            return evaluateCollecting(
                persisted = persisted,
                todayStartMs = todayStartMs,
                nowMs = nowMs,
                resetDayStartMs = resetDayStartMs,
                liveDaysByStart = liveDaysByStart,
                watchedPackages = watchedPackages,
                zoneId = zoneId
            )
        }

        return evaluateEstablished(
            persisted = persisted,
            established = established,
            todayStartMs = todayStartMs,
            liveDaysByStart = liveDaysByStart,
            watchedPackages = watchedPackages,
            zoneId = zoneId
        )
    }

    private fun evaluateCollecting(
        persisted: HabitBaselinePersistedState,
        todayStartMs: Long,
        nowMs: Long,
        resetDayStartMs: Long,
        liveDaysByStart: Map<Long, HabitDayRecord>,
        watchedPackages: Set<String>,
        zoneId: ZoneId
    ): EvaluationResult {
        val validLiveDays = liveDaysByStart.values
            .filter { isDayValid(it) && it.dayStartMs >= resetDayStartMs }

        val startDayMs = when {
            persisted.collectionStartDayMs > 0L -> persisted.collectionStartDayMs
            persisted.activeResetAtMs > 0L -> resetDayStartMs
            validLiveDays.isNotEmpty() -> validLiveDays.minOf { it.dayStartMs }
            else -> todayStartMs
        }

        val mergedMap = linkedMapOf<Long, HabitDayRecord>()
        persisted.activeCollectedDays
            .filter { it.dayStartMs >= startDayMs && isDayValid(it) }
            .forEach { mergedMap[it.dayStartMs] = it }
        validLiveDays
            .filter { it.dayStartMs >= startDayMs }
            .forEach { mergedMap[it.dayStartMs] = it }

        val validDays = mergedMap.values.sortedBy { it.dayStartMs }
        val startDate = Instant.ofEpochMilli(startDayMs).atZone(zoneId).toLocalDate()
        val todayDate = Instant.ofEpochMilli(todayStartMs).atZone(zoneId).toLocalDate()
        val calendarDaysElapsed = (ChronoUnit.DAYS.between(startDate, todayDate).toInt() + 1)
            .coerceAtLeast(1)

        val validDaysCount = validDays.size
        val hasWeekendValidDay = validDays.any { it.isWeekend }
        val provisionalReady = validDaysCount >= PROVISIONAL_MIN_VALID_DAYS
        val requirementsMet = calendarDaysElapsed >= REQUIRED_CALENDAR_DAYS &&
            validDaysCount >= REQUIRED_VALID_DAYS &&
            hasWeekendValidDay

        val avgAppMs = if (validDaysCount > 0) {
            validDays.sumOf { it.appUsageMs } / validDaysCount
        } else {
            0L
        }
        val avgShortMs = if (validDaysCount > 0) {
            validDays.sumOf { it.shortFormDwellMs } / validDaysCount
        } else {
            0L
        }
        val avgShortCount = if (validDaysCount > 0) {
            validDays.sumOf { it.shortFormCount }.toFloat() / validDaysCount.toFloat()
        } else {
            0f
        }

        val perAppAvg = buildPerAppDailyMap(validDays)

        if (requirementsMet) {
            val established = EstablishedHabitBaseline(
                id = "bl_$nowMs",
                collectionStartDayMs = startDayMs,
                establishedAtMs = nowMs,
                calendarDaysCount = calendarDaysElapsed,
                validDaysCount = validDaysCount,
                appUsageDailyMs = avgAppMs,
                shortFormDailyMs = avgShortMs,
                shortFormDailyCount = avgShortCount,
                perAppDailyMs = perAppAvg,
                collectionDays = validDays
            )
            val updatedPersisted = persisted.copy(
                collectionStartDayMs = startDayMs,
                established = established,
                activeCollectedDays = validDays
            )
            return evaluateEstablished(
                persisted = updatedPersisted,
                established = established,
                todayStartMs = todayStartMs,
                liveDaysByStart = liveDaysByStart,
                watchedPackages = watchedPackages,
                zoneId = zoneId,
                persistedToReturn = updatedPersisted
            )
        }

        val isExtended = calendarDaysElapsed > REQUIRED_CALENDAR_DAYS ||
            (calendarDaysElapsed == REQUIRED_CALENDAR_DAYS && !requirementsMet)
        val status = when {
            isExtended -> HabitBaselineStatus.COLLECTING_EXTENDED
            provisionalReady -> HabitBaselineStatus.COLLECTING_PROVISIONAL
            else -> HabitBaselineStatus.COLLECTING_EARLY
        }

        val recent7Days = buildSevenDaySeries(
            todayStartMs = todayStartMs,
            daysByStart = liveDaysByStart,
            zoneId = zoneId
        )

        val appBreakdowns = buildCollectingAppBreakdowns(
            validDays = validDays,
            perAppAvg = perAppAvg,
            watchedPackages = watchedPackages
        )

        val uiState = HabitBaselineUiState(
            status = status,
            collectionStartDayMs = startDayMs,
            calendarDaysElapsed = calendarDaysElapsed,
            requiredCalendarDays = REQUIRED_CALENDAR_DAYS,
            validDaysCount = validDaysCount,
            requiredValidDays = REQUIRED_VALID_DAYS,
            hasWeekendValidDay = hasWeekendValidDay,
            isExtended = isExtended,
            provisionalReady = provisionalReady,
            establishedAtMs = null,
            appUsage = MeasurementBaselineSummary(
                originalDailyMs = 0L,
                provisionalDailyMs = if (provisionalReady) avgAppMs else null,
                recentRollingAvgMs = null,
                selectedReductionPct = null,
                dailyTargetMs = null,
                improvementPct = null,
                feedback = BaselineTrendFeedback.NO_RECENT_DATA
            ),
            shortForm = MeasurementBaselineSummary(
                originalDailyMs = 0L,
                provisionalDailyMs = if (provisionalReady) avgShortMs else null,
                recentRollingAvgMs = null,
                selectedReductionPct = null,
                dailyTargetMs = null,
                improvementPct = null,
                feedback = BaselineTrendFeedback.NO_RECENT_DATA,
                originalDailyCount = 0f,
                provisionalDailyCount = if (provisionalReady) avgShortCount else null
            ),
            appBreakdowns = appBreakdowns,
            recent7Days = recent7Days,
            collectionDays = validDays,
            history = persisted.history,
            mascotState = BaselineMascotState.NORMAL
        )

        val needsSave = persisted.collectionStartDayMs != startDayMs ||
            persisted.activeCollectedDays != validDays
        val nextPersisted = if (needsSave) {
            persisted.copy(
                collectionStartDayMs = startDayMs,
                activeCollectedDays = validDays
            )
        } else {
            null
        }
        return EvaluationResult(uiState = uiState, updatedPersisted = nextPersisted)
    }

    private fun evaluateEstablished(
        persisted: HabitBaselinePersistedState,
        established: EstablishedHabitBaseline,
        todayStartMs: Long,
        liveDaysByStart: Map<Long, HabitDayRecord>,
        watchedPackages: Set<String>,
        zoneId: ZoneId,
        persistedToReturn: HabitBaselinePersistedState? = null
    ): EvaluationResult {
        val recent7Days = buildSevenDaySeries(
            todayStartMs = todayStartMs,
            daysByStart = liveDaysByStart,
            zoneId = zoneId
        )
        val validRecentDays = recent7Days.filter {
            isDayValid(it) && it.dayStartMs >= established.collectionStartDayMs
        }

        val recentAppAvgMs: Long?
        val recentShortAvgMs: Long?
        val recentShortAvgCount: Float?
        if (validRecentDays.isNotEmpty()) {
            recentAppAvgMs = validRecentDays.sumOf { it.appUsageMs } / validRecentDays.size
            recentShortAvgMs = validRecentDays.sumOf { it.shortFormDwellMs } / validRecentDays.size
            recentShortAvgCount = validRecentDays.sumOf { it.shortFormCount }.toFloat() /
                validRecentDays.size.toFloat()
        } else {
            recentAppAvgMs = null
            recentShortAvgMs = null
            recentShortAvgCount = null
        }

        val appPct = persisted.appReductionPct?.takeIf { it in ALLOWED_REDUCTION_PERCENTAGES }
        val shortPct = persisted.shortFormReductionPct?.takeIf { it in ALLOWED_REDUCTION_PERCENTAGES }

        val appTargetMs = appPct?.let { targetMsFor(established.appUsageDailyMs, it) }
        val shortTargetMs = shortPct?.let { targetMsFor(established.shortFormDailyMs, it) }

        val (appImpPct, appFeedback) = computeImprovement(
            originalMs = established.appUsageDailyMs,
            recentMs = recentAppAvgMs
        )
        val (shortImpPct, shortFeedback) = computeImprovement(
            originalMs = established.shortFormDailyMs,
            recentMs = recentShortAvgMs
        )

        val recentPerAppAvg = buildPerAppDailyMap(validRecentDays)
        val appBreakdowns = buildEstablishedAppBreakdowns(
            established = established,
            recentPerAppAvg = recentPerAppAvg,
            validRecentDays = validRecentDays,
            watchedPackages = watchedPackages
        )

        val mascot = pickMascotState(
            appFeedback = appFeedback,
            appImprovementPct = appImpPct,
            shortFeedback = shortFeedback,
            shortImprovementPct = shortImpPct,
            validRecentDays = validRecentDays,
            originalAppMs = established.appUsageDailyMs
        )

        val uiState = HabitBaselineUiState(
            status = HabitBaselineStatus.ESTABLISHED,
            collectionStartDayMs = established.collectionStartDayMs,
            calendarDaysElapsed = established.calendarDaysCount,
            requiredCalendarDays = REQUIRED_CALENDAR_DAYS,
            validDaysCount = established.validDaysCount,
            requiredValidDays = REQUIRED_VALID_DAYS,
            hasWeekendValidDay = true,
            isExtended = established.calendarDaysCount > REQUIRED_CALENDAR_DAYS,
            provisionalReady = true,
            establishedAtMs = established.establishedAtMs,
            appUsage = MeasurementBaselineSummary(
                originalDailyMs = established.appUsageDailyMs,
                provisionalDailyMs = established.appUsageDailyMs,
                recentRollingAvgMs = recentAppAvgMs,
                selectedReductionPct = appPct,
                dailyTargetMs = appTargetMs,
                improvementPct = appImpPct,
                feedback = appFeedback
            ),
            shortForm = MeasurementBaselineSummary(
                originalDailyMs = established.shortFormDailyMs,
                provisionalDailyMs = established.shortFormDailyMs,
                recentRollingAvgMs = recentShortAvgMs,
                selectedReductionPct = shortPct,
                dailyTargetMs = shortTargetMs,
                improvementPct = shortImpPct,
                feedback = shortFeedback,
                originalDailyCount = established.shortFormDailyCount,
                provisionalDailyCount = established.shortFormDailyCount,
                recentRollingAvgCount = recentShortAvgCount
            ),
            appBreakdowns = appBreakdowns,
            recent7Days = recent7Days,
            collectionDays = established.collectionDays,
            history = persisted.history,
            mascotState = mascot
        )

        return EvaluationResult(uiState = uiState, updatedPersisted = persistedToReturn)
    }

    fun targetMsFor(originalDailyMs: Long, reductionPct: Int): Long {
        val safeOriginal = originalDailyMs.coerceAtLeast(0L)
        val safePct = reductionPct.coerceIn(0, 100)
        return (safeOriginal.toDouble() * (1.0 - safePct / 100.0)).roundToLong().coerceAtLeast(0L)
    }

    fun targetMinutesFor(originalDailyMs: Long, reductionPct: Int): Int {
        val targetMs = targetMsFor(originalDailyMs, reductionPct)
        return (targetMs.toDouble() / 60_000.0).roundToInt().coerceIn(15, 480)
    }

    fun withReductionPct(
        persisted: HabitBaselinePersistedState,
        isShortForm: Boolean,
        pct: Int
    ): HabitBaselinePersistedState {
        if (pct !in ALLOWED_REDUCTION_PERCENTAGES) return persisted
        return if (isShortForm) {
            persisted.copy(shortFormReductionPct = pct)
        } else {
            persisted.copy(appReductionPct = pct)
        }
    }

    fun startFresh(
        persisted: HabitBaselinePersistedState,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): HabitBaselinePersistedState {
        val current = persisted.established
        val updatedHistory = if (current != null) {
            val archived = HabitBaselineHistoryEntry(
                id = current.id,
                collectionStartDayMs = current.collectionStartDayMs,
                establishedAtMs = current.establishedAtMs,
                archivedAtMs = nowMs,
                validDaysCount = current.validDaysCount,
                appUsageDailyMs = current.appUsageDailyMs,
                shortFormDailyMs = current.shortFormDailyMs,
                shortFormDailyCount = current.shortFormDailyCount,
                appReductionPct = persisted.appReductionPct,
                shortFormReductionPct = persisted.shortFormReductionPct
            )
            (listOf(archived) + persisted.history)
                .distinctBy { it.id }
                .take(MAX_HISTORY_ENTRIES)
        } else {
            persisted.history
        }

        val todayStart = DailySummaryRollup.dayStartFor(nowMs, zoneId)
        return HabitBaselinePersistedState(
            collectionStartDayMs = todayStart,
            activeResetAtMs = nowMs,
            established = null,
            appReductionPct = null,
            shortFormReductionPct = null,
            activeCollectedDays = emptyList(),
            history = updatedHistory
        )
    }

    internal fun computeImprovement(
        originalMs: Long,
        recentMs: Long?
    ): Pair<Int?, BaselineTrendFeedback> {
        if (recentMs == null) return null to BaselineTrendFeedback.NO_RECENT_DATA
        if (originalMs <= 0L) {
            return if (recentMs == 0L) {
                0 to BaselineTrendFeedback.NO_CHANGE
            } else {
                null to BaselineTrendFeedback.INCREASED
            }
        }
        val rawPct = ((originalMs - recentMs).toDouble() / originalMs.toDouble()) * 100.0
        val rounded = rawPct.roundToInt()
        val feedback = when {
            rounded > 0 -> BaselineTrendFeedback.IMPROVING
            rounded < 0 -> BaselineTrendFeedback.INCREASED
            else -> BaselineTrendFeedback.NO_CHANGE
        }
        return rounded to feedback
    }

    internal fun isDayValid(record: HabitDayRecord): Boolean =
        record.appUsageMs > 0L || record.shortFormDwellMs > 0L || record.shortFormCount > 0

    private fun pickMascotState(
        appFeedback: BaselineTrendFeedback,
        appImprovementPct: Int?,
        shortFeedback: BaselineTrendFeedback,
        shortImprovementPct: Int?,
        validRecentDays: List<HabitDayRecord>,
        originalAppMs: Long
    ): BaselineMascotState {
        val impPct = appImprovementPct ?: shortImprovementPct ?: 0
        val primaryFeedback = if (appFeedback != BaselineTrendFeedback.NO_RECENT_DATA) {
            appFeedback
        } else {
            shortFeedback
        }
        return when (primaryFeedback) {
            BaselineTrendFeedback.INCREASED -> {
                if (impPct <= SIGNIFICANT_SETBACK_PCT) {
                    BaselineMascotState.DEPRESSED
                } else {
                    BaselineMascotState.SAD
                }
            }
            BaselineTrendFeedback.IMPROVING -> {
                val improvingDayCount = if (originalAppMs > 0L) {
                    validRecentDays.count { it.appUsageMs < originalAppMs }
                } else {
                    0
                }
                if (impPct >= CONSISTENT_IMPROVEMENT_MIN_PCT || improvingDayCount >= 3) {
                    BaselineMascotState.OVEREXCITED
                } else {
                    BaselineMascotState.EXCITED
                }
            }
            BaselineTrendFeedback.NO_CHANGE,
            BaselineTrendFeedback.NO_RECENT_DATA -> BaselineMascotState.EXCITED
        }
    }

    private fun buildDailyRecordsMap(
        todayStartMs: Long,
        resetAtMs: Long,
        summaries: List<DailySummary>,
        rawSessions: List<AppSession>,
        rawReels: List<ReelView>,
        todaySnapshot: TodayDashboardSnapshot,
        zoneId: ZoneId
    ): Map<Long, HabitDayRecord> {
        val resetDayStart = if (resetAtMs > 0L) {
            DailySummaryRollup.dayStartFor(resetAtMs, zoneId)
        } else {
            0L
        }

        val summariesByDay = summaries
            .filter { it.dayStartMs >= resetDayStart && it.dayStartMs < todayStartMs }
            .groupBy { it.dayStartMs }

        val pastSessionsByDay = rawSessions
            .filter { it.startTime >= resetAtMs && it.startTime < todayStartMs }
            .groupBy { DailySummaryRollup.dayStartFor(it.startTime, zoneId) }

        val pastReelsByDay = rawReels
            .filter { it.startEpoch >= resetAtMs && it.startEpoch < todayStartMs }
            .groupBy { DailySummaryRollup.dayStartFor(it.startEpoch, zoneId) }

        val allPastDays = linkedSetOf<Long>().apply {
            addAll(summariesByDay.keys)
            addAll(pastSessionsByDay.keys)
            addAll(pastReelsByDay.keys)
        }

        val result = linkedMapOf<Long, HabitDayRecord>()
        allPastDays.forEach { dayStart ->
            val daySummaries = summariesByDay[dayStart].orEmpty()
            val daySessions = pastSessionsByDay[dayStart].orEmpty()
            val dayReels = pastReelsByDay[dayStart].orEmpty()

            val perApp = linkedMapOf<String, Long>()
            var shortDwellMs = 0L
            var shortCount = 0

            daySummaries.forEach { summary ->
                val dur = summary.sessionDurationMs.coerceAtLeast(0L)
                if (dur > 0L) {
                    perApp[summary.packageName] = (perApp[summary.packageName] ?: 0L) + dur
                }
                shortDwellMs += summary.reelDwellMs.coerceAtLeast(0L)
                shortCount += summary.reelCount.coerceAtLeast(0)
            }
            daySessions.forEach { session ->
                val dur = SessionValidator.validSessionDurationMs(session) ?: return@forEach
                perApp[session.packageName] = (perApp[session.packageName] ?: 0L) + dur
            }
            dayReels.forEach { reel ->
                val dwell = SessionValidator.validReelDwellMs(reel) ?: return@forEach
                shortDwellMs += dwell
                shortCount += 1
            }

            result[dayStart] = HabitDayRecord(
                dayStartMs = dayStart,
                appUsageMs = perApp.values.sum(),
                shortFormDwellMs = shortDwellMs,
                shortFormCount = shortCount,
                perAppUsageMs = perApp,
                isWeekend = isWeekendDay(dayStart, zoneId)
            )
        }

        // For today, avoid pulling pre-reset UsageStats totals if the user started fresh mid-day.
        if (resetAtMs > todayStartMs) {
            val postResetSessions = rawSessions.filter { it.startTime >= resetAtMs }
            val postResetReels = rawReels.filter { it.startEpoch >= resetAtMs }
            val perApp = linkedMapOf<String, Long>()
            postResetSessions.forEach { session ->
                val dur = SessionValidator.validSessionDurationMs(session) ?: return@forEach
                perApp[session.packageName] = (perApp[session.packageName] ?: 0L) + dur
            }
            var shortDwell = 0L
            var shortCount = 0
            postResetReels.forEach { reel ->
                val dwell = SessionValidator.validReelDwellMs(reel) ?: return@forEach
                shortDwell += dwell
                shortCount += 1
            }
            val totalApp = perApp.values.sum()
            if (totalApp > 0L || shortDwell > 0L || shortCount > 0) {
                result[todayStartMs] = HabitDayRecord(
                    dayStartMs = todayStartMs,
                    appUsageMs = totalApp,
                    shortFormDwellMs = shortDwell,
                    shortFormCount = shortCount,
                    perAppUsageMs = perApp,
                    isWeekend = isWeekendDay(todayStartMs, zoneId)
                )
            }
        } else {
            val perApp = todaySnapshot.appBreakdowns
                .filter { it.effectiveDurationMs > 0L }
                .associate { it.packageName to it.effectiveDurationMs }
            val totalApp = todaySnapshot.effectiveTotalDurationMs.coerceAtLeast(0L)
            val shortDwell = todaySnapshot.reelDwellMs.coerceAtLeast(0L)
            val shortCount = todaySnapshot.reelCount.coerceAtLeast(0)
            if (totalApp > 0L || shortDwell > 0L || shortCount > 0) {
                result[todayStartMs] = HabitDayRecord(
                    dayStartMs = todayStartMs,
                    appUsageMs = totalApp,
                    shortFormDwellMs = shortDwell,
                    shortFormCount = shortCount,
                    perAppUsageMs = perApp,
                    isWeekend = isWeekendDay(todayStartMs, zoneId)
                )
            }
        }

        return result
    }

    private fun buildSevenDaySeries(
        todayStartMs: Long,
        daysByStart: Map<Long, HabitDayRecord>,
        zoneId: ZoneId
    ): List<HabitDayRecord> {
        val todayDate = Instant.ofEpochMilli(todayStartMs).atZone(zoneId).toLocalDate()
        return (6 downTo 0).map { offset ->
            val date = todayDate.minusDays(offset.toLong())
            val dayStart = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            daysByStart[dayStart] ?: HabitDayRecord(
                dayStartMs = dayStart,
                appUsageMs = 0L,
                shortFormDwellMs = 0L,
                shortFormCount = 0,
                perAppUsageMs = emptyMap(),
                isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            )
        }
    }

    private fun buildPerAppDailyMap(days: List<HabitDayRecord>): Map<String, Long> {
        if (days.isEmpty()) return emptyMap()
        val totals = linkedMapOf<String, Long>()
        days.forEach { day ->
            day.perAppUsageMs.forEach { (pkg, dur) ->
                if (dur > 0L) {
                    totals[pkg] = (totals[pkg] ?: 0L) + dur
                }
            }
        }
        val denom = days.size.toLong()
        return totals.mapValues { (_, sum) -> sum / denom }
    }

    private fun buildCollectingAppBreakdowns(
        validDays: List<HabitDayRecord>,
        perAppAvg: Map<String, Long>,
        watchedPackages: Set<String>
    ): List<HabitAppBreakdown> {
        val packages = linkedSetOf<String>().apply {
            addAll(perAppAvg.keys)
            addAll(watchedPackages)
        }
        return packages.map { pkg ->
            val daysObserved = validDays.count { (it.perAppUsageMs[pkg] ?: 0L) > 0L }
            HabitAppBreakdown(
                packageName = pkg,
                displayName = PackageLabels.label(pkg),
                baselineDailyMs = perAppAvg[pkg] ?: 0L,
                recentDailyMs = perAppAvg[pkg],
                validDaysObserved = daysObserved
            )
        }.sortedWith(
            compareByDescending<HabitAppBreakdown> { it.baselineDailyMs }
                .thenBy { it.displayName }
        )
    }

    private fun buildEstablishedAppBreakdowns(
        established: EstablishedHabitBaseline,
        recentPerAppAvg: Map<String, Long>,
        validRecentDays: List<HabitDayRecord>,
        watchedPackages: Set<String>
    ): List<HabitAppBreakdown> {
        val packages = linkedSetOf<String>().apply {
            addAll(established.perAppDailyMs.keys)
            addAll(recentPerAppAvg.keys)
            addAll(watchedPackages)
        }
        return packages.map { pkg ->
            val baselineDaily = established.perAppDailyMs[pkg] ?: 0L
            val recentDaily = if (validRecentDays.isNotEmpty()) {
                recentPerAppAvg[pkg] ?: 0L
            } else {
                null
            }
            val daysObserved = validRecentDays.count { (it.perAppUsageMs[pkg] ?: 0L) > 0L }
            HabitAppBreakdown(
                packageName = pkg,
                displayName = PackageLabels.label(pkg),
                baselineDailyMs = baselineDaily,
                recentDailyMs = recentDaily,
                validDaysObserved = daysObserved
            )
        }.sortedWith(
            compareByDescending<HabitAppBreakdown> { maxOf(it.baselineDailyMs, it.recentDailyMs ?: 0L) }
                .thenBy { it.displayName }
        )
    }

    private fun isWeekendDay(dayStartMs: Long, zoneId: ZoneId): Boolean {
        val dow = Instant.ofEpochMilli(dayStartMs).atZone(zoneId).dayOfWeek
        return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
    }
}
