package com.dynobyte.mindscroll.data

import java.time.Instant
import java.time.ZoneId

/**
 * Pure daily aggregation helpers used to roll up expiring raw Room rows into [DailySummary]
 * atomically before the 24-hour purge deletes raw rows.
 */
object DailySummaryRollup {

    private data class DayPkgKey(val dayStartMs: Long, val packageName: String)

    private class MutableRollup {
        var sessionCount = 0
        var sessionDurationMs = 0L
        var reelCount = 0
        var reelDwellMs = 0L
        var scrollCount = 0
        var engagementClickCount = 0
        var lateNightDurationMs = 0L
    }

    fun dayStartFor(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return Instant.ofEpochMilli(epochMs)
            .atZone(zoneId)
            .toLocalDate()
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun aggregateExpiredRows(
        sessions: List<AppSession>,
        reels: List<ReelView>,
        scrolls: List<ScrollEvent>,
        engagementClicks: List<ClickEvent>,
        bedtimeHour: Int,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailySummary> {
        val buckets = linkedMapOf<DayPkgKey, MutableRollup>()
        fun bucketFor(ts: Long, pkg: String): MutableRollup? {
            if (ts <= 0L || !SessionValidator.isValidPackage(pkg)) return null
            val dayStart = dayStartFor(ts, zoneId)
            return buckets.getOrPut(DayPkgKey(dayStart, pkg)) { MutableRollup() }
        }

        sessions.forEach { session ->
            val validDuration = SessionValidator.validSessionDurationMs(session) ?: return@forEach
            val bucket = bucketFor(session.startTime, session.packageName) ?: return@forEach
            val dayStart = dayStartFor(session.startTime, zoneId)
            val window = lateNightWindow(dayStart, bedtimeHour)
            val lateOverlap = (
                minOf(session.endTime, window.endMs) - maxOf(session.startTime, window.startMs)
                ).coerceAtLeast(0L)
            bucket.sessionCount += 1
            bucket.sessionDurationMs += validDuration
            bucket.lateNightDurationMs += lateOverlap
        }

        reels.forEach { reel ->
            val dwellMs = SessionValidator.validReelDwellMs(reel) ?: return@forEach
            val bucket = bucketFor(reel.startEpoch, reel.packageName) ?: return@forEach
            bucket.reelCount += 1
            bucket.reelDwellMs += dwellMs
        }

        scrolls.forEach { scroll ->
            val bucket = bucketFor(scroll.timestamp, scroll.packageName) ?: return@forEach
            bucket.scrollCount += 1
        }

        engagementClicks.forEach { click ->
            if (!click.isEngagement) return@forEach
            val bucket = bucketFor(click.timestamp, click.packageName) ?: return@forEach
            bucket.engagementClickCount += 1
        }

        return buckets.map { (key, acc) ->
            DailySummary(
                dayStartMs = key.dayStartMs,
                packageName = key.packageName,
                sessionCount = acc.sessionCount,
                sessionDurationMs = acc.sessionDurationMs,
                reelCount = acc.reelCount,
                reelDwellMs = acc.reelDwellMs,
                scrollCount = acc.scrollCount,
                engagementClickCount = acc.engagementClickCount,
                lateNightDurationMs = acc.lateNightDurationMs,
                updatedAtMs = nowMs
            )
        }
    }

    fun mergeDailySummary(
        existing: DailySummary?,
        delta: DailySummary,
        nowMs: Long
    ): DailySummary {
        if (existing == null) return delta.copy(updatedAtMs = nowMs)
        return DailySummary(
            dayStartMs = delta.dayStartMs,
            packageName = delta.packageName,
            sessionCount = existing.sessionCount + delta.sessionCount,
            sessionDurationMs = existing.sessionDurationMs + delta.sessionDurationMs,
            reelCount = existing.reelCount + delta.reelCount,
            reelDwellMs = existing.reelDwellMs + delta.reelDwellMs,
            scrollCount = existing.scrollCount + delta.scrollCount,
            engagementClickCount = existing.engagementClickCount + delta.engagementClickCount,
            lateNightDurationMs = existing.lateNightDurationMs + delta.lateNightDurationMs,
            updatedAtMs = nowMs
        )
    }
}
