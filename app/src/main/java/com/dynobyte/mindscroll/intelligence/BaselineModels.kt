package com.dynobyte.mindscroll.intelligence

enum class BaselineStatus(val label: String) {
    COLLECTING("Collecting"),
    CALIBRATING("Calibrating"),
    READY("Ready")
}

data class AppBaseline(
    val packageName: String,
    val typicalSessionDurationMs: Long,
    val typicalDailyDurationMs: Long,
    val averageReelsPerSession: Float,
    val observedSessionCount: Int,
    val observedDays: Int
)

data class PersonalBaseline(
    val status: BaselineStatus = BaselineStatus.COLLECTING,
    val observationDays: Int = 0,
    val requiredDays: Int = 3,
    val totalSessionsObserved: Int = 0,
    val typicalSessionDurationMs: Long = 0L,
    val typicalDailyDurationMs: Long = 0L,
    val typicalScrollGapMs: Long? = null,
    val peakHours: List<Int> = emptyList(),
    val appBaselines: List<AppBaseline> = emptyList(),
    val lastUpdatedAtMs: Long = 0L,
    val resetAtMs: Long = 0L
)
