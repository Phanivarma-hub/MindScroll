package com.dynobyte.mindscroll.intelligence

data class TopicSlice(
    val topic: String,
    val count: Int,
    val share: Float,
    val averageConfidence: Float
)

data class TopicDistributionSummary(
    val available: Boolean = false,
    val totalSamples: Int = 0,
    val textSampleCount: Int = 0,
    val ocrSampleCount: Int = 0,
    val classifiedCount: Int = 0,
    val unknownCount: Int = 0,
    val slices: List<TopicSlice> = emptyList(),
    val sentimentNote: String =
        "Sentiment classification stays disabled: short noisy captions and OCR lines are unreliable for sentiment inference.",
    val limitationNote: String =
        "Rule-based classification covers captured captions, hashtags, and optional OCR only; feeds without readable metadata fall back to Unknown."
)
