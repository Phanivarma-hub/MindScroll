package com.dynobyte.mindscroll.reels

import kotlin.math.abs

/**
 * Maximum like-count delta treated as jitter on the same reel (e.g., liking/unliking or live count
 * ticks) rather than a different reel.
 */
internal const val LIKE_JITTER_TOLERANCE = 1L

/** Window within which same-direction generic scroll events without an index jump coalesce. */
internal const val GENERIC_FLING_COALESCE_MS = 280L

private val LIKE_COUNT_DIGITS = Regex("\\d+")

internal fun parseLikeCountValue(text: String): Long? =
    LIKE_COUNT_DIGITS.find(text.replace(",", ""))?.value?.toLongOrNull()

internal fun isLikeCountWithinJitter(
    previousAuthor: String,
    previousLikeCountText: String,
    author: String,
    likeCountText: String
): Boolean {
    if (author.isBlank() || author != previousAuthor) return false
    val previous = parseLikeCountValue(previousLikeCountText) ?: return false
    val current = parseLikeCountValue(likeCountText) ?: return false
    return abs(current - previous) <= LIKE_JITTER_TOLERANCE
}

/**
 * Infers scroll direction from adapter index changes first, falling back to `scrollDeltaY`
 * (`< 0` means scrolling back toward earlier items; `> 0` means scrolling forward).
 */
internal fun inferScrollDirection(
    fromIndex: Int?,
    prevFromIndex: Int?,
    toIndex: Int?,
    prevToIndex: Int?,
    scrollDeltaY: Float?,
    fallback: ReelDirection = ReelDirection.FORWARD
): ReelDirection {
    if (toIndex != null && prevToIndex != null && toIndex != prevToIndex) {
        return if (toIndex < prevToIndex) ReelDirection.BACK else ReelDirection.FORWARD
    }
    if (fromIndex != null && prevFromIndex != null && fromIndex != prevFromIndex) {
        return if (fromIndex < prevFromIndex) ReelDirection.BACK else ReelDirection.FORWARD
    }
    if (scrollDeltaY != null && scrollDeltaY != 0f) {
        return if (scrollDeltaY < 0f) ReelDirection.BACK else ReelDirection.FORWARD
    }
    return fallback
}

/**
 * Tracks visited author-identified reels (e.g., Instagram Reels) within one session so scrolling
 * back to an earlier reel or re-advancing across previously visited reels does not double-count.
 */
internal class VisitedReelHistory {
    private data class SeenEntry(
        val key: String,
        val author: String,
        val likeCountText: String,
        val index: Int?
    )

    private val seenKeys = HashSet<String>()
    private val seenEntries = ArrayList<SeenEntry>()
    private val authorsByIndex = HashMap<Int, MutableSet<String>>()
    var maxIndexReached: Int? = null
        private set

    fun clear() {
        seenKeys.clear()
        seenEntries.clear()
        authorsByIndex.clear()
        maxIndexReached = null
    }

    /**
     * Records a reel observed in the current session. Should be called when entering the initial
     * reel and on every transition (including revisits so updated like counts stay matched).
     */
    fun record(key: String, author: String, likeCountText: String, index: Int?) {
        seenKeys.add(key)
        seenEntries.add(SeenEntry(key, author, likeCountText, index))
        if (index != null) {
            if (author.isNotBlank()) {
                authorsByIndex.getOrPut(index) { HashSet() }.add(author)
            }
            val currentMax = maxIndexReached
            if (currentMax == null || index > currentMax) {
                maxIndexReached = index
            }
        }
    }

    /**
     * Returns true if the candidate represents an already-visited reel or a backward/sub-frontier
     * position behind `maxIndexReached`.
     */
    fun isRevisit(
        key: String,
        author: String,
        likeCountText: String,
        index: Int?,
        direction: ReelDirection
    ): Boolean {
        if (direction == ReelDirection.BACK) return true

        val frontier = maxIndexReached
        if (index != null && frontier != null) {
            if (index > frontier) {
                // Strictly past the highest index seen so far in this session.
                return false
            }
            if (index < frontier) {
                return true
            }
            // index == frontier: revisit only if this reel (key, like-jitter, or author at frontier)
            // was seen before; a stuck constant adapter index with an unseen author stays new.
            if (key in seenKeys) return true
            if (author.isNotBlank() && authorsByIndex[index]?.contains(author) == true) return true
            return seenEntries.any {
                isLikeCountWithinJitter(it.author, it.likeCountText, author, likeCountText)
            }
        }

        if (key in seenKeys) return true
        return seenEntries.any {
            isLikeCountWithinJitter(it.author, it.likeCountText, author, likeCountText)
        }
    }
}

/** Result of evaluating a scroll event against a generic feed cursor (YouTube Shorts / TikTok). */
internal data class GenericScrollStep(
    val accepted: Boolean,
    val direction: ReelDirection = ReelDirection.FORWARD,
    val isRevisit: Boolean = false,
    val position: Int = 0
)

/**
 * Tracks logical feed cursor and fling coalescing for generic short-form feeds that lack
 * per-item author/like accessibility IDs (YouTube Shorts, TikTok).
 */
internal class GenericFeedCursor(
    private val coalesceWindowMs: Long = GENERIC_FLING_COALESCE_MS
) {
    private var initialized = false
    private var hasScrollTransition = false
    private var position = 0
    private var maxPosition = 0
    private var lastToIndex: Int? = null
    private var lastFromIndex: Int? = null
    private var lastTransitionElapsed = 0L
    private var lastDirection = ReelDirection.FORWARD

    fun reset() {
        initialized = false
        hasScrollTransition = false
        position = 0
        maxPosition = 0
        lastToIndex = null
        lastFromIndex = null
        lastTransitionElapsed = 0L
        lastDirection = ReelDirection.FORWARD
    }

    fun onEnter(
        toIndex: Int?,
        fromIndex: Int?,
        eventElapsed: Long,
        fromScroll: Boolean = false
    ) {
        initialized = true
        hasScrollTransition = fromScroll
        position = toIndex ?: 0
        maxPosition = position
        lastToIndex = toIndex
        lastFromIndex = fromIndex
        lastTransitionElapsed = if (fromScroll) eventElapsed else 0L
        lastDirection = ReelDirection.FORWARD
    }

    /**
     * Evaluates a new scroll event (`TYPE_VIEW_SCROLLED`) on a generic feed.
     * Drops zero-delta micro-scrolls and coalesces multi-event flings within `coalesceWindowMs`
     * when the adapter index has not moved.
     */
    fun onScroll(
        toIndex: Int?,
        fromIndex: Int?,
        scrollDeltaY: Float?,
        eventElapsed: Long
    ): GenericScrollStep {
        if (!initialized) {
            onEnter(toIndex, fromIndex, eventElapsed, fromScroll = true)
            return GenericScrollStep(
                accepted = true,
                direction = ReelDirection.FORWARD,
                isRevisit = false,
                position = position
            )
        }

        val toMoved = toIndex != null && lastToIndex != null && toIndex != lastToIndex
        val fromMoved = fromIndex != null && lastFromIndex != null && fromIndex != lastFromIndex
        val indexMoved = toMoved || fromMoved

        // Ignore explicit zero-delta noise when no adapter index changed.
        if (!indexMoved && scrollDeltaY == 0f) {
            return GenericScrollStep(accepted = false)
        }

        val direction = inferScrollDirection(
            fromIndex = fromIndex,
            prevFromIndex = lastFromIndex,
            toIndex = toIndex,
            prevToIndex = lastToIndex,
            scrollDeltaY = scrollDeltaY,
            fallback = lastDirection
        )

        // Multiple accessibility scroll events from one swipe/fling within the coalesce window
        // without an adapter index change represent the same reel transition.
        if (hasScrollTransition &&
            !indexMoved &&
            direction == lastDirection &&
            eventElapsed - lastTransitionElapsed < coalesceWindowMs
        ) {
            if (toIndex != null) lastToIndex = toIndex
            if (fromIndex != null) lastFromIndex = fromIndex
            return GenericScrollStep(accepted = false)
        }

        if (direction == ReelDirection.BACK) {
            if (position > 0) position--
        } else {
            position++
        }

        val isRevisit = direction == ReelDirection.BACK || position <= maxPosition
        if (!isRevisit && position > maxPosition) {
            maxPosition = position
        }

        if (toIndex != null) lastToIndex = toIndex
        if (fromIndex != null) lastFromIndex = fromIndex
        hasScrollTransition = true
        lastTransitionElapsed = eventElapsed
        lastDirection = direction

        return GenericScrollStep(
            accepted = true,
            direction = direction,
            isRevisit = isRevisit,
            position = position
        )
    }
}
