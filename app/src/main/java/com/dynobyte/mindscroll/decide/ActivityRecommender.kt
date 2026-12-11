package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.dynobyte.mindscroll.understand.ReelDigest
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException

/** One activity-recommender cadence decision. */
data class ActivityUpdate(
    val activityDue: Boolean,
    val reelsSinceLast: Int,
    val activitiesShown: Int
)

/**
 * Picks when to offer a non-scrolling activity and asks the LLM what link to show.
 *
 * This is deliberately unrelated to doomscrolling. Its job is "you have been here a
 * while, here is something else worth doing", so the trigger counts watched reels
 * (>= [WATCH_MS] dwell): one card every [REELS_PER_ACTIVITY] watched reels in a session.
 * Doomscroll detection decides whether to interrupt; this decides whether to redirect.
 */
class ActivityRecommender(
    private val llmCall: suspend (systemPrompt: String, userPrompt: String) -> String = { _, _ ->
        throw IllegalStateException("LLM client is not configured")
    }
) {

    constructor(client: LlmClient) : this({ system, user -> client.call(user, system) })

    private data class LlmInputPayload(
        val author: String,
        val topic: String?,
        val topicConfidence: Float,
        val place: String?,
        val hashtags: List<String>,
        val topPhrases: List<String>,
        val wantedWeight: Float,
        val dwellMs: Long,
        val sessionDepth: Int,
        val daypart: Int
    )

    private val gson = Gson()
    private val lock = Any()

    private var reelsSinceLast = 0
    private var showsThisSession = 0
    private var lastSessionId = 0L
    private var lastDismissEpoch: Long? = null

    val modelVersion: Int get() = MODEL_VERSION
    val shownThisSession: Int get() = synchronized(lock) { showsThisSession }
    val reelsSinceLastActivity: Int get() = synchronized(lock) { reelsSinceLast }

    /**
     * Consumes one closed reel. Only real watches (`dwellMs >= WATCH_MS`) increment the
     * cadence counter; quick flicks never accumulate toward an activity card.
     */
    fun ingest(facts: NudgeFacts, dwellMs: Long, endEpoch: Long): ActivityUpdate = synchronized(lock) {
        if (facts.sessionId != lastSessionId) {
            lastSessionId = facts.sessionId
            reelsSinceLast = 0
            showsThisSession = 0
            lastDismissEpoch = null
        }

        val watched = dwellMs >= WATCH_MS
        if (watched) {
            reelsSinceLast++
        }

        val activityDue = watched &&
            reelsSinceLast >= REELS_PER_ACTIVITY &&
            guardsPass(facts, endEpoch)

        ActivityUpdate(
            activityDue = activityDue,
            reelsSinceLast = reelsSinceLast,
            activitiesShown = showsThisSession
        )
    }

    /**
     * Calls the LLM with the reel digest and session context and returns a validated
     * [Recommendation], or `null` if the call, JSON parse, or URL validation fails.
     */
    suspend fun getRecommendation(
        digest: ReelDigest?,
        context: RecommendationContext,
        onError: (String, Throwable?) -> Unit = { _, _ -> }
    ): Recommendation? {
        val prompt = buildLLMPrompt(digest, context)
        val raw = try {
            llmCall(SYSTEM_PROMPT, prompt)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onError("LLM call failed: ${t.message}", t)
            return null
        }

        val parsed = parseRecommendation(raw)
        if (parsed == null) {
            onError("LLM returned invalid or unsafe recommendation", null)
        }
        return parsed
    }

    fun buildLLMPrompt(digest: ReelDigest?, context: RecommendationContext): String {
        val author = (digest?.author?.takeIf { it.isNotBlank() } ?: context.authorFallback)
            .trim()
            .take(MAX_TEXT_FIELD_CHARS)
        val payload = LlmInputPayload(
            author = author,
            topic = digest?.topic?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TEXT_FIELD_CHARS),
            topicConfidence = digest?.topicConfidence ?: 0f,
            place = digest?.place?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TEXT_FIELD_CHARS),
            hashtags = digest?.hashtags.orEmpty()
                .mapNotNull { it.trim().takeIf(String::isNotEmpty)?.take(MAX_TEXT_FIELD_CHARS) }
                .take(MAX_HASHTAGS),
            topPhrases = digest?.topPhrases.orEmpty()
                .mapNotNull { it.trim().takeIf(String::isNotEmpty)?.take(MAX_TEXT_FIELD_CHARS) }
                .take(MAX_PHRASES),
            wantedWeight = digest?.wantedWeight ?: 0f,
            dwellMs = context.dwellMs.coerceAtLeast(0L),
            sessionDepth = context.sessionDepth.coerceAtLeast(1),
            daypart = context.daypart.coerceIn(0, 3)
        )
        return gson.toJson(payload)
    }

    fun parseRecommendation(rawResponse: String): Recommendation? {
        val jsonText = extractJsonObject(rawResponse) ?: return null
        val root = try {
            val parsed = JsonParser.parseString(jsonText)
            if (!parsed.isJsonObject) return null
            parsed.asJsonObject
        } catch (_: Throwable) {
            return null
        }

        val url = root.stringOrNull("url") ?: return null
        val label = root.stringOrNull("label") ?: return null
        val typeWire = root.stringOrNull("type") ?: return null
        val type = RecommendationType.fromWire(typeWire) ?: return null
        return UrlSafety.validateRecommendation(url, label, type)
    }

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
        }
    }

    /** Called when the user dismisses the card or it auto-dismisses. */
    fun resolveCard(endEpoch: Long) {
        synchronized(lock) {
            lastDismissEpoch = endEpoch
            reelsSinceLast = 0
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            reelsSinceLast = reelsSinceLast,
            showsThisSession = showsThisSession,
            lastSessionId = lastSessionId,
            lastDismissEpoch = lastDismissEpoch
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

        synchronized(lock) {
            reelsSinceLast = snapshot.reelsSinceLast.coerceAtLeast(0)
            showsThisSession = snapshot.showsThisSession.coerceAtLeast(0)
            lastSessionId = snapshot.lastSessionId
            lastDismissEpoch = snapshot.lastDismissEpoch
        }
    }

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun com.google.gson.JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (!el.isJsonPrimitive || !el.asJsonPrimitive.isString) return null
        return el.asString.trim().takeIf { it.isNotEmpty() }
    }

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val reelsSinceLast: Int = 0,
        val showsThisSession: Int = 0,
        val lastSessionId: Long = 0L,
        val lastDismissEpoch: Long? = null
    )

    companion object {
        const val STATE_KEY = "activity"
        const val MODEL_VERSION = 2

        /** A glance is not a watch. Matches `NudgeDetector.WATCH_MS`. */
        const val WATCH_MS = 5_000L
        const val REELS_PER_ACTIVITY = 20
        const val MAX_ACTIVITIES_PER_SESSION = 5
        const val DISMISS_COOLDOWN_MS = 10L * 60L * 1000L

        private const val MAX_TEXT_FIELD_CHARS = 100
        private const val MAX_HASHTAGS = 10
        private const val MAX_PHRASES = 5

        val SYSTEM_PROMPT: String = """
            You are a concise action recommender. Given a short-video digest, return exactly one actionable link the user can tap.
            Allowed link types:
            - youtube -> https://www.youtube.com/... (search or video)
            - web -> any https:// URL (article, product, creator site, etc.)
            - app -> a deep-link the OS can handle (youtube://, instagram://, twitter://, maps://, geo:, spotify://)
            Rules:
            1. Prefer YouTube when a clear topic exists.
            2. Prefer creator profile (app or web) when author is strong and topic is weak.
            3. Prefer a relevant web article/product when place or specific entity is detected.
            4. Never return instagram.com/explore/tags/... — hashtags are low value.
            5. If nothing is confident, return a generic "Discover more on YouTube" search for the topic or author.
            6. Output only valid JSON: {"url": "...", "label": "...", "type": "youtube|web|app"}.
        """.trimIndent()
    }
}
