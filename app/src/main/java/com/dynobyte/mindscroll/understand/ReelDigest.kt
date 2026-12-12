package com.dynobyte.mindscroll.understand

/** One reel, understood from its OCR text and its dwell behaviour. */
data class ReelDigest(
    val reelId: Long,
    val author: String,
    val topic: String?,
    val topicConfidence: Float,
    val place: String?,
    val hashtags: List<String>,
    val topPhrases: List<String>,
    val wantedWeight: Float,
    val rawWordCount: Int,
    val keptWordCount: Int
)

data class CleanResult(
    val words: List<String>,
    val dropped: Map<String, Int>
)
