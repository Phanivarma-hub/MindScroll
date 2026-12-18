package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.ModelStateEntity
import com.dynobyte.mindscroll.data.ReelDigestEntity
import com.dynobyte.mindscroll.data.ReelView
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException

/** One activity-recommender cadence decision. */
data class ActivityUpdate(
    val activityDue: Boolean,
    val reelsSinceLast: Int,
    val activitiesShown: Int,
    val reason: String = ""
)

enum class ActivityOutcome {
    TAPPED,
    NOT_NOW,
    TIMEOUT
}

data class ActivityHistoryEntry(
    val activity: String,
    val topic: String,
    val outcome: ActivityOutcome,
    val epoch: Long
)

data class TopicSummary(
    val topic: String,
    val watchSec: Int,
    val reels: Int,
    val phrases: List<String>
)

data class AggregatedSession(
    val topTopics: List<TopicSummary>,
    val place: String?
)

data class RecommendationResult(
    val recommendation: Recommendation?,
    val rawRequest: String,
    val rawResponse: String,
    val errorReason: String?
)

/**
 * Picks when to offer a real-life break activity, aggregates the recent session for the
 * LLM, tracks past accepted/ignored activities, and falls back locally on errors.
 *
 * Cadence gate: one card every [REELS_PER_ACTIVITY] watched reels (>= [WATCH_MS] dwell),
 * max [MAX_ACTIVITIES_PER_SESSION] per session, [DISMISS_COOLDOWN_MS] cooldown.
 */
class ActivityRecommender(
    private val llmExchangeCall: suspend (systemPrompt: String, userPrompt: String) -> LlmExchange = { _, _ ->
        throw IllegalStateException("LLM client is not configured")
    }
) {

    constructor(client: LlmClient) : this({ system, user -> client.callWithDetails(user, system) })

    private data class LlmInputPayload(
        val daypart: String,
        val sessionReels: Int,
        val sessionMinutes: Int,
        val topTopics: List<TopicSummary>,
        val place: String?,
        val pastDone: List<String>?,
        val pastIgnored: List<String>?,
        val skippedThisSession: List<String>?
    )

    private val gson = Gson()
    private val lock = Any()

    private var reelsSinceLast = 0
    private var showsThisSession = 0
    private var lastSessionId = 0L
    private var lastDismissEpoch: Long? = null
    private var nextThresholdReels: Int? = null
    private val history = ArrayList<ActivityHistoryEntry>()
    private val skippedThisSession = ArrayList<String>()

    val modelVersion: Int get() = MODEL_VERSION
    val shownThisSession: Int get() = synchronized(lock) { showsThisSession }
    val reelsSinceLastActivity: Int get() = synchronized(lock) { reelsSinceLast }

    /**
     * Consumes one closed reel. Only real watches (`dwellMs >= WATCH_MS`) increment the
     * cadence counter; quick flicks never accumulate toward an activity card.
     */
    fun ingest(
        facts: NudgeFacts,
        dwellMs: Long,
        endEpoch: Long,
        reelsPerActivity: Int = REELS_PER_ACTIVITY
    ): ActivityUpdate = synchronized(lock) {
        if (facts.sessionId != lastSessionId) {
            lastSessionId = facts.sessionId
            reelsSinceLast = 0
            showsThisSession = 0
            lastDismissEpoch = null
            nextThresholdReels = null
            skippedThisSession.clear()
        }

        val watched = dwellMs >= WATCH_MS
        if (watched) {
            reelsSinceLast++
        }

        val threshold = (nextThresholdReels ?: reelsPerActivity).coerceAtLeast(1)
        val activityDue = reelsSinceLast >= threshold &&
            guardsPass(facts, endEpoch)
        val reason = decisionReason(facts, dwellMs, endEpoch, activityDue, threshold)

        ActivityUpdate(
            activityDue = activityDue,
            reelsSinceLast = reelsSinceLast,
            activitiesShown = showsThisSession,
            reason = reason
        )
    }

    private fun decisionReason(
        facts: NudgeFacts,
        dwellMs: Long,
        endEpoch: Long,
        activityDue: Boolean,
        threshold: Int = REELS_PER_ACTIVITY
    ): String {
        if (activityDue) return "due"
        if (!facts.watchedApp) return "unwatched-app"
        if (reelsSinceLast < threshold) {
            return if (dwellMs < WATCH_MS) {
                "dwell=${dwellMs}ms<${WATCH_MS}ms ($reelsSinceLast/$threshold)"
            } else {
                "counting ($reelsSinceLast/$threshold)"
            }
        }
        if (facts.commentsOpen) return "comments-open"
        if (showsThisSession >= MAX_ACTIVITIES_PER_SESSION) {
            return "session-cap ($showsThisSession/$MAX_ACTIVITIES_PER_SESSION)"
        }
        val dismissed = lastDismissEpoch
        if (dismissed != null && endEpoch - dismissed < DISMISS_COOLDOWN_MS) {
            val remainingSec = ((DISMISS_COOLDOWN_MS - (endEpoch - dismissed)) / 1000L).coerceAtLeast(1L)
            return "cooldown (${remainingSec}s left)"
        }
        return "blocked"
    }

    /**
     * Calls the LLM with the aggregated session payload and returns both the validated
     * [Recommendation] (or null on failure) and raw request/response strings for diagnostics.
     */
    suspend fun getRecommendationWithResult(context: RecommendationContext): RecommendationResult {
        val userPayload = buildLLMPrompt(context)
        val exchange = try {
            llmExchangeCall(SYSTEM_PROMPT, userPayload)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val req = (t as? LlmCallException)?.requestJson ?: userPayload
            val msg = t.message ?: t.javaClass.simpleName
            return RecommendationResult(
                recommendation = null,
                rawRequest = req,
                rawResponse = "",
                errorReason = "LLM call failed: $msg"
            )
        }

        val (parsed, failureReason) = parseRecommendationWithReason(exchange.responseText)
        return RecommendationResult(
            recommendation = parsed,
            rawRequest = exchange.requestJson,
            rawResponse = exchange.responseText,
            errorReason = if (parsed == null) {
                "LLM output rejected (${failureReason ?: "invalid"})"
            } else {
                null
            }
        )
    }

    suspend fun getRecommendation(
        context: RecommendationContext,
        onError: (String, Throwable?) -> Unit = { _, _ -> }
    ): Recommendation? {
        val result = getRecommendationWithResult(context)
        if (result.recommendation == null && result.errorReason != null) {
            onError(result.errorReason, null)
        }
        return result.recommendation
    }

    fun buildLLMPrompt(context: RecommendationContext): String {
        val aggregated = aggregateSession(context.samples)
        val done = pastDone()
        val ignored = pastIgnored()
        val skipped = skippedThisSession()
        val daypartClean = sanitizeField(context.daypart).lowercase(Locale.ROOT)
            .takeIf { it in ALLOWED_DAYPARTS } ?: "evening"

        val payload = LlmInputPayload(
            daypart = daypartClean,
            sessionReels = context.sessionReels.coerceAtLeast(0),
            sessionMinutes = context.sessionMinutes.coerceAtLeast(0),
            topTopics = aggregated.topTopics,
            place = aggregated.place,
            pastDone = done.takeIf { it.isNotEmpty() },
            pastIgnored = ignored.takeIf { it.isNotEmpty() },
            skippedThisSession = skipped.takeIf { it.isNotEmpty() }
        )
        return gson.toJson(payload)
    }

    fun parseRecommendation(rawResponse: String): Recommendation? =
        parseRecommendationWithReason(rawResponse).first

    fun parseRecommendationWithReason(rawResponse: String): Pair<Recommendation?, String?> {
        val jsonText = extractJsonObject(rawResponse)
            ?: return null to "no JSON object in response"
        val root = try {
            val parsed = JsonParser.parseString(jsonText)
            if (!parsed.isJsonObject) return null to "parsed JSON is not an object"
            parsed.asJsonObject
        } catch (t: Throwable) {
            return null to "JSON syntax error: ${t.message}"
        }

        val rawMessage = root.stringOrNull("message") ?: return null to "missing/empty message"
        val message = UrlSafety.stripControlChars(rawMessage)
        if (message.isEmpty()) return null to "empty message"
        if (message.length > MAX_MESSAGE_CHARS) return null to "message exceeds $MAX_MESSAGE_CHARS chars"

        val rawActivity = root.stringOrNull("activity") ?: return null to "missing/empty activity"
        val activity = UrlSafety.stripControlChars(rawActivity)
        if (activity.isEmpty()) return null to "empty activity"
        if (activity.length > MAX_ACTIVITY_CHARS) return null to "activity exceeds $MAX_ACTIVITY_CHARS chars"

        val durationMin = root.intOrNull("durationMin")
            ?: return null to "missing/invalid durationMin"
        if (durationMin !in MIN_DURATION_MIN..MAX_DURATION_MIN) {
            return null to "durationMin=$durationMin out of $MIN_DURATION_MIN..$MAX_DURATION_MIN"
        }

        val topic = root.stringOrNull("topic")
            ?.let(UrlSafety::stripControlChars)
            ?.lowercase(Locale.ROOT)
            ?.take(MAX_TOPIC_CHARS)
            ?.takeIf { it.isNotEmpty() }
            ?: "general"

        val actionEl = root.get("action")
        if (actionEl == null || !actionEl.isJsonObject) {
            return null to "missing/invalid action object"
        }
        val actionObj = actionEl.asJsonObject
        val typeWire = actionObj.stringOrNull("type")
        val type = RecommendationType.fromWire(typeWire)
            ?: return null to "unsupported action.type=$typeWire"

        val rawQuery = actionObj.stringOrNull("query")
            ?.let(UrlSafety::stripControlChars)
            ?.takeIf { it.isNotEmpty() }

        val builtUrl = if (type == RecommendationType.NONE) {
            null
        } else {
            val q = rawQuery ?: return null to "missing action.query for ${type.wireName}"
            UrlSafety.buildActionUrl(type, q)
                ?: return null to "UrlSafety rejected query for ${type.wireName}"
        }

        return Recommendation(
            message = message,
            activity = activity,
            durationMin = durationMin,
            topic = topic,
            type = type,
            actionQuery = if (type == RecommendationType.NONE) null else rawQuery,
            url = builtUrl,
            isFallback = false
        ) to null
    }

    fun recordOutcome(
        activity: String,
        topic: String,
        outcome: ActivityOutcome,
        epoch: Long
    ) {
        val cleanActivity = sanitizeField(activity)
        if (cleanActivity.isEmpty()) return
        val cleanTopic = sanitizeField(topic).lowercase(Locale.ROOT)
            .take(MAX_TOPIC_CHARS)
            .ifEmpty { "general" }
        synchronized(lock) {
            history.add(
                ActivityHistoryEntry(
                    activity = cleanActivity,
                    topic = cleanTopic,
                    outcome = outcome,
                    epoch = epoch
                )
            )
            while (history.size > MAX_HISTORY_STORED) {
                history.removeAt(0)
            }
        }
    }

    fun pastDone(): List<String> = synchronized(lock) {
        history.asSequence()
            .filter { it.outcome == ActivityOutcome.TAPPED }
            .map { sanitizeField(it.activity) }
            .filter { it.isNotEmpty() }
            .toList()
            .takeLast(MAX_HISTORY_SENT)
    }

    fun pastIgnored(): List<String> = synchronized(lock) {
        history.asSequence()
            .filter { it.outcome == ActivityOutcome.NOT_NOW }
            .map { sanitizeField(it.activity) }
            .filter { it.isNotEmpty() }
            .toList()
            .takeLast(MAX_HISTORY_SENT)
    }

    fun recordSessionSkip(activity: String) {
        val cleanActivity = sanitizeField(activity)
        if (cleanActivity.isEmpty()) return
        synchronized(lock) {
            if (skippedThisSession.any { it.equals(cleanActivity, ignoreCase = true) }) return
            skippedThisSession.add(cleanActivity)
            while (skippedThisSession.size > MAX_HISTORY_SENT) {
                skippedThisSession.removeAt(0)
            }
        }
    }

    fun skippedThisSession(): List<String> = synchronized(lock) {
        skippedThisSession.asSequence()
            .map(::sanitizeField)
            .filter { it.isNotEmpty() }
            .toList()
            .takeLast(MAX_HISTORY_SENT)
    }

    fun pickFallback(topTopic: String?): Recommendation =
        pickFallbackRecommendation(topTopic, pastIgnored() + skippedThisSession())

    private fun guardsPass(facts: NudgeFacts, endEpoch: Long): Boolean {
        if (!facts.watchedApp) return false
        if (facts.commentsOpen) return false
        if (showsThisSession >= MAX_ACTIVITIES_PER_SESSION) return false
        val dismissed = lastDismissEpoch
        if (dismissed != null && endEpoch - dismissed < DISMISS_COOLDOWN_MS) return false
        return true
    }

    /** Called by the coordinator only after the card was actually attached. */
    fun markCardShown(endEpoch: Long) {
        synchronized(lock) {
            showsThisSession++
            reelsSinceLast = 0
            lastDismissEpoch = endEpoch
            nextThresholdReels = null
        }
    }

    /** Called when the user dismisses the card, taps Do it, or it auto-dismisses. */
    fun resolveCard(endEpoch: Long, backoffReels: Int? = null) {
        synchronized(lock) {
            lastDismissEpoch = endEpoch
            reelsSinceLast = 0
            nextThresholdReels = backoffReels?.coerceAtLeast(1)
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            reelsSinceLast = reelsSinceLast,
            showsThisSession = showsThisSession,
            lastSessionId = lastSessionId,
            lastDismissEpoch = lastDismissEpoch,
            nextThresholdReels = nextThresholdReels,
            history = history.toList(),
            skippedThisSession = skippedThisSession.toList()
        )
    }

    fun toJson(): String = gson.toJson(snapshot())

    fun modelState(): ModelStateEntity {
        val snap = snapshot()
        return ModelStateEntity(
            key = STATE_KEY,
            version = MODEL_VERSION,
            weightsJson = gson.toJson(snap),
            muJson = "{}",
            sdJson = "{}",
            samples = snap.showsThisSession,
            updatedAt = System.currentTimeMillis(),
            prevWeightsJson = null
        )
    }

    fun restore(json: String?) {
        if (json.isNullOrBlank()) return
        val snapshot = try {
            gson.fromJson(json, Snapshot::class.java)
        } catch (_: Throwable) {
            null
        } ?: return

        // Gson uses Unsafe allocation and can leave a Kotlin non-null list property as null
        // when restoring an older v2 Snapshot JSON that lacked the `history` key.
        @Suppress("USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
        val restoredHistory = (snapshot.history ?: emptyList())
            .filter {
                val rawActivity = it.activity as String?
                val rawOutcome = it.outcome as ActivityOutcome?
                !rawActivity.isNullOrBlank() && rawOutcome != null
            }
            .map {
                ActivityHistoryEntry(
                    activity = sanitizeField(it.activity),
                    topic = sanitizeField(it.topic.orEmpty()).lowercase(Locale.ROOT).ifEmpty { "general" },
                    outcome = it.outcome,
                    epoch = it.epoch
                )
            }
            .filter { it.activity.isNotEmpty() }
            .takeLast(MAX_HISTORY_STORED)

        // Same Gson Unsafe guard for snapshots saved before `skippedThisSession` existed.
        @Suppress("USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
        val restoredSkipped = (snapshot.skippedThisSession ?: emptyList())
            .filterNotNull()
            .map(::sanitizeField)
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .takeLast(MAX_HISTORY_SENT)

        synchronized(lock) {
            reelsSinceLast = snapshot.reelsSinceLast.coerceAtLeast(0)
            showsThisSession = snapshot.showsThisSession.coerceAtLeast(0)
            lastSessionId = snapshot.lastSessionId
            lastDismissEpoch = snapshot.lastDismissEpoch
            nextThresholdReels = snapshot.nextThresholdReels?.coerceAtLeast(1)
            history.clear()
            history.addAll(restoredHistory)
            skippedThisSession.clear()
            skippedThisSession.addAll(restoredSkipped)
        }
    }

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isString) return null
        return el.asString.trim().takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
        val number = el.asNumber
        val asDouble = number.toDouble()
        val asInt = number.toInt()
        if (!asDouble.isFinite() || asDouble != asInt.toDouble()) return null
        return asInt
    }

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val reelsSinceLast: Int = 0,
        val showsThisSession: Int = 0,
        val lastSessionId: Long = 0L,
        val lastDismissEpoch: Long? = null,
        val nextThresholdReels: Int? = null,
        val history: List<ActivityHistoryEntry> = emptyList(),
        val skippedThisSession: List<String> = emptyList()
    )

    companion object {
        const val STATE_KEY = "activity"
        const val MODEL_VERSION = 3

        /** A glance is not a watch. Matches `NudgeDetector.WATCH_MS`. */
        const val WATCH_MS = 5_000L
        const val REELS_PER_ACTIVITY = 10
        const val MAX_ACTIVITIES_PER_SESSION = 5
        const val DISMISS_COOLDOWN_MS = 10L * 60L * 1000L

        const val MAX_SESSION_DIGESTS = 10
        const val MIN_AGGREGATE_DWELL_MS = 3_000L
        const val MAX_TOPICS = 3
        const val MAX_PHRASES = 3
        const val MAX_HISTORY_STORED = 20
        const val MAX_HISTORY_SENT = 5
        const val MAX_TEXT_FIELD_CHARS = 100
        const val MAX_MESSAGE_CHARS = 120
        const val MAX_ACTIVITY_CHARS = 80
        const val MAX_TOPIC_CHARS = 60
        const val MIN_DURATION_MIN = 1
        const val MAX_DURATION_MIN = 60

        private val ALLOWED_DAYPARTS = setOf("morning", "afternoon", "evening", "night")

        val SYSTEM_PROMPT: String =
            "You are a friendly habit coach inside a screen-time app. The user has been scrolling short videos. Use topTopics (higher watchSec = real interest) to suggest ONE real-life activity they can start now, away from the phone, doable in under 30 minutes at home or nearby. Match their top interest and fit the daypart. If topTopics is empty, still pick one concrete offline activity suited to the daypart and set topic to 'general'. Never ask the user what they like, never leave message, activity, or topic empty, and always set durationMin between 5 and 30 (never 0). Never repeat or closely resemble anything in pastIgnored (permanently rejected) or skippedThisSession (unavailable right now, ok in future sessions). You may build on pastDone. Message must be under 20 words, friendly, no lecturing. Use action.type 'maps' only if the activity needs a nearby place, 'youtube' only if learning a skill needs a tutorial, otherwise 'none'. Reply ONLY with JSON matching the schema."

        private data class FallbackItem(
            val message: String,
            val activity: String,
            val durationMin: Int,
            val topic: String
        )

        private val FALLBACK_ACTIVITIES: Map<String, List<FallbackItem>> = mapOf(
            "cooking" to listOf(
                FallbackItem(
                    message = "You've been watching food clips—try making something warm yourself!",
                    activity = "Make a quick snack or spiced tea",
                    durationMin = 15,
                    topic = "cooking"
                ),
                FallbackItem(
                    message = "Put those food ideas to work with a quick kitchen experiment.",
                    activity = "Prep ingredients for your next meal",
                    durationMin = 20,
                    topic = "cooking"
                ),
                FallbackItem(
                    message = "Take a screen break and whip up a simple plate.",
                    activity = "Cook a quick omelet or toast",
                    durationMin = 15,
                    topic = "cooking"
                )
            ),
            "sports" to listOf(
                FallbackItem(
                    message = "Trade the highlight reel for some real movement right now.",
                    activity = "Step outside for a brisk 15-min walk",
                    durationMin = 15,
                    topic = "sports"
                ),
                FallbackItem(
                    message = "Lots of sports clips! Do a quick agility drill nearby.",
                    activity = "Do 10 min of footwork or juggling",
                    durationMin = 10,
                    topic = "sports"
                ),
                FallbackItem(
                    message = "Get off the feed and loosen up with light mobility.",
                    activity = "Stretch hips, calves, and shoulders",
                    durationMin = 10,
                    topic = "sports"
                )
            ),
            "fitness" to listOf(
                FallbackItem(
                    message = "Turn that fitness streak into a quick offline set.",
                    activity = "Do 3 sets of pushups and squats",
                    durationMin = 15,
                    topic = "fitness"
                ),
                FallbackItem(
                    message = "Give your eyes a break and get your heart rate up.",
                    activity = "15 min bodyweight stretch and plank",
                    durationMin = 15,
                    topic = "fitness"
                ),
                FallbackItem(
                    message = "A short walk beats another ten minutes of scrolling.",
                    activity = "Take a brisk walk without your phone",
                    durationMin = 20,
                    topic = "fitness"
                )
            ),
            "gaming" to listOf(
                FallbackItem(
                    message = "Give your hands and eyes a screen reset for a bit.",
                    activity = "Grab water and stretch wrists and neck",
                    durationMin = 10,
                    topic = "gaming"
                ),
                FallbackItem(
                    message = "Pause the feed and sketch or plan something offline.",
                    activity = "Jot down a game idea on paper",
                    durationMin = 15,
                    topic = "gaming"
                ),
                FallbackItem(
                    message = "Step away from the screen for a quick desk reset.",
                    activity = "Tidy your desk and step onto the balcony",
                    durationMin = 10,
                    topic = "gaming"
                )
            ),
            "music" to listOf(
                FallbackItem(
                    message = "Step away from the screen and enjoy music purely by ear.",
                    activity = "Listen to one album track eyes closed",
                    durationMin = 10,
                    topic = "music"
                ),
                FallbackItem(
                    message = "Got a rhythm stuck in your head? Practice offline.",
                    activity = "Practice humming, beats, or an instrument",
                    durationMin = 15,
                    topic = "music"
                ),
                FallbackItem(
                    message = "Take a calm break away from bright short videos.",
                    activity = "Make tea and listen to calm audio",
                    durationMin = 15,
                    topic = "music"
                )
            ),
            "travel" to listOf(
                FallbackItem(
                    message = "Swap travel clips for a bit of fresh air outside.",
                    activity = "Walk around your block and notice 3 details",
                    durationMin = 15,
                    topic = "travel"
                ),
                FallbackItem(
                    message = "Turn travel inspo into an actual mini plan on paper.",
                    activity = "Sketch a weekend day-trip checklist",
                    durationMin = 15,
                    topic = "travel"
                ),
                FallbackItem(
                    message = "Step outside for real daylight and a change of scene.",
                    activity = "Sit outdoors for 10 min without phone",
                    durationMin = 10,
                    topic = "travel"
                )
            ),
            "tech" to listOf(
                FallbackItem(
                    message = "Rest your eyes from tech clips and sketch on paper.",
                    activity = "Write 3 project ideas in a notebook",
                    durationMin = 15,
                    topic = "tech"
                ),
                FallbackItem(
                    message = "Give your brain space to digest what you just saw.",
                    activity = "Do a 15-min walk with no headphones",
                    durationMin = 15,
                    topic = "tech"
                ),
                FallbackItem(
                    message = "Quick screen detox—tidy your workspace offline.",
                    activity = "Clear desk and organize cables or notes",
                    durationMin = 15,
                    topic = "tech"
                )
            ),
            "default" to listOf(
                FallbackItem(
                    message = "Nice pause spot—step away from the phone for 10 minutes.",
                    activity = "Drink a glass of water and stretch",
                    durationMin = 10,
                    topic = "default"
                ),
                FallbackItem(
                    message = "Give your eyes a quick rest from short-form clips.",
                    activity = "Take a short walk around your home",
                    durationMin = 10,
                    topic = "default"
                ),
                FallbackItem(
                    message = "Reset your focus with a quick offline breather.",
                    activity = "Step outside for 10 min of fresh air",
                    durationMin = 10,
                    topic = "default"
                )
            )
        )

        private val TOPIC_ALIASES: Map<String, String> = mapOf(
            "cooking" to "cooking",
            "food" to "cooking",
            "recipe" to "cooking",
            "baking" to "cooking",
            "sports" to "sports",
            "football" to "sports",
            "cricket" to "sports",
            "fitness" to "fitness",
            "gym" to "fitness",
            "workout" to "fitness",
            "exercise" to "fitness",
            "gaming" to "gaming",
            "games" to "gaming",
            "music" to "music",
            "movies" to "music",
            "songs" to "music",
            "travel" to "travel",
            "places" to "travel",
            "news" to "travel",
            "tech" to "tech",
            "study" to "tech",
            "coding" to "tech",
            "programming" to "tech",
            "default" to "default"
        )

        fun sanitizeField(raw: String): String =
            UrlSafety.stripControlChars(raw).take(MAX_TEXT_FIELD_CHARS)

        /**
         * Pairs up to [limit] recent [ReelDigestEntity] rows of a session with their
         * corresponding [ReelView.dwellMs] values. Handles both Instagram (`reelId > 0`)
         * and generic YouTube/TikTok reels (`reelId == 0`).
         */
        fun pairSessionDigests(
            views: List<ReelView>,
            digests: List<ReelDigestEntity>,
            limit: Int = MAX_SESSION_DIGESTS
        ): List<SessionReelSample> {
            if (views.isEmpty() || digests.isEmpty() || limit <= 0) return emptyList()
            val unusedViews = views.sortedByDescending { it.startEpoch }.toMutableList()
            val orderedDigests = digests.sortedByDescending { it.createdAt }
            val result = ArrayList<SessionReelSample>(minOf(limit, orderedDigests.size))

            for (digest in orderedDigests) {
                if (result.size >= limit) break
                val matchedIdx = findMatchingViewIndex(unusedViews, digest) ?: continue
                val view = unusedViews.removeAt(matchedIdx)
                result.add(
                    SessionReelSample(
                        topic = digest.topic,
                        place = digest.place,
                        topPhrases = JsonCodec.decodeLines(digest.topPhrases),
                        dwellMs = view.dwellMs
                    )
                )
            }
            return result
        }

        private fun findMatchingViewIndex(
            views: List<ReelView>,
            digest: ReelDigestEntity
        ): Int? {
            if (digest.reelId > 0L) {
                var bestIdx: Int? = null
                var bestDiff = Long.MAX_VALUE
                for (i in views.indices) {
                    val v = views[i]
                    if (v.reelId == digest.reelId &&
                        v.packageName == digest.packageName &&
                        digest.createdAt >= v.startEpoch - 5_000L
                    ) {
                        val diff = abs(digest.createdAt - v.endEpoch)
                        if (diff < bestDiff) {
                            bestDiff = diff
                            bestIdx = i
                        }
                    }
                }
                if (bestIdx != null) return bestIdx
            }

            var bestIdx: Int? = null
            var bestDiff = Long.MAX_VALUE
            for (i in views.indices) {
                val v = views[i]
                if (v.packageName == digest.packageName &&
                    (digest.reelId == 0L || v.reelId == 0L) &&
                    digest.createdAt >= v.startEpoch - 5_000L
                ) {
                    val diff = abs(digest.createdAt - v.endEpoch)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIdx = i
                    }
                }
            }
            return bestIdx
        }

        fun aggregateSession(samples: List<SessionReelSample>): AggregatedSession {
            val qualified = samples.filter { it.dwellMs >= MIN_AGGREGATE_DWELL_MS }
            if (qualified.isEmpty()) {
                return AggregatedSession(topTopics = emptyList(), place = null)
            }

            data class TopicBucket(
                var totalDwellMs: Long = 0L,
                var reels: Int = 0,
                val phraseCounts: LinkedHashMap<String, Int> = LinkedHashMap()
            )

            val buckets = LinkedHashMap<String, TopicBucket>()
            val placeCounts = LinkedHashMap<String, Int>()

            for (sample in qualified) {
                val cleanPlace = sample.place?.let(::sanitizeField)?.lowercase(Locale.ROOT)
                    ?.takeIf { it.isNotEmpty() }
                if (cleanPlace != null) {
                    placeCounts[cleanPlace] = (placeCounts[cleanPlace] ?: 0) + 1
                }

                val cleanTopic = sample.topic?.let(::sanitizeField)?.lowercase(Locale.ROOT)
                    ?.takeIf { it.isNotEmpty() }
                    ?: continue

                val bucket = buckets.getOrPut(cleanTopic) { TopicBucket() }
                bucket.totalDwellMs += sample.dwellMs
                bucket.reels += 1
                for (rawPhrase in sample.topPhrases) {
                    val phrase = sanitizeField(rawPhrase)
                    if (phrase.isNotEmpty()) {
                        bucket.phraseCounts[phrase] = (bucket.phraseCounts[phrase] ?: 0) + 1
                    }
                }
            }

            val topTopics = buckets.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, TopicBucket>> { it.value.totalDwellMs }
                        .thenByDescending { it.value.reels }
                )
                .take(MAX_TOPICS)
                .map { (topic, bucket) ->
                    val phrases = bucket.phraseCounts.entries
                        .sortedByDescending { it.value }
                        .take(MAX_PHRASES)
                        .map { it.key }
                    TopicSummary(
                        topic = topic,
                        watchSec = (bucket.totalDwellMs / 1000L).toInt(),
                        reels = bucket.reels,
                        phrases = phrases
                    )
                }

            val frequentPlace = placeCounts.entries
                .filter { it.value >= 2 }
                .maxByOrNull { it.value }
                ?.key

            return AggregatedSession(
                topTopics = topTopics,
                place = frequentPlace
            )
        }

        fun pickFallbackRecommendation(
            topTopic: String?,
            pastIgnored: List<String>
        ): Recommendation {
            val ignoredLower = pastIgnored
                .map { sanitizeField(it).lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
                .toSet()

            val normalizedTopic = topTopic?.let(::sanitizeField)?.lowercase(Locale.ROOT).orEmpty()
            val mappedKey = TOPIC_ALIASES[normalizedTopic] ?: "default"
            val candidates = FALLBACK_ACTIVITIES[mappedKey] ?: FALLBACK_ACTIVITIES.getValue("default")
            val defaultCandidates = FALLBACK_ACTIVITIES.getValue("default")

            val picked = candidates.firstOrNull {
                it.activity.lowercase(Locale.ROOT) !in ignoredLower
            } ?: defaultCandidates.firstOrNull {
                it.activity.lowercase(Locale.ROOT) !in ignoredLower
            } ?: defaultCandidates.first()

            return Recommendation(
                message = picked.message,
                activity = picked.activity,
                durationMin = picked.durationMin,
                topic = picked.topic,
                type = RecommendationType.NONE,
                actionQuery = null,
                url = null,
                isFallback = true
            )
        }
    }
}
