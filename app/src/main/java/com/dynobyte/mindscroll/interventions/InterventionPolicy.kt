package com.dynobyte.mindscroll.interventions

import com.dynobyte.mindscroll.reels.ReelStats

object NudgeOutcomes {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val SNOOZED = "SNOOZED"
    const val DISMISSED = "DISMISSED"
    const val HELPFUL = "HELPFUL"
    const val NOT_HELPFUL = "NOT_HELPFUL"
}

object NudgeReasons {
    const val SESSION_DURATION = "SESSION_DURATION"
    const val REEL_PACE = "REEL_PACE"
    const val MANUAL_PREVIEW = "MANUAL_PREVIEW"
}

data class NudgeTriggerCandidate(
    val packageName: String,
    val reason: String,
    val elapsedMs: Long
)

data class NudgeCopy(
    val headline: String,
    val body: String,
    val suggestion: String?
)

data class InterventionPolicyConfig(
    val interventionsEnabled: Boolean,
    val collectionEnabled: Boolean,
    val thresholdMinutes: Int,
    val cooldownMinutes: Int,
    val quietHoursEnabled: Boolean,
    val quietStartHour: Int,
    val quietEndHour: Int,
    val snoozedUntilMs: Long,
    val lastNudgeAtMs: Long,
    val reminderFrequency: String
)

/**
 * Pure rate-limiting, quiet-hours, trigger evaluation, and non-shaming copy logic.
 */
object InterventionPolicy {

    private const val REEL_PACE_MIN_ELAPSED_MS = 180_000L
    private const val REEL_PACE_RPM_THRESHOLD = 8
    private const val REEL_PACE_SKIP_STREAK_THRESHOLD = 5

    fun isInQuietHours(localHour24: Int, startHour24: Int, endHour24: Int): Boolean {
        val h = localHour24.coerceIn(0, 23)
        val start = startHour24.coerceIn(0, 23)
        val end = endHour24.coerceIn(0, 23)
        return when {
            start == end -> false
            start < end -> h in start until end
            else -> h >= start || h < end
        }
    }

    fun effectiveCooldownMs(baseMinutes: Int, reminderFrequency: String): Long {
        val clampedBase = baseMinutes.coerceIn(5, 120)
        val factor = when (reminderFrequency) {
            "Gentle" -> 1.5
            "Proactive" -> 0.75
            else -> 1.0
        }
        return (clampedBase * factor).toLong().coerceAtLeast(5L) * 60_000L
    }

    fun maxDailyNudges(reminderFrequency: String): Int = when (reminderFrequency) {
        "Gentle" -> 6
        "Proactive" -> 14
        else -> 10
    }

    fun canTrigger(
        config: InterventionPolicyConfig,
        nowMs: Long,
        localHour24: Int,
        todayNudgeCount: Int
    ): Boolean {
        if (!config.interventionsEnabled || !config.collectionEnabled) return false
        if (nowMs < config.snoozedUntilMs) return false
        if (config.quietHoursEnabled &&
            isInQuietHours(localHour24, config.quietStartHour, config.quietEndHour)
        ) {
            return false
        }
        if (todayNudgeCount >= maxDailyNudges(config.reminderFrequency)) return false

        val cooldownMs = effectiveCooldownMs(config.cooldownMinutes, config.reminderFrequency)
        if (config.lastNudgeAtMs > 0L && (nowMs - config.lastNudgeAtMs) < cooldownMs) {
            return false
        }
        return true
    }

    fun evaluateTrigger(
        activeUsageSession: Pair<String, Long>?,
        reelStats: ReelStats,
        thresholdMinutes: Int,
        nowMs: Long
    ): NudgeTriggerCandidate? {
        val thresholdMs = thresholdMinutes.coerceIn(5, 60) * 60_000L

        // 1. Contextual trigger when Reels mode shows rapid scrolling or quick-skip streaks
        val reelPkg = reelStats.packageName
        if (reelStats.sessionActive &&
            reelStats.inReelsMode &&
            reelPkg != null &&
            reelStats.sessionElapsedMs >= REEL_PACE_MIN_ELAPSED_MS &&
            (reelStats.reelsPerMinute >= REEL_PACE_RPM_THRESHOLD ||
                reelStats.quickSkipStreak >= REEL_PACE_SKIP_STREAK_THRESHOLD)
        ) {
            return NudgeTriggerCandidate(
                packageName = reelPkg,
                reason = NudgeReasons.REEL_PACE,
                elapsedMs = reelStats.sessionElapsedMs
            )
        }

        // 2. Session-duration trigger from active UsageCollector or ReelTracker session
        if (activeUsageSession != null) {
            val (pkg, startTime) = activeUsageSession
            val elapsed = (nowMs - startTime).coerceAtLeast(0L)
            if (elapsed >= thresholdMs) {
                return NudgeTriggerCandidate(
                    packageName = pkg,
                    reason = NudgeReasons.SESSION_DURATION,
                    elapsedMs = elapsed
                )
            }
        }

        if (reelStats.sessionActive && reelPkg != null && reelStats.sessionElapsedMs >= thresholdMs) {
            return NudgeTriggerCandidate(
                packageName = reelPkg,
                reason = NudgeReasons.SESSION_DURATION,
                elapsedMs = reelStats.sessionElapsedMs
            )
        }

        return null
    }

    fun buildCopy(
        appDisplayName: String,
        candidate: NudgeTriggerCandidate,
        personality: String,
        humorEnabled: Boolean,
        alternatives: Set<String>
    ): NudgeCopy {
        val minutes = (candidate.elapsedMs / 60_000L).coerceAtLeast(1L)
        val suggestion = alternatives.firstOrNull()
        val suggestLine = suggestion?.let { " Try instead: $it." } ?: ""

        val (headline, body) = when (candidate.reason) {
            NudgeReasons.REEL_PACE -> when {
                personality == "Sarcastic" && humorEnabled ->
                    "Quick-skip streak on $appDisplayName" to
                        "Your thumb is sprinting through clips without pausing. Ready for a 60-second reset?$suggestLine"
                personality == "Minimal" ->
                    "Fast scroll pace" to
                        "$appDisplayName (${minutes}m). Pause when ready.$suggestLine"
                else ->
                    "Still finding something worth watching?" to
                        "You've skipped several reels quickly in $appDisplayName. A short breather helps reset.$suggestLine"
            }

            else -> when {
                personality == "Sarcastic" && humorEnabled ->
                    "${minutes}m on $appDisplayName already" to
                        "No judgment, just checking if you meant to stay this long—or if the feed stole your chair.$suggestLine"
                personality == "Minimal" ->
                    "${minutes}m session on $appDisplayName" to
                        "Time check. Step away whenever you're ready.$suggestLine"
                else ->
                    "Gentle check-in after ${minutes}m" to
                        "You've spent ${minutes} minutes in $appDisplayName. Want to wrap up or take a quick break?$suggestLine"
            }
        }

        return NudgeCopy(
            headline = headline,
            body = body,
            suggestion = suggestion
        )
    }
}
