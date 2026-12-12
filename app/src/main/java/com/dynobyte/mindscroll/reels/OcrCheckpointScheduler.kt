package com.dynobyte.mindscroll.reels

import android.os.SystemClock
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.util.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MS_OCR_SCHED"

/**
 * Drives checkpoint-based OCR for the current reel.
 * One pending checkpoint job at a time; tail is unbounded but capped at MAX_CHECKPOINTS_PER_REEL.
 * Cancellation is O(1) via Job.cancel().
 */
class OcrCheckpointScheduler(
    private val repository: Repository,
    private val capturer: OcrCapturer
) : ReelLifecycleObserver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var currentJob: Job? = null
    private var currentReel: CurrentReel? = null
    private var checkpointIndex = 0
    private var lastOcrTextNormalized: String? = null

    @Volatile
    private var lastCaptureAttemptElapsed = 0L

    // OCR outcome counters for this scheduler instance
    private var ocrSavedCount = 0
    private var ocrDedupedCount = 0
    private var ocrEmptyCount = 0
    private var ocrSkippedCount = 0

    // Next checkpoint target info (for UI)
    private var nextCheckpointIdx: Int? = null
    private var nextCheckpointAtElapsedMs: Long? = null

    // Checkpoint targets (ms from reel startElapsed)
    companion object {
        const val CHECKPOINT_1_MS = 2_500L
        const val CHECKPOINT_2_MS = 15_000L
        const val CHECKPOINT_3_MS = 35_000L
        const val CHECKPOINT_4_MS = 60_000L
        const val CHECKPOINT_TAIL_INTERVAL_MS = 25_000L
        const val MAX_CHECKPOINTS_PER_REEL = 4
        private const val MIN_CAPTURE_GAP_MS = 3_000L
    }

    override fun onReelStarted(reel: CurrentReel) {
        // Generic fallback reels (YouTube Shorts, TikTok) carry reelId = 0 and no author,
        // but they still get the checkpoint schedule so OCR runs on watched apps.
        currentReel = reel
        checkpointIndex = 0
        lastOcrTextNormalized = null
        DebugLog.i(TAG, "Attached to reelId=${reel.reelId} author=${reel.author}")
        scheduleNextCheckpoint()
    }

    override fun onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String) {
        if (currentReel === reel) {
            DebugLog.i(TAG, "Reel closed reelId=${reel.reelId} reason=$reason checkpoints=$checkpointIndex")
            cancelPending()
            currentReel = null
        }
    }

    override fun onReelCommentsOpened(reel: CurrentReel) {
        if (currentReel === reel) {
            DebugLog.i(TAG, "Comments opened, cancelling pending checkpoint reelId=${reel.reelId}")
            cancelPending()
        }
    }

    override fun onReelCommentsClosed(reel: CurrentReel) {
        if (currentReel === reel) {
            DebugLog.i(TAG, "Comments closed, rescheduling checkpoint reelId=${reel.reelId}")
            scheduleNextCheckpoint()
        }
    }

    override fun updateStats(stats: ReelStats) {
        // No-op: stats are published by ReelTracker
    }

    override fun getNextCheckpointIndex(): Int? = nextCheckpointIdx

    override fun getNextCheckpointAtElapsed(): Long? = nextCheckpointAtElapsedMs

    override fun isOcrAttached(): Boolean = currentReel != null

    override fun getOcrSavedCount(): Int = ocrSavedCount

    override fun getOcrDedupedCount(): Int = ocrDedupedCount

    override fun getOcrEmptyCount(): Int = ocrEmptyCount

    override fun getOcrSkippedCount(): Int = ocrSkippedCount

    private fun cancelPending() {
        currentJob?.cancel()
        currentJob = null
        nextCheckpointIdx = null
        nextCheckpointAtElapsedMs = null
    }

    private fun scheduleNextCheckpoint() {
        val reel = currentReel ?: return
        if (reel.commentsOpen) {
            DebugLog.v(TAG, "Comments open, skipping checkpoint scheduling")
            nextCheckpointIdx = null
            nextCheckpointAtElapsedMs = null
            return
        }
        if (checkpointIndex >= MAX_CHECKPOINTS_PER_REEL) {
            DebugLog.i(TAG, "Max checkpoints reached for reelId=${reel.reelId}")
            nextCheckpointIdx = null
            nextCheckpointAtElapsedMs = null
            return
        }

        val now = SystemClock.elapsedRealtime()
        val elapsedSinceStart = now - reel.startElapsed
        val targetElapsed = when (checkpointIndex) {
            0 -> CHECKPOINT_1_MS
            1 -> CHECKPOINT_2_MS
            2 -> CHECKPOINT_3_MS
            3 -> CHECKPOINT_4_MS
            else -> CHECKPOINT_4_MS + (checkpointIndex - 3) * CHECKPOINT_TAIL_INTERVAL_MS
        }
        val minGapDelay = if (lastCaptureAttemptElapsed > 0L) {
            (lastCaptureAttemptElapsed + MIN_CAPTURE_GAP_MS - now).coerceAtLeast(0L)
        } else {
            0L
        }
        val delayMs = maxOf((targetElapsed - elapsedSinceStart).coerceAtLeast(0L), minGapDelay)

        nextCheckpointIdx = checkpointIndex + 1
        nextCheckpointAtElapsedMs = targetElapsed

        DebugLog.d(TAG, "Scheduling checkpoint ${checkpointIndex + 1}/${MAX_CHECKPOINTS_PER_REEL} for reelId=${reel.reelId} in ${delayMs}ms (targetElapsed=${targetElapsed}ms)")

        currentJob = scope.launch {
            if (delayMs > 0) {
                try {
                    delay(delayMs)
                } catch (e: Throwable) {
                    if (e !is kotlinx.coroutines.CancellationException) {
                        DebugLog.w(TAG, "Checkpoint delay interrupted: ${e.message ?: e.javaClass.simpleName}")
                    }
                    return@launch
                }
            }
            // Re-validate state before capturing
            val activeReel = currentReel
            if (activeReel == null) return@launch
            if (activeReel.commentsOpen) {
                DebugLog.v(TAG, "Comments open at checkpoint fire, skipping reelId=${activeReel.reelId}")
                return@launch
            }
            if (!AppPrefs.collectionEnabled.value || !AppPrefs.autoOcrEnabled.value) return@launch
            if (!ReelTracker.inReelsMode.value || ReelTracker.reelsPackage.value != activeReel.packageName) return@launch
            if (!ReelTracker.screenOn.value) return@launch
            if (!activeReel.packageName.isNotEmpty()) return@launch

            lastCaptureAttemptElapsed = SystemClock.elapsedRealtime()
            captureCheckpoint(activeReel, checkpointIndex + 1, targetElapsed)
        }
    }

    private fun captureCheckpoint(reel: CurrentReel, index: Int, targetElapsedMs: Long) {
        // Run OCR through the accessibility screenshot capturer
        scope.launch(Dispatchers.IO) {
            try {
                val ocrResult = capturer.captureOneShot(reel.packageName)
                if (ocrResult == null) {
                    Counters.recordOcrSkipped()
                    ocrSkippedCount++
                    DebugLog.v(TAG, "OCR one-shot returned null for reelId=${reel.reelId}")
                    checkpointIndex++
                    scheduleNextCheckpoint()
                    return@launch
                }

                val (lines, processingMs, width, height) = ocrResult
                if (lines.isEmpty()) {
                    Counters.recordOcrSkipped()
                    Counters.recordOcrEmpty()
                    ocrSkippedCount++
                    ocrEmptyCount++
                    DebugLog.v(TAG, "OCR empty lines for reelId=${reel.reelId} checkpoint=$index")
                    checkpointIndex++
                    scheduleNextCheckpoint()
                    return@launch
                }

                // Normalize for dedup: lowercase, punctuation -> space, collapse whitespace
                val normalized = lines.joinToString(" ")
                    .lowercase()
                    .replace(Regex("[\\p{Punct}]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()

                if (normalized.isBlank()) {
                    Counters.recordOcrSkipped()
                    Counters.recordOcrEmpty()
                    ocrSkippedCount++
                    ocrEmptyCount++
                    DebugLog.v(TAG, "OCR normalized blank for reelId=${reel.reelId} checkpoint=$index")
                    checkpointIndex++
                    scheduleNextCheckpoint()
                    return@launch
                }

                // Fuzzy dedup: token Jaccard >= 0.85 against previous checkpoint
                if (lastOcrTextNormalized != null) {
                    val similarity = jaccardSimilarity(normalized, lastOcrTextNormalized!!)
                    if (similarity >= 0.85) {
                        Counters.recordDeduped()
                        Counters.recordOcrDeduped()
                        Counters.recordOcrSkipped() // deduped checkpoints are skipped
                        ocrDedupedCount++
                        ocrSkippedCount++
                        DebugLog.i(TAG, "OCR deduped reelId=${reel.reelId} checkpoint=$index similarity=${String.format("%.2f", similarity)}")
                        checkpointIndex++
                        scheduleNextCheckpoint()
                        return@launch
                    }
                }

                lastOcrTextNormalized = normalized

                // Insert OCR snapshot with correlation metadata
                val now = System.currentTimeMillis()
                val elapsedActual = SystemClock.elapsedRealtime() - reel.startElapsed

                val linesJson = com.dynobyte.mindscroll.data.JsonCodec.encodeLines(lines)
                repository.insertOcr(
                    com.dynobyte.mindscroll.data.OcrSnapshot(
                        timestamp = now,
                        packageName = reel.packageName,
                        linesJson = linesJson,
                        lineCount = lines.size,
                        processingMs = processingMs,
                        bitmapWidth = width,
                        bitmapHeight = height,
                        reelId = reel.reelId,
                        checkpointIndex = index,
                        checkpointElapsedMs = elapsedActual
                    )
                )
                Counters.recordOcr(reel.packageName, now)
                Counters.recordOcrCheckpoint()
                HealthState.setLastOcrAt(now)
                ocrSavedCount++
                DebugLog.i(
                    TAG,
                    "OCR checkpoint reelId=${reel.reelId} index=$index lines=${lines.size} " +
                        "elapsed=${elapsedActual}ms processing=${processingMs}ms"
                )

                checkpointIndex++
                scheduleNextCheckpoint()
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Counters.recordError()
                DebugLog.e(TAG, "OCR checkpoint failed reelId=${reel.reelId} checkpoint=$index", e)
                checkpointIndex++
                scheduleNextCheckpoint()
            }
        }
    }

    private fun jaccardSimilarity(a: String, b: String): Double {
        val setA = a.split(" ").filter { it.isNotBlank() }.toSet()
        val setB = b.split(" ").filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() && setB.isEmpty()) return 1.0
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size
        val union = setA.union(setB).size
        return intersection.toDouble() / union.toDouble()
    }

    fun shutdown() {
        cancelPending()
        scope.cancel()
        currentReel = null
    }
}