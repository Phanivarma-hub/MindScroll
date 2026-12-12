package com.dynobyte.mindscroll.understand

import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.ReelDigestEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.reels.CurrentReel
import com.dynobyte.mindscroll.reels.ReelLifecycleObserver
import com.dynobyte.mindscroll.reels.ReelStats
import java.util.Locale
import kotlin.math.ln
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

private const val TAG = "MS_DIGEST"
private val HASHTAG_REGEX = Regex("#([\\p{L}\\p{N}_]+)")

/**
 * Builds one digest per closed reel, off the hot path.
 *
 * This is the reel-lifecycle entry point for the whole understand/decide loop. Close
 * events are serialised through a channel so a slow digest cannot reorder decisions,
 * and so the reward settlement for the previous card always happens before the next
 * detector update.
 */
class DigestBuilder(
    private val repository: Repository,
    private val stats: WordStatsStore,
    private val cleaner: TextCleaner,
    private val handler: Handler
) : ReelLifecycleObserver {

    interface Handler {
        suspend fun onCloseStarted(reel: CurrentReel, dwellMs: Long, reason: String, atEpoch: Long)
        suspend fun onDigestReady(reel: CurrentReel, dwellMs: Long, digest: ReelDigest?, atEpoch: Long)
    }

    private data class CloseEvent(
        val reel: CurrentReel,
        val dwellMs: Long,
        val reason: String,
        val atEpoch: Long
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val events = Channel<CloseEvent>(capacity = Channel.UNLIMITED)
    private var unpersistedReels = 0

    init {
        scope.launch {
            for (event in events) {
                // A throw in one reel must never end this loop: it is the only feed for
                // both the nudge detector and the action cards.
                try {
                    handler.onCloseStarted(event.reel, event.dwellMs, event.reason, event.atEpoch)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    DebugLog.e(TAG, "Close handler failed reelId=${event.reel.reelId}", t)
                }
                val shouldPersist = event.reason != "new-reel" ||
                    unpersistedReels + 1 >= PERSIST_BATCH_REELS
                val digest = try {
                    build(event.reel, event.dwellMs, persistStats = shouldPersist)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    DebugLog.e(TAG, "Digest failed reelId=${event.reel.reelId}; continuing without it", t)
                    null
                }
                if (digest != null) {
                    unpersistedReels = if (shouldPersist) 0 else unpersistedReels + 1
                }
                try {
                    handler.onDigestReady(event.reel, event.dwellMs, digest, event.atEpoch)
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    DebugLog.e(TAG, "Digest handler failed reelId=${event.reel.reelId}", t)
                }
            }
        }
    }

    override fun onReelStarted(reel: CurrentReel) = Unit

    override fun onReelClosed(reel: CurrentReel, dwellMs: Long, reason: String) {
        events.trySend(
            CloseEvent(
                reel = reel,
                dwellMs = dwellMs,
                reason = reason,
                atEpoch = System.currentTimeMillis()
            )
        )
    }

    override fun onReelCommentsOpened(reel: CurrentReel) = Unit

    override fun onReelCommentsClosed(reel: CurrentReel) = Unit

    override fun updateStats(stats: ReelStats) = Unit

    suspend fun build(
        reel: CurrentReel,
        dwellMs: Long,
        persistStats: Boolean = true
    ): ReelDigest {
        stats.ensureLoaded()
        repository.awaitWrites()

        val snapshots = if (reel.reelId > 0L) {
            repository.getOcrSnapshotsForReel(reel.reelId)
        } else {
            repository.getOcrSnapshotsForWindow(
                packageName = reel.packageName,
                startEpoch = reel.startEpoch,
                endEpoch = reel.startEpoch + dwellMs
            )
        }
        val textSnapshots = if (reel.reelId > 0L) {
            repository.getTextSnapshotsForReel(reel.reelId)
        } else {
            repository.getTextSnapshotsForWindow(
                packageName = reel.packageName,
                startEpoch = reel.startEpoch,
                endEpoch = reel.startEpoch + dwellMs
            )
        }

        // One reel is read at several checkpoints. Keep each line once, first seen order.
        val seen = HashSet<String>()
        val lines = ArrayList<String>()
        fun addUniqueLine(rawText: String?) {
            val text = rawText?.trim().orEmpty()
            if (text.isEmpty()) return
            if (text.startsWith("Comment number is", ignoreCase = true) ||
                text.startsWith("Followed by", ignoreCase = true)
            ) {
                return
            }
            if (seen.add(text.lowercase(Locale.ROOT))) lines.add(text)
        }

        for (snapshot in snapshots) {
            for (rawLine in JsonCodec.decodeLines(snapshot.linesJson)) {
                addUniqueLine(rawLine)
            }
        }
        // Accessibility captions/hashtags supplement OCR (and keep digests populated when OCR is absent).
        for (snapshot in textSnapshots) {
            addUniqueLine(snapshot.caption)
            addUniqueLine(snapshot.hashtags)
        }
        if (lines.isEmpty()) {
            for (snapshot in textSnapshots) {
                for (item in JsonCodec.decodeTextItems(snapshot.itemsJson)) {
                    if (item.text.trim().length >= 4) {
                        addUniqueLine(item.text)
                    }
                }
            }
        }

        val rawTokens = lines.flatMap { Lexicon.tokens(it) }
        stats.recordReel(
            tokens = rawTokens,
            author = reel.author,
            dwellMs = dwellMs,
            clickCount = 0,
            atEpoch = reel.startEpoch
        )

        val digest = buildDigestFromLines(
            stats = stats,
            cleaner = cleaner,
            lines = lines,
            author = reel.author,
            reelId = reel.reelId,
            dwellMs = dwellMs,
            clickCount = 0,
            commentsOpened = reel.commentsOpened
        )

        repository.insertReelDigest(
            ReelDigestEntity(
                reelId = digest.reelId,
                packageName = reel.packageName,
                topic = digest.topic,
                topicConfidence = digest.topicConfidence,
                author = digest.author,
                place = digest.place,
                hashtags = JsonCodec.encodeLines(digest.hashtags),
                topPhrases = JsonCodec.encodeLines(digest.topPhrases),
                wantedWeight = digest.wantedWeight,
                rawWords = digest.rawWordCount,
                keptWords = digest.keptWordCount,
                createdAt = System.currentTimeMillis()
            )
        )
        if (persistStats) {
            stats.persist(stats.modelVersion)
        }

        DebugLog.d(
            TAG,
            "DIGEST reelId=${reel.reelId} raw=${digest.rawWordCount} kept=${digest.keptWordCount} " +
                "topic=${digest.topic ?: "-"} place=${digest.place ?: "-"} " +
                "phrases=${digest.topPhrases.take(3)}"
        )
        return digest
    }

    fun shutdown() {
        events.close()
        scope.cancel()
    }

    private companion object {
        const val PERSIST_BATCH_REELS = 10
    }
}

/**
 * Pure digest assembly shared by the on-device builder and the dataset replay.
 *
 * It does not read the database and does not record corpus statistics; the caller
 * decides whether the corpus is causal (device) or a full pass (replay).
 */
internal fun buildDigestFromLines(
    stats: WordStatsSource,
    cleaner: TextCleaner,
    lines: List<String>,
    author: String,
    reelId: Long,
    dwellMs: Long,
    clickCount: Int,
    commentsOpened: Boolean
): ReelDigest {
    val rawTokens = lines.flatMap { Lexicon.tokens(it) }
    val clean = cleaner.clean(lines, author)
    val keptWords = clean.words

    val topicCounts = LinkedHashMap<String, Int>()
    for (word in keptWords) {
        if (Lexicon.isLexiconWord(word)) {
            topicCounts[word] = (topicCounts[word] ?: 0) + 1
        }
    }
    val topic = topicCounts.maxByOrNull { it.value }?.key

    val rawCount = rawTokens.size
    val topicConfidence = if (rawCount == 0) {
        0.1f
    } else {
        (keptWords.size.toFloat() / rawCount).coerceIn(0.1f, 1.0f)
    }

    val place = keptWords.firstOrNull { it in Lexicon.PLACES }

    val hashtags = LinkedHashSet<String>()
    for (line in lines) {
        for (match in HASHTAG_REGEX.findAll(line)) {
            hashtags.add(match.groupValues[1].lowercase(Locale.ROOT))
            if (hashtags.size >= 10) break
        }
        if (hashtags.size >= 10) break
    }

    val phraseCounts = LinkedHashMap<String, Int>()
    for (i in 0 until keptWords.size - 1) {
        val phrase = "${keptWords[i]} ${keptWords[i + 1]}"
        phraseCounts[phrase] = (phraseCounts[phrase] ?: 0) + 1
    }
    val topPhrases = phraseCounts.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Int>> {
                it.value * (1.0 + 0.5 * it.key.substringBefore(' ').length)
            }.thenByDescending { it.value }
        )
        .take(5)
        .map { it.key }

    val wantedWeight = if (dwellMs < 2000L && clickCount == 0) {
        0.0f
    } else {
        var weight = 1.0 + ln(1.0 + dwellMs / 5000.0) + 2.0 * clickCount
        if (commentsOpened) weight += 1.0
        weight.toFloat()
    }

    return ReelDigest(
        reelId = reelId,
        author = author,
        topic = topic,
        topicConfidence = topicConfidence,
        place = place,
        hashtags = hashtags.toList(),
        topPhrases = topPhrases,
        wantedWeight = wantedWeight,
        rawWordCount = rawCount,
        keptWordCount = keptWords.size
    )
}
