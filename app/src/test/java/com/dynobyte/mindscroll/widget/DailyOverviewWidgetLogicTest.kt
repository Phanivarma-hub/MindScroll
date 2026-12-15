package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.AppUsageSummary
import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.MultiDayTrendsSnapshot
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyOverviewWidgetLogicTest {

    private fun dayPoint(date: LocalDate, durationMs: Long): DailyTrendPoint = DailyTrendPoint(
        dayStartMs = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        durationMs = durationMs,
        reelCount = 10,
        sessionCount = 4,
        scrollCount = 50,
        lateNightDurationMs = 0L
    )

    @Test
    fun buildState_calmerThanYesterdayPopulatesAllFourBentoCards() {
        val zone = ZoneOffset.UTC
        val todayDate = LocalDate.of(2026, 12, 15)
        val todayStart = todayDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayMs = 135L * 60_000L // 2h 15m
        val yesterdayMs = 165L * 60_000L // ~18% higher than today

        val trends = MultiDayTrendsSnapshot(
            last7Days = listOf(
                dayPoint(todayDate.minusDays(6), 120L * 60_000L),
                dayPoint(todayDate.minusDays(5), 140L * 60_000L),
                dayPoint(todayDate.minusDays(4), 210L * 60_000L), // peak over 180m cap
                dayPoint(todayDate.minusDays(3), 110L * 60_000L),
                dayPoint(todayDate.minusDays(2), 130L * 60_000L),
                dayPoint(todayDate.minusDays(1), yesterdayMs),
                dayPoint(todayDate, todayMs)
            ),
            last30Days = emptyList(),
            historicalDayCount = 6
        )

        val todaySnapshot = TodayDashboardSnapshot(
            dayStartEpochMs = todayStart,
            closedSessionDurationMs = todayMs,
            osForegroundDurationMs = todayMs,
            effectiveTotalDurationMs = todayMs,
            sessionCount = 5,
            reelCount = 12,
            reelDwellMs = 300_000L,
            quickSkipCount = 2,
            scrollCount = 40,
            appBreakdowns = listOf(
                AppUsageSummary(
                    packageName = "com.instagram.android",
                    displayName = "Instagram",
                    sessionDurationMs = 64L * 60_000L,
                    osForegroundDurationMs = 64L * 60_000L,
                    effectiveDurationMs = 64L * 60_000L,
                    sessionCount = 3,
                    reelCount = 12,
                    reelDwellMs = 300_000L,
                    scrollCount = 40
                )
            )
        )

        val state = DailyOverviewWidgetLogic.buildState(
            today = todaySnapshot,
            multiDayTrends = trends,
            mss = MssResult(score = 22, band = MssBand.CALM, isEstimate = false),
            lateNightDurationMs = 0L,
            targetMinutes = 180,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true,
            personality = "Supportive",
            humorEnabled = true,
            zoneId = zone
        )

        assertEquals("DAILY OVERVIEW · LIVE", state.eyebrowText)
        assertEquals("18% calmer than yesterday!", state.heroHeadline)
        assertEquals(MindyExpression.HAPPY, state.mindyExpression)
        assertEquals("45m left", state.screenTimeStatusText)
        assertEquals("2h 15m", state.screenTimeValueText)
        assertEquals("Goal: 3h 00m", state.screenTimeGoalText)
        assertEquals(75, state.screenTimeProgressPct)
        assertFalse(state.screenTimeOverCap)
        assertEquals("Calm", state.mssState.statusText)
        assertEquals("22", state.mssState.scoreText)
        assertEquals("Instagram", state.topAppName)
        assertEquals("1h 04m", state.topAppDurationText)
        assertEquals("47% of today's screen time", state.topAppShareText)
        assertEquals(7, state.sevenDayBars.size)
        assertEquals(OverviewBarTone.CORAL, state.sevenDayBars[2].tone)
        assertEquals(OverviewBarTone.SAGE, state.sevenDayBars[6].tone)
    }

    @Test
    fun buildState_overCapMarksScreenTimeOverCapAndClampsProgress() {
        val zone = ZoneOffset.UTC
        val todayDate = LocalDate.of(2026, 12, 15)
        val todayStart = todayDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val todaySnapshot = TodayDashboardSnapshot(
            dayStartEpochMs = todayStart,
            closedSessionDurationMs = 120L * 60_000L,
            osForegroundDurationMs = 120L * 60_000L,
            effectiveTotalDurationMs = 120L * 60_000L,
            sessionCount = 4,
            reelCount = 0,
            reelDwellMs = 0L,
            quickSkipCount = 0,
            scrollCount = 0,
            appBreakdowns = emptyList()
        )

        val state = DailyOverviewWidgetLogic.buildState(
            today = todaySnapshot,
            multiDayTrends = MultiDayTrendsSnapshot(emptyList(), emptyList(), 0),
            mss = MssResult(score = 50, band = MssBand.MODERATE, isEstimate = true),
            lateNightDurationMs = 0L,
            targetMinutes = 90,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true,
            personality = "Supportive",
            humorEnabled = true,
            zoneId = zone
        )

        assertTrue(state.screenTimeOverCap)
        assertEquals("+30m", state.screenTimeStatusText)
        assertEquals(WidgetStatusTone.CORAL, state.screenTimeStatusTone)
        assertEquals(100, state.screenTimeProgressPct)
    }

    @Test
    fun buildState_setupMissingMasksSensitiveMetrics() {
        val zone = ZoneOffset.UTC
        val todayDate = LocalDate.of(2026, 12, 15)
        val todayStart = todayDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val todaySnapshot = TodayDashboardSnapshot(
            dayStartEpochMs = todayStart,
            closedSessionDurationMs = 60L * 60_000L,
            osForegroundDurationMs = 60L * 60_000L,
            effectiveTotalDurationMs = 60L * 60_000L,
            sessionCount = 2,
            reelCount = 4,
            reelDwellMs = 100_000L,
            quickSkipCount = 1,
            scrollCount = 20,
            appBreakdowns = emptyList()
        )

        val state = DailyOverviewWidgetLogic.buildState(
            today = todaySnapshot,
            multiDayTrends = MultiDayTrendsSnapshot(emptyList(), emptyList(), 0),
            mss = MssResult(score = 40, band = MssBand.MODERATE, isEstimate = true),
            lateNightDurationMs = 0L,
            targetMinutes = 90,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = false,
            personality = "Supportive",
            humorEnabled = true,
            zoneId = zone
        )

        assertEquals("DAILY OVERVIEW · SETUP", state.eyebrowText)
        assertEquals("—", state.screenTimeValueText)
        assertEquals("—", state.mssState.scoreText)
        assertEquals("Setup needed", state.topAppName)
        assertEquals("—", state.topAppDurationText)
        assertEquals(MindyExpression.CURIOUS, state.mindyExpression)
        assertTrue(state.sevenDayBars.all { it.tone == OverviewBarTone.EMPTY })
    }
}
