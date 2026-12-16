package com.dynobyte.mindscroll.ui.screens

import androidx.compose.ui.graphics.Color
import com.dynobyte.mindscroll.intelligence.BaselineMascotState
import com.dynobyte.mindscroll.intelligence.BaselineTrendFeedback
import com.dynobyte.mindscroll.intelligence.HabitBaselineStatus
import com.dynobyte.mindscroll.intelligence.HabitBaselineUiState
import com.dynobyte.mindscroll.intelligence.MeasurementBaselineSummary
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun BaselineMascotState.toMindyExpression(): MindyExpression = when (this) {
    BaselineMascotState.NORMAL -> MindyExpression.CURIOUS
    BaselineMascotState.EXCITED -> MindyExpression.HAPPY
    BaselineMascotState.OVEREXCITED -> MindyExpression.EXCITED
    BaselineMascotState.SAD -> MindyExpression.SAD
    BaselineMascotState.DEPRESSED -> MindyExpression.VERY_SAD
}

internal fun formatBaselineDuration(durationMs: Long): String =
    TimeFormat.formatHoursMinutes(durationMs)

internal fun formatClipsPerDay(countPerDay: Float): String {
    val rounded = countPerDay.roundToInt().coerceAtLeast(0)
    return if (rounded == 1) "1 clip/day" else "$rounded clips/day"
}

internal fun formatShortDayLabel(dayStartMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val formatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    return Instant.ofEpochMilli(dayStartMs).atZone(zoneId).format(formatter)
}

internal fun formatWeekdayInitial(dayStartMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val formatter = DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())
    return Instant.ofEpochMilli(dayStartMs).atZone(zoneId).format(formatter)
}

internal fun baselineStatusPill(state: HabitBaselineUiState): Triple<String, Color, Color> =
    when (state.status) {
        HabitBaselineStatus.COLLECTING_EARLY -> Triple(
            "Collecting ${state.calendarDaysElapsed}/${state.requiredCalendarDays}d",
            MindScrollAmberContainer,
            MindScrollOnAmberContainer
        )
        HabitBaselineStatus.COLLECTING_PROVISIONAL -> Triple(
            "Early estimate · ${state.calendarDaysElapsed}/${state.requiredCalendarDays}d",
            MindScrollAmberContainer,
            MindScrollOnAmberContainer
        )
        HabitBaselineStatus.COLLECTING_EXTENDED -> Triple(
            "Extended · ${state.validDaysCount}/${state.requiredValidDays} days",
            MindScrollAmberContainer,
            MindScrollOnAmberContainer
        )
        HabitBaselineStatus.ESTABLISHED -> when (state.appUsage.feedback) {
            BaselineTrendFeedback.IMPROVING -> Triple(
                "Improving",
                MindScrollLimeContainer,
                MindScrollOnLimeContainer
            )
            BaselineTrendFeedback.INCREASED -> Triple(
                "Usage increased",
                MindScrollCoralContainer,
                MindScrollOnCoralContainer
            )
            BaselineTrendFeedback.NO_CHANGE -> Triple(
                "No change",
                MindScrollAmberContainer,
                MindScrollOnAmberContainer
            )
            BaselineTrendFeedback.NO_RECENT_DATA -> Triple(
                "Ready",
                MindScrollLimeContainer,
                MindScrollOnLimeContainer
            )
        }
    }

internal fun baselineCardCopy(state: HabitBaselineUiState): String = when {
    !state.isEstablished ->
        "We're learning your screen-time habits. Just use your phone normally!"
    state.appUsage.selectedReductionPct == null && state.shortForm.selectedReductionPct == null ->
        "Here's where you're starting. Ready to make a change?"
    state.appUsage.feedback == BaselineTrendFeedback.IMPROVING ->
        "You're doing better than when you started!"
    state.appUsage.feedback == BaselineTrendFeedback.INCREASED ->
        "Your recent average is up a little — every day is a fresh chance."
    state.appUsage.feedback == BaselineTrendFeedback.NO_CHANGE ->
        "Steady around your starting point. Keep going at your pace."
    else ->
        "Your starting point is saved. Use your phone normally to see progress."
}

internal fun measurementFeedbackText(summary: MeasurementBaselineSummary): Pair<String, Color> {
    return when (summary.feedback) {
        BaselineTrendFeedback.IMPROVING -> {
            val pct = abs(summary.improvementPct ?: 0)
            "${pct}% better" to MindScrollLime
        }
        BaselineTrendFeedback.INCREASED -> {
            val pct = summary.improvementPct?.let { abs(it) }
            val text = if (pct != null && pct > 0) "${pct}% higher" else "Usage increased"
            text to MindScrollCoral
        }
        BaselineTrendFeedback.NO_CHANGE -> "No change" to MindScrollAmber
        BaselineTrendFeedback.NO_RECENT_DATA -> "Waiting for days" to MindScrollTextSecondary
    }
}
