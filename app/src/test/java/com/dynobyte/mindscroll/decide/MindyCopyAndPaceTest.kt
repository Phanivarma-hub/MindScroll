package com.dynobyte.mindscroll.decide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MindyCopyAndPaceTest {

    private val languages = listOf("English", "English + Hinglish", "Hindi", "Telugu")
    private val tones = listOf("Supportive", "Sarcastic", "Minimal")
    private val paces = listOf("Gentle", "Balanced", "Proactive")

    @Test
    fun allNudgeMomentsAndHomeStatesResolveWithoutUnresolvedPlaceholders() {
        val placeholders = listOf("{n}", "{name}", "{time}", "{m}", "{b}")
        for (lang in languages) {
            for (tone in tones) {
                for (pace in paces) {
                    for (moment in NudgeMoment.entries) {
                        val withName = MindyCopyCatalog.nudgeLine(
                            moment = moment,
                            language = lang,
                            personality = tone,
                            pace = pace,
                            humorEnabled = true,
                            reelCount = 24,
                            displayName = "Phani",
                            timeLabel = "11:45 PM",
                            reclaimedMinutes = 5
                        )
                        assertTrue("Blank nudge for $lang/$tone/$pace/$moment", withName.isNotBlank())
                        placeholders.forEach { token ->
                            assertFalse("Unresolved $token in $withName", withName.contains(token))
                        }

                        val withoutName = MindyCopyCatalog.nudgeLine(
                            moment = moment,
                            language = lang,
                            personality = tone,
                            pace = pace,
                            humorEnabled = true,
                            reelCount = 24,
                            displayName = "",
                            timeLabel = "11:45 PM",
                            reclaimedMinutes = 5
                        )
                        assertTrue("Blank nudge (no name) for $lang/$tone/$pace/$moment", withoutName.isNotBlank())
                        placeholders.forEach { token ->
                            assertFalse("Unresolved $token in $withoutName", withoutName.contains(token))
                        }
                    }
                }

                for (state in HomeCopyState.entries) {
                    val homeText = MindyCopyCatalog.homeLine(
                        state = state,
                        language = lang,
                        personality = tone,
                        humorEnabled = true,
                        countValue = 5,
                        displayName = "",
                        timeLabel = "11:30 PM"
                    )
                    assertTrue("Blank home line for $lang/$tone/$state", homeText.isNotBlank())
                    placeholders.forEach { token ->
                        assertFalse("Unresolved $token in $homeText", homeText.contains(token))
                    }
                }
            }
        }
    }

    @Test
    fun paceRules_matchSpecDefaultsAndAffixes() {
        assertEquals(15, NudgePace.GENTLE.breakOfferEveryReels)
        assertEquals(20, NudgePace.GENTLE.notNowBackoffReels)
        assertEquals(setOf(2, 5, 6, 9, 10), NudgePace.GENTLE.allowedMoments)

        assertEquals(10, NudgePace.BALANCED.breakOfferEveryReels)
        assertEquals(10, NudgePace.BALANCED.notNowBackoffReels)
        assertEquals(setOf(1, 2, 3, 4, 5, 6, 7, 9, 10), NudgePace.BALANCED.allowedMoments)

        assertEquals(7, NudgePace.PROACTIVE.breakOfferEveryReels)
        assertEquals(5, NudgePace.PROACTIVE.notNowBackoffReels)
        assertEquals((1..10).toSet(), NudgePace.PROACTIVE.allowedMoments)

        val gentleBreak = MindyCopyCatalog.nudgeLine(
            moment = NudgeMoment.BREAK_OFFER,
            language = "English",
            personality = "Supportive",
            pace = "Gentle"
        )
        assertTrue(gentleBreak.startsWith("No rush \u2014 "))

        val proactiveBreak = MindyCopyCatalog.nudgeLine(
            moment = NudgeMoment.BREAK_OFFER,
            language = "English + Hinglish",
            personality = "Supportive",
            pace = "Proactive"
        )
        assertTrue(proactiveBreak.endsWith(" Abhi 5 min, phone neeche."))

        val gentleMoment10 = MindyCopyCatalog.nudgeLine(
            moment = NudgeMoment.NOT_NOW_TAPPED,
            language = "English",
            personality = "Sarcastic",
            pace = "Gentle"
        )
        assertTrue(gentleMoment10.contains("20 reels"))

        val proactiveMoment10 = MindyCopyCatalog.nudgeLine(
            moment = NudgeMoment.NOT_NOW_TAPPED,
            language = "Telugu",
            personality = "Sarcastic",
            pace = "Proactive"
        )
        assertTrue(proactiveMoment10.contains("5 reels"))
    }

    @Test
    fun humorOffFallsBackToMinimalAndLegacyTamilFallsBackToEnglish() {
        val humorOffLine = MindyCopyCatalog.nudgeLine(
            moment = NudgeMoment.FIRST_CHECK_IN,
            language = "Tamil",
            personality = "Sarcastic",
            pace = "Balanced",
            humorEnabled = false
        )
        assertEquals("Still watching?", humorOffLine)
    }

    @Test
    fun activityRecommender_respectsPaceCadenceAndNotNowBackoff() {
        val recommender = ActivityRecommender()
        fun ingest(step: Int, ts: Long, threshold: Int) = recommender.ingest(
            facts = NudgeFacts(
                sessionId = 7L,
                sessionReelCount = step,
                sessionAgeMs = step * 10_000L,
                commentsOpen = false,
                watchedApp = true
            ),
            dwellMs = 6_000L,
            endEpoch = ts,
            reelsPerActivity = threshold
        )

        // Proactive: due at 7 reels
        for (i in 1..6) assertFalse(ingest(i, i * 10_000L, 7).activityDue)
        assertTrue(ingest(7, 70_000L, 7).activityDue)

        // Tap "Not now" -> 5-reel backoff in Proactive
        recommender.markCardShown(70_000L)
        recommender.resolveCard(75_000L, backoffReels = 5)
        val afterCooldown = 800_000L
        for (i in 1..4) assertFalse(ingest(i, afterCooldown + i * 10_000L, 7).activityDue)
        assertTrue(ingest(5, afterCooldown + 50_000L, 7).activityDue)
    }

    @Test
    fun resolveHomeState_coversAllTenStates() {
        val target = 60L * 60_000L
        assertEquals(
            HomeCopyState.SETUP_INCOMPLETE,
            MindyCopyCatalog.resolveHomeState(false, false, 0L, target, false, 0, 0L, 9)
        )
        assertEquals(
            HomeCopyState.FRESH_MORNING,
            MindyCopyCatalog.resolveHomeState(true, false, 0L, target, false, 0, 0L, 9)
        )
        assertEquals(
            HomeCopyState.LOW_USAGE_ON_TRACK,
            MindyCopyCatalog.resolveHomeState(true, true, 10L * 60_000L, target, false, 1, 0L, 11)
        )
        assertEquals(
            HomeCopyState.MIDDAY_HALFWAY,
            MindyCopyCatalog.resolveHomeState(true, true, 35L * 60_000L, target, false, 1, 0L, 14)
        )
        assertEquals(
            HomeCopyState.NEARLY_THERE,
            MindyCopyCatalog.resolveHomeState(true, true, 52L * 60_000L, target, false, 1, 0L, 17)
        )
        assertEquals(
            HomeCopyState.OVER_TARGET,
            MindyCopyCatalog.resolveHomeState(true, true, 65L * 60_000L, target, false, 1, 0L, 17)
        )
        assertEquals(
            HomeCopyState.EVENING_INTACT,
            MindyCopyCatalog.resolveHomeState(true, true, 20L * 60_000L, target, false, 1, 0L, 20)
        )
        assertEquals(
            HomeCopyState.LATE_NIGHT_BREACH,
            MindyCopyCatalog.resolveHomeState(true, true, 20L * 60_000L, target, true, 1, 0L, 23)
        )
        assertEquals(
            HomeCopyState.STREAK_3_PLUS,
            MindyCopyCatalog.resolveHomeState(true, true, 15L * 60_000L, target, false, 4, 0L, 14)
        )
        assertEquals(
            HomeCopyState.COMEBACK_HEAVY_DAY,
            MindyCopyCatalog.resolveHomeState(true, false, 0L, target, false, 0, 90L * 60_000L, 9)
        )
    }
}
