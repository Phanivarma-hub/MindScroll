package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import kotlin.math.roundToInt

enum class ReelDotTone {
    DARK,
    CREAM,
    LIME
}

data class ReelCounterWidgetState(
    val loopLabel: String,
    val countText: String,
    val clipsLabel: String,
    val subtitleText: String,
    val dots: List<ReelDotTone>,
    val capLabel: String,
    val mindyQuote: String,
    val mindyExpression: MindyExpression,
    val dotsDescription: String
)

object ReelCounterWidgetLogic {
    const val DAILY_REEL_CAP = 40
    const val DOT_COUNT = 5

    /**
     * Builds the immutable 4x2 Reel Counter widget state from today's [ReelView] rows
     * and accessibility/consent readiness.
     */
    fun buildState(
        todayReels: List<ReelView>,
        consentGiven: Boolean,
        collectionEnabled: Boolean,
        accessibilityEnabled: Boolean,
        personality: String,
        humorEnabled: Boolean
    ): ReelCounterWidgetState {
        val setupReady = consentGiven && accessibilityEnabled
        val reelCount = todayReels.size
        val quickSkipCount = todayReels.count { it.dwellClass == DwellClasses.SKIP }
        val totalDwellMs = todayReels.sumOf { it.dwellMs.coerceAtLeast(0L) }
        val totalDwellMinutes = (totalDwellMs / 60_000.0).roundToInt().coerceAtLeast(0)
        val sarcastic = humorEnabled && personality.equals("Sarcastic", ignoreCase = true)

        val loopLabel = when {
            !setupReady -> "Setup needed"
            !collectionEnabled && reelCount == 0 -> "Paused"
            else -> "~${totalDwellMinutes}m loop"
        }

        val countText = if (setupReady) reelCount.toString() else "—"

        val clipsLabel = if (setupReady && reelCount == 1) {
            "clip watched"
        } else {
            "clips watched"
        }

        val subtitleText = when {
            !consentGiven -> "finish onboarding"
            !accessibilityEnabled -> "grant accessibility"
            !collectionEnabled && reelCount == 0 -> "tracking paused"
            reelCount == 0 -> "today · clean slate"
            quickSkipCount > 0 -> "today · $quickSkipCount quick skips"
            else -> "today · watched apps"
        }

        val dots = if (!setupReady) {
            List(DOT_COUNT) { ReelDotTone.LIME }
        } else {
            computeDots(reelCount = reelCount, cap = DAILY_REEL_CAP)
        }

        val expression = when {
            !setupReady -> MindyExpression.CURIOUS
            !collectionEnabled && reelCount == 0 -> MindyExpression.SLEEPY
            reelCount == 0 -> MindyExpression.PROUD
            reelCount >= DAILY_REEL_CAP -> MindyExpression.VERY_SAD
            reelCount >= 30 -> MindyExpression.SAD
            reelCount >= 15 -> MindyExpression.UNIMPRESSED
            else -> MindyExpression.HAPPY
        }

        val quote = buildMindyQuote(
            consentGiven = consentGiven,
            accessibilityEnabled = accessibilityEnabled,
            collectionEnabled = collectionEnabled,
            reelCount = reelCount,
            cap = DAILY_REEL_CAP,
            sarcastic = sarcastic
        )

        val dotsDescription = if (!setupReady) {
            "Reel counter unavailable until accessibility setup is complete"
        } else {
            "$reelCount of $DAILY_REEL_CAP daily clips watched"
        }

        return ReelCounterWidgetState(
            loopLabel = loopLabel,
            countText = countText,
            clipsLabel = clipsLabel,
            subtitleText = subtitleText,
            dots = dots,
            capLabel = "Cap: $DAILY_REEL_CAP clips",
            mindyQuote = quote,
            mindyExpression = expression,
            dotsDescription = dotsDescription
        )
    }

    internal fun computeDots(reelCount: Int, cap: Int = DAILY_REEL_CAP): List<ReelDotTone> {
        if (reelCount <= 0 || cap <= 0) return List(DOT_COUNT) { ReelDotTone.LIME }
        if (reelCount >= cap) return List(DOT_COUNT) { ReelDotTone.DARK }

        val activeIndex = ((reelCount * (DOT_COUNT - 1)) / cap).coerceIn(0, DOT_COUNT - 1)
        return List(DOT_COUNT) { idx ->
            when {
                idx < activeIndex -> ReelDotTone.DARK
                idx == activeIndex -> ReelDotTone.CREAM
                else -> ReelDotTone.LIME
            }
        }
    }

    private fun buildMindyQuote(
        consentGiven: Boolean,
        accessibilityEnabled: Boolean,
        collectionEnabled: Boolean,
        reelCount: Int,
        cap: Int,
        sarcastic: Boolean
    ): String = when {
        !consentGiven -> "\"Tap to finish setup!\""
        !accessibilityEnabled -> "\"Enable Accessibility to count clips.\""
        !collectionEnabled && reelCount == 0 -> "\"Paused. Ready when you are.\""
        reelCount == 0 -> if (sarcastic) {
            "\"Zero clips. Is your thumb okay?\""
        } else {
            "\"Zero clips today. Nice!\""
        }
        reelCount >= cap -> if (sarcastic) {
            "\"$reelCount clips. Hit the brakes!\""
        } else {
            "\"$reelCount clips. Ready for a break?\""
        }
        reelCount >= 30 -> if (sarcastic) {
            "\"$reelCount clips deep. Thumb tired yet?\""
        } else {
            "\"$reelCount clips deep. Wrap up soon?\""
        }
        reelCount >= 15 -> if (sarcastic) {
            "\"$reelCount clips in. Still intentional?\""
        } else {
            "\"$reelCount clips today. Pace it?\""
        }
        else -> "\"$reelCount ${if (reelCount == 1) "clip" else "clips"} today. Light pace!\""
    }
}
