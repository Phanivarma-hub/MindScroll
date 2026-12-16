package com.dynobyte.mindscroll.overlay

import com.dynobyte.mindscroll.decide.ActivityRecommender
import com.dynobyte.mindscroll.decide.NudgeFacts
import com.dynobyte.mindscroll.decide.Recommendation
import com.dynobyte.mindscroll.decide.RecommendationType
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakCardHelperTest {

    @Test
    fun mapActivityToBreakProp_coversAllGoalSwapsAndCustomFallback() {
        assertEquals(BreakCardHelper.PROP_WALK, BreakCardHelper.mapActivityToBreakProp("5-min walk"))
        assertEquals(BreakCardHelper.PROP_WATER, BreakCardHelper.mapActivityToBreakProp("Water & stretch"))
        assertEquals(BreakCardHelper.PROP_READ, BreakCardHelper.mapActivityToBreakProp("Read a few pages"))
        assertEquals(BreakCardHelper.PROP_MUSIC, BreakCardHelper.mapActivityToBreakProp("Listen to music"))
        assertEquals(BreakCardHelper.PROP_JOURNAL, BreakCardHelper.mapActivityToBreakProp("Quick journal"))
        assertEquals(BreakCardHelper.PROP_MESSAGE, BreakCardHelper.mapActivityToBreakProp("Message a friend"))
        assertEquals(BreakCardHelper.PROP_CUSTOM, BreakCardHelper.mapActivityToBreakProp("Play with my dog"))
    }

    @Test
    fun titleForRecommendation_returnsSingleSuggestionTitleWithoutDuplication() {
        val rec = Recommendation(
            message = "You scrolled 30 reels.",
            activity = "Drink a glass of water",
            durationMin = 5,
            topic = "default",
            type = RecommendationType.NONE
        )
        assertEquals("Drink a glass of water", BreakCardHelper.titleForRecommendation(rec))
    }

    @Test
    fun formatReason_usesRealReelsAndDurationAcrossLanguages() {
        assertEquals("30 reels in 14 min", BreakCardHelper.formatReason(30, 14L * 60_000L, "English"))
        assertEquals("14 min mein 30 reels", BreakCardHelper.formatReason(30, 14L * 60_000L, "English + Hinglish"))
        assertTrue(BreakCardHelper.formatReason(10, 5L * 60_000L, "Hindi").contains("10"))
    }

    @Test
    fun rewardHeadlines_existForAllTonesAndLanguages() {
        val tones = listOf("Supportive", "Sarcastic", "Minimal")
        val langs = listOf("English", "English + Hinglish", "Hindi", "Telugu")
        for (lang in langs) {
            for (tone in tones) {
                for (kind in 0..5) {
                    val text = MindyStrings.rewardHeadline(kind, lang, tone, minutes = 8, tier = 7)
                    assertTrue("Empty copy for kind=$kind lang=$lang tone=$tone", text.isNotBlank())
                }
            }
        }
    }

    @Test
    fun recommenderResolveCard_backsOffForTenWatchedReelsAfterNotNow() {
        val recommender = ActivityRecommender()
        val baseEpoch = 1_000_000L
        fun ingestWatched(step: Int, ts: Long) = recommender.ingest(
            NudgeFacts(
                sessionId = 42L,
                sessionReelCount = step,
                sessionAgeMs = step * 10_000L,
                commentsOpen = false,
                watchedApp = true
            ),
            dwellMs = 6_000L,
            endEpoch = ts
        )

        // First 10 reels -> due
        var update = ingestWatched(1, baseEpoch + 10_000L)
        for (i in 2..10) {
            update = ingestWatched(i, baseEpoch + i * 10_000L)
        }
        assertTrue(update.activityDue)

        // Decline / resolveCard clears cadence and enforces 10-reel + cooldown backoff
        recommender.markCardShown(baseEpoch + 100_000L)
        recommender.resolveCard(baseEpoch + 105_000L)
        assertEquals(0, recommender.reelsSinceLastActivity)

        // Next 9 watched reels after cooldown should NOT re-trigger yet
        val afterCooldown = baseEpoch + 800_000L
        for (i in 11..19) {
            assertFalse(ingestWatched(i, afterCooldown + i * 10_000L).activityDue)
        }
        assertTrue(ingestWatched(20, afterCooldown + 200_000L).activityDue)
    }
}
