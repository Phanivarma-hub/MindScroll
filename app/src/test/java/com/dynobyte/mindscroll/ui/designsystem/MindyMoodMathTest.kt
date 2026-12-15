package com.dynobyte.mindscroll.ui.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class MindyMoodMathTest {

    @Test
    fun computeContinuousMood_matchesAllSpecAnchors() {
        assertEquals(0f, computeContinuousMood(0, 0f), 0.01f)
        assertEquals(25f, computeContinuousMood(5, 0f), 0.01f)
        assertEquals(45f, computeContinuousMood(10, 0f), 0.01f)
        assertEquals(70f, computeContinuousMood(20, 0f), 0.01f)
        assertEquals(90f, computeContinuousMood(30, 0f), 0.01f)
        assertEquals(90f, computeContinuousMood(65, 0f), 0.01f)
    }

    @Test
    fun computeContinuousMood_nudgesUpWithSkipRateAndClampsAt100() {
        val nudged = computeContinuousMood(10, skipRate = 0.5f)
        assertEquals(50f, nudged, 0.01f)
        assertEquals(100f, computeContinuousMood(40, skipRate = 1.5f), 0.01f)
    }

    @Test
    fun pillProgressToNextTen_cyclesInTenthsAndHitsFullOnMultiples() {
        assertEquals(0f, pillProgressToNextTen(0), 0.001f)
        assertEquals(0.1f, pillProgressToNextTen(1), 0.001f)
        assertEquals(0.5f, pillProgressToNextTen(5), 0.001f)
        assertEquals(1f, pillProgressToNextTen(10), 0.001f)
        assertEquals(0.3f, pillProgressToNextTen(13), 0.001f)
        assertEquals(1f, pillProgressToNextTen(20), 0.001f)
    }

    @Test
    fun moodBandFor_classifiesExpectedBands() {
        assertEquals(MindyMoodBand.CHILL, moodBandFor(0f))
        assertEquals(MindyMoodBand.AWARE, moodBandFor(25f))
        assertEquals(MindyMoodBand.WOBBLY, moodBandFor(45f))
        assertEquals(MindyMoodBand.TIRED, moodBandFor(70f))
        assertEquals(MindyMoodBand.OVERWHELMED, moodBandFor(90f))
    }
}
