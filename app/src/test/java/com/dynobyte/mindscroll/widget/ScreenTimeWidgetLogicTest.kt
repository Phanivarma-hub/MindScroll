package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeWidgetLogicTest {

    @Test
    fun buildState_overCapMatchesStitchReferenceMetricsAndCapsules() {
        val zone = ZoneOffset.UTC
        val peakStart = LocalDateTime.of(2026, 12, 15, 16, 0).toInstant(zone).toEpochMilli()
        val peakEnd = LocalDateTime.of(2026, 12, 15, 16, 30).toInstant(zone).toEpochMilli()
        val sessions = listOf(
            AppSession(
                id = 1,
                packageName = "com.instagram.android",
                startTime = peakStart,
                endTime = peakEnd,
                durationMs = 30L * 60_000L,
                isWatched = true
            )
        )

        val state = ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = 190L * 60_000L,
            targetMinutes = 180,
            sessions = sessions,
            reelCount = 12,
            unlockCount = 42,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true,
            personality = "Supportive",
            humorEnabled = true,
            zoneId = zone
        )

        assertEquals("TARGET 3h 00m", state.targetLabel)
        assertEquals("+10m over cap", state.statusText)
        assertEquals(WidgetStatusTone.CORAL, state.statusTone)
        assertEquals("3h 10m", state.primaryStatText)
        assertEquals("42 unlocks · Peak at 4:15 PM", state.subtitleText)
        assertEquals(MindyExpression.SAD, state.mindyExpression)
        assertEquals("\"Just 10m over. Wrap up soon?\"", state.mindyQuote)
        assertEquals(
            listOf(
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.SAGE,
                CapsuleTone.LIME,
                CapsuleTone.CORAL
            ),
            state.capsules
        )
    }

    @Test
    fun buildState_underCapShowsRemainingTimeAndPartialCapsules() {
        val state = ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = 45L * 60_000L,
            targetMinutes = 90,
            sessions = emptyList(),
            reelCount = 5,
            unlockCount = null,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("TARGET 1h 30m", state.targetLabel)
        assertEquals("45m left", state.statusText)
        assertEquals(WidgetStatusTone.LIME, state.statusTone)
        assertEquals("45m", state.primaryStatText)
        assertEquals("0 sessions · 5 reels", state.subtitleText)
        assertEquals(MindyExpression.HAPPY, state.mindyExpression)
        assertEquals(5, state.capsules.count { it == CapsuleTone.SAGE })
        assertEquals(5, state.capsules.count { it == CapsuleTone.EMPTY })
    }

    @Test
    fun buildState_setupMissingHidesMetricsSafely() {
        val state = ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = 60L * 60_000L,
            targetMinutes = 90,
            sessions = emptyList(),
            reelCount = 0,
            unlockCount = 10,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = false,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("Setup needed", state.statusText)
        assertEquals(WidgetStatusTone.AMBER, state.statusTone)
        assertEquals("—", state.primaryStatText)
        assertEquals("Grant Usage Access to track", state.subtitleText)
        assertEquals(MindyExpression.CURIOUS, state.mindyExpression)
        assertTrue(state.capsules.all { it == CapsuleTone.EMPTY })
    }

    @Test
    fun buildState_pausedWithZeroDataShowsSleepyState() {
        val state = ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = 0L,
            targetMinutes = 90,
            sessions = emptyList(),
            reelCount = 0,
            unlockCount = null,
            consentGiven = true,
            collectionEnabled = false,
            usageAccessGranted = true,
            personality = "Sarcastic",
            humorEnabled = true
        )

        assertEquals("Paused", state.statusText)
        assertEquals(WidgetStatusTone.NEUTRAL, state.statusTone)
        assertEquals("0m", state.primaryStatText)
        assertEquals("Tracking paused", state.subtitleText)
        assertEquals(MindyExpression.SLEEPY, state.mindyExpression)
        assertTrue(state.capsules.all { it == CapsuleTone.EMPTY })
    }

    @Test
    fun buildState_cleanSlateActiveShowsZeroAndEmptyCapsules() {
        val state = ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = 0L,
            targetMinutes = 90,
            sessions = emptyList(),
            reelCount = 0,
            unlockCount = 0,
            consentGiven = true,
            collectionEnabled = true,
            usageAccessGranted = true,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("1h 30m left", state.statusText)
        assertEquals("0m", state.primaryStatText)
        assertEquals("0 sessions · Clean slate today", state.subtitleText)
        assertEquals(MindyExpression.PROUD, state.mindyExpression)
        assertTrue(state.capsules.all { it == CapsuleTone.EMPTY })
    }
}
