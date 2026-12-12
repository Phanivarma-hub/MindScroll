package com.dynobyte.mindscroll.data

/**
 * Pure sanity validation helpers for captured sessions and events before aggregation.
 */
object SessionValidator {
    private const val MAX_SINGLE_SESSION_MS = 12L * 60L * 60L * 1000L

    fun isValidPackage(packageName: String): Boolean = packageName.isNotBlank()

    fun validSessionDurationMs(session: AppSession): Long? {
        if (!isValidPackage(session.packageName)) return null
        if (session.startTime <= 0L || session.endTime < session.startTime) return null
        val computed = (session.endTime - session.startTime).coerceAtLeast(0L)
        val raw = if (session.durationMs > 0L) session.durationMs else computed
        val bounded = minOf(raw, MAX_SINGLE_SESSION_MS)
        return if (bounded > 0L) bounded else null
    }

    fun validReelDwellMs(reel: ReelView): Long? {
        if (!isValidPackage(reel.packageName)) return null
        if (reel.startEpoch <= 0L) return null
        return reel.dwellMs.coerceIn(0L, MAX_SINGLE_SESSION_MS)
    }
}
