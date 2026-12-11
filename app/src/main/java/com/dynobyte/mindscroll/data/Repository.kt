package com.dynobyte.mindscroll.data

import android.content.Context
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Repository private constructor(context: Context) {
    private val dao = MindScrollDatabase.get(context).dao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeChannel = Channel<DbWrite>(capacity = 512)
    private val pending = AtomicInteger(0)
    private val insertedSinceLog = AtomicLong(0)

    private sealed interface DbWrite {
        data class Scroll(val event: ScrollEvent) : DbWrite
        data class Click(val event: ClickEvent) : DbWrite
        data class Text(val event: TextSnapshot) : DbWrite
        data class Session(val event: AppSession) : DbWrite
        data class Ocr(val event: OcrSnapshot) : DbWrite
        data class Reel(val event: ReelView) : DbWrite
        data class MarkScrollCounted(
            val packageName: String,
            val rawScrollSeq: Long,
            val reelId: Long
        ) : DbWrite
        data class AssignScrollReel(
            val packageName: String,
            val rawScrollSeq: Long,
            val reelId: Long
        ) : DbWrite
        data class Barrier(val done: CompletableDeferred<Unit>) : DbWrite
    }

    init {
        scope.launch { consumeWrites() }
        scope.launch { logInsertStats() }
        scope.launch { retentionLoop() }
    }

    fun insertScroll(event: ScrollEvent) = enqueue(DbWrite.Scroll(event))

    fun insertClick(event: ClickEvent) = enqueue(DbWrite.Click(event))

    fun insertText(event: TextSnapshot) = enqueue(DbWrite.Text(event))

    fun insertSession(event: AppSession) = enqueue(DbWrite.Session(event))

    fun insertOcr(event: OcrSnapshot) = enqueue(DbWrite.Ocr(event))

    fun insertReel(event: ReelView) = enqueue(DbWrite.Reel(event))

    fun markScrollCounted(packageName: String, rawScrollSeq: Long, reelId: Long) =
        enqueue(DbWrite.MarkScrollCounted(packageName, rawScrollSeq, reelId))

    fun assignScrollReel(packageName: String, rawScrollSeq: Long, reelId: Long) =
        enqueue(DbWrite.AssignScrollReel(packageName, rawScrollSeq, reelId))

    fun observeRecentScrolls(limit: Int = 120): Flow<List<ScrollEvent>> =
        dao.observeRecentScrolls(limit)

    fun observeRecentClicks(limit: Int = 120): Flow<List<ClickEvent>> =
        dao.observeRecentClicks(limit)

    fun observeRecentTextSnapshots(limit: Int = 60): Flow<List<TextSnapshot>> =
        dao.observeRecentTextSnapshots(limit)

    fun observeRecentSessions(limit: Int = 120): Flow<List<AppSession>> =
        dao.observeRecentSessions(limit)

    fun observeRecentOcrSnapshots(limit: Int = 60): Flow<List<OcrSnapshot>> =
        dao.observeRecentOcrSnapshots(limit)

    fun observeRecentReelViews(limit: Int = 120): Flow<List<ReelView>> =
        dao.observeRecentReelViews(limit)

    fun observeReelCountForSession(sessionId: Long): Flow<Int> =
        dao.observeReelCountForSession(sessionId)

    fun observeReelCountSince(since: Long): Flow<Int> =
        dao.observeReelCountSince(since)

    fun observeLatestTextSnapshot(packageName: String): Flow<TextSnapshot?> =
        dao.observeLatestTextSnapshot(packageName)

    fun observeLatestOcrSnapshot(packageName: String): Flow<OcrSnapshot?> =
        dao.observeLatestOcrSnapshot(packageName)

    fun observeScrollTotal(): Flow<Int> = dao.observeScrollTotal()

    fun observeClickTotal(): Flow<Int> = dao.observeClickTotal()

    fun observeTextTotal(): Flow<Int> = dao.observeTextTotal()

    fun observeSessionTotal(): Flow<Int> = dao.observeSessionTotal()

    fun observeOcrTotal(): Flow<Int> = dao.observeOcrTotal()

    fun observeScrollCountSince(since: Long): Flow<Int> = dao.observeScrollCountSince(since)

    fun observeClickCountSince(since: Long): Flow<Int> = dao.observeClickCountSince(since)

    fun observeTextCountSince(since: Long): Flow<Int> = dao.observeTextCountSince(since)

    fun observeSessionCountSince(since: Long): Flow<Int> = dao.observeSessionCountSince(since)

    fun observeOcrCountSince(since: Long): Flow<Int> = dao.observeOcrCountSince(since)

    fun observeScrollCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeScrollCountsByPackage(since)

    fun observeClickCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeClickCountsByPackage(since)

    fun observeEngagementClickCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeEngagementClickCountsByPackage(since)

    fun observeTextCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeTextCountsByPackage(since)

    fun observeTextCaptionCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeTextCaptionCountsByPackage(since)

    fun observeTextHashtagCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeTextHashtagCountsByPackage(since)

    fun observeSessionCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeSessionCountsByPackage(since)

    fun observeOcrCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeOcrCountsByPackage(since)

    fun observeReelCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeReelCountsByPackage(since)

    fun observeOcrCheckpointCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeOcrCheckpointCountsByPackage(since)

    fun observeAnyEventCountsByPackage(since: Long): Flow<List<PackageCount>> =
        dao.observeAnyEventCountsByPackage(since)

    fun observeSessionsSince(since: Long): Flow<List<AppSession>> =
        dao.observeSessionsSince(since)

    fun observeSessionById(sessionId: Long): Flow<AppSession?> =
        dao.observeSessionById(sessionId)

    fun observeReelsSince(since: Long): Flow<List<ReelView>> =
        dao.observeReelsSince(since)

    fun observeReelsInWindow(
        packageName: String,
        startEpoch: Long,
        endEpoch: Long
    ): Flow<List<ReelView>> = dao.observeReelsInWindow(packageName, startEpoch, endEpoch)

    fun observeScrollCountInWindow(
        packageName: String,
        startTime: Long,
        endTime: Long
    ): Flow<Int> = dao.observeScrollCountInWindow(packageName, startTime, endTime)

    fun observeEngagementClickCountInWindow(
        packageName: String,
        startTime: Long,
        endTime: Long
    ): Flow<Int> = dao.observeEngagementClickCountInWindow(packageName, startTime, endTime)

    fun observeRecentNudges(limit: Int = 50): Flow<List<NudgeEvent>> =
        dao.observeRecentNudges(limit.coerceAtLeast(1))

    fun observePendingNudge(): Flow<NudgeEvent?> = dao.observePendingNudge()

    suspend fun insertNudge(event: NudgeEvent): Long = withContext(Dispatchers.IO) {
        dao.insertNudgeEvent(event)
    }

    suspend fun updateNudgeOutcome(
        id: Long,
        outcome: String,
        respondedAtMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        dao.updateNudgeOutcome(id, outcome, respondedAtMs)
    }

    suspend fun countNudgesSince(sinceMs: Long): Int = withContext(Dispatchers.IO) {
        dao.countNudgesSince(sinceMs)
    }

    fun observeScrollsSince(since: Long): Flow<List<ScrollEvent>> =
        dao.observeScrollsSince(since)

    fun observeEngagementClicksSince(since: Long): Flow<List<ClickEvent>> =
        dao.observeEngagementClicksSince(since)

    /**
     * FIFO barrier: returns only after every write enqueued before this call has been
     * inserted. DigestBuilder uses it before reading OCR snapshots, because the write
     * consumer runs asynchronously and a plain query can race a pending OCR insert.
     */
    suspend fun awaitWrites() {
        val done = CompletableDeferred<Unit>()
        pending.incrementAndGet()
        val result = writeChannel.trySend(DbWrite.Barrier(done))
        if (result.isFailure) {
            try {
                writeChannel.send(DbWrite.Barrier(done))
            } catch (t: Throwable) {
                pending.decrementAndGet()
                throw t
            }
        }
        done.await()
    }

    suspend fun getOcrSnapshotsForReel(reelId: Long): List<OcrSnapshot> =
        dao.getOcrSnapshotsForReel(reelId)

    suspend fun getOcrSnapshotsForWindow(
        packageName: String,
        startEpoch: Long,
        endEpoch: Long
    ): List<OcrSnapshot> =
        dao.getOcrSnapshotsForWindow(packageName, startEpoch, endEpoch)

    suspend fun insertReelDigest(item: ReelDigestEntity): Long = dao.insertReelDigest(item)

    fun observeRecentReelDigests(limit: Int = 30): Flow<List<ReelDigestEntity>> =
        dao.observeRecentReelDigests(limit)

    suspend fun getRecentReelDigests(limit: Int): List<ReelDigestEntity> =
        dao.getRecentReelDigests(limit)

    suspend fun getAllReelDigests(): List<ReelDigestEntity> = dao.getAllReelDigests()

    suspend fun loadWordStats(): List<WordStatEntity> = dao.getAllWordStats()

    suspend fun upsertWordStats(items: List<WordStatEntity>) {
        if (items.isNotEmpty()) dao.upsertWordStats(items)
    }

    suspend fun loadWordAuthors(): List<WordAuthorEntity> = dao.getAllWordAuthors()

    suspend fun upsertWordAuthors(items: List<WordAuthorEntity>) {
        if (items.isNotEmpty()) dao.upsertWordAuthors(items)
    }

    suspend fun loadWordPairs(): List<WordPairEntity> = dao.getAllWordPairs()

    suspend fun upsertWordPairs(items: List<WordPairEntity>) {
        if (items.isNotEmpty()) dao.upsertWordPairs(items)
    }

    suspend fun getAllWordStats(): List<WordStatEntity> = dao.getAllWordStats()

    suspend fun getAllWordAuthors(): List<WordAuthorEntity> = dao.getAllWordAuthors()

    suspend fun getAllWordPairs(): List<WordPairEntity> = dao.getAllWordPairs()

    suspend fun getRecentSavedReels(limit: Int): List<SavedReelEntity> =
        dao.getRecentSavedReels(limit)

    suspend fun getAllSavedReels(): List<SavedReelEntity> = dao.getAllSavedReels()

    suspend fun pruneWordStats(cutoff: Long): Int {
        val deleted = dao.deleteWordStatsBefore(cutoff)
        if (deleted > 0) {
            dao.deleteOrphanWordAuthors()
            dao.deleteOrphanWordPairs()
        }
        return deleted
    }

    suspend fun insertNudgeEvent(event: NudgeEventEntity): Long =
        dao.insertNudgeEvent(event)

    suspend fun updateNudgeOutcome(id: Long, dismissed: Boolean, acted: Boolean): Int =
        dao.updateNudgeEventOutcome(id, dismissed, acted)

    suspend fun getLastDismissedEpoch(): Long? = dao.getLastDismissedEpoch()

    suspend fun getRecentNudgeEvents(limit: Int): List<NudgeEventEntity> =
        dao.getRecentNudgeEvents(limit)

    suspend fun insertSavedReel(item: SavedReelEntity): Long = dao.insertSavedReel(item)

    suspend fun upsertModelState(state: ModelStateEntity) = dao.upsertModelState(state)

    suspend fun getModelState(key: String): ModelStateEntity? = dao.getModelState(key)

    suspend fun getAllModelStates(): List<ModelStateEntity> = dao.getAllModelStates()

    fun observeModelStates(): Flow<List<ModelStateEntity>> = dao.observeModelStates()

    fun observeTextSnapshotsSince(since: Long): Flow<List<TextSnapshot>> =
        dao.observeTextSnapshotsSince(since)

    fun observeOcrSnapshotsSince(since: Long): Flow<List<OcrSnapshot>> =
        dao.observeOcrSnapshotsSince(since)

    fun observeDailySummariesSince(sinceDayStartMs: Long): Flow<List<DailySummary>> =
        dao.observeDailySummariesSince(sinceDayStartMs)

    suspend fun clearAll() {
        dao.clearAll()
        DebugLog.i("MS_DB", "All local tables cleared")
    }

    suspend fun snapshotAll(): AllData = AllData(
        scrollEvents = dao.getAllScrollEvents(),
        clickEvents = dao.getAllClickEvents(),
        textSnapshots = dao.getAllTextSnapshots(),
        appSessions = dao.getAllAppSessions(),
        ocrSnapshots = dao.getAllOcrSnapshots(),
        reelViews = dao.getAllReelViews(),
        reelDigests = dao.getAllReelDigests(),
        wordStats = dao.getAllWordStats(),
        nudgeEvents = dao.getAllNudgeEvents(),
        savedReels = dao.getAllSavedReels(),
        modelStates = dao.getAllModelStates(),
        dailySummaries = dao.getAllDailySummaries()
    )

    private fun enqueue(write: DbWrite) {
        val result = writeChannel.trySend(write)
        if (result.isSuccess) {
            pending.incrementAndGet()
        } else {
            Counters.recordDropped()
            DebugLog.w("MS_DB", "Write queue full; dropped ${write.javaClass.simpleName}")
        }
    }

    private suspend fun consumeWrites() {
        for (first in writeChannel) {
            val batch = ArrayList<DbWrite>(64)
            batch.add(first)
            while (batch.size < 64) {
                val next = writeChannel.tryReceive().getOrNull() ?: break
                batch.add(next)
            }
            insertBatch(batch)
        }
    }

    private suspend fun insertBatch(batch: List<DbWrite>) {
        var inserted = 0
        try {
            val scrolls = batch.filterIsInstance<DbWrite.Scroll>().map { it.event }
            val clicks = batch.filterIsInstance<DbWrite.Click>().map { it.event }
            val texts = batch.filterIsInstance<DbWrite.Text>().map { it.event }
            val sessions = batch.filterIsInstance<DbWrite.Session>().map { it.event }
            val ocr = batch.filterIsInstance<DbWrite.Ocr>().map { it.event }
            val reels = batch.filterIsInstance<DbWrite.Reel>().map { it.event }
            val marks = batch.filterIsInstance<DbWrite.MarkScrollCounted>()
            val assigns = batch.filterIsInstance<DbWrite.AssignScrollReel>()

            inserted += insertSafely("scroll", scrolls.size) { dao.insertScrollEvents(scrolls) }
            inserted += insertSafely("click", clicks.size) { dao.insertClickEvents(clicks) }
            inserted += insertSafely("text", texts.size) { dao.insertTextSnapshots(texts) }
            inserted += insertSafely("session", sessions.size) { dao.insertAppSessions(sessions) }
            inserted += insertSafely("ocr", ocr.size) { dao.insertOcrSnapshots(ocr) }
            inserted += insertSafely("reel", reels.size) { dao.insertReelViews(reels) }
            marks.forEach { mark ->
                inserted += insertSafely("mark-scroll", 1) {
                    dao.markScrollCounted(mark.packageName, mark.rawScrollSeq, mark.reelId)
                }
            }
            assigns.forEach { assign ->
                inserted += insertSafely("assign-scroll", 1) {
                    dao.assignScrollReel(assign.packageName, assign.rawScrollSeq, assign.reelId)
                }
            }
        } finally {
            pending.addAndGet(-batch.size)
            insertedSinceLog.addAndGet(inserted.toLong())
            batch.filterIsInstance<DbWrite.Barrier>().forEach { it.done.complete(Unit) }
        }
    }

    private suspend fun insertSafely(
        kind: String,
        count: Int,
        block: suspend () -> Unit
    ): Int {
        if (count == 0) return 0
        return try {
            block()
            count
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Counters.recordError()
            Counters.recordDropped(count)
            DebugLog.e("MS_DB", "Insert failed for $kind ($count rows)", t)
            0
        }
    }

    private suspend fun logInsertStats() {
        while (true) {
            delay(10_000)
            val inserted = insertedSinceLog.getAndSet(0)
            DebugLog.d(
                "MS_DB",
                "DB inserts last 10s=$inserted pending=${pending.get()} channelCapacity=512"
            )
        }
    }

    private suspend fun retentionLoop() {
        while (true) {
            try {
                val now = System.currentTimeMillis()
                val cutoff = now - 24L * 60L * 60L * 1000L
                val deleted = dao.rollupAndPurgeOlderThan(
                    cutoff = cutoff,
                    bedtimeHour = AppPrefs.bedtimeHour.value,
                    nowMs = now
                )
                if (deleted > 0) {
                    DebugLog.i("MS_DB", "Retention rolled up and deleted $deleted rows older than 24h")
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Counters.recordError()
                DebugLog.e("MS_DB", "Retention cleanup failed", t)
            }
            delay(15L * 60L * 1000L)
        }
    }

    companion object {
        @Volatile
        private var instance: Repository? = null

        fun get(context: Context): Repository {
            return instance ?: synchronized(this) {
                instance ?: Repository(context.applicationContext).also { instance = it }
            }
        }
    }
}
