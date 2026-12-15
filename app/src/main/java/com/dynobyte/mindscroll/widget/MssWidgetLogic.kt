package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression

enum class MssStatusTone {
    LIME,
    AMBER,
    CORAL,
    NEUTRAL
}

data class MssWidgetState(
    val statusText: String,
    val statusTone: MssStatusTone,
    val scoreText: String,
    val subLabelText: String,
    val scoreProgress: Int?,
    val ringTone: MssStatusTone,
    val mindyExpression: MindyExpression,
    val captionText: String,
    val ringDescription: String
)

object MssWidgetLogic {

    /**
     * Builds the immutable 2x2 MindScroll Score widget state from [MssResult] and readiness flags.
     */
    fun buildState(
        mss: MssResult,
        lateNightDurationMs: Long,
        consentGiven: Boolean,
        collectionEnabled: Boolean,
        usageAccessGranted: Boolean
    ): MssWidgetState {
        val setupReady = consentGiven && usageAccessGranted
        val score = if (setupReady) mss.score else null
        val band = if (setupReady) mss.band else MssBand.UNAVAILABLE
        val lateNightMinutes = (lateNightDurationMs.coerceAtLeast(0L) / 60_000L).toInt()

        val (statusText, statusTone) = when {
            !setupReady -> "Setup" to MssStatusTone.AMBER
            !collectionEnabled && score == null -> "Paused" to MssStatusTone.NEUTRAL
            band == MssBand.CALM -> "Calm" to MssStatusTone.LIME
            band == MssBand.MODERATE -> "Moderate" to MssStatusTone.AMBER
            band == MssBand.HIGH -> "High drift" to MssStatusTone.CORAL
            else -> "No data" to MssStatusTone.NEUTRAL
        }

        val scoreText = score?.toString() ?: "—"

        val subLabelText = when {
            !setupReady -> "setup needed"
            !collectionEnabled && score == null -> "paused"
            score == null -> "no data yet"
            else -> "out of 100"
        }

        val ringTone = when (band) {
            MssBand.CALM -> MssStatusTone.LIME
            MssBand.MODERATE -> MssStatusTone.AMBER
            MssBand.HIGH -> MssStatusTone.CORAL
            MssBand.UNAVAILABLE -> MssStatusTone.NEUTRAL
        }

        val expression = when {
            !setupReady -> MindyExpression.CURIOUS
            !collectionEnabled && score == null -> MindyExpression.SLEEPY
            score == null -> MindyExpression.PROUD
            band == MssBand.CALM -> MindyExpression.HAPPY
            band == MssBand.MODERATE -> MindyExpression.UNIMPRESSED
            (score >= 82) -> MindyExpression.SHOCKED
            else -> MindyExpression.SAD
        }

        val captionText = buildCaption(
            consentGiven = consentGiven,
            usageAccessGranted = usageAccessGranted,
            collectionEnabled = collectionEnabled,
            score = score,
            band = band,
            isEstimate = mss.isEstimate,
            lateNightMinutes = lateNightMinutes
        )

        val ringDescription = if (score != null) {
            "Mindless Scroll Score $score out of 100, ${band.label}"
        } else {
            "Mindless Scroll Score unavailable: $captionText"
        }

        return MssWidgetState(
            statusText = statusText,
            statusTone = statusTone,
            scoreText = scoreText,
            subLabelText = subLabelText,
            scoreProgress = score,
            ringTone = ringTone,
            mindyExpression = expression,
            captionText = captionText,
            ringDescription = ringDescription
        )
    }

    private fun buildCaption(
        consentGiven: Boolean,
        usageAccessGranted: Boolean,
        collectionEnabled: Boolean,
        score: Int?,
        band: MssBand,
        isEstimate: Boolean,
        lateNightMinutes: Int
    ): String = when {
        !consentGiven -> "Open app to finish setup"
        !usageAccessGranted -> "Grant Usage Access"
        !collectionEnabled && score == null -> "Tracking paused"
        score == null -> "Open a watched app to start"
        band == MssBand.CALM -> if (isEstimate) "Steady pace · Estimate" else "Steady pace"
        band == MssBand.MODERATE -> when {
            lateNightMinutes >= 15 -> "Late-night drift"
            isEstimate -> "Pace picking up · Estimate"
            else -> "Pace picking up"
        }
        band == MssBand.HIGH -> when {
            lateNightMinutes >= 15 -> "Late-night spiral"
            else -> "Rapid scroll drift"
        }
        else -> "Open a watched app to start"
    }
}
