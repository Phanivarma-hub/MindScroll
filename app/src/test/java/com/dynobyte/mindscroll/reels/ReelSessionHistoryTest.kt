package com.dynobyte.mindscroll.reels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelSessionHistoryTest {

    @Test
    fun inferScrollDirection_prefersAdapterIndicesThenScrollDeltaThenFallback() {
        assertEquals(
            ReelDirection.BACK,
            inferScrollDirection(
                fromIndex = 2,
                prevFromIndex = 3,
                toIndex = 2,
                prevToIndex = 3,
                scrollDeltaY = 120f
            )
        )
        assertEquals(
            ReelDirection.FORWARD,
            inferScrollDirection(
                fromIndex = 3,
                prevFromIndex = 2,
                toIndex = 4,
                prevToIndex = 3,
                scrollDeltaY = -50f
            )
        )
        assertEquals(
            ReelDirection.BACK,
            inferScrollDirection(
                fromIndex = 1,
                prevFromIndex = 2,
                toIndex = null,
                prevToIndex = null,
                scrollDeltaY = 100f
            )
        )
        assertEquals(
            ReelDirection.BACK,
            inferScrollDirection(
                fromIndex = null,
                prevFromIndex = null,
                toIndex = null,
                prevToIndex = null,
                scrollDeltaY = -420f
            )
        )
        assertEquals(
            ReelDirection.FORWARD,
            inferScrollDirection(
                fromIndex = null,
                prevFromIndex = null,
                toIndex = null,
                prevToIndex = null,
                scrollDeltaY = 420f
            )
        )
        assertEquals(
            ReelDirection.BACK,
            inferScrollDirection(
                fromIndex = null,
                prevFromIndex = null,
                toIndex = null,
                prevToIndex = null,
                scrollDeltaY = 0f,
                fallback = ReelDirection.BACK
            )
        )
    }

    @Test
    fun visitedReelHistory_tracksBackAndReAdvanceWithoutDoubleCounting() {
        val history = VisitedReelHistory()
        var uniqueCount = 0

        fun visit(key: String, author: String, likes: String, index: Int?, dir: ReelDirection) {
            val revisit = history.isRevisit(key, author, likes, index, dir)
            history.record(key, author, likes, index)
            if (!revisit) uniqueCount++
        }

        visit("alice|10", "alice", "10", 0, ReelDirection.FORWARD)
        visit("bob|20", "bob", "20", 1, ReelDirection.FORWARD)
        visit("carol|30", "carol", "30", 2, ReelDirection.FORWARD)
        visit("dave|40", "dave", "40", 3, ReelDirection.FORWARD)
        assertEquals(4, uniqueCount)

        // Scroll back to carol (even with like count jumped) and bob
        visit("carol|35", "carol", "35", 2, ReelDirection.BACK)
        visit("bob|20", "bob", "20", 1, ReelDirection.BACK)
        assertEquals(4, uniqueCount)

        // Scroll forward again past visited reels carol -> dave
        visit("carol|35", "carol", "35", 2, ReelDirection.FORWARD)
        visit("dave|44", "dave", "44", 3, ReelDirection.FORWARD)
        assertEquals(4, uniqueCount)

        // Advance past frontier to new reel eve
        visit("eve|50", "eve", "50", 4, ReelDirection.FORWARD)
        assertEquals(5, uniqueCount)
    }

    @Test
    fun visitedReelHistory_handlesNullIndexWithLikeJitterAndStuckConstantIndex() {
        val history = VisitedReelHistory()

        // Null-index flow (e.g., delayed window check without adapter index)
        history.record("alice|100", "alice", "100", null)
        history.record("bob|200", "bob", "200", null)
        assertTrue(history.isRevisit("alice|101", "alice", "101", null, ReelDirection.FORWARD))
        assertFalse(history.isRevisit("carol|300", "carol", "300", null, ReelDirection.FORWARD))

        // Stuck constant index = 1 across different unseen authors must still count as new
        history.clear()
        history.record("alice|10", "alice", "10", 1)
        assertFalse(history.isRevisit("bob|20", "bob", "20", 1, ReelDirection.FORWARD))
        history.record("bob|20", "bob", "20", 1)
        assertTrue(history.isRevisit("alice|10", "alice", "10", 1, ReelDirection.FORWARD))
    }

    @Test
    fun genericFeedCursor_tracksBackReAdvanceFlingCoalescingAndZeroDelta() {
        val cursor = GenericFeedCursor(coalesceWindowMs = 280L)
        cursor.onEnter(toIndex = 0, fromIndex = 0, eventElapsed = 1_000L, fromScroll = false)

        // Immediate forward scroll shortly after non-scroll entry must not be swallowed
        val s1 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 400f, eventElapsed = 1_120L)
        assertTrue(s1.accepted)
        assertFalse(s1.isRevisit)
        assertEquals(ReelDirection.FORWARD, s1.direction)
        assertEquals(1, s1.position)

        // Fling settle tail within 280 ms without index advance is coalesced
        val flingTail = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 90f, eventElapsed = 1_240L)
        assertFalse(flingTail.accepted)

        // Explicit zero-delta event without index change is ignored
        val zeroNoise = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 0f, eventElapsed = 1_600L)
        assertFalse(zeroNoise.accepted)

        // Legitimate next scroll after coalesce window counts
        val s2 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 450f, eventElapsed = 1_650L)
        assertTrue(s2.accepted)
        assertFalse(s2.isRevisit)
        assertEquals(2, s2.position)

        // Scroll back twice -> revisits, position moves 2 -> 1 -> 0
        val back1 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = -420f, eventElapsed = 2_100L)
        assertTrue(back1.accepted)
        assertTrue(back1.isRevisit)
        assertEquals(ReelDirection.BACK, back1.direction)
        assertEquals(1, back1.position)

        val back2 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = -420f, eventElapsed = 2_600L)
        assertTrue(back2.accepted)
        assertTrue(back2.isRevisit)
        assertEquals(0, back2.position)

        // Re-advance 0 -> 1 -> 2 stay revisits; 2 -> 3 is a new Short
        val fwd1 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 400f, eventElapsed = 3_100L)
        assertTrue(fwd1.accepted && fwd1.isRevisit && fwd1.position == 1)

        val fwd2 = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 400f, eventElapsed = 3_600L)
        assertTrue(fwd2.accepted && fwd2.isRevisit && fwd2.position == 2)

        val fwdNew = cursor.onScroll(toIndex = null, fromIndex = null, scrollDeltaY = 400f, eventElapsed = 4_100L)
        assertTrue(fwdNew.accepted)
        assertFalse(fwdNew.isRevisit)
        assertEquals(3, fwdNew.position)
    }

    @Test
    fun genericFeedCursor_midFeedEntryAndZeroDeltaWithIndexMoveAndReset() {
        val cursor = GenericFeedCursor(coalesceWindowMs = 280L)
        cursor.onEnter(toIndex = 3, fromIndex = 3, eventElapsed = 1_000L, fromScroll = false)

        // Even with scrollDeltaY == 0f, real adapter index change is accepted
        val back = cursor.onScroll(toIndex = 2, fromIndex = 2, scrollDeltaY = 0f, eventElapsed = 1_100L)
        assertTrue(back.accepted && back.isRevisit)
        assertEquals(ReelDirection.BACK, back.direction)
        assertEquals(2, back.position)

        // Advancing immediately within 280 ms WITH index move is accepted; still revisit at pos=3
        val reAdvance = cursor.onScroll(toIndex = 3, fromIndex = 3, scrollDeltaY = 0f, eventElapsed = 1_200L)
        assertTrue(reAdvance.accepted && reAdvance.isRevisit)
        assertEquals(ReelDirection.FORWARD, reAdvance.direction)
        assertEquals(3, reAdvance.position)

        val newShort = cursor.onScroll(toIndex = 4, fromIndex = 4, scrollDeltaY = 0f, eventElapsed = 1_300L)
        assertTrue(newShort.accepted && !newShort.isRevisit)
        assertEquals(4, newShort.position)

        cursor.reset()
        val afterReset = cursor.onScroll(toIndex = 0, fromIndex = 0, scrollDeltaY = 300f, eventElapsed = 5_000L)
        assertTrue(afterReset.accepted && !afterReset.isRevisit)
        assertEquals(0, afterReset.position)
    }

    @Test
    fun likeCountParsingAndHydration_handlesSuffixesAndBlankTransitions() {
        assertEquals(12_300L, parseLikeCountValue("12.3K"))
        assertEquals(1_200_000L, parseLikeCountValue("1.2M"))
        assertTrue(isLikeCountWithinJitter("alice", "12.3K", "alice", "12.4K"))
        assertFalse(isLikeCountWithinJitter("alice", "12.3K", "alice", "12.9K"))
        assertTrue(isSameAuthorLikeHydrationOrJitter("alice", "", "alice", "4,521"))
        assertFalse(isSameAuthorLikeHydrationOrJitter("alice", "", "bob", "4,521"))
    }

    @Test
    fun visitedReelHistory_preventsPeekDoubleCountAndTracksSkippedIndices() {
        val history = VisitedReelHistory()
        history.record("alice|100", "alice", "100", 5)

        // Viewport peek bumps toIndex 5 -> 6 while same reel (or +-1 like jitter) stays on screen
        assertTrue(history.isRevisit("alice|100", "alice", "100", 6, ReelDirection.FORWARD))
        assertTrue(history.isRevisit("alice|101", "alice", "101", 6, ReelDirection.FORWARD))

        // Fast fling skipped indices 6 and 7, landing on dave at 8
        history.recordSkippedIndex(6)
        history.recordSkippedIndex(7)
        assertFalse(history.isRevisit("dave|400", "dave", "400", 8, ReelDirection.FORWARD))
        history.record("dave|400", "dave", "400", 8)

        // Scrolling back to skipped index 6 or 7 is recognized as a revisit
        assertTrue(history.isRevisit("carol|300", "carol", "300", 7, ReelDirection.BACK))
        assertTrue(history.isRevisit("carol|300", "carol", "300", 7, ReelDirection.FORWARD))

        // Unseen author/key after an adapter reset below frontier (not skipped) still counts as new
        assertFalse(history.isRevisit("erin|500", "erin", "500", 2, ReelDirection.FORWARD))
    }

    @Test
    fun genericFeedCursor_deduplicatesSettlePairsBridgesFastFlingsAndIgnoresMicroScrolls() {
        val cursor = GenericFeedCursor(coalesceWindowMs = 280L)
        cursor.onEnter(toIndex = 5, fromIndex = 5, eventElapsed = 1_000L, fromScroll = false)

        // Single forward swipe: scroll-start (5, 6) counts once; settle (6, 6) and tail noise do not
        val s1 = cursor.onScroll(toIndex = 6, fromIndex = 5, scrollDeltaY = 420f, eventElapsed = 1_100L)
        assertTrue(s1.accepted && !s1.isRevisit && s1.steps == 1 && s1.position == 6)

        val settle1 = cursor.onScroll(toIndex = 6, fromIndex = 6, scrollDeltaY = 260f, eventElapsed = 1_220L)
        assertFalse(settle1.accepted)

        val postSettleNoise = cursor.onScroll(toIndex = 6, fromIndex = 6, scrollDeltaY = 120f, eventElapsed = 1_700L)
        assertFalse(postSettleNoise.accepted)

        // Fast fling skips 7 and 8, landing on (8, 9) -> delta = 3
        val fling = cursor.onScroll(toIndex = 9, fromIndex = 8, scrollDeltaY = 1_100f, eventElapsed = 2_000L)
        assertTrue(fling.accepted && !fling.isRevisit && fling.steps == 3 && fling.position == 9)

        // Back swipe (from=8, to=9) while at 9 counts as revisit; settle (from=8, to=8) is ignored
        val back = cursor.onScroll(toIndex = 9, fromIndex = 8, scrollDeltaY = -400f, eventElapsed = 2_500L)
        assertTrue(back.accepted && back.isRevisit && back.direction == ReelDirection.BACK && back.position == 8)

        val backSettle = cursor.onScroll(toIndex = 8, fromIndex = 8, scrollDeltaY = -120f, eventElapsed = 2_620L)
        assertFalse(backSettle.accepted)

        // Large discontinuous jump (e.g., feed switch 8 -> 25) only counts 1 step
        val jump = cursor.onScroll(toIndex = 25, fromIndex = 25, scrollDeltaY = 300f, eventElapsed = 3_000L)
        assertTrue(jump.accepted && !jump.isRevisit && jump.steps == 1 && jump.position == 10)

        // Static/null index cursor ignores sub-threshold micro-scroll jitter (< 40 px)
        val staticCursor = GenericFeedCursor(coalesceWindowMs = 280L)
        staticCursor.onEnter(toIndex = 0, fromIndex = 0, eventElapsed = 1_000L, fromScroll = false)
        val tinyJitter = staticCursor.onScroll(toIndex = 0, fromIndex = 0, scrollDeltaY = 18f, eventElapsed = 1_500L)
        assertFalse(tinyJitter.accepted)
    }
}
