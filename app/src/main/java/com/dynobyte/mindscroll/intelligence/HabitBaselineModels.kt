package com.dynobyte.mindscroll.intelligence

/**
 * Status of the user's 7-day Personal Baseline ("Your starting point").
 */
enum class HabitBaselineStatus {
    /** Fewer than 3 valid tracking days collected; no averages shown yet. */
    COLLECTING_EARLY,

    /** 3+ valid tracking days collected inside the initial 7-day window; provisional averages shown. */
    COLLECTING_PROVISIONAL,

    /** Past 7 calendar days but still missing 5 valid days or 1 weekend day; collection extended. */
    COLLECTING_EXTENDED,

    /** Initial 7-day baseline established and frozen as the user's starting point. */
    ESTABLISHED
}

/**
 * Feedback comparing recent 7-day rolling usage against the established starting point.
 */
enum class BaselineTrendFeedback {
    IMPROVING,
    INCREASED,
    NO_CHANGE,
    NO_RECENT_DATA
}

/**
 * Mascot emotional state for the Personal Baseline feature, mapped 1:1 to MindScroll's 5 PNGs.
 */
enum class BaselineMascotState {
    NORMAL,
    EXCITED,
    OVEREXCITED,
    SAD,
    DEPRESSED
}

/**
 * Percentage reduction options available independently for App Usage and Short-form Consumption.
 */
enum class ReductionOption(
    val percentage: Int,
    val title: String,
    val subtitle: String
) {
    EASY(10, "10%", "Easy start"),
    STEADY(20, "20%", "Steady progress"),
    BIG_CHANGE(30, "30%", "Big change"),
    CHALLENGE(40, "40%", "Challenge yourself");

    companion object {
        fun fromPercentage(pct: Int?): ReductionOption? = entries.find { it.percentage == pct }
    }
}

data class HabitDayRecord(
    val dayStartMs: Long,
    val appUsageMs: Long,
    val shortFormDwellMs: Long,
    val shortFormCount: Int,
    val perAppUsageMs: Map<String, Long> = emptyMap(),
    val isWeekend: Boolean = false
)

data class HabitAppBreakdown(
    val packageName: String,
    val displayName: String,
    val baselineDailyMs: Long,
    val recentDailyMs: Long?,
    val validDaysObserved: Int
)

data class MeasurementBaselineSummary(
    val originalDailyMs: Long,
    val provisionalDailyMs: Long?,
    val recentRollingAvgMs: Long?,
    val selectedReductionPct: Int?,
    val dailyTargetMs: Long?,
    val improvementPct: Int?,
    val feedback: BaselineTrendFeedback,
    val originalDailyCount: Float = 0f,
    val provisionalDailyCount: Float? = null,
    val recentRollingAvgCount: Float? = null
)

data class EstablishedHabitBaseline(
    val id: String,
    val collectionStartDayMs: Long,
    val establishedAtMs: Long,
    val calendarDaysCount: Int,
    val validDaysCount: Int,
    val appUsageDailyMs: Long,
    val shortFormDailyMs: Long,
    val shortFormDailyCount: Float,
    val perAppDailyMs: Map<String, Long> = emptyMap(),
    val collectionDays: List<HabitDayRecord> = emptyList()
)

data class HabitBaselineHistoryEntry(
    val id: String,
    val collectionStartDayMs: Long,
    val establishedAtMs: Long,
    val archivedAtMs: Long,
    val validDaysCount: Int,
    val appUsageDailyMs: Long,
    val shortFormDailyMs: Long,
    val shortFormDailyCount: Float,
    val appReductionPct: Int?,
    val shortFormReductionPct: Int?
)

/**
 * Serialized state stored in [com.dynobyte.mindscroll.util.AppPrefs] so starting points,
 * active collections, target selections, and archived baseline history survive restarts and
 * Room retention purges without schema changes.
 */
data class HabitBaselinePersistedState(
    val collectionStartDayMs: Long = 0L,
    val activeResetAtMs: Long = 0L,
    val established: EstablishedHabitBaseline? = null,
    val appReductionPct: Int? = null,
    val shortFormReductionPct: Int? = null,
    val activeCollectedDays: List<HabitDayRecord> = emptyList(),
    val history: List<HabitBaselineHistoryEntry> = emptyList()
)

/**
 * Immutable UI-ready state for GoalsScreen card and PersonalBaselineDetailScreen.
 */
data class HabitBaselineUiState(
    val status: HabitBaselineStatus = HabitBaselineStatus.COLLECTING_EARLY,
    val collectionStartDayMs: Long = 0L,
    val calendarDaysElapsed: Int = 1,
    val requiredCalendarDays: Int = 7,
    val validDaysCount: Int = 0,
    val requiredValidDays: Int = 5,
    val hasWeekendValidDay: Boolean = false,
    val isExtended: Boolean = false,
    val provisionalReady: Boolean = false,
    val establishedAtMs: Long? = null,
    val appUsage: MeasurementBaselineSummary = MeasurementBaselineSummary(
        originalDailyMs = 0L,
        provisionalDailyMs = null,
        recentRollingAvgMs = null,
        selectedReductionPct = null,
        dailyTargetMs = null,
        improvementPct = null,
        feedback = BaselineTrendFeedback.NO_RECENT_DATA
    ),
    val shortForm: MeasurementBaselineSummary = MeasurementBaselineSummary(
        originalDailyMs = 0L,
        provisionalDailyMs = null,
        recentRollingAvgMs = null,
        selectedReductionPct = null,
        dailyTargetMs = null,
        improvementPct = null,
        feedback = BaselineTrendFeedback.NO_RECENT_DATA
    ),
    val appBreakdowns: List<HabitAppBreakdown> = emptyList(),
    val recent7Days: List<HabitDayRecord> = emptyList(),
    val collectionDays: List<HabitDayRecord> = emptyList(),
    val history: List<HabitBaselineHistoryEntry> = emptyList(),
    val mascotState: BaselineMascotState = BaselineMascotState.NORMAL
) {
    val isEstablished: Boolean get() = status == HabitBaselineStatus.ESTABLISHED
}
