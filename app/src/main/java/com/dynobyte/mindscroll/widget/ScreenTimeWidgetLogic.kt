package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

enum class WidgetStatusTone {
    CORAL,
    LIME,
    AMBER,
    NEUTRAL
}

enum class CapsuleTone {
    SAGE,
    LIME,
    CORAL,
    EMPTY
}

data class ScreenTimeWidgetState(
    val targetLabel: String,
    val statusText: String,
    val statusTone: WidgetStatusTone,
    val primaryStatText: String,
    val subtitleText: String,
    val mindyExpression: MindyExpression,
    val mindyQuote: String,
    val capsules: List<CapsuleTone>,
    val meterDescription: String
)

object ScreenTimeWidgetLogic {
    const val CAPSULE_COUNT = 10

    private val peakTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    /**
     * Builds the immutable display state for the 4x2 Screen Time Tracker widget
     * from MindScroll's real local telemetry and preferences.
     */
    fun buildState(
        effectiveTotalDurationMs: Long,
        targetMinutes: Int,
        sessions: List<AppSession>,
        reelCount: Int,
        unlockCount: Int?,
        consentGiven: Boolean,
        collectionEnabled: Boolean,
        usageAccessGranted: Boolean,
        personality: String,
        humorEnabled: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScreenTimeWidgetState {
        val safeTargetMinutes = targetMinutes.coerceAtLeast(1)
        val safeDurationMs = effectiveTotalDurationMs.coerceAtLeast(0L)
        val usedMinutes = (safeDurationMs / 60_000L).toInt()
        val setupReady = consentGiven && usageAccessGranted
        val sarcastic = humorEnabled && personality.equals("Sarcastic", ignoreCase = true)

        val targetLabel = "TARGET ${formatHoursMinutes(safeTargetMinutes)}"

        val (statusText, statusTone) = when {
            !setupReady -> "Setup needed" to WidgetStatusTone.AMBER
            !collectionEnabled -> "Paused" to WidgetStatusTone.NEUTRAL
            usedMinutes > safeTargetMinutes -> {
                "+${formatHoursMinutes(usedMinutes - safeTargetMinutes)} over cap" to WidgetStatusTone.CORAL
            }
            usedMinutes == safeTargetMinutes -> "At daily cap" to WidgetStatusTone.LIME
            else -> "${formatHoursMinutes(safeTargetMinutes - usedMinutes)} left" to WidgetStatusTone.LIME
        }

        val primaryStatText = if (!setupReady) {
            "—"
        } else {
            formatHoursMinutes(usedMinutes)
        }

        val subtitleText = buildSubtitle(
            consentGiven = consentGiven,
            usageAccessGranted = usageAccessGranted,
            collectionEnabled = collectionEnabled,
            usedMinutes = usedMinutes,
            sessions = sessions,
            reelCount = reelCount,
            unlockCount = unlockCount,
            zoneId = zoneId
        )

        val expression = pickExpression(
            setupReady = setupReady,
            collectionEnabled = collectionEnabled,
            usedMinutes = usedMinutes,
            targetMinutes = safeTargetMinutes
        )

        val quote = buildMindyQuote(
            consentGiven = consentGiven,
            usageAccessGranted = usageAccessGranted,
            collectionEnabled = collectionEnabled,
            usedMinutes = usedMinutes,
            targetMinutes = safeTargetMinutes,
            sarcastic = sarcastic
        )

        val capsules = if (!setupReady) {
            List(CAPSULE_COUNT) { CapsuleTone.EMPTY }
        } else {
            computeCapsules(usedMinutes = usedMinutes, targetMinutes = safeTargetMinutes)
        }

        val meterDescription = buildMeterDescription(
            setupReady = setupReady,
            usedMinutes = usedMinutes,
            targetMinutes = safeTargetMinutes
        )

        return ScreenTimeWidgetState(
            targetLabel = targetLabel,
            statusText = statusText,
            statusTone = statusTone,
            primaryStatText = primaryStatText,
            subtitleText = subtitleText,
            mindyExpression = expression,
            mindyQuote = quote,
            capsules = capsules,
            meterDescription = meterDescription
        )
    }

    internal fun formatHoursMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 -> "${hours}h ${mins.toString().padStart(2, '0')}m"
            else -> "${mins}m"
        }
    }

    internal fun computeCapsules(usedMinutes: Int, targetMinutes: Int): List<CapsuleTone> {
        if (usedMinutes <= 0 || targetMinutes <= 0) {
            return List(CAPSULE_COUNT) { CapsuleTone.EMPTY }
        }
        val ratio = usedMinutes.toDouble() / targetMinutes.toDouble()
        if (ratio > 1.0) {
            val coralCount = if (ratio >= 1.25) 2 else 1
            return List(CAPSULE_COUNT) { idx ->
                when {
                    idx >= CAPSULE_COUNT - coralCount -> CapsuleTone.CORAL
                    idx >= 8 -> CapsuleTone.LIME
                    else -> CapsuleTone.SAGE
                }
            }
        }
        val filledCount = ceil(ratio * CAPSULE_COUNT).toInt().coerceIn(1, CAPSULE_COUNT)
        return List(CAPSULE_COUNT) { idx ->
            when {
                idx >= filledCount -> CapsuleTone.EMPTY
                idx >= 8 -> CapsuleTone.LIME
                else -> CapsuleTone.SAGE
            }
        }
    }

    internal fun findPeakTimeText(
        sessions: List<AppSession>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        val peakSession = sessions
            .filter { it.durationMs > 0L && it.endTime >= it.startTime }
            .maxByOrNull { it.durationMs }
            ?: return null
        val midpointMs = peakSession.startTime + (peakSession.endTime - peakSession.startTime) / 2L
        val formatted = Instant.ofEpochMilli(midpointMs)
            .atZone(zoneId)
            .format(peakTimeFormatter)
        return "Peak at $formatted"
    }

    private fun buildSubtitle(
        consentGiven: Boolean,
        usageAccessGranted: Boolean,
        collectionEnabled: Boolean,
        usedMinutes: Int,
        sessions: List<AppSession>,
        reelCount: Int,
        unlockCount: Int?,
        zoneId: ZoneId
    ): String {
        if (!consentGiven) return "Open MindScroll to finish setup"
        if (!usageAccessGranted) return "Grant Usage Access to track"
        if (!collectionEnabled && usedMinutes == 0 && sessions.isEmpty()) {
            return "Tracking paused"
        }

        val leftPart = when {
            unlockCount != null && unlockCount > 0 ->
                "$unlockCount ${if (unlockCount == 1) "unlock" else "unlocks"}"
            else ->
                "${sessions.size} ${if (sessions.size == 1) "session" else "sessions"}"
        }

        val rightPart = findPeakTimeText(sessions, zoneId)
            ?: when {
                reelCount > 0 -> "$reelCount ${if (reelCount == 1) "reel" else "reels"}"
                usedMinutes > 0 -> "Watched apps active"
                else -> "Clean slate today"
            }

        return "$leftPart · $rightPart"
    }

    private fun pickExpression(
        setupReady: Boolean,
        collectionEnabled: Boolean,
        usedMinutes: Int,
        targetMinutes: Int
    ): MindyExpression = when {
        !setupReady -> MindyExpression.CURIOUS
        !collectionEnabled -> MindyExpression.SLEEPY
        usedMinutes == 0 -> MindyExpression.PROUD
        usedMinutes > targetMinutes + 30 -> MindyExpression.VERY_SAD
        usedMinutes > targetMinutes -> MindyExpression.SAD
        usedMinutes >= (targetMinutes * 0.85).toInt() -> MindyExpression.UNIMPRESSED
        else -> MindyExpression.HAPPY
    }

    private fun buildMindyQuote(
        consentGiven: Boolean,
        usageAccessGranted: Boolean,
        collectionEnabled: Boolean,
        usedMinutes: Int,
        targetMinutes: Int,
        sarcastic: Boolean
    ): String = when {
        !consentGiven -> "\"Finish setup to track!\""
        !usageAccessGranted -> "\"Need Usage Access.\""
        !collectionEnabled -> if (sarcastic) {
            "\"Off the clock. Wake me up?\""
        } else {
            "\"Paused. Tap to resume.\""
        }
        usedMinutes == 0 -> if (sarcastic) {
            "\"Zero scrolls. Who are you?\""
        } else {
            "\"Clean slate so far!\""
        }
        usedMinutes > targetMinutes -> {
            val over = usedMinutes - targetMinutes
            when {
                over <= 15 && sarcastic -> "\"Just ${over}m over. Wrap up?\""
                over <= 15 -> "\"Just ${over}m over. Wrap up soon?\""
                sarcastic -> "\"${formatHoursMinutes(over)} over. Phone down?\""
                else -> "\"${formatHoursMinutes(over)} over cap. Pause?\""
            }
        }
        usedMinutes == targetMinutes -> "\"At daily cap. Wrap up?\""
        else -> {
            val left = targetMinutes - usedMinutes
            when {
                usedMinutes >= (targetMinutes * 0.85).toInt() ->
                    "\"${formatHoursMinutes(left)} left today. Pace it?\""
                sarcastic -> "\"${formatHoursMinutes(left)} left. Stay sharp!\""
                else -> "\"${formatHoursMinutes(left)} under cap. Nice!\""
            }
        }
    }

    private fun buildMeterDescription(
        setupReady: Boolean,
        usedMinutes: Int,
        targetMinutes: Int
    ): String {
        if (!setupReady) return "Screen time meter unavailable until setup is complete"
        if (usedMinutes > targetMinutes) {
            val over = usedMinutes - targetMinutes
            return "100% target reached plus $over minutes over"
        }
        val pct = ((usedMinutes.toDouble() / targetMinutes.toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
        return "$pct% of daily screen time target used"
    }
}
