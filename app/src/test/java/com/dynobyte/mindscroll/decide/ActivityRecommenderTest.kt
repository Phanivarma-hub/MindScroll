package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.ReelDigestEntity
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.reels.OcrCheckpointScheduler
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityRecommenderTest {

    @Test
    fun sessionAggregation_filtersShortReelsGroupsTop3AndRequiresTwoPlaces() {
        val samples = listOf(
            // Ignored (< 3s) even though topic/place are set
            SessionReelSample("ignored_topic", "mumbai", listOf("fast flick"), 2_999L),
            SessionReelSample("cooking", "mumbai", listOf("ignored phrase"), 2_000L),
            // Cooking: 40s + 50s = 90s, 2 reels
            SessionReelSample("cooking", "hyderabad", listOf("dum biryani", "slow cook", "spice mix"), 40_000L),
            SessionReelSample("cooking", "hyderabad", listOf("dum biryani", "masala tea", "rice pot"), 50_000L),
            // Fitness: 70s, 1 reel
            SessionReelSample("fitness", "delhi", listOf("pushup form", "core flow"), 70_000L),
            // Tech: 30s + 20s = 50s, 2 reels
            SessionReelSample("tech", null, listOf("kotlin tips", "compose ui"), 30_000L),
            SessionReelSample("tech", null, listOf("kotlin tips", "room db"), 20_000L),
            // Music: 15s (4th topic -> dropped)
            SessionReelSample("music", null, listOf("lofi beat"), 15_000L)
        )

        val aggregated = ActivityRecommender.aggregateSession(samples)

        assertEquals(3, aggregated.topTopics.size)
        assertEquals("cooking", aggregated.topTopics[0].topic)
        assertEquals(90, aggregated.topTopics[0].watchSec)
        assertEquals(2, aggregated.topTopics[0].reels)
        assertEquals("dum biryani", aggregated.topTopics[0].phrases.first())
        assertEquals(3, aggregated.topTopics[0].phrases.size)

        assertEquals("fitness", aggregated.topTopics[1].topic)
        assertEquals(70, aggregated.topTopics[1].watchSec)
        assertEquals("tech", aggregated.topTopics[2].topic)
        assertEquals(50, aggregated.topTopics[2].watchSec)

        // Place "hyderabad" appeared in 2 qualifying reels; "delhi" in 1; "mumbai" only in <3s reels
        assertEquals("hyderabad", aggregated.place)
    }

    @Test
    fun sessionAggregation_omitsPlaceAppearingOnce() {
        val samples = listOf(
            SessionReelSample("cooking", "hyderabad", listOf("dum biryani"), 10_000L),
            SessionReelSample("fitness", "delhi", listOf("pushups"), 10_000L)
        )

        val aggregated = ActivityRecommender.aggregateSession(samples)
        assertNull(aggregated.place)
    }

    @Test
    fun pairSessionDigests_handlesInstagramAndGenericFallbackReelsUpToTen() {
        val views = (1..12).map { i ->
            ReelView(
                packageName = if (i % 2 == 0) "com.instagram.android" else "com.google.android.youtube",
                reelKey = "k$i",
                author = "creator$i",
                startEpoch = i * 20_000L,
                endEpoch = i * 20_000L + 10_000L,
                dwellMs = i * 1_000L,
                dwellClass = "WATCH",
                likeCountText = null,
                indexAtStart = i,
                direction = "FORWARD",
                commentsOpen = false,
                reelSessionId = 999L,
                reelId = if (i % 2 == 0) i.toLong() else 0L
            )
        }
        val digests = (1..12).map { i ->
            ReelDigestEntity(
                reelId = if (i % 2 == 0) i.toLong() else 0L,
                packageName = if (i % 2 == 0) "com.instagram.android" else "com.google.android.youtube",
                topic = "cooking",
                topicConfidence = 0.9f,
                author = "creator$i",
                place = null,
                hashtags = "[]",
                topPhrases = JsonCodec.encodeLines(listOf("phrase $i")),
                wantedWeight = 1.5f,
                rawWords = 10,
                keptWords = 5,
                createdAt = i * 20_000L + 10_100L
            )
        }

        val paired = ActivityRecommender.pairSessionDigests(views, digests, limit = 10)
        assertEquals(10, paired.size)
        // Newest first (12 down to 3)
        assertEquals(12_000L, paired.first().dwellMs)
        assertEquals(3_000L, paired.last().dwellMs)
    }

    @Test
    fun payloadBuilding_enforcesLimitsOmitsNullsAndExcludesAuthor() {
        val recommender = ActivityRecommender()
        // Record 6 TAPPED, 6 NOT_NOW, and 2 TIMEOUT entries
        for (i in 1..6) {
            recommender.recordOutcome("Done Activity $i " + "x".repeat(120), "cooking", ActivityOutcome.TAPPED, i.toLong())
            recommender.recordOutcome("Ignored Activity $i " + "y".repeat(120), "fitness", ActivityOutcome.NOT_NOW, i.toLong())
        }
        recommender.recordOutcome("Timed Out Activity", "tech", ActivityOutcome.TIMEOUT, 99L)

        val longPhrase = "p".repeat(140)
        val longTopic = "t".repeat(130)
        val samples = listOf(
            SessionReelSample(longTopic, "SinglePlace", listOf(longPhrase, "b", "c", "d"), 50_000L),
            SessionReelSample("cooking", null, listOf("biryani", "chai"), 40_000L),
            SessionReelSample("fitness", null, listOf("plank"), 30_000L),
            SessionReelSample("music", null, listOf("guitar"), 20_000L)
        )

        val json = recommender.buildLLMPrompt(
            RecommendationContext(
                daypart = "night",
                sessionReels = 10,
                sessionMinutes = 14,
                samples = samples
            )
        )
        val obj = JsonParser.parseString(json).asJsonObject

        assertFalse("author must never be sent", obj.has("author"))
        assertFalse("place with < 2 occurrences must be omitted", obj.has("place"))
        assertEquals("night", obj.get("daypart").asString)
        assertEquals(10, obj.get("sessionReels").asInt)
        assertEquals(14, obj.get("sessionMinutes").asInt)

        val topics = obj.getAsJsonArray("topTopics")
        assertEquals(3, topics.size())
        val firstTopic = topics[0].asJsonObject
        assertEquals(100, firstTopic.get("topic").asString.length)
        val phrases = firstTopic.getAsJsonArray("phrases")
        assertEquals(3, phrases.size())
        assertEquals(100, phrases[0].asString.length)

        val pastDone = obj.getAsJsonArray("pastDone")
        val pastIgnored = obj.getAsJsonArray("pastIgnored")
        assertEquals(5, pastDone.size())
        assertEquals(5, pastIgnored.size())
        // Kept last 5 (items 2..6), capped to 100 chars, and TIMEOUT excluded
        assertTrue(pastDone[0].asString.startsWith("Done Activity 2"))
        assertEquals(100, pastDone[0].asString.length)
        assertTrue(pastIgnored[4].asString.startsWith("Ignored Activity 6"))
        assertFalse(json.contains("Timed Out Activity"))

        // Snapshot keeps at most 20 history items and omits empty pastDone/pastIgnored on fresh instance
        val fresh = ActivityRecommender()
        val freshObj = JsonParser.parseString(
            fresh.buildLLMPrompt(RecommendationContext("morning", 1, 1, emptyList()))
        ).asJsonObject
        assertFalse(freshObj.has("pastDone"))
        assertFalse(freshObj.has("pastIgnored"))
        assertFalse(freshObj.has("place"))
    }

    @Test
    fun snapshotRestore_capsHistoryAt20AndHandlesLegacyJson() {
        val recommender = ActivityRecommender()
        for (i in 1..25) {
            recommender.recordOutcome("Act $i", "cooking", ActivityOutcome.TAPPED, i.toLong())
        }
        assertEquals(20, recommender.snapshot().history.size)
        assertEquals("Act 6", recommender.snapshot().history.first().activity)

        // Legacy v2 snapshot without `history` field must restore without NPE
        val legacy = ActivityRecommender()
        legacy.restore("""{"version":2,"reelsSinceLast":4,"showsThisSession":1,"lastSessionId":42}""")
        assertEquals(4, legacy.reelsSinceLastActivity)
        assertEquals(1, legacy.shownThisSession)
        assertTrue(legacy.pastDone().isEmpty())
    }

    @Test
    fun responseValidation_enforcesSchemaAndStripsControlChars() {
        val recommender = ActivityRecommender()

        val validYoutube = """
            Here is your suggestion:
            {
              "message": "Take a\n break and try a quick recipe!",
              "activity": "Cook\t simple biryani",
              "durationMin": 25,
              "topic": "cooking",
              "action": {"type": "youtube", "query": "biryani\nrecipe"}
            }
        """.trimIndent()
        val parsedYt = recommender.parseRecommendation(validYoutube)
        assertNotNull(parsedYt)
        assertEquals("Take a break and try a quick recipe!", parsedYt!!.message)
        assertEquals("Cook simple biryani", parsedYt.activity)
        assertEquals(25, parsedYt.durationMin)
        assertEquals("cooking", parsedYt.topic)
        assertEquals(RecommendationType.YOUTUBE, parsedYt.type)
        assertEquals(
            "https://www.youtube.com/results?search_query=biryani+recipe",
            parsedYt.url
        )

        val validNone = """
            {
              "message": "Step outside for fresh air.",
              "activity": "10 minute walk",
              "durationMin": 10,
              "topic": "fitness",
              "action": {"type": "none", "query": ""}
            }
        """.trimIndent()
        val parsedNone = recommender.parseRecommendation(validNone)
        assertNotNull(parsedNone)
        assertEquals(RecommendationType.NONE, parsedNone!!.type)
        assertNull(parsedNone.url)

        // Invalid cases
        assertNull(recommender.parseRecommendation("""{"message":"${"a".repeat(121)}","activity":"Walk","durationMin":10,"topic":"fitness","action":{"type":"none","query":""}}"""))
        assertNull(recommender.parseRecommendation("""{"message":"Hi","activity":"${"a".repeat(81)}","durationMin":10,"topic":"fitness","action":{"type":"none","query":""}}"""))
        assertNull(recommender.parseRecommendation("""{"message":"Hi","activity":"Walk","durationMin":0,"topic":"fitness","action":{"type":"none","query":""}}"""))
        assertNull(recommender.parseRecommendation("""{"message":"Hi","activity":"Walk","durationMin":61,"topic":"fitness","action":{"type":"none","query":""}}"""))
        assertNull(recommender.parseRecommendation("""{"message":"Hi","activity":"Walk","durationMin":15,"topic":"fitness","action":{"type":"web","query":"https://evil.test"}}"""))
        assertNull(recommender.parseRecommendation("""{"message":"Hi","activity":"Walk","durationMin":15,"topic":"fitness","action":{"type":"maps","query":""}}"""))
    }

    @Test
    fun urlBuildingFromAction_buildsExpectedSafeUris() {
        val mapsUrl = UrlSafety.buildActionUrl(RecommendationType.MAPS, "biryani spot hyderabad")
        assertEquals("geo:0,0?q=biryani+spot+hyderabad", mapsUrl)
        assertTrue(UrlSafety.isAllowedLaunchUri(mapsUrl!!))

        val ytUrl = UrlSafety.buildActionUrl(RecommendationType.YOUTUBE, "dum biryani recipe")
        assertEquals("https://www.youtube.com/results?search_query=dum+biryani+recipe", ytUrl)
        assertTrue(UrlSafety.isAllowedLaunchUri(ytUrl!!))

        assertNull(UrlSafety.buildActionUrl(RecommendationType.NONE, "anything"))
        assertNull(UrlSafety.buildActionUrl(RecommendationType.MAPS, "   \n\t "))

        // Existing UrlSafety guardrails still active
        assertFalse(UrlSafety.isAllowedLaunchUri("http://example.com"))
        assertFalse(UrlSafety.isAllowedLaunchUri("https://127.0.0.1/test"))
        assertFalse(UrlSafety.isAllowedLaunchUri("https://instagram.com/explore/tags/food"))
    }

    @Test
    fun fallbackPicker_matchesTopicAndSkipsPastIgnored() {
        val recommender = ActivityRecommender()
        val first = recommender.pickFallback("cooking")
        assertTrue(first.isFallback)
        assertEquals("cooking", first.topic)
        assertEquals(RecommendationType.NONE, first.type)
        assertNull(first.url)

        // Ignore first cooking activity -> picks second cooking activity
        recommender.recordOutcome(first.activity, "cooking", ActivityOutcome.NOT_NOW, 1L)
        val second = recommender.pickFallback("cooking")
        assertEquals("cooking", second.topic)
        assertNotEquals(first.activity, second.activity)

        // Ignore remaining two cooking activities -> falls back to default
        recommender.recordOutcome(second.activity, "cooking", ActivityOutcome.NOT_NOW, 2L)
        val third = recommender.pickFallback("cooking")
        assertEquals("cooking", third.topic)
        recommender.recordOutcome(third.activity, "cooking", ActivityOutcome.NOT_NOW, 3L)

        val fourth = recommender.pickFallback("cooking")
        assertEquals("default", fourth.topic)

        // Aliases map cleanly
        assertEquals("sports", recommender.pickFallback("football").topic)
        assertEquals("fitness", recommender.pickFallback("gym").topic)
        assertEquals("tech", recommender.pickFallback("study").topic)
        assertEquals("default", recommender.pickFallback(null).topic)
    }

    @Test
    fun skippedThisSession_staysSessionScopedAndSeparateFromPastIgnored() {
        val recommender = ActivityRecommender()
        // Populate session 1
        recommender.ingest(
            NudgeFacts(sessionId = 10L, sessionReelCount = 1, sessionAgeMs = 10_000L, commentsOpen = false, watchedApp = true),
            dwellMs = 6_000L,
            endEpoch = 100L
        )
        // Fresh prompt omits skippedThisSession
        val emptyObj = JsonParser.parseString(
            recommender.buildLLMPrompt(RecommendationContext("morning", 1, 1, emptyList()))
        ).asJsonObject
        assertFalse(emptyObj.has("skippedThisSession"))

        // Permanent history stays untouched by session skips
        recommender.recordOutcome("Permanent Ignore", "fitness", ActivityOutcome.NOT_NOW, 1L)
        for (i in 1..6) {
            recommender.recordSessionSkip("Temp Skip $i")
        }
        recommender.recordSessionSkip("temp skip 6") // case-insensitive dup

        val promptObj = JsonParser.parseString(
            recommender.buildLLMPrompt(RecommendationContext("evening", 5, 4, emptyList()))
        ).asJsonObject
        val skipped = promptObj.getAsJsonArray("skippedThisSession")
        assertEquals(5, skipped.size())
        assertEquals("Temp Skip 2", skipped[0].asString)
        assertEquals("Temp Skip 6", skipped[4].asString)
        assertEquals(1, promptObj.getAsJsonArray("pastIgnored").size())
        assertEquals(1, recommender.snapshot().history.size)

        // Fallback skips both pastIgnored and skippedThisSession in the same session
        val firstCooking = recommender.pickFallback("cooking")
        recommender.recordSessionSkip(firstCooking.activity)
        val secondCooking = recommender.pickFallback("cooking")
        assertNotEquals(firstCooking.activity, secondCooking.activity)

        // Snapshot round-trip preserves skippedThisSession
        val restored = ActivityRecommender()
        restored.restore(recommender.toJson())
        assertTrue(restored.skippedThisSession().contains(firstCooking.activity))

        // Legacy snapshot without skippedThisSession restores without NPE
        val legacy = ActivityRecommender()
        legacy.restore("""{"version":3,"reelsSinceLast":2,"showsThisSession":1,"lastSessionId":10,"history":[]}""")
        assertTrue(legacy.skippedThisSession().isEmpty())

        // New session clears skippedThisSession while keeping pastIgnored
        recommender.ingest(
            NudgeFacts(sessionId = 20L, sessionReelCount = 1, sessionAgeMs = 10_000L, commentsOpen = false, watchedApp = true),
            dwellMs = 6_000L,
            endEpoch = 200L
        )
        assertTrue(recommender.skippedThisSession().isEmpty())
        assertEquals(listOf("Permanent Ignore"), recommender.pastIgnored())
        assertEquals(firstCooking.activity, recommender.pickFallback("cooking").activity)

        val nextObj = JsonParser.parseString(
            recommender.buildLLMPrompt(RecommendationContext("evening", 1, 1, emptyList()))
        ).asJsonObject
        assertFalse(nextObj.has("skippedThisSession"))
        assertTrue(ActivityRecommender.SYSTEM_PROMPT.contains("pastIgnored"))
        assertTrue(ActivityRecommender.SYSTEM_PROMPT.contains("skippedThisSession"))
    }

    @Test
    fun constantsAndDaypart_matchSpec() {
        assertEquals(35_000L, OcrCheckpointScheduler.CHECKPOINT_3_MS)
        assertEquals(60_000L, OcrCheckpointScheduler.CHECKPOINT_4_MS)
        assertEquals("morning", daypartForHour(8))
        assertEquals("afternoon", daypartForHour(14))
        assertEquals("evening", daypartForHour(19))
        assertEquals("night", daypartForHour(23))
        assertEquals("night", daypartForHour(2))
    }
}
