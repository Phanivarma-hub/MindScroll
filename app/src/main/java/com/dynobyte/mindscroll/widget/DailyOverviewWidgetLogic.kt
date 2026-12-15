package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.MultiDayTrendsSnapshot
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class OverviewBarTone {
    LIME,
    SAGE,
    CORAL,
    EMPTY
}

data class DayBarItem(
    val dayLetter: String,
    val fraction: Float,
    val tone: OverviewBarTone,
    val isToday: Boolean
)

data class DailyOverviewWidgetState(
    val eyebrowText: String,
    val heroHeadline: String,
    val heroSubline: String,
    val mindyExpression: MindyExpression,
    val screenTimeStatusText: String,
    val screenTimeStatusTone: WidgetStatusTone,
    val screenTimeValueText: String,
    val screenTimeGoalText: String,
    val screenTimeProgressPct: Int,
    val screenTimeOverCap: Boolean,
    val mssState: MssWidgetState,
    val topAppName: String,
    val topAppDurationText: String,
    val topAppShareText: String,
    val sevenDayBars: List<DayBarItem>,
    val chartDescription: String
)

object DailyOverviewWidgetLogic {

    /**
     * Builds the immutable 4x4 Daily Overview widget state from real MindScroll telemetry,
     * reusing [MssWidgetLogic] and [ScreenTimeWidgetLogic] formatters.
     */
    fun buildState(
        today: TodayDashboardSnapshot,
        multiDayTrends: MultiDayTrendsSnapshot,
        mss: MssResult,
        lateNightDurationMs: Long,
        targetMinutes: Int,
        consentGiven: Boolean,
        collectionEnabled: Boolean,
        usageAccessGranted: Boolean,
        personality: String,
        humorEnabled: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailyOverviewWidgetState {
        val setupReady = consentGiven && usageAccessGranted
        val safeTargetMinutes = targetMinutes.coerceAtLeast(1)
        val usedMs = today.effectiveTotalDurationMs.coerceAtLeast(0L)
        val usedMinutes = (usedMs / 60_000L).toInt()
        val sarcastic = humorEnabled && personality.equals("Sarcastic", ignoreCase = true)

        val mssState = MssWidgetLogic.buildState(
            mss = mss,
            lateNightDurationMs = lateNightDurationMs,
            consentGiven = consentGiven,
            collectionEnabled = collectionEnabled,
            usageAccessGranted = usageAccessGranted
        )

        val eyebrowText = when {
            !setupReady -> "DAILY OVERVIEW · SETUP"
            !collectionEnabled -> "DAILY OVERVIEW · PAUSED"
            else -> "DAILY OVERVIEW · LIVE"
        }

        val last7 = multiDayTrends.last7Days
        val yesterdayMs = if (last7.size >= 2) last7[last7.size - 2].durationMs.coerceAtLeast(0L) else 0L

        val heroHeadline = buildHeroHeadline(
            setupReady = setupReady,
            collectionEnabled = collectionEnabled,
            todayMs = usedMs,
            yesterdayMs = yesterdayMs,
            usedMinutes = usedMinutes
        )

        val heroSubline = buildHeroSubline(
            consentGiven = consentGiven,
            usageAccessGranted = usageAccessGranted,
            collectionEnabled = collectionEnabled,
            usedMinutes = usedMinutes,
            targetMinutes = safeTargetMinutes,
            mssBand = mssState.ringTone,
            lateNightDurationMs = lateNightDurationMs,
            sarcastic = sarcastic
        )

        val expression = pickHeroExpression(
            setupReady = setupReady,
            collectionEnabled = collectionEnabled,
            usedMinutes = usedMinutes,
            targetMinutes = safeTargetMinutes,
            mssBand = mss.band
        )

        val (screenStatusText, screenStatusTone) = when {
            !setupReady -> "Setup" to WidgetStatusTone.AMBER
            !collectionEnabled -> "Paused" to WidgetStatusTone.NEUTRAL
            usedMinutes > safeTargetMinutes -> {
                "+${ScreenTimeWidgetLogic.formatHoursMinutes(usedMinutes - safeTargetMinutes)}" to WidgetStatusTone.CORAL
            }
            usedMinutes == safeTargetMinutes -> "At cap" to WidgetStatusTone.LIME
            else -> "${ScreenTimeWidgetLogic.formatHoursMinutes(safeTargetMinutes - usedMinutes)} left" to WidgetStatusTone.LIME
        }

        val screenTimeValueText = if (setupReady) {
            ScreenTimeWidgetLogic.formatHoursMinutes(usedMinutes)
        } else {
            "—"
        }
        val screenTimeGoalText = "Goal: ${ScreenTimeWidgetLogic.formatHoursMinutes(safeTargetMinutes)}"
        val progressPct = if (!setupReady) {
            0
        } else {
            ((usedMinutes.toDouble() / safeTargetMinutes.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }

        val topApp = if (setupReady) {
            today.appBreakdowns.firstOrNull { it.effectiveDurationMs > 0L }
        } else {
            null
        }
        val topAppName = when {
            !setupReady -> "Setup needed"
            topApp != null -> topApp.displayName
            else -> "None yet"
        }
        val topAppDurationText = when {
            !setupReady -> "—"
            topApp != null -> ScreenTimeWidgetLogic.formatHoursMinutes((topApp.effectiveDurationMs / 60_000L).toInt())
            else -> "0m"
        }
        val topAppShareText = when {
            !consentGiven -> "Finish onboarding"
            !usageAccessGranted -> "Needs Usage Access"
            topApp != null && usedMs > 0L -> {
                val pct = ((topApp.effectiveDurationMs.toDouble() / usedMs.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(1, 100)
                "$pct% of today's screen time"
            }
            else -> "No watched usage today"
        }

        val sevenDayBars = buildSevenDayBars(
            days = last7,
            todayStartMs = today.dayStartEpochMs,
            targetMinutes = safeTargetMinutes,
            setupReady = setupReady,
            zoneId = zoneId
        )

        val chartDescription = if (!setupReady) {
            "7-day usage chart unavailable until setup is complete"
        } else {
            "7-day usage bar chart across ${sevenDayBars.count { it.tone != OverviewBarTone.EMPTY }} active days"
        }

        return DailyOverviewWidgetState(
            eyebrowText = eyebrowText,
            heroHeadline = heroHeadline,
            heroSubline = heroSubline,
            mindyExpression = expression,
            screenTimeStatusText = screenStatusText,
            screenTimeStatusTone = screenStatusTone,
            screenTimeValueText = screenTimeValueText,
            screenTimeGoalText = screenTimeGoalText,
            screenTimeProgressPct = progressPct,
            screenTimeOverCap = setupReady && usedMinutes > safeTargetMinutes,
            mssState = mssState,
            topAppName = topAppName,
            topAppDurationText = topAppDurationText,
            topAppShareText = topAppShareText,
            sevenDayBars = sevenDayBars,
            chartDescription = chartDescription
        )
    }

    internal fun buildSevenDayBars(
        days: List<DailyTrendPoint>,
        todayStartMs: Long,
        targetMinutes: Int,
        setupReady: Boolean,
        zoneId: ZoneId
    ): List<DayBarItem> {
        val todayDate = Instant.ofEpochMilli(todayStartMs).atZone(zoneId).toLocalDate()
        val normalizedDays = if (days.size == 7) {
            days
        } else {
            val byDay = days.associateBy { it.dayStartMs }
            (6 downTo 0).map { offset ->
                val dayStart = todayDate.minusDays(offset.toLong())
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toEpochMilli()
                byDay[dayStart] ?: DailyTrendPoint(
                    dayStartMs = dayStart,
                    durationMs = 0L,
                    reelCount = 0,
                    sessionCount = 0,
                    scrollCount = 0,
                    lateNightDurationMs = 0L
                )
            }
        }

        if (!setupReady) {
            return normalizedDays.mapIndexed { idx, point ->
                val letter = dayLetter(point.dayStartMs, zoneId)
                DayBarItem(letter, 0.08f, OverviewBarTone.EMPTY, isToday = idx == normalizedDays.lastIndex)
            }
        }

        val targetMs = targetMinutes.toLong() * 60_000L
        val maxMs = maxOf(normalizedDays.maxOfOrNull { it.durationMs } ?: 0L, targetMs).coerceAtLeast(60_000L)
        val peakVal = normalizedDays.maxOfOrNull { it.durationMs } ?: 0L
        val peakIndex = if (peakVal > 0L) normalizedDays.indexOfFirst { it.durationMs == peakVal } else -1

        return normalizedDays.mapIndexed { index, point ->
            val isToday = index == normalizedDays.lastIndex
            val duration = point.durationMs.coerceAtLeast(0L)
            val fraction = if (duration <= 0L) {
                0.08f
            } else {
                (duration.toFloat() / maxMs.toFloat()).coerceIn(0.16f, 1.0f)
            }
            val tone = when {
                duration <= 0L -> OverviewBarTone.EMPTY
                index == peakIndex && duration > targetMs -> OverviewBarTone.CORAL
                isToday && duration <= targetMs -> OverviewBarTone.SAGE
                index == peakIndex -> OverviewBarTone.CORAL
                else -> OverviewBarTone.LIME
            }
            DayBarItem(
                dayLetter = dayLetter(point.dayStartMs, zoneId),
                fraction = fraction,
                tone = tone,
                isToday = isToday
            )
        }
    }

    private fun dayLetter(dayStartMs: Long, zoneId: ZoneId): String {
        val dow = Instant.ofEpochMilli(dayStartMs).atZone(zoneId).dayOfWeek
        return dow.getDisplayName(TextStyle.NARROW, Locale.US)
    }

    private fun buildHeroHeadline(
        setupReady: Boolean,
        collectionEnabled: Boolean,
        todayMs: Long,
        yesterdayMs: Long,
        usedMinutes: Int
    ): String {
        if (!setupReady) return "Finish setup to see your day"
        if (!collectionEnabled && todayMs == 0L) return "Tracking is paused today"
        if (yesterdayMs > 0L && todayMs > 0L) {
            val deltaPct = (((todayMs - yesterdayMs).toDouble() / yesterdayMs.toDouble()) * 100.0)
                .roundToInt()
            return when {
                deltaPct <= -5 -> "${-deltaPct}% calmer than yesterday!"
                deltaPct >= 5 -> "${deltaPct}% heavier than yesterday"
                else -> "Matching yesterday's pace"
            }
        }
        return if (todayMs > 0L) {
            "${ScreenTimeWidgetLogic.formatHoursMinutes(usedMinutes)} logged today"
        } else {
            "Clean slate so far today!"
        }
    }

    private fun buildHeroSubline(
        consentGiven: Boolean,
        usageAccessGranted: Boolean,
        collectionEnabled: Boolean,
        usedMinutes: Int,
        targetMinutes: Int,
        mssBand: MssStatusTone,
        lateNightDurationMs: Long,
        sarcastic: Boolean
    ): String = when {
        !consentGiven -> "Tap to complete local onboarding."
        !usageAccessGranted -> "Grant Usage Access to read today's sessions."
        !collectionEnabled && usedMinutes == 0 -> "Flip capture on whenever you're ready."
        usedMinutes == 0 -> if (sarcastic) {
            "Zero watched minutes. Suspiciously disciplined."
        } else {
            "Mindy says your focus is wide open today."
        }
        usedMinutes > targetMinutes -> {
            val over = usedMinutes - targetMinutes
            if (sarcastic) {
                "Mindy notes +${ScreenTimeWidgetLogic.formatHoursMinutes(over)} over cap."
            } else {
                "${ScreenTimeWidgetLogic.formatHoursMinutes(over)} over your daily target."
            }
        }
        lateNightDurationMs >= 20L * 60_000L -> "Late-night scrolling bumped your drift today."
        mssBand == MssStatusTone.LIME -> "Mindy says your pacing paid off today."
        else -> "Steady rhythm — tap for hourly trends."
    }

    private fun pickHeroExpression(
        setupReady: Boolean,
        collectionEnabled: Boolean,
        usedMinutes: Int,
        targetMinutes: Int,
        mssBand: MssBand
    ): MindyExpression = when {
        !setupReady -> MindyExpression.CURIOUS
        !collectionEnabled && usedMinutes == 0 -> MindyExpression.SLEEPY
        usedMinutes == 0 -> MindyExpression.PROUD
        usedMinutes > targetMinutes + 30 || mssBand == MssBand.HIGH -> MindyExpression.SAD
        usedMinutes > targetMinutes || mssBand == MssBand.MODERATE -> MindyExpression.UNIMPRESSED
        else -> MindyExpression.HAPPY
    }
}
