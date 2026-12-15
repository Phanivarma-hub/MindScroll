package com.dynobyte.mindscroll.reels

enum class ReelMood { CALM, AMBER, RED }

enum class ReelDirection { FORWARD, BACK }

/**
 * Observer interface for reel lifecycle events.
 * Implemented by OcrCheckpointScheduler to drive checkpoint-based OCR.
 */
interface ReelLifecycleObserver {
    fun onReelStarted(reel: CurrentReel)
    fun onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String)
    fun onReelCommentsOpened(reel: CurrentReel)
    fun onReelCommentsClosed(reel: CurrentReel)
    fun updateStats(stats: ReelStats)

    /** Called by ReelTracker.publishStats to get OCR scheduler state for inclusion in ReelStats. */
    fun getNextCheckpointIndex(): Int? = null
    fun getNextCheckpointAtElapsed(): Long? = null
    fun isOcrAttached(): Boolean = false
    fun getOcrSavedCount(): Int = 0
    fun getOcrDedupedCount(): Int = 0
    fun getOcrEmptyCount(): Int = 0
    fun getOcrSkippedCount(): Int = 0
}

data class CurrentReel(
    val packageName: String,
    val key: String,
    val author: String,
    val startElapsed: Long,
    val startEpoch: Long,
    /** Latest observed like-count text; updated in place when only the count jitters. */
    var likeCountText: String,
    val indexAtStart: Int?,
    val direction: ReelDirection,
    /** Unique reel ID assigned by ReelTracker. 0 for generic fallbacks. */
    val reelId: Long = 0,
    /** True when this reel was already visited earlier in the current session. */
    val isRevisit: Boolean = false,
    var commentsOpen: Boolean = false,
    /** Sticky: true once comments were opened, even if they were closed again. */
    var commentsOpened: Boolean = false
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
    val mood: ReelMood = ReelMood.CALM,
    val currentReelId: Long? = null,
    val nextCheckpointIndex: Int? = null,
    val nextCheckpointAtElapsed: Long? = null,
    val ocrAttached: Boolean = false,
    val ocrSavedCount: Int = 0,
    val ocrDedupedCount: Int = 0,
    val ocrEmptyCount: Int = 0,
    val ocrSkippedCount: Int = 0,
    val sessionSkipCount: Int = 0
)

object DwellClasses {
    const val SKIP = "SKIP"
    const val GLANCE = "GLANCE"
    const val WATCH = "WATCH"
    const val ENGAGED = "ENGAGED"
    const val LINGER = "LINGER"
}
