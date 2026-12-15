package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.SparkLedgerEntity
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import java.util.Locale

data class DaySparkStatus(
    val dayStartMs: Long,
    val dateIso: String,
    val label: String,
    val hasUsage: Boolean,
    val met: Boolean,
    val isToday: Boolean,
    val sparkCount: Int
)

data class SparkStreakSummary(
    val currentStreak: Int = 0,
    val metDaysInWindow: Int = 0,
    val activeDaysInWindow: Int = 0,
    val brokenFromPriorStreak: Boolean = false,
    val todayMet: Boolean = false,
    val nextMilestone: Int? = 3,
    val milestoneReachedNow: Int? = null,
    val weekDays: List<DaySparkStatus> = emptyList(),
    val clearEveningsCount: Int = 0
)

data class WeeklyRecapData(
    val weekKey: String,
    val thisWeekMinutes: Int,
    val lastWeekMinutes: Int,
    val deltaPercent: Int?,
    val bestDayLabel: String,
    val bestDayMinutes: Int,
    val minutesReclaimed: Int
)

object SparkStreakCalculator {

    val STREAK_MILESTONES = listOf(3, 7, 14, 30)

    fun dateIsoFor(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toString()

    fun todayIso(nowMs: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): String =
        dateIsoFor(nowMs, zoneId)

    /**
     * Reuses GoalsScreen's exact "days met" predicate: active days whose usage stayed at or below target.
     */
    fun daysMetStats(days: List<DailyTrendPoint>, targetMinutes: Int): Pair<Int, Int> {
        val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
        val activeDays = days.filter { it.durationMs > 0L }
        val metDays = activeDays.count { it.durationMs <= targetMs }
        return metDays to activeDays.size
    }

    fun evaluateStreak(
        days30: List<DailyTrendPoint>,
        targetMinutes: Int,
        sparkEntries: List<SparkLedgerEntity> = emptyList(),
        todayStartMs: Long = TimeFormat.todayStart(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SparkStreakSummary {
        if (days30.isEmpty()) return SparkStreakSummary()

        val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
        val sorted = days30.sortedBy { it.dayStartMs }
        val sparksByDate = sparkEntries.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.value } }

        val statuses = sorted.map { point ->
            val date = Instant.ofEpochMilli(point.dayStartMs).atZone(zoneId).toLocalDate()
            val iso = date.toString()
            val hasUsage = point.durationMs > 0L
            DaySparkStatus(
                dayStartMs = point.dayStartMs,
                dateIso = iso,
                label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1),
                hasUsage = hasUsage,
                met = hasUsage && point.durationMs <= targetMs,
                isToday = point.dayStartMs == todayStartMs,
                sparkCount = sparksByDate[iso] ?: 0
            )
        }

        val todayStatus = statuses.lastOrNull { it.isToday } ?: statuses.last()
        val beforeToday = statuses.filter { it.dayStartMs < todayStatus.dayStartMs }

        var streakBeforeToday = 0
        for (idx in beforeToday.indices.reversed()) {
            val day = beforeToday[idx]
            if (day.met) {
                streakBeforeToday++
            } else {
                break
            }
        }

        val currentStreak = when {
            todayStatus.met -> streakBeforeToday + 1
            !todayStatus.hasUsage -> streakBeforeToday
            else -> 0
        }

        // Broken when the user previously built at least a 1-day streak and crossed target today or yesterday.
        val lastActivePrior = beforeToday.lastOrNull { it.hasUsage }
        val brokenFromPriorStreak = when {
            todayStatus.hasUsage && !todayStatus.met -> streakBeforeToday > 0
            !todayStatus.hasUsage && lastActivePrior != null && !lastActivePrior.met -> {
                beforeToday.dropLastWhile { !it.hasUsage || !it.met }.any { it.met }
            }
            else -> false
        }

        val window7 = sorted.takeLast(7)
        val (met7, active7) = daysMetStats(window7, targetMinutes)

        val cleanDatesFromTrends = sorted
            .filter { it.durationMs > 0L && it.lateNightDurationMs == 0L }
            .map { dateIsoFor(it.dayStartMs, zoneId) }
        val cleanDatesFromLedger = sparkEntries
            .filter { it.kind == SPARK_KIND_EVENING }
            .map { it.date }
        val clearEveningsCount = (cleanDatesFromTrends + cleanDatesFromLedger).distinct().size

        val nextMilestone = STREAK_MILESTONES.firstOrNull { it > currentStreak }
        val milestoneReachedNow = STREAK_MILESTONES.lastOrNull { currentStreak >= it }

        return SparkStreakSummary(
            currentStreak = currentStreak,
            metDaysInWindow = met7,
            activeDaysInWindow = active7,
            brokenFromPriorStreak = brokenFromPriorStreak,
            todayMet = todayStatus.met,
            nextMilestone = nextMilestone,
            milestoneReachedNow = milestoneReachedNow,
            weekDays = statuses.takeLast(7),
            clearEveningsCount = clearEveningsCount
        )
    }

    fun isEveningKeptEligible(
        lateNight: LateNightSummary,
        hasPriorDayActivity: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!hasPriorDayActivity) return false
        if (lateNight.windowEndMs <= 0L || nowMs < lateNight.windowEndMs) return false
        return lateNight.durationMs == 0L
    }

    /**
     * Awards a Daily Goal spark on next open for a completed day whose usage stayed under target
     * (never prematurely at 8 AM when the user has barely opened the phone yet).
     */
    fun eligibleCompletedGoalDateIso(
        days30: List<DailyTrendPoint>,
        targetMinutes: Int,
        todayStartMs: Long = TimeFormat.todayStart(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
        val yesterday = days30
            .filter { it.dayStartMs < todayStartMs }
            .maxByOrNull { it.dayStartMs }
            ?: return null
        if (yesterday.durationMs <= 0L || yesterday.durationMs > targetMs) return null
        return dateIsoFor(yesterday.dayStartMs, zoneId)
    }

    fun isSundayRecapWindowOpen(
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Boolean, String> {
        val zdt = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val date = zdt.toLocalDate()
        val weekYear = date.get(IsoFields.WEEK_BASED_YEAR)
        val weekNum = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val weekKey = "$weekYear-W${weekNum.toString().padStart(2, '0')}"
        // Show on Monday/Tuesday on next open after Sunday evening (or Sunday >= 20:00).
        val afterSundayEvening = (date.dayOfWeek == DayOfWeek.SUNDAY && zdt.hour >= 20) ||
            date.dayOfWeek == DayOfWeek.MONDAY ||
            date.dayOfWeek == DayOfWeek.TUESDAY
        return afterSundayEvening to weekKey
    }

    fun buildWeeklyRecap(
        days30: List<DailyTrendPoint>,
        reclaimedMinutesTotal: Int,
        breakSparkCount: Int,
        weekKey: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WeeklyRecapData? {
        val sorted = days30.sortedBy { it.dayStartMs }
        if (sorted.none { it.durationMs > 0L }) return null
        val thisWeek = sorted.takeLast(7)
        val prevWeek = if (sorted.size > 7) sorted.dropLast(7).takeLast(7) else emptyList()

        val thisWeekMin = (thisWeek.sumOf { it.durationMs } / 60_000L).toInt()
        val prevWeekMin = (prevWeek.sumOf { it.durationMs } / 60_000L).toInt()
        val deltaPercent = if (prevWeekMin > 0) {
            (((thisWeekMin - prevWeekMin).toDouble() / prevWeekMin.toDouble()) * 100.0).toInt()
        } else {
            null
        }

        val activeThisWeek = thisWeek.filter { it.durationMs > 0L }
        val bestPoint = activeThisWeek.minByOrNull { it.durationMs }
        val bestLabel = bestPoint?.let {
            val d = Instant.ofEpochMilli(it.dayStartMs).atZone(zoneId).toLocalDate()
            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        } ?: "--"
        val bestMin = bestPoint?.let { (it.durationMs / 60_000L).toInt() } ?: 0
        val reclaimed = maxOf(reclaimedMinutesTotal, breakSparkCount * 5)

        return WeeklyRecapData(
            weekKey = weekKey,
            thisWeekMinutes = thisWeekMin,
            lastWeekMinutes = prevWeekMin,
            deltaPercent = deltaPercent,
            bestDayLabel = bestLabel,
            bestDayMinutes = bestMin,
            minutesReclaimed = reclaimed
        )
    }

    const val SPARK_KIND_BREAK = "break"
    const val SPARK_KIND_EVENING = "evening"
    const val SPARK_KIND_GOAL = "goal"
    const val SPARK_KIND_STREAK_PREFIX = "streak_"
    const val SPARK_KIND_BASELINE = "baseline"
    const val SPARK_KIND_SETUP = "setup"
}
