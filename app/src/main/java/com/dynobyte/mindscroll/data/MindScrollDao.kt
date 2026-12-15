package com.dynobyte.mindscroll.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MindScrollDao {

    @Insert
    abstract suspend fun insertScrollEvents(items: List<ScrollEvent>)

    @Insert
    abstract suspend fun insertTextSnapshots(items: List<TextSnapshot>)

    @Insert
    abstract suspend fun insertAppSessions(items: List<AppSession>)

    @Insert
    abstract suspend fun insertOcrSnapshots(items: List<OcrSnapshot>)

    @Insert
    abstract suspend fun insertReelViews(items: List<ReelView>)

    @Query("UPDATE scroll_events SET countedAsReel = 1, reelId = :reelId WHERE packageName = :packageName AND rawScrollSeq = :rawScrollSeq")
    abstract suspend fun markScrollCounted(packageName: String, rawScrollSeq: Long, reelId: Long): Int

    @Query("UPDATE scroll_events SET reelId = :reelId WHERE packageName = :packageName AND rawScrollSeq = :rawScrollSeq")
    abstract suspend fun assignScrollReel(packageName: String, rawScrollSeq: Long, reelId: Long): Int

    @Query("SELECT * FROM reel_views ORDER BY startEpoch DESC LIMIT :limit")
    abstract fun observeRecentReelViews(limit: Int): Flow<List<ReelView>>

    @Query("SELECT * FROM reel_views ORDER BY startEpoch DESC LIMIT :limit")
    abstract suspend fun getRecentReelViews(limit: Int): List<ReelView>

    @Query("SELECT * FROM reel_views WHERE reelSessionId = :sessionId ORDER BY startEpoch DESC")
    abstract suspend fun getReelViewsForSession(sessionId: Long): List<ReelView>

    @Query("SELECT COUNT(*) FROM reel_views WHERE reelSessionId = :sessionId")
    abstract fun observeReelCountForSession(sessionId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reel_views WHERE startEpoch >= :since")
    abstract fun observeReelCountSince(since: Long): Flow<Int>

    @Query("SELECT packageName, COUNT(*) AS count FROM reel_views WHERE startEpoch >= :since GROUP BY packageName")
    abstract fun observeReelCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT * FROM scroll_events ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecentScrolls(limit: Int): Flow<List<ScrollEvent>>

    @Query("SELECT * FROM text_snapshots ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecentTextSnapshots(limit: Int): Flow<List<TextSnapshot>>

    @Query("SELECT * FROM app_sessions ORDER BY startTime DESC LIMIT :limit")
    abstract fun observeRecentSessions(limit: Int): Flow<List<AppSession>>

    @Query("SELECT * FROM ocr_snapshots ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecentOcrSnapshots(limit: Int): Flow<List<OcrSnapshot>>

    @Query("SELECT * FROM text_snapshots WHERE packageName = :packageName ORDER BY timestamp DESC LIMIT 1")
    abstract fun observeLatestTextSnapshot(packageName: String): Flow<TextSnapshot?>

    @Query("SELECT * FROM ocr_snapshots WHERE packageName = :packageName ORDER BY timestamp DESC LIMIT 1")
    abstract fun observeLatestOcrSnapshot(packageName: String): Flow<OcrSnapshot?>

    @Query("SELECT COUNT(*) FROM scroll_events")
    abstract fun observeScrollTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM text_snapshots")
    abstract fun observeTextTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_sessions")
    abstract fun observeSessionTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ocr_snapshots")
    abstract fun observeOcrTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM scroll_events WHERE timestamp >= :since")
    abstract fun observeScrollCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM text_snapshots WHERE timestamp >= :since")
    abstract fun observeTextCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_sessions WHERE startTime >= :since")
    abstract fun observeSessionCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM ocr_snapshots WHERE timestamp >= :since")
    abstract fun observeOcrCountSince(since: Long): Flow<Int>

    @Query("SELECT packageName, COUNT(*) AS count FROM scroll_events WHERE timestamp >= :since GROUP BY packageName")
    abstract fun observeScrollCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM text_snapshots WHERE timestamp >= :since GROUP BY packageName")
    abstract fun observeTextCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM text_snapshots WHERE timestamp >= :since AND caption IS NOT NULL AND caption != '' GROUP BY packageName")
    abstract fun observeTextCaptionCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM text_snapshots WHERE timestamp >= :since AND hashtags != '' GROUP BY packageName")
    abstract fun observeTextHashtagCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM app_sessions WHERE startTime >= :since GROUP BY packageName")
    abstract fun observeSessionCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM ocr_snapshots WHERE timestamp >= :since AND lineCount > 0 GROUP BY packageName")
    abstract fun observeOcrCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM ocr_snapshots WHERE timestamp >= :since AND checkpointIndex IS NOT NULL GROUP BY packageName")
    abstract fun observeOcrCheckpointCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query(
        """
        SELECT packageName, COUNT(*) AS count FROM (
            SELECT packageName FROM scroll_events WHERE timestamp >= :since
            UNION ALL
            SELECT packageName FROM text_snapshots WHERE timestamp >= :since
            UNION ALL
            SELECT packageName FROM app_sessions WHERE startTime >= :since
            UNION ALL
            SELECT packageName FROM ocr_snapshots WHERE timestamp >= :since
        ) AS events GROUP BY packageName
        """
    )
    abstract fun observeAnyEventCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT * FROM app_sessions WHERE startTime >= :since ORDER BY startTime DESC")
    abstract fun observeSessionsSince(since: Long): Flow<List<AppSession>>

    @Query("SELECT * FROM app_sessions WHERE startTime >= :since ORDER BY startTime DESC")
    abstract suspend fun getSessionsSince(since: Long): List<AppSession>

    @Query("SELECT * FROM app_sessions WHERE id = :sessionId LIMIT 1")
    abstract fun observeSessionById(sessionId: Long): Flow<AppSession?>

    @Query("SELECT * FROM reel_views WHERE startEpoch >= :since ORDER BY startEpoch DESC")
    abstract fun observeReelsSince(since: Long): Flow<List<ReelView>>

    @Query("SELECT * FROM reel_views WHERE startEpoch >= :since ORDER BY startEpoch DESC")
    abstract suspend fun getReelsSince(since: Long): List<ReelView>

    @Query("SELECT * FROM reel_views WHERE packageName = :packageName AND startEpoch >= :startEpoch AND startEpoch <= :endEpoch ORDER BY startEpoch ASC")
    abstract fun observeReelsInWindow(packageName: String, startEpoch: Long, endEpoch: Long): Flow<List<ReelView>>

    @Query("SELECT COUNT(*) FROM scroll_events WHERE packageName = :packageName AND timestamp >= :startTime AND timestamp <= :endTime")
    abstract fun observeScrollCountInWindow(packageName: String, startTime: Long, endTime: Long): Flow<Int>

    @Query("SELECT * FROM scroll_events WHERE timestamp >= :since ORDER BY timestamp ASC")
    abstract fun observeScrollsSince(since: Long): Flow<List<ScrollEvent>>

    @Query("SELECT * FROM scroll_events WHERE timestamp >= :since ORDER BY timestamp ASC")
    abstract suspend fun getScrollsSince(since: Long): List<ScrollEvent>

    @Query("SELECT * FROM text_snapshots WHERE timestamp >= :since ORDER BY timestamp DESC LIMIT 200")
    abstract fun observeTextSnapshotsSince(since: Long): Flow<List<TextSnapshot>>

    @Query("SELECT * FROM ocr_snapshots WHERE timestamp >= :since AND lineCount > 0 ORDER BY timestamp DESC LIMIT 200")
    abstract fun observeOcrSnapshotsSince(since: Long): Flow<List<OcrSnapshot>>

    @Query("SELECT * FROM scroll_events ORDER BY timestamp ASC")
    abstract suspend fun getAllScrollEvents(): List<ScrollEvent>

    @Query("SELECT * FROM text_snapshots ORDER BY timestamp ASC")
    abstract suspend fun getAllTextSnapshots(): List<TextSnapshot>

    @Query("SELECT * FROM app_sessions ORDER BY startTime ASC")
    abstract suspend fun getAllAppSessions(): List<AppSession>

    @Query("SELECT * FROM ocr_snapshots ORDER BY timestamp ASC")
    abstract suspend fun getAllOcrSnapshots(): List<OcrSnapshot>

    @Query("SELECT * FROM reel_views ORDER BY startEpoch ASC")
    abstract suspend fun getAllReelViews(): List<ReelView>

    // ---- v4: understand / decide / learn ----

    @Query("SELECT * FROM ocr_snapshots WHERE reelId = :reelId ORDER BY timestamp ASC")
    abstract suspend fun getOcrSnapshotsForReel(reelId: Long): List<OcrSnapshot>

    @Query("SELECT * FROM text_snapshots WHERE reelId = :reelId ORDER BY timestamp ASC")
    abstract suspend fun getTextSnapshotsForReel(reelId: Long): List<TextSnapshot>

    /**
     * Generic reels in YouTube Shorts and TikTok are stored with reelId = 0. Their OCR
     * rows are correlated with a time window. `timestamp - checkpointElapsedMs` is the
     * wall-clock reel start, so it stays stable even when OCR processing finishes late.
     */
    @Query(
        """
        SELECT * FROM ocr_snapshots
        WHERE packageName = :packageName
          AND (reelId = 0 OR reelId IS NULL)
          AND checkpointElapsedMs IS NOT NULL
          AND (timestamp - checkpointElapsedMs) BETWEEN :startEpoch AND :endEpoch
        ORDER BY timestamp ASC
        """
    )
    abstract suspend fun getOcrSnapshotsForWindow(
        packageName: String,
        startEpoch: Long,
        endEpoch: Long
    ): List<OcrSnapshot>

    @Query(
        """
        SELECT * FROM text_snapshots
        WHERE packageName = :packageName
          AND (reelId = 0 OR reelId IS NULL)
          AND timestamp BETWEEN :startEpoch AND :endEpoch
        ORDER BY timestamp ASC
        """
    )
    abstract suspend fun getTextSnapshotsForWindow(
        packageName: String,
        startEpoch: Long,
        endEpoch: Long
    ): List<TextSnapshot>

    @Insert
    abstract suspend fun insertReelDigest(item: ReelDigestEntity): Long

    @Query("SELECT * FROM reel_digest ORDER BY createdAt DESC LIMIT :limit")
    abstract suspend fun getRecentReelDigests(limit: Int): List<ReelDigestEntity>

    @Query("SELECT * FROM reel_digest WHERE createdAt >= :sinceEpoch ORDER BY createdAt DESC LIMIT :limit")
    abstract suspend fun getReelDigestsSince(sinceEpoch: Long, limit: Int): List<ReelDigestEntity>

    @Query("SELECT * FROM reel_digest ORDER BY createdAt DESC LIMIT :limit")
    abstract fun observeRecentReelDigests(limit: Int): Flow<List<ReelDigestEntity>>

    @Query("SELECT * FROM reel_digest ORDER BY createdAt ASC")
    abstract suspend fun getAllReelDigests(): List<ReelDigestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWordStats(items: List<WordStatEntity>)

    @Query("SELECT * FROM word_stat")
    abstract suspend fun getAllWordStats(): List<WordStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWordAuthors(items: List<WordAuthorEntity>)

    @Query("SELECT * FROM word_author")
    abstract suspend fun getAllWordAuthors(): List<WordAuthorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWordPairs(items: List<WordPairEntity>)

    @Query("SELECT * FROM word_pair")
    abstract suspend fun getAllWordPairs(): List<WordPairEntity>

    @Query("DELETE FROM word_stat WHERE lastSeen < :cutoff")
    abstract suspend fun deleteWordStatsBefore(cutoff: Long): Int

    @Query("DELETE FROM word_author WHERE word NOT IN (SELECT word FROM word_stat)")
    abstract suspend fun deleteOrphanWordAuthors(): Int

    @Query(
        """
        DELETE FROM word_pair
        WHERE wordA NOT IN (SELECT word FROM word_stat)
           OR wordB NOT IN (SELECT word FROM word_stat)
        """
    )
    abstract suspend fun deleteOrphanWordPairs(): Int

    @Insert
    abstract suspend fun insertNudgeEvent(event: NudgeEventEntity): Long

    @Query("UPDATE nudge_event SET dismissed = :dismissed, acted = :acted WHERE id = :id")
    abstract suspend fun updateNudgeEventOutcome(id: Long, dismissed: Boolean, acted: Boolean): Int

    @Query("SELECT MAX(atEpoch) FROM nudge_event WHERE dismissed = 1")
    abstract suspend fun getLastDismissedEpoch(): Long?

    @Query("SELECT * FROM nudge_event ORDER BY atEpoch DESC LIMIT :limit")
    abstract suspend fun getRecentNudgeEvents(limit: Int): List<NudgeEventEntity>

    @Query("SELECT * FROM nudge_event ORDER BY atEpoch ASC")
    abstract suspend fun getAllNudgeEvents(): List<NudgeEventEntity>

    @Query("SELECT * FROM nudge_event ORDER BY atEpoch DESC LIMIT :limit")
    abstract fun observeRecentNudgeEvents(limit: Int): Flow<List<NudgeEventEntity>>

    @Insert
    abstract suspend fun insertSavedReel(item: SavedReelEntity): Long

    @Query("SELECT * FROM saved_reel ORDER BY savedAt DESC LIMIT :limit")
    abstract suspend fun getRecentSavedReels(limit: Int): List<SavedReelEntity>

    @Query("SELECT * FROM saved_reel ORDER BY savedAt ASC")
    abstract suspend fun getAllSavedReels(): List<SavedReelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertModelState(state: ModelStateEntity)

    @Query("SELECT * FROM model_state WHERE `key` = :key")
    abstract suspend fun getModelState(key: String): ModelStateEntity?

    @Query("SELECT * FROM model_state")
    abstract suspend fun getAllModelStates(): List<ModelStateEntity>

    @Query("SELECT * FROM model_state")
    abstract fun observeModelStates(): Flow<List<ModelStateEntity>>

    @Query("DELETE FROM reel_digest")
    abstract suspend fun clearReelDigests(): Int

    @Query("DELETE FROM word_stat")
    abstract suspend fun clearWordStats(): Int

    @Query("DELETE FROM word_author")
    abstract suspend fun clearWordAuthors(): Int

    @Query("DELETE FROM word_pair")
    abstract suspend fun clearWordPairs(): Int

    @Query("DELETE FROM nudge_event")
    abstract suspend fun clearNudgeEvents(): Int

    @Query("DELETE FROM saved_reel")
    abstract suspend fun clearSavedReels(): Int

    @Query("DELETE FROM model_state")
    abstract suspend fun clearModelStates(): Int

    @Query("SELECT * FROM app_sessions WHERE startTime < :cutoff")
    abstract suspend fun getSessionsOlderThan(cutoff: Long): List<AppSession>

    @Query("SELECT * FROM reel_views WHERE startEpoch < :cutoff")
    abstract suspend fun getReelsOlderThan(cutoff: Long): List<ReelView>

    @Query("SELECT * FROM scroll_events WHERE timestamp < :cutoff")
    abstract suspend fun getScrollsOlderThan(cutoff: Long): List<ScrollEvent>

    @Query("SELECT * FROM daily_summary WHERE dayStartMs = :dayStartMs AND packageName = :packageName LIMIT 1")
    abstract suspend fun getDailySummary(dayStartMs: Long, packageName: String): DailySummary?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertDailySummaries(items: List<DailySummary>)

    @Query("SELECT * FROM daily_summary WHERE dayStartMs >= :sinceDayStartMs ORDER BY dayStartMs ASC")
    abstract fun observeDailySummariesSince(sinceDayStartMs: Long): Flow<List<DailySummary>>

    @Query("SELECT * FROM daily_summary WHERE dayStartMs >= :sinceDayStartMs ORDER BY dayStartMs ASC")
    abstract suspend fun getDailySummariesSince(sinceDayStartMs: Long): List<DailySummary>

    @Query("SELECT * FROM daily_summary ORDER BY dayStartMs ASC, packageName ASC")
    abstract suspend fun getAllDailySummaries(): List<DailySummary>

    @Query("DELETE FROM daily_summary")
    abstract suspend fun clearDailySummaries(): Int

    @Insert
    abstract suspend fun insertSpark(entry: SparkLedgerEntity): Long

    @Query("SELECT * FROM spark_ledger ORDER BY createdAt DESC")
    abstract fun observeSparkLedger(): Flow<List<SparkLedgerEntity>>

    @Query("SELECT COALESCE(SUM(value), 0) FROM spark_ledger")
    abstract fun observeTotalSparks(): Flow<Int>

    @Query("SELECT COUNT(*) FROM spark_ledger WHERE date = :date AND kind = :kind")
    abstract suspend fun countSparkForDateAndKind(date: String, kind: String): Int

    @Query("SELECT COUNT(*) FROM spark_ledger WHERE kind = :kind")
    abstract suspend fun countSparkByKind(kind: String): Int

    @Query("DELETE FROM spark_ledger")
    abstract suspend fun clearSparkLedger(): Int

    @Transaction
    open suspend fun insertSparkIfAbsent(
        date: String,
        kind: String,
        value: Int,
        uniqueGlobally: Boolean
    ): Boolean {
        val existing = if (uniqueGlobally) {
            countSparkByKind(kind)
        } else {
            countSparkForDateAndKind(date, kind)
        }
        if (existing > 0) return false
        insertSpark(SparkLedgerEntity(date = date, kind = kind, value = value))
        return true
    }

    @Query("DELETE FROM scroll_events WHERE timestamp < :cutoff")
    abstract suspend fun deleteOldScrollEvents(cutoff: Long): Int

    @Query("DELETE FROM text_snapshots WHERE timestamp < :cutoff")
    abstract suspend fun deleteOldTextSnapshots(cutoff: Long): Int

    @Query("DELETE FROM app_sessions WHERE startTime < :cutoff")
    abstract suspend fun deleteOldAppSessions(cutoff: Long): Int

    @Query("DELETE FROM ocr_snapshots WHERE timestamp < :cutoff")
    abstract suspend fun deleteOldOcrSnapshots(cutoff: Long): Int

    @Query("DELETE FROM reel_views WHERE startEpoch < :cutoff")
    abstract suspend fun deleteOldReelViews(cutoff: Long): Int

    @Query("DELETE FROM scroll_events")
    abstract suspend fun clearScrollEvents(): Int

    @Query("DELETE FROM text_snapshots")
    abstract suspend fun clearTextSnapshots(): Int

    @Query("DELETE FROM app_sessions")
    abstract suspend fun clearAppSessions(): Int

    @Query("DELETE FROM ocr_snapshots")
    abstract suspend fun clearOcrSnapshots(): Int

    @Query("DELETE FROM reel_views")
    abstract suspend fun clearReelViews(): Int

    @Transaction
    open suspend fun deleteOlderThan(cutoff: Long): Int {
        return deleteOldScrollEvents(cutoff) +
            deleteOldTextSnapshots(cutoff) +
            deleteOldAppSessions(cutoff) +
            deleteOldOcrSnapshots(cutoff) +
            deleteOldReelViews(cutoff)
    }

    @Transaction
    open suspend fun rollupAndPurgeOlderThan(
        cutoff: Long,
        bedtimeMinutes: Int,
        wakeupMinutes: Int,
        nowMs: Long
    ): Int {
        val deltas = DailySummaryRollup.aggregateExpiredRows(
            sessions = getSessionsOlderThan(cutoff),
            reels = getReelsOlderThan(cutoff),
            scrolls = getScrollsOlderThan(cutoff),
            bedtimeMinutes = bedtimeMinutes,
            wakeupMinutes = wakeupMinutes,
            nowMs = nowMs
        )
        if (deltas.isNotEmpty()) {
            val merged = deltas.map { delta ->
                val existing = getDailySummary(delta.dayStartMs, delta.packageName)
                DailySummaryRollup.mergeDailySummary(existing, delta, nowMs)
            }
            upsertDailySummaries(merged)
        }
        return deleteOlderThan(cutoff)
    }

    @Transaction
    open suspend fun clearAll() {
        clearScrollEvents()
        clearTextSnapshots()
        clearAppSessions()
        clearOcrSnapshots()
        clearReelViews()
        clearReelDigests()
        clearWordStats()
        clearWordAuthors()
        clearWordPairs()
        clearNudgeEvents()
        clearSavedReels()
        clearModelStates()
        clearDailySummaries()
        clearSparkLedger()
    }
}
