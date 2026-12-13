package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.CREATE_SPARK_LEDGER_DATE_INDEX_SQL
import com.dynobyte.mindscroll.data.CREATE_SPARK_LEDGER_KIND_INDEX_SQL
import com.dynobyte.mindscroll.data.CREATE_SPARK_LEDGER_TABLE_SQL
import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.MIGRATION_8_9
import com.dynobyte.mindscroll.data.SparkLedgerEntity
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SparkStreakAndRewardTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun dayPoint(
        daysAgo: Long,
        durationMin: Long,
        lateNightMin: Long = 0L,
        anchorToday: LocalDate = LocalDate.of(2026, 12, 13)
    ): DailyTrendPoint {
        val startMs = anchorToday.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
        return DailyTrendPoint(
            dayStartMs = startMs,
            durationMs = durationMin * 60_000L,
            reelCount = durationMin.toInt(),
            sessionCount = if (durationMin > 0L) 1 else 0,
            scrollCount = durationMin.toInt() * 2,
            lateNightDurationMs = lateNightMin * 60_000L
        )
    }

    @Test
    fun migration_8_9_defines_spark_ledger_schema_and_indices() {
        assertEquals(8, MIGRATION_8_9.startVersion)
        assertEquals(9, MIGRATION_8_9.endVersion)
        assertTrue(CREATE_SPARK_LEDGER_TABLE_SQL.contains("`spark_ledger`"))
        assertTrue(CREATE_SPARK_LEDGER_TABLE_SQL.contains("`date` TEXT NOT NULL"))
        assertTrue(CREATE_SPARK_LEDGER_TABLE_SQL.contains("`kind` TEXT NOT NULL"))
        assertTrue(CREATE_SPARK_LEDGER_TABLE_SQL.contains("`value` INTEGER NOT NULL"))
        assertTrue(CREATE_SPARK_LEDGER_TABLE_SQL.contains("`createdAt` INTEGER NOT NULL"))
        assertTrue(CREATE_SPARK_LEDGER_DATE_INDEX_SQL.contains("index_spark_ledger_date"))
        assertTrue(CREATE_SPARK_LEDGER_KIND_INDEX_SQL.contains("index_spark_ledger_kind"))
    }

    @Test
    fun streak_counts_consecutive_days_met_and_identifies_milestone() {
        val anchor = LocalDate.of(2026, 12, 13)
        val todayMs = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val days = listOf(
            dayPoint(4, 110, anchorToday = anchor), // over 90 -> stops streak before day 3
            dayPoint(3, 65, anchorToday = anchor),  // met
            dayPoint(2, 45, anchorToday = anchor),  // met
            dayPoint(1, 70, anchorToday = anchor),  // met
            dayPoint(0, 30, anchorToday = anchor)   // met today -> 4-day streak
        )
        val summary = SparkStreakCalculator.evaluateStreak(
            days30 = days,
            targetMinutes = 90,
            todayStartMs = todayMs,
            zoneId = zone
        )
        assertEquals(4, summary.currentStreak)
        assertEquals(4, summary.metDaysInWindow)
        assertEquals(5, summary.activeDaysInWindow)
        assertFalse(summary.brokenFromPriorStreak)
        assertTrue(summary.todayMet)
        assertEquals(3, summary.milestoneReachedNow)
        assertEquals(7, summary.nextMilestone)
    }

    @Test
    fun broken_streak_sets_flag_and_uses_kind_message() {
        val anchor = LocalDate.of(2026, 12, 13)
        val todayMs = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val days = listOf(
            dayPoint(2, 50, anchorToday = anchor),
            dayPoint(1, 55, anchorToday = anchor),
            dayPoint(0, 125, anchorToday = anchor) // crossed target today
        )
        val summary = SparkStreakCalculator.evaluateStreak(
            days30 = days,
            targetMinutes = 90,
            todayStartMs = todayMs,
            zoneId = zone
        )
        assertEquals(0, summary.currentStreak)
        assertTrue(summary.brokenFromPriorStreak)
        assertEquals("New day, new Spark", MindyStrings.brokenStreakMessage("English"))
    }

    @Test
    fun evening_kept_and_goal_eligibility_gate_properly() {
        val anchor = LocalDate.of(2026, 12, 13)
        val todayMs = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val windowEndPast = todayMs + 6L * 3_600_000L
        val afterWindowMs = windowEndPast + 3_600_000L
        val quietNight = LateNightSummary(
            bedtimeHour = 23,
            windowStartMs = todayMs - 3_600_000L,
            windowEndMs = windowEndPast,
            sessionCount = 0,
            durationMs = 0L,
            reelCount = 0,
            topPackageName = null,
            topAppDurationMs = 0L
        )
        assertFalse(SparkStreakCalculator.isEveningKeptEligible(quietNight, hasPriorDayActivity = false, nowMs = afterWindowMs))
        assertTrue(SparkStreakCalculator.isEveningKeptEligible(quietNight, hasPriorDayActivity = true, nowMs = afterWindowMs))
        assertFalse(SparkStreakCalculator.isEveningKeptEligible(quietNight.copy(durationMs = 120_000L), hasPriorDayActivity = true, nowMs = afterWindowMs))

        val days = listOf(
            dayPoint(1, 45, anchorToday = anchor),
            dayPoint(0, 15, anchorToday = anchor)
        )
        assertEquals(
            "2026-12-12",
            SparkStreakCalculator.eligibleCompletedGoalDateIso(days, targetMinutes = 90, todayStartMs = todayMs, zoneId = zone)
        )
        assertNull(
            SparkStreakCalculator.eligibleCompletedGoalDateIso(
                listOf(dayPoint(1, 130, anchorToday = anchor), dayPoint(0, 15, anchorToday = anchor)),
                targetMinutes = 90,
                todayStartMs = todayMs,
                zoneId = zone
            )
        )
    }

    @Test
    fun reward_headlines_cover_tones_and_languages() {
        val en = MindyStrings.rewardHeadline(kind = 0, lang = "English", tone = "Supportive", minutes = 5)
        val hg = MindyStrings.rewardHeadline(kind = 1, lang = "English + Hinglish", tone = "Sarcastic")
        val hi = MindyStrings.rewardHeadline(kind = 2, lang = "Hindi", tone = "Minimal")
        assertTrue(en.contains("+5"))
        assertTrue(hg.isNotBlank())
        assertTrue(hi.isNotBlank())

        val streakSummary = SparkStreakCalculator.evaluateStreak(
            days30 = listOf(dayPoint(0, 40, lateNightMin = 15)),
            targetMinutes = 90,
            sparkEntries = listOf(SparkLedgerEntity(date = "2026-12-12", kind = SparkStreakCalculator.SPARK_KIND_EVENING, value = 1)),
            todayStartMs = LocalDate.of(2026, 12, 13).atStartOfDay(zone).toInstant().toEpochMilli(),
            zoneId = zone
        )
        assertEquals(1, streakSummary.clearEveningsCount)
    }

    @Test
    fun sunday_recap_and_nightcap_unlock_and_tone_samples() {
        val anchor = LocalDate.of(2026, 12, 13) // Sunday
        val sundayNight = anchor.atTime(21, 0).atZone(zone).toInstant().toEpochMilli()
        val thursdayNoon = anchor.plusDays(4).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        assertTrue(SparkStreakCalculator.isSundayRecapWindowOpen(sundayNight, zone).first)
        assertFalse(SparkStreakCalculator.isSundayRecapWindowOpen(thursdayNoon, zone).first)

        val days14 = (13L downTo 7L).map { dayPoint(it, 80, anchorToday = anchor) } +
            (6L downTo 0L).map { dayPoint(it, 50, lateNightMin = 0L, anchorToday = anchor) }
        val recap = SparkStreakCalculator.buildWeeklyRecap(
            days30 = days14,
            reclaimedMinutesTotal = 25,
            breakSparkCount = 3,
            weekKey = "2026-W50",
            zoneId = zone
        )!!
        assertEquals(350, recap.thisWeekMinutes)
        assertEquals(560, recap.lastWeekMinutes)
        assertEquals(25, recap.minutesReclaimed)

        val streakWithNightcap = SparkStreakCalculator.evaluateStreak(
            days30 = days14,
            targetMinutes = 90,
            todayStartMs = anchor.atStartOfDay(zone).toInstant().toEpochMilli(),
            zoneId = zone
        )
        assertTrue(streakWithNightcap.clearEveningsCount >= 7)

        for (lang in listOf("English", "English + Hinglish", "Hindi")) {
            for (tone in listOf("Supportive", "Sarcastic", "Minimal")) {
                assertTrue(MindyStrings.tonePreviewSample(lang, tone).isNotBlank())
            }
        }
    }
}
