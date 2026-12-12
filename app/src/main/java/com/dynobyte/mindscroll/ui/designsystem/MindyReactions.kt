package com.dynobyte.mindscroll.ui.designsystem

import com.dynobyte.mindscroll.intelligence.MssBand

/**
 * Short on-screen text reactions and captions for Mindy across consumer screens.
 * Strictly visual/text-only copy — no audio, TTS, or voice features.
 */
object MindyReactions {

    private fun isSarcastic(personality: String, humorEnabled: Boolean): Boolean =
        humorEnabled && personality.equals("Sarcastic", ignoreCase = true)

    private fun isMinimal(personality: String): Boolean =
        personality.equals("Minimal", ignoreCase = true)

    fun homeLine(
        personality: String,
        humorEnabled: Boolean,
        mssScore: Int?,
        mssBand: MssBand,
        usedMinutes: Int,
        targetMinutes: Int,
        lateNightMinutes: Int,
        quickSkipCount: Int,
        collectionEnabled: Boolean,
        setupComplete: Boolean,
        hasAnyTodayData: Boolean
    ): String {
        if (!collectionEnabled) {
            return when {
                isMinimal(personality) -> "Tracking paused."
                isSarcastic(personality, humorEnabled) -> "Off the clock. Wake me when you're brave."
                else -> "Tracking paused — flip it on anytime."
            }
        }
        if (!setupComplete) {
            return when {
                isMinimal(personality) -> "Permissions needed."
                isSarcastic(personality, humorEnabled) -> "I'm blindfolded here — finish setup so I can roast properly."
                else -> "Finish setup so I can read today's sessions."
            }
        }
        if (!hasAnyTodayData) {
            return when {
                isMinimal(personality) -> "No sessions yet today."
                isSarcastic(personality, humorEnabled) -> "Zero scrolls today. Who are you and where's my human?"
                else -> "Clean slate today. Open a watched app to start."
            }
        }
        if (lateNightMinutes >= 30) {
            return when {
                isMinimal(personality) -> "${lateNightMinutes}m past bedtime."
                isSarcastic(personality, humorEnabled) -> "${lateNightMinutes}m past bedtime. Your pillow filed a missing-person report."
                else -> "${lateNightMinutes}m past bedtime — good time to wind down."
            }
        }
        if (quickSkipCount >= 20) {
            return when {
                isMinimal(personality) -> "$quickSkipCount quick-skips."
                isSarcastic(personality, humorEnabled) -> "$quickSkipCount rapid skips. Thumb cardio isn't a sport."
                else -> "$quickSkipCount quick-skips spotted — feed isn't hitting."
            }
        }
        if (usedMinutes > targetMinutes) {
            val over = usedMinutes - targetMinutes
            return when {
                isMinimal(personality) -> "+${over}m over goal."
                isSarcastic(personality, humorEnabled) -> "+${over}m over budget. The algorithm owes you rent."
                else -> "${over}m over cap — zero guilt, pause when ready."
            }
        }
        if (mssScore != null && mssBand == MssBand.CALM && usedMinutes in 1..targetMinutes) {
            val left = (targetMinutes - usedMinutes).coerceAtLeast(0)
            return when {
                isMinimal(personality) -> "${left}m under goal."
                isSarcastic(personality, humorEnabled) -> "Calm score & ${left}m left. Self-control looks weirdly good on you."
                else -> "Cruising under cap with ${left}m left. Nice pace!"
            }
        }
        return when {
            isMinimal(personality) -> "${usedMinutes}m / ${targetMinutes}m today."
            isSarcastic(personality, humorEnabled) -> "${usedMinutes}m in. Still intentional or drifting?"
            else -> "${usedMinutes}m of ${targetMinutes}m used today. Steady rhythm."
        }
    }

    fun pokeCaption(
        personality: String,
        humorEnabled: Boolean,
        expression: MindyExpression,
        tapCount: Int
    ): String {
        val sarcasticPool = listOf(
            "Poke me again and I'm taxing your screen time.",
            "Yes, I'm judging your thumb speed. Respectfully.",
            "Not a fidget spinner — give that thumb a break.",
            "Breaking news: tapping your mascot still counts as screen time."
        )
        val supportivePool = listOf(
            "Checking in beats zoning out!",
            "One slow breath right here feels good.",
            "Proud of you for staying aware today.",
            "Small pauses beat big regrets."
        )
        val minimalPool = listOf(
            "Mood: ${expression.name.lowercase().replace('_', ' ')}.",
            "100% on-device tracking.",
            "Tap Trends for hourly detail."
        )
        return when {
            isMinimal(personality) -> minimalPool[tapCount % minimalPool.size]
            isSarcastic(personality, humorEnabled) -> sarcasticPool[tapCount % sarcasticPool.size]
            else -> supportivePool[tapCount % supportivePool.size]
        }
    }

    fun trendsPeakLine(
        personality: String,
        humorEnabled: Boolean,
        peakLabel: String,
        peakMinutes: Int
    ): String = when {
        peakMinutes <= 0 -> if (isSarcastic(personality, humorEnabled)) {
            "Flatline on the curve. Suspiciously disciplined."
        } else {
            "No peak window logged yet."
        }
        isMinimal(personality) -> "Peak: $peakLabel (${peakMinutes}m)."
        isSarcastic(personality, humorEnabled) -> "$peakLabel hit ${peakMinutes}m — prime doomscroll habitat."
        else -> "Peak window was $peakLabel (${peakMinutes}m)."
    }

    fun goalSliderLine(
        personality: String,
        humorEnabled: Boolean,
        targetMinutes: Int
    ): String = when {
        targetMinutes <= 45 -> if (isSarcastic(personality, humorEnabled)) {
            "Monk mode? Bold. Let's see if it survives Friday."
        } else {
            "Sharp focus! Every saved minute adds up."
        }
        targetMinutes <= 120 -> if (isSarcastic(personality, humorEnabled)) {
            "Not heroic, not tragic — solid middle ground."
        } else {
            "Balanced target! Sustainable beats strict."
        }
        targetMinutes <= 210 -> if (isSarcastic(personality, humorEnabled)) {
            "Giving yourself a pretty generous runway there."
        } else {
            "Roomy target — steady progress still counts."
        }
        else -> if (isSarcastic(personality, humorEnabled)) {
            "At this point the feed is a part-time job."
        } else {
            "Start honest; tighten anytime you want."
        }
    }

    fun sessionVerdictLine(
        personality: String,
        humorEnabled: Boolean,
        reelCount: Int,
        quickSkipCount: Int,
        durationMinutes: Int,
        isLateNight: Boolean
    ): String = when {
        isLateNight -> if (isSarcastic(personality, humorEnabled)) {
            "Past-bedtime scroll marathon. Future-you already wants a nap."
        } else {
            "Late-night session logged — winding down earlier helps sleep."
        }
        quickSkipCount >= 5 -> if (isSarcastic(personality, humorEnabled)) {
            "$quickSkipCount reels skipped in seconds. Your thumb was on autopilot."
        } else {
            "$quickSkipCount quick-skips here — easy sign the feed wasn't worth it."
        }
        reelCount >= 15 -> if (isSarcastic(personality, humorEnabled)) {
            "$reelCount reels in ${durationMinutes}m. Hope at least two were funny."
        } else {
            "$reelCount reels watched across ${durationMinutes}m."
        }
        else -> if (isMinimal(personality)) {
            "${durationMinutes}m · $reelCount reels."
        } else {
            "Short, contained session (${durationMinutes}m)."
        }
    }

    fun profileMoodReason(
        expression: MindyExpression,
        mssScore: Int?,
        lateNightMinutes: Int,
        quickSkipCount: Int,
        usedMinutes: Int,
        targetMinutes: Int,
        collectionEnabled: Boolean
    ): String = when {
        !collectionEnabled -> "I'm resting because local capture is paused."
        lateNightMinutes >= 30 -> "Drained face: ${lateNightMinutes}m logged past bedtime today."
        quickSkipCount >= 20 -> "Shocked face: $quickSkipCount rapid reel skips today."
        usedMinutes > targetMinutes -> "Over today's ${targetMinutes}m target by ${usedMinutes - targetMinutes}m."
        mssScore != null && mssScore <= 15 -> "Calm score ($mssScore) and steady pacing got me hyped!"
        expression == MindyExpression.CURIOUS -> "Still reading today's pattern (MSS ${mssScore ?: "pending"})."
        else -> "Balanced day so far (${usedMinutes}m / ${targetMinutes}m)."
    }
}
