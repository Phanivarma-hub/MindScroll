package com.dynobyte.mindscroll.reels

import kotlin.math.abs

/**
 * Maximum like-count delta treated as jitter on the same reel (e.g., liking/unliking or live count
 * ticks) rather than a different reel.
 */
internal const val LIKE_JITTER_TOLERANCE = 1L

/** Window within which same-direction generic scroll events without an index jump coalesce. */
internal const val GENERIC_FLING_COALESCE_MS = 280L

/** Maximum forward adapter-index gap bridged as passed reels on a single fast fling. */
internal const val MAX_SKIPPED_INDEX_ADVANCE = 5

/** Minimum Y scroll delta (px) treated as an intentional swipe when adapter indices are absent/static. */
internal const val MIN_GENERIC_SCROLL_DELTA_PX = 40f

private val LIKE_COUNT_VALUE_REGEX = Regex("(\\d+(?:\\.\\d+)?)\\s*([KMB])?")

internal fun parseLikeCountValue(text: String): Long? {
    val normalized = text.trim().replace(",", "").uppercase()
    if (normalized.isEmpty()) return null
    val match = LIKE_COUNT_VALUE_REGEX.find(normalized) ?: return null
    val number = match.groupValues[1].toDoubleOrNull() ?: return null
    val multiplier = when (match.groupValues[2]) {
        "K" -> 1_000.0
        "M" -> 1_000_000.0
        "B" -> 1_000_000_000.0
        else -> 1.0
    }
    return (number * multiplier).toLong()
}

private fun likeJitterTolerance(previousText: String, currentText: String): Long {
    val combined = "${previousText.uppercase()}|${currentText.uppercase()}"
    return when {
        'B' in combined -> 100_000_000L
        'M' in combined -> 100_000L
        'K' in combined -> 100L
        else -> LIKE_JITTER_TOLERANCE
    }
}

internal fun isLikeCountWithinJitter(
    previousAuthor: String,
    previousLikeCountText: String,
    author: String,
    likeCountText: String
): Boolean {
    if (author.isBlank() || author != previousAuthor) return false
    val previous = parseLikeCountValue(previousLikeCountText) ?: return false
    val current = parseLikeCountValue(likeCountText) ?: return false
    return abs(current - previous) <= likeJitterTolerance(previousLikeCountText, likeCountText)
}

/**
 * Checks whether a like-count change on the active reel represents either ±1 like jitter or
 * asynchronous binding/hydration of the like-count text on the same author.
 */
internal fun isSameAuthorLikeHydrationOrJitter(
    previousAuthor: String,
    previousLikeCountText: String,
    author: String,
    likeCountText: String
): Boolean {
    if (author.isBlank() || author != previousAuthor) return false
    if (previousLikeCountText.isBlank() || likeCountText.isBlank()) return true
    return isLikeCountWithinJitter(previousAuthor, previousLikeCountText, author, likeCountText)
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
    private val skippedIndices = HashSet<Int>()
    var maxIndexReached: Int? = null
        private set

    fun clear() {
        seenKeys.clear()
        seenEntries.clear()
        authorsByIndex.clear()
        skippedIndices.clear()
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

    /** Advances `maxIndexReached` across an intermediate adapter index passed during a fast fling. */
    fun recordSkippedIndex(index: Int) {
        skippedIndices.add(index)
        val currentMax = maxIndexReached
        if (currentMax == null || index > currentMax) {
            maxIndexReached = index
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

        // A previously seen non-blank reel identity (or ±1 like jitter on it) stays a revisit even
        // if the adapter index drifts by +1 on a viewport peek or overscroll.
        if (likeCountText.isNotBlank()) {
            if (key in seenKeys) return true
            if (seenEntries.any {
                    it.likeCountText.isNotBlank() &&
                        isLikeCountWithinJitter(it.author, it.likeCountText, author, likeCountText)
                }
            ) {
                return true
            }
        }

        val frontier = maxIndexReached
        if (index != null && frontier != null) {
            if (index > frontier) {
                // Strictly past the highest index seen so far in this session.
                return false
            }
            if (index < frontier) {
                // Only treat sub-frontier forward positions as revisits if that index was skipped
                // earlier or this reel/author was actually observed before, so adapter resets do
                // not suppress brand-new reels for the rest of the session.
                if (index in skippedIndices) return true
                if (key in seenKeys) return true
                if (author.isBlank()) return true
                if (authorsByIndex[index]?.contains(author) == true) return true
                return seenEntries.any {
                    isLikeCountWithinJitter(it.author, it.likeCountText, author, likeCountText)
                }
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
    val position: Int = 0,
    val steps: Int = 1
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
    private var hasDynamicIndices = false
    private var position = 0
    private var maxPosition = 0
    private var activeAdapterIndex: Int? = null
    private var lastToIndex: Int? = null
    private var lastFromIndex: Int? = null
    private var lastTransitionElapsed = 0L
    private var lastDirection = ReelDirection.FORWARD

    fun reset() {
        initialized = false
        hasScrollTransition = false
        hasDynamicIndices = false
        position = 0
        maxPosition = 0
        activeAdapterIndex = null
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
        hasDynamicIndices = toIndex != null && fromIndex != null && toIndex != fromIndex
        position = toIndex ?: fromIndex ?: 0
        maxPosition = position
        activeAdapterIndex = toIndex ?: fromIndex
        lastToIndex = toIndex
        lastFromIndex = fromIndex
        lastTransitionElapsed = if (fromScroll) eventElapsed else 0L
        lastDirection = ReelDirection.FORWARD
    }

    /**
     * Evaluates a new scroll event (`TYPE_VIEW_SCROLLED`) on a generic feed.
     * When dynamic adapter indices are available, pairs scroll-start (`from=N, to=N+1`) and
     * settle (`from=N+1, to=N+1`) events into a single step and bridges bounded fast-fling
     * index skips. Falls back to `scrollDeltaY` + `coalesceWindowMs` when indices are static/null.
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
                position = position,
                steps = 1
            )
        }

        val toMoved = toIndex != null && lastToIndex != null && toIndex != lastToIndex
        val fromMoved = fromIndex != null && lastFromIndex != null && fromIndex != lastFromIndex
        val indexMoved = toMoved || fromMoved
        if (indexMoved || (toIndex != null && fromIndex != null && toIndex != fromIndex)) {
            hasDynamicIndices = true
        }

        if (hasDynamicIndices && (toIndex != null || fromIndex != null)) {
            return onDynamicIndexScroll(toIndex, fromIndex, eventElapsed)
        }

        // Ignore zero-delta and sub-threshold micro-scroll noise when adapter indices did not move.
        if (!indexMoved && scrollDeltaY != null && abs(scrollDeltaY) < MIN_GENERIC_SCROLL_DELTA_PX) {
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
            position = position,
            steps = 1
        )
    }

    private fun onDynamicIndexScroll(
        toIndex: Int?,
        fromIndex: Int?,
        eventElapsed: Long
    ): GenericScrollStep {
        val currentAdapter = activeAdapterIndex
        if (currentAdapter == null) {
            val anchor = toIndex ?: fromIndex ?: 0
            activeAdapterIndex = anchor
            position++
            val isRevisit = position <= maxPosition
            if (!isRevisit) maxPosition = position
            if (toIndex != null) lastToIndex = toIndex
            if (fromIndex != null) lastFromIndex = fromIndex
            hasScrollTransition = true
            lastTransitionElapsed = eventElapsed
            return GenericScrollStep(
                accepted = true,
                direction = ReelDirection.FORWARD,
                isRevisit = isRevisit,
                position = position,
                steps = 1
            )
        }

        // Determine the newly exposed target adapter index relative to the active item.
        // Forward scroll: (from=N, to=N+1) -> toIndex > currentAdapter.
        // Forward settle: (from=N+1, to=N+1) -> both equal currentAdapter (ignored).
        // Back scroll: (from=N, to=N+1) while active=N+1 -> fromIndex < currentAdapter.
        // Back settle: (from=N, to=N) -> both equal currentAdapter (ignored).
        val targetIndex = when {
            toIndex != null && toIndex > currentAdapter -> toIndex
            fromIndex != null && fromIndex < currentAdapter -> fromIndex
            toIndex != null && toIndex < currentAdapter -> toIndex
            fromIndex != null && fromIndex > currentAdapter -> fromIndex
            else -> currentAdapter
        }

        if (targetIndex == currentAdapter) {
            if (toIndex != null) lastToIndex = toIndex
            if (fromIndex != null) lastFromIndex = fromIndex
            return GenericScrollStep(accepted = false)
        }

        val delta = targetIndex - currentAdapter
        val direction = if (delta < 0) ReelDirection.BACK else ReelDirection.FORWARD
        activeAdapterIndex = targetIndex

        val steps: Int
        if (direction == ReelDirection.BACK) {
            val backDelta = -delta
            position = if (backDelta <= MAX_SKIPPED_INDEX_ADVANCE) {
                (position - backDelta).coerceAtLeast(0)
            } else {
                (position - 1).coerceAtLeast(0)
            }
            steps = 1
        } else if (delta <= MAX_SKIPPED_INDEX_ADVANCE) {
            val prevMax = maxPosition
            position += delta
            steps = (position - prevMax).coerceAtLeast(0)
            if (position > maxPosition) {
                maxPosition = position
            }
        } else {
            // Large discontinuous jump (e.g. feed reload or stack switch): advance by 1 new reel.
            position = maxOf(position + 1, maxPosition + 1)
            maxPosition = position
            steps = 1
        }

        val isRevisit = direction == ReelDirection.BACK || steps == 0
        if (toIndex != null) lastToIndex = toIndex
        if (fromIndex != null) lastFromIndex = fromIndex
        hasScrollTransition = true
        lastTransitionElapsed = eventElapsed
        lastDirection = direction

        return GenericScrollStep(
            accepted = true,
            direction = direction,
            isRevisit = isRevisit,
            position = position,
            steps = steps.coerceAtLeast(1)
        )
    }
}
