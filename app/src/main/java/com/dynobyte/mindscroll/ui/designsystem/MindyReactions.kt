package com.dynobyte.mindscroll.ui.designsystem

import com.dynobyte.mindscroll.decide.HomeCopyState
import com.dynobyte.mindscroll.decide.MindyCopyCatalog
import com.dynobyte.mindscroll.intelligence.MssBand
import java.time.LocalTime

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
        language: String,
        personality: String,
        humorEnabled: Boolean,
        setupComplete: Boolean,
        hasAnyTodayData: Boolean,
        usedMs: Long,
        targetMs: Long,
        lateNightHasData: Boolean,
        streakDays: Int,
        yesterdayMs: Long,
        reelCount: Int,
        displayName: String,
        currentHour: Int = LocalTime.now().hour,
        nowEpochMs: Long = System.currentTimeMillis()
    ): String {
        val state = MindyCopyCatalog.resolveHomeState(
            setupComplete = setupComplete,
            hasAnyTodayData = hasAnyTodayData,
            usedMs = usedMs,
            targetMs = targetMs,
            lateNightHasData = lateNightHasData,
            streakDays = streakDays,
            yesterdayMs = yesterdayMs,
            currentHour = currentHour
        )
        val countValue = if (state == HomeCopyState.STREAK_3_PLUS) streakDays else reelCount
        return MindyCopyCatalog.homeLine(
            state = state,
            language = language,
            personality = personality,
            humorEnabled = humorEnabled,
            countValue = countValue,
            displayName = displayName,
            timeLabel = MindyCopyCatalog.formatClockTime(nowEpochMs)
        )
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
