package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.OcrSnapshot
import com.dynobyte.mindscroll.data.TextSnapshot

/**
 * Conditional, rule-based on-device topic classifier using only captured captions, hashtags,
 * filtered accessibility text, and optional OCR lines. Uncertain samples fall back to "Unknown".
 */
object ContentTopicClassifier {

    const val TOPIC_UNKNOWN = "Unknown"
    private const val MIN_CONFIDENCE_THRESHOLD = 0.35f

    private val excludedUiPrefixes = listOf(
        "comment number is",
        "followed by",
        "like number is",
        "view all"
    )

    private val topicKeywords: Map<String, Set<String>> = linkedMapOf(
        "Tech & Coding" to setOf(
            "code", "coding", "programming", "python", "kotlin", "java", "javascript",
            "flutter", "android", "ai", "ml", "llm", "tech", "software", "developer",
            "dev", "github", "startup", "linux", "computer", "cyber"
        ),
        "Comedy & Memes" to setOf(
            "meme", "memes", "funny", "comedy", "humor", "humour", "joke", "skit",
            "relatable", "pov", "parody", "laugh", "lol", "roast", "prank"
        ),
        "Fitness" to setOf(
            "fitness", "gym", "workout", "cardio", "protein", "lift", "muscle",
            "running", "marathon", "yoga", "stretch", "calisthenics", "health", "diet"
        ),
        "Music" to setOf(
            "music", "song", "lyrics", "guitar", "piano", "beats", "remix", "concert",
            "album", "singer", "rap", "hiphop", "lofi", "melody", "cover"
        ),
        "Gaming" to setOf(
            "game", "gaming", "gamer", "esports", "valorant", "minecraft", "roblox",
            "fortnite", "ps5", "xbox", "nintendo", "steam", "speedrun", "gameplay"
        ),
        "News & World" to setOf(
            "news", "breaking", "politics", "economy", "election", "world", "climate",
            "finance", "market", "stocks", "crypto", "headline", "report"
        ),
        "Study & Career" to setOf(
            "study", "exam", "college", "university", "career", "interview", "resume",
            "job", "internship", "productivity", "notes", "learning", "lecture", "math"
        ),
        "Art & Design" to setOf(
            "art", "design", "ui", "ux", "drawing", "sketch", "illustration", "anime",
            "painting", "photography", "photo", "cinema", "film", "edit", "3d"
        )
    )

    private val tokenSplitRegex = Regex("[^a-z0-9]+")

    internal data class ClassificationResult(
        val topic: String,
        val confidence: Float
    )

    fun summarize(
        textSnapshots: List<TextSnapshot>,
        ocrSnapshots: List<OcrSnapshot>
    ): TopicDistributionSummary {
        val textSamples = textSnapshots.mapNotNull(::extractSupportedText)
        val ocrSamples = ocrSnapshots.mapNotNull(::extractSupportedOcr)
        val allSamples = textSamples + ocrSamples

        if (allSamples.isEmpty()) {
            return TopicDistributionSummary(
                available = false,
                totalSamples = 0
            )
        }

        val results = allSamples.map(::classifyText)
        val counts = linkedMapOf<String, MutableList<Float>>()
        results.forEach { result ->
            counts.getOrPut(result.topic) { mutableListOf() }.add(result.confidence)
        }

        val total = results.size
        val unknownCount = counts[TOPIC_UNKNOWN]?.size ?: 0
        val classifiedCount = total - unknownCount

        val slices = counts.entries
            .map { (topic, confidences) ->
                TopicSlice(
                    topic = topic,
                    count = confidences.size,
                    share = confidences.size.toFloat() / total.toFloat(),
                    averageConfidence = confidences.average().toFloat()
                )
            }
            .sortedWith(
                compareBy<TopicSlice> { it.topic == TOPIC_UNKNOWN }
                    .thenByDescending { it.count }
                    .thenBy { it.topic }
            )

        return TopicDistributionSummary(
            available = true,
            totalSamples = total,
            textSampleCount = textSamples.size,
            ocrSampleCount = ocrSamples.size,
            classifiedCount = classifiedCount,
            unknownCount = unknownCount,
            slices = slices
        )
    }

    internal fun extractSupportedText(snapshot: TextSnapshot): String? {
        val parts = buildList {
            if (snapshot.hashtags.isNotBlank()) add(snapshot.hashtags)
            if (!snapshot.caption.isNullOrBlank()) add(snapshot.caption)
            if (isEmpty()) {
                val items = JsonCodec.decodeTextItems(snapshot.itemsJson)
                items.asSequence()
                    .map { it.text.trim() }
                    .filter { text ->
                        text.length >= 12 &&
                            excludedUiPrefixes.none { prefix ->
                                text.startsWith(prefix, ignoreCase = true)
                            }
                    }
                    .take(3)
                    .forEach { add(it) }
            }
        }
        val combined = parts.joinToString(" ").trim()
        return combined.takeIf { it.length >= 4 }
    }

    internal fun extractSupportedOcr(snapshot: OcrSnapshot): String? {
        if (snapshot.lineCount <= 0) return null
        val lines = JsonCodec.decodeLines(snapshot.linesJson)
            .map { it.trim() }
            .filter { it.length >= 4 }
        val combined = lines.joinToString(" ").trim()
        return combined.takeIf { it.length >= 6 }
    }

    internal fun classifyText(rawText: String): ClassificationResult {
        val tokens = rawText.lowercase()
            .split(tokenSplitRegex)
            .filter { it.length >= 2 }
            .toSet()

        if (tokens.isEmpty()) {
            return ClassificationResult(TOPIC_UNKNOWN, 0f)
        }

        var bestTopic = TOPIC_UNKNOWN
        var bestMatches = 0
        var secondMatches = 0

        topicKeywords.forEach { (topic, keywords) ->
            val matches = tokens.count { keywords.contains(it) }
            if (matches > bestMatches) {
                secondMatches = bestMatches
                bestMatches = matches
                bestTopic = topic
            } else if (matches > secondMatches) {
                secondMatches = matches
            }
        }

        if (bestMatches == 0) {
            return ClassificationResult(TOPIC_UNKNOWN, 0f)
        }

        val margin = (bestMatches - secondMatches).coerceAtLeast(0)
        val rawConfidence = (0.35f + bestMatches * 0.18f + margin * 0.12f).coerceIn(0f, 0.95f)
        return if (rawConfidence < MIN_CONFIDENCE_THRESHOLD) {
            ClassificationResult(TOPIC_UNKNOWN, rawConfidence)
        } else {
            ClassificationResult(bestTopic, rawConfidence)
        }
    }
}
