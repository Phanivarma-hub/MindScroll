package com.dynobyte.mindscroll.intelligence

enum class MssBand(val label: String) {
    UNAVAILABLE("No data"),
    CALM("Calm"),
    MODERATE("Moderate"),
    HIGH("High drift")
}

data class MssFactor(
    val code: String,
    val label: String,
    val weight: Double,
    val normalizedValue: Double?,
    val available: Boolean,
    val detail: String
)

data class MssResult(
    val score: Int? = null,
    val band: MssBand = MssBand.UNAVAILABLE,
    val isEstimate: Boolean = true,
    val factors: List<MssFactor> = emptyList(),
    val disclaimer: String =
        "Estimated from your daily scroll activity — for personal insight only, not medical advice.",
    val limitations: List<String> = emptyList()
)
