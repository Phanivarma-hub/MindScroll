package com.dynobyte.mindscroll.data

import com.dynobyte.mindscroll.reels.ReelStats

/**
 * Per-app usage summary combining Room session/event records with OS UsageStats totals.
 */
data class AppUsageSummary(
    val packageName: String,
    val displayName: String,
    val sessionDurationMs: Long,
    val osForegroundDurationMs: Long,
    val effectiveDurationMs: Long,
    val sessionCount: Int,
    val reelCount: Int,
    val reelDwellMs: Long,
    val scrollCount: Int
)

/**
 * Summary row for a single foreground [AppSession] with correlated reel counts.
 */
data class SessionOverview(
    val id: Long,
    val packageName: String,
    val displayName: String,
    val startTime: Long,
    val endTime: Long,
    val durationMs: Long,
    val isWatched: Boolean,
    val correlatedReelCount: Int
)

/**
 * Aggregated today overview for consumer dashboard screens.
 * Keeps closed Room sessions distinct from live OS foreground totals.
 */
data class TodayDashboardSnapshot(
    val dayStartEpochMs: Long,
    val closedSessionDurationMs: Long,
    val osForegroundDurationMs: Long,
    val effectiveTotalDurationMs: Long,
    val sessionCount: Int,
    val reelCount: Int,
    val reelDwellMs: Long,
    val quickSkipCount: Int,
    val scrollCount: Int,
    val appBreakdowns: List<AppUsageSummary>,
    val isRetentionWindowLimited: Boolean = true
)

/**
 * Closed-session usage that overlaps the most recent sleep window
 * (bedtime through wake-up time).
 */
data class LateNightSummary(
    val bedtimeHour: Int,
    val windowStartMs: Long,
    val windowEndMs: Long,
    val sessionCount: Int,
    val durationMs: Long,
    val reelCount: Int,
    val topPackageName: String?,
    val topAppDurationMs: Long,
    val bedtimeMinutes: Int = bedtimeHour.coerceIn(0, 23) * 60,
    val wakeupMinutes: Int = 6 * 60
) {
    val hasData: Boolean get() = sessionCount > 0 && durationMs > 0L
}

/**
 * Detailed breakdown for a single [AppSession] and events captured within its window.
 */
data class SessionDetailData(
    val session: SessionOverview,
    val reels: List<ReelView>,
    val scrollCount: Int
)

/**
 * Combined daily metrics (rolled-up [DailySummary] + still-retained raw rows) for one calendar day.
 */
data class DailyTrendPoint(
    val dayStartMs: Long,
    val durationMs: Long,
    val reelCount: Int,
    val sessionCount: Int,
    val scrollCount: Int,
    val lateNightDurationMs: Long
)

data class MultiDayTrendsSnapshot(
    val last7Days: List<DailyTrendPoint>,
    val last30Days: List<DailyTrendPoint>,
    val historicalDayCount: Int
)

/**
 * Consolidated permission, collector, and preference readiness for UI screens.
 */
data class CaptureReadiness(
    val consentGiven: Boolean,
    val collectionEnabled: Boolean,
    val accessibilityEnabled: Boolean,
    val usageAccessEnabled: Boolean,
    val overlayEnabled: Boolean,
    val overlayAttached: Boolean,
    val batteryUnrestricted: Boolean,
    val accessibilityConnected: Boolean,
    val screenCaptureRunning: Boolean,
    val watchedPackages: Set<String>,
    val activeReelStats: ReelStats
)
