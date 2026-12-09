package com.dynobyte.mindscroll.ui

enum class FeedType {
    SCROLL, CLICK, TEXT, SESSION, OCR, REEL, ERROR
}

data class FeedItem(
    val id: String,
    val type: FeedType,
    val timestamp: Long,
    val packageName: String,
    val summary: String,
    val detail: String
)

data class TableCounts(
    val scrolls: Int = 0,
    val clicks: Int = 0,
    val texts: Int = 0,
    val sessions: Int = 0,
    val ocr: Int = 0,
    val reels: Int = 0
)

data class MatrixCounts(
    val anyEvent: Map<String, Int> = emptyMap(),
    val scroll: Map<String, Int> = emptyMap(),
    val text: Map<String, Int> = emptyMap(),
    val caption: Map<String, Int> = emptyMap(),
    val hashtags: Map<String, Int> = emptyMap(),
    val engagement: Map<String, Int> = emptyMap(),
    val ocr: Map<String, Int> = emptyMap(),
    val reels: Map<String, Int> = emptyMap(),
    val ocrCheckpoints: Map<String, Int> = emptyMap()
)
