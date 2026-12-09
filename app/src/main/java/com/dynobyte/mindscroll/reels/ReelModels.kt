package com.dynobyte.mindscroll.reels

enum class ReelMood { CALM, AMBER, RED }

enum class ReelDirection { FORWARD, BACK }

data class CurrentReel(
    val packageName: String,
    val key: String,
    val author: String,
    val startElapsed: Long,
    val startEpoch: Long,
    val likeCountText: String,
    val indexAtStart: Int?,
    val direction: ReelDirection,
    var commentsOpen: Boolean = false,
    var engaged: Boolean = false
)

data class ReelStats(
    val inReelsMode: Boolean = false,
    val packageName: String? = null,
    val sessionId: Long? = null,
    val sessionActive: Boolean = false,
    val sessionCount: Int = 0,
    val sessionRawScrolls: Int = 0,
    val forwardCount: Int = 0,
    val backCount: Int = 0,
    val currentAuthor: String? = null,
    val currentIndex: Int? = null,
    val commentsOpen: Boolean = false,
    val lastDwellMs: Long? = null,
    val lastDwellClass: String? = null,
    val averageDwellMs: Long? = null,
    val medianDwellMs: Long? = null,
    val reelsPerMinute: Int = 0,
    val quickSkipStreak: Int = 0,
    val sessionElapsedMs: Long = 0L,
    val mood: ReelMood = ReelMood.CALM
)

object DwellClasses {
    const val SKIP = "SKIP"
    const val GLANCE = "GLANCE"
    const val WATCH = "WATCH"
    const val ENGAGED = "ENGAGED"
    const val LINGER = "LINGER"
}
