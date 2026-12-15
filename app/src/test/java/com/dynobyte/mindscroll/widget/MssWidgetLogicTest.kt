package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MssWidgetLogicTest {

    @Test
    fun buildState_calmEstimateMapsLimeRingAndSteadyCaption() {
        val state = MssWidgetLogic.buildState(
            mss = MssResult(score = 24, band = MssBand.CALM, isEstimate = true),
            lateNightDurationMs = 0L,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true
        )

        assertEquals("Calm", state.statusText)
        assertEquals(MssStatusTone.LIME, state.statusTone)
        assertEquals("24", state.scoreText)
        assertEquals("out of 100", state.subLabelText)
        assertEquals(24, state.scoreProgress)
        assertEquals(MssStatusTone.LIME, state.ringTone)
        assertEquals(MindyExpression.HAPPY, state.mindyExpression)
        assertEquals("Steady pace · Estimate", state.captionText)
    }

    @Test
    fun buildState_highDriftWithLateNightShowsSpiralCaptionAndShockedMindy() {
        val state = MssWidgetLogic.buildState(
            mss = MssResult(score = 84, band = MssBand.HIGH, isEstimate = false),
            lateNightDurationMs = 25L * 60_000L,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true
        )

        assertEquals("High drift", state.statusText)
        assertEquals(MssStatusTone.CORAL, state.statusTone)
        assertEquals("84", state.scoreText)
        assertEquals(MssStatusTone.CORAL, state.ringTone)
        assertEquals(MindyExpression.SHOCKED, state.mindyExpression)
        assertEquals("Late-night spiral", state.captionText)
    }

    @Test
    fun buildState_moderateNoLateNightUsesAmberAndPaceCaption() {
        val state = MssWidgetLogic.buildState(
            mss = MssResult(score = 52, band = MssBand.MODERATE, isEstimate = false),
            lateNightDurationMs = 0L,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true
        )

        assertEquals("Moderate", state.statusText)
        assertEquals(MssStatusTone.AMBER, state.statusTone)
        assertEquals(MindyExpression.UNIMPRESSED, state.mindyExpression)
        assertEquals("Pace picking up", state.captionText)
    }

    @Test
    fun buildState_missingUsageAccessHidesScoreSafely() {
        val state = MssWidgetLogic.buildState(
            mss = MssResult(score = 40, band = MssBand.MODERATE, isEstimate = false),
            lateNightDurationMs = 0L,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = false
        )

        assertEquals("Setup", state.statusText)
        assertEquals(MssStatusTone.AMBER, state.statusTone)
        assertEquals("—", state.scoreText)
        assertEquals("setup needed", state.subLabelText)
        assertNull(state.scoreProgress)
        assertEquals(MindyExpression.CURIOUS, state.mindyExpression)
        assertEquals("Grant Usage Access", state.captionText)
    }

    @Test
    fun buildState_pausedWithNoScoreShowsSleepyPausedState() {
        val state = MssWidgetLogic.buildState(
            mss = MssResult(score = null, band = MssBand.UNAVAILABLE, isEstimate = true),
            lateNightDurationMs = 0L,
            consentGiven = true,
            collectionEnabled = false,
            usageAccessGranted = true
        )

        assertEquals("Paused", state.statusText)
        assertEquals(MssStatusTone.NEUTRAL, state.statusTone)
        assertEquals("—", state.scoreText)
        assertEquals("paused", state.subLabelText)
        assertNull(state.scoreProgress)
        assertEquals(MindyExpression.SLEEPY, state.mindyExpression)
        assertEquals("Tracking paused", state.captionText)
    }
}
