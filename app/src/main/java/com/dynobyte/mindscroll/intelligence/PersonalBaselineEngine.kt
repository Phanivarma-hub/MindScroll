package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.DailySummary
import com.dynobyte.mindscroll.data.DailySummaryRollup
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.SessionValidator
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

/**
 * Computes and gradually smooths the user's personal scrolling baseline from
 * retained sessions, reels, scrolls, and [DailySummary] rows.
 */
object PersonalBaselineEngine {

    private const val REQUIRED_DAYS = 3
    private const val REQUIRED_SESSIONS_FALLBACK = 5
    private const val MIN_ACTIVE_SCROLL_GAP_MS = 50L
    private const val MAX_ACTIVE_SCROLL_GAP_MS = 30_000L
    private const val EMA_ALPHA = 0.25

    fun compute(
        summaries: List<DailySummary>,
        sessions: List<AppSession>,
        reels: List<ReelView>,
        scrolls: List<ScrollEvent>,
        resetAtMs: Long,
        nowMs: Long,
        previous: PersonalBaseline? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PersonalBaseline {
        val resetDayStart = if (resetAtMs > 0L) {
            DailySummaryRollup.dayStartFor(resetAtMs, zoneId)
        } else {
            0L
        }

        val validSessions = sessions.mapNotNull { session ->
            if (session.startTime < resetAtMs) return@mapNotNull null
            val duration = SessionValidator.validSessionDurationMs(session) ?: return@mapNotNull null
            session to duration
        }
        val validSummaries = summaries.filter {
            it.dayStartMs >= resetDayStart && (it.sessionCount > 0 || it.sessionDurationMs > 0L || it.reelCount > 0)
        }
        val validReels = reels.filter { it.startEpoch >= resetAtMs }
        val validScrollGaps = scrolls.mapNotNull { scroll ->
            if (scroll.timestamp < resetAtMs) return@mapNotNull null
            val gap = scroll.gapMs ?: return@mapNotNull null
            if (gap in MIN_ACTIVE_SCROLL_GAP_MS..MAX_ACTIVE_SCROLL_GAP_MS) gap else null
        }

        val observedDayStarts = linkedSetOf<Long>().apply {
            validSummaries.forEach { add(it.dayStartMs) }
            validSessions.forEach { (s, _) -> add(DailySummaryRollup.dayStartFor(s.startTime, zoneId)) }
        }
        val observationDays = observedDayStarts.size

        val rawSessionDurations = validSessions.map { it.second }
        val summaryAvgSessionDurations = validSummaries.mapNotNull { summary ->
            if (summary.sessionCount > 0 && summary.sessionDurationMs > 0L) {
                summary.sessionDurationMs / summary.sessionCount
            } else {
                null
            }
        }
        val typicalSessionMs = medianLong(
            if (rawSessionDurations.isNotEmpty()) rawSessionDurations else summaryAvgSessionDurations
        ) ?: 0L

        val dailyTotalsMap = linkedMapOf<Long, Long>()
        validSummaries.forEach { summary ->
            dailyTotalsMap[summary.dayStartMs] =
                (dailyTotalsMap[summary.dayStartMs] ?: 0L) + summary.sessionDurationMs.coerceAtLeast(0L)
        }
        validSessions.forEach { (session, duration) ->
            val dayStart = DailySummaryRollup.dayStartFor(session.startTime, zoneId)
            dailyTotalsMap[dayStart] = (dailyTotalsMap[dayStart] ?: 0L) + duration
        }
        val typicalDailyMs = medianLong(dailyTotalsMap.values.filter { it > 0L }) ?: 0L

        val totalSessionsObserved = validSessions.size + validSummaries.sumOf { it.sessionCount }

        val peakHours = computePeakHours(validSessions.map { it.first }, zoneId)
        val typicalScrollGapMs = medianLong(validScrollGaps)

        val appBaselines = buildAppBaselines(
            validSummaries = validSummaries,
            validSessions = validSessions,
            validReels = validReels,
            zoneId = zoneId
        )

        val status = when {
            totalSessionsObserved == 0 && observationDays == 0 -> BaselineStatus.COLLECTING
            observationDays >= REQUIRED_DAYS || totalSessionsObserved >= REQUIRED_SESSIONS_FALLBACK ->
                BaselineStatus.READY
            else -> BaselineStatus.CALIBRATING
        }

        val fresh = PersonalBaseline(
            status = status,
            observationDays = observationDays,
            requiredDays = REQUIRED_DAYS,
            totalSessionsObserved = totalSessionsObserved,
            typicalSessionDurationMs = typicalSessionMs,
            typicalDailyDurationMs = typicalDailyMs,
            typicalScrollGapMs = typicalScrollGapMs,
            peakHours = peakHours,
            appBaselines = appBaselines,
            lastUpdatedAtMs = nowMs,
            resetAtMs = resetAtMs
        )

        return blendGradually(previous = previous, fresh = fresh)
    }

    internal fun blendGradually(
        previous: PersonalBaseline?,
        fresh: PersonalBaseline
    ): PersonalBaseline {
        if (previous == null ||
            previous.status == BaselineStatus.COLLECTING ||
            previous.resetAtMs != fresh.resetAtMs ||
            fresh.status == BaselineStatus.COLLECTING
        ) {
            return fresh
        }

        fun ema(oldVal: Long, newVal: Long): Long {
            if (oldVal <= 0L) return newVal
            if (newVal <= 0L) return oldVal
            return ((1.0 - EMA_ALPHA) * oldVal + EMA_ALPHA * newVal).roundToLong()
        }

        val prevByPkg = previous.appBaselines.associateBy { it.packageName }
        val smoothedApps = fresh.appBaselines.map { app ->
            val prevApp = prevByPkg[app.packageName] ?: return@map app
            app.copy(
                typicalSessionDurationMs = ema(prevApp.typicalSessionDurationMs, app.typicalSessionDurationMs),
                typicalDailyDurationMs = ema(prevApp.typicalDailyDurationMs, app.typicalDailyDurationMs)
            )
        }

        return fresh.copy(
            typicalSessionDurationMs = ema(previous.typicalSessionDurationMs, fresh.typicalSessionDurationMs),
            typicalDailyDurationMs = ema(previous.typicalDailyDurationMs, fresh.typicalDailyDurationMs),
            appBaselines = smoothedApps
        )
    }

    private fun buildAppBaselines(
        validSummaries: List<DailySummary>,
        validSessions: List<Pair<AppSession, Long>>,
        validReels: List<ReelView>,
        zoneId: ZoneId
    ): List<AppBaseline> {
        val summariesByPkg = validSummaries.groupBy { it.packageName }
        val sessionsByPkg = validSessions.groupBy { it.first.packageName }
        val reelsByPkg = validReels.groupBy { it.packageName }

        val packages = linkedSetOf<String>().apply {
            addAll(summariesByPkg.keys)
            addAll(sessionsByPkg.keys)
        }

        return packages.map { pkg ->
            val pkgSummaries = summariesByPkg[pkg].orEmpty()
            val pkgSessions = sessionsByPkg[pkg].orEmpty()
            val pkgReels = reelsByPkg[pkg].orEmpty()

            val durations = pkgSessions.map { it.second }.ifEmpty {
                pkgSummaries.mapNotNull {
                    if (it.sessionCount > 0) it.sessionDurationMs / it.sessionCount else null
                }
            }
            val typicalSessionMs = medianLong(durations) ?: 0L

            val pkgDailyMap = linkedMapOf<Long, Long>()
            pkgSummaries.forEach {
                pkgDailyMap[it.dayStartMs] = (pkgDailyMap[it.dayStartMs] ?: 0L) + it.sessionDurationMs
            }
            pkgSessions.forEach { (session, duration) ->
                val day = DailySummaryRollup.dayStartFor(session.startTime, zoneId)
                pkgDailyMap[day] = (pkgDailyMap[day] ?: 0L) + duration
            }
            val typicalDailyMs = medianLong(pkgDailyMap.values.filter { it > 0L }) ?: 0L

            val totalSessionCount = pkgSessions.size + pkgSummaries.sumOf { it.sessionCount }
            val totalReelCount = pkgReels.size + pkgSummaries.sumOf { it.reelCount }
            val avgReels = if (totalSessionCount > 0) {
                totalReelCount.toFloat() / totalSessionCount.toFloat()
            } else {
                0f
            }

            AppBaseline(
                packageName = pkg,
                typicalSessionDurationMs = typicalSessionMs,
                typicalDailyDurationMs = typicalDailyMs,
                averageReelsPerSession = avgReels,
                observedSessionCount = totalSessionCount,
                observedDays = pkgDailyMap.size
            )
        }.sortedByDescending { it.typicalDailyDurationMs }
    }

    private fun computePeakHours(sessions: List<AppSession>, zoneId: ZoneId): List<Int> {
        if (sessions.isEmpty()) return emptyList()
        val counts = IntArray(24)
        sessions.forEach { session ->
            val hour = Instant.ofEpochMilli(session.startTime).atZone(zoneId).hour
            counts[hour] += 1
        }
        return counts.indices
            .filter { counts[it] > 0 }
            .sortedWith(compareByDescending<Int> { counts[it] }.thenBy { it })
            .take(3)
    }

    internal fun medianLong(values: List<Long>): Long? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2L
        }
    }
}
