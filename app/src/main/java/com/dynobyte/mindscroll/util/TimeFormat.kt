package com.dynobyte.mindscroll.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimeFormat {
    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss")
    private val exportFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun formatClock(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(clockFormatter)

    fun formatDateTime(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

    fun exportStamp(): String =
        Instant.now().atZone(ZoneId.systemDefault()).format(exportFormatter)

    fun relative(timestamp: Long?, now: Long = System.currentTimeMillis()): String {
        if (timestamp == null) return "never"
        val delta = (now - timestamp).coerceAtLeast(0)
        return when {
            delta < 1_000 -> "just now"
            delta < 60_000 -> "${delta / 1_000}s ago"
            delta < 3_600_000 -> "${delta / 60_000}m ago"
            delta < 86_400_000 -> "${delta / 3_600_000}h ago"
            else -> "${delta / 86_400_000}d ago"
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1_000).coerceAtLeast(0)
        val hours = totalSeconds / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
            minutes > 0 -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
            else -> "${seconds}s"
        }
    }

    /** Formats [durationMs] using only hours and minutes (e.g. "1h 39m", "53m", "0m"). */
    fun formatHoursMinutes(durationMs: Long): String {
        val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
            else -> "${minutes}m"
        }
    }

    /** Formats [durationMs] for countdowns using only hours and minutes (no seconds). */
    fun formatCountdownDuration(durationMs: Long): String = formatHoursMinutes(durationMs)

    fun formatGap(gapMs: Long?): String = gapMs?.let { "${it}ms" } ?: "—"

    fun formatDelta(delta: Float?): String = delta?.let { "%.1f".format(it) } ?: "—"

    fun todayStart(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
