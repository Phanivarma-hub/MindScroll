package com.dynobyte.mindscroll.widget

import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelCounterWidgetLogicTest {

    private fun fakeReel(id: Long, dwellMs: Long, dwellClass: String): ReelView = ReelView(
        id = id,
        packageName = "com.instagram.android",
        reelKey = "author$id|100",
        author = "author$id",
        startEpoch = 1_000L * id,
        endEpoch = 1_000L * id + dwellMs,
        dwellMs = dwellMs,
        dwellClass = dwellClass,
        likeCountText = "100",
        indexAtStart = id.toInt(),
        direction = "FORWARD",
        commentsOpen = false,
        reelSessionId = 1L,
        reelId = id
    )

    @Test
    fun buildState_34ClipsMatchesStitchReferenceAndDots() {
        // 34 clips totaling 26 minutes (8 quick skips + 26 watches)
        val reels = (1..34).map { idx ->
            if (idx <= 8) {
                fakeReel(idx.toLong(), dwellMs = 2_000L, dwellClass = DwellClasses.SKIP)
            } else {
                fakeReel(idx.toLong(), dwellMs = 59_385L, dwellClass = DwellClasses.WATCH)
            }
        }

        val state = ReelCounterWidgetLogic.buildState(
            todayReels = reels,
            consentGiven = true,
            collectionEnabled = true,
            accessibilityEnabled = true,
            personality = "Sarcastic",
            humorEnabled = true
        )

        assertEquals("~26m loop", state.loopLabel)
        assertEquals("34", state.countText)
        assertEquals("clips watched", state.clipsLabel)
        assertEquals("today · 8 quick skips", state.subtitleText)
        assertEquals("Cap: 40 clips", state.capLabel)
        assertEquals(MindyExpression.SAD, state.mindyExpression)
        assertEquals("\"34 clips deep. Thumb tired yet?\"", state.mindyQuote)
        assertEquals(
            listOf(
                ReelDotTone.DARK,
                ReelDotTone.DARK,
                ReelDotTone.DARK,
                ReelDotTone.CREAM,
                ReelDotTone.LIME
            ),
            state.dots
        )
    }

    @Test
    fun buildState_atOrOverCapFillsAllDotsAndShowsVerySadMindy() {
        val reels = (1..42).map { idx ->
            fakeReel(idx.toLong(), dwellMs = 15_000L, dwellClass = DwellClasses.WATCH)
        }

        val state = ReelCounterWidgetLogic.buildState(
            todayReels = reels,
            consentGiven = true,
            collectionEnabled = true,
            accessibilityEnabled = true,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("42", state.countText)
        assertEquals(MindyExpression.VERY_SAD, state.mindyExpression)
        assertTrue(state.dots.all { it == ReelDotTone.DARK })
    }

    @Test
    fun buildState_accessibilityMissingHidesCountSafely() {
        val reels = listOf(fakeReel(1L, dwellMs = 10_000L, dwellClass = DwellClasses.WATCH))

        val state = ReelCounterWidgetLogic.buildState(
            todayReels = reels,
            consentGiven = true,
            collectionEnabled = true,
            accessibilityEnabled = false,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("Setup needed", state.loopLabel)
        assertEquals("—", state.countText)
        assertEquals("grant accessibility", state.subtitleText)
        assertEquals(MindyExpression.CURIOUS, state.mindyExpression)
        assertTrue(state.dots.all { it == ReelDotTone.LIME })
    }

    @Test
    fun buildState_pausedWithZeroReelsShowsSleepyState() {
        val state = ReelCounterWidgetLogic.buildState(
            todayReels = emptyList(),
            consentGiven = true,
            collectionEnabled = false,
            accessibilityEnabled = true,
            personality = "Supportive",
            humorEnabled = true
        )

        assertEquals("Paused", state.loopLabel)
        assertEquals("0", state.countText)
        assertEquals("tracking paused", state.subtitleText)
        assertEquals(MindyExpression.SLEEPY, state.mindyExpression)
        assertTrue(state.dots.all { it == ReelDotTone.LIME })
    }
}
