package com.dynobyte.mindscroll.ui.designsystem

import kotlin.math.roundToInt

enum class MindyMoodBand {
    CHILL,
    AWARE,
    WOBBLY,
    TIRED,
    OVERWHELMED
}

/**
 * Computes continuous Mindy mood (0f..100f) using the spec anchors:
 * 0 -> 0, 5 -> 25, 10 -> 45, 20 -> 70, 30+ -> 90, nudged up by session skip rate.
 */
fun computeContinuousMood(reelCount: Int, skipRate: Float = 0f): Float {
    val c = reelCount.coerceAtLeast(0).toFloat()
    val base = when {
        c <= 0f -> 0f
        c < 5f -> lerp(0f, 25f, c / 5f)
        c < 10f -> lerp(25f, 45f, (c - 5f) / 5f)
        c < 20f -> lerp(45f, 70f, (c - 10f) / 10f)
        c < 30f -> lerp(70f, 90f, (c - 20f) / 10f)
        else -> 90f
    }
    val nudge = skipRate.coerceIn(0f, 1f) * 10f
    return (base + nudge).coerceIn(0f, 100f)
}

fun moodBandFor(mood: Float): MindyMoodBand = when {
    mood < 20f -> MindyMoodBand.CHILL
    mood < 40f -> MindyMoodBand.AWARE
    mood < 60f -> MindyMoodBand.WOBBLY
    mood < 85f -> MindyMoodBand.TIRED
    else -> MindyMoodBand.OVERWHELMED
}

/**
 * Single source of truth mapping effective daily reel count and session skip rate
 * to Mindy's discrete mood band (shared by the floating pill and the dynamic launcher icon).
 */
fun computeMoodBand(effectiveReelCount: Int, skipRate: Float = 0f): MindyMoodBand =
    moodBandFor(computeContinuousMood(effectiveReelCount, skipRate))

/**
 * Progress (0f..1f) toward the next multiple-of-10 reel break threshold.
 * Returns 1f on exact multiples >= 10 so the pill ring fills completely on handoff.
 */
fun pillProgressToNextTen(reelCount: Int): Float {
    val c = reelCount.coerceAtLeast(0)
    if (c == 0) return 0f
    val mod = c % 10
    return if (mod == 0) 1f else mod / 10f
}

fun personaCodeFor(personality: String): Int = when {
    personality.equals("Sarcastic", ignoreCase = true) -> 1
    personality.equals("Minimal", ignoreCase = true) -> 2
    else -> 0
}

fun isMinimalTone(personality: String): Boolean =
    personality.equals("Minimal", ignoreCase = true)

fun formatPillDuration(elapsedMs: Long): String {
    val totalMin = (elapsedMs.coerceAtLeast(0L) / 60_000f).roundToInt()
    return "${totalMin}m"
}

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)
