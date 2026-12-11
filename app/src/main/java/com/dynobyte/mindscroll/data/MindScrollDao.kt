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
    abstract suspend fun insertClickEvents(items: List<ClickEvent>)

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

    @Query("SELECT COUNT(*) FROM reel_views WHERE reelSessionId = :sessionId")
    abstract fun observeReelCountForSession(sessionId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reel_views WHERE startEpoch >= :since")
    abstract fun observeReelCountSince(since: Long): Flow<Int>

    @Query("SELECT packageName, COUNT(*) AS count FROM reel_views WHERE startEpoch >= :since GROUP BY packageName")
    abstract fun observeReelCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT * FROM scroll_events ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecentScrolls(limit: Int): Flow<List<ScrollEvent>>

    @Query("SELECT * FROM click_events ORDER BY timestamp DESC LIMIT :limit")
    abstract fun observeRecentClicks(limit: Int): Flow<List<ClickEvent>>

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

    @Query("SELECT COUNT(*) FROM click_events")
    abstract fun observeClickTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM text_snapshots")
    abstract fun observeTextTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_sessions")
    abstract fun observeSessionTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ocr_snapshots")
    abstract fun observeOcrTotal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM scroll_events WHERE timestamp >= :since")
    abstract fun observeScrollCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM click_events WHERE timestamp >= :since")
    abstract fun observeClickCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM text_snapshots WHERE timestamp >= :since")
    abstract fun observeTextCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_sessions WHERE startTime >= :since")
    abstract fun observeSessionCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM ocr_snapshots WHERE timestamp >= :since")
    abstract fun observeOcrCountSince(since: Long): Flow<Int>

    @Query("SELECT packageName, COUNT(*) AS count FROM scroll_events WHERE timestamp >= :since GROUP BY packageName")
    abstract fun observeScrollCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM click_events WHERE timestamp >= :since GROUP BY packageName")
    abstract fun observeClickCountsByPackage(since: Long): Flow<List<PackageCount>>

    @Query("SELECT packageName, COUNT(*) AS count FROM click_events WHERE timestamp >= :since AND isEngagement = 1 GROUP BY packageName")
    abstract fun observeEngagementClickCountsByPackage(since: Long): Flow<List<PackageCount>>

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
            SELECT packageName FROM click_events WHERE timestamp >= :since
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

    @Query("SELECT * FROM scroll_events WHERE timestamp >= :since ORDER BY timestamp ASC")
    abstract fun observeScrollsSince(since: Long): Flow<List<ScrollEvent>>

    @Query("SELECT * FROM click_events WHERE timestamp >= :since AND isEngagement = 1 ORDER BY timestamp ASC")
    abstract fun observeEngagementClicksSince(since: Long): Flow<List<ClickEvent>>

    @Query("SELECT * FROM scroll_events ORDER BY timestamp ASC")
    abstract suspend fun getAllScrollEvents(): List<ScrollEvent>

    @Query("SELECT * FROM click_events ORDER BY timestamp ASC")
    abstract suspend fun getAllClickEvents(): List<ClickEvent>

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

    @Insert
    abstract suspend fun insertReelDigest(item: ReelDigestEntity): Long

    @Query("SELECT * FROM reel_digest ORDER BY createdAt DESC LIMIT :limit")
    abstract suspend fun getRecentReelDigests(limit: Int): List<ReelDigestEntity>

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
    abstract suspend fun insertActionEvent(event: ActionEventEntity): Long

    @Query("UPDATE action_event SET tappedAt = :tappedAt WHERE id = :id")
    abstract suspend fun updateActionEventTap(id: Long, tappedAt: Long): Int

    @Query("UPDATE action_event SET returnDwellMs = :dwellMs, reward = :reward WHERE id = :id")
    abstract suspend fun updateActionEventSettlement(
        id: Long,
        dwellMs: Long?,
        reward: Float
    ): Int

    @Query("SELECT * FROM action_event ORDER BY shownAt DESC LIMIT :limit")
    abstract suspend fun getRecentActionEvents(limit: Int): List<ActionEventEntity>

    @Query("SELECT * FROM action_event ORDER BY shownAt DESC LIMIT :limit")
    abstract fun observeRecentActionEvents(limit: Int): Flow<List<ActionEventEntity>>

    @Query("SELECT * FROM action_event ORDER BY shownAt ASC")
    abstract suspend fun getAllActionEvents(): List<ActionEventEntity>

    @Query("SELECT * FROM action_event WHERE shownAt >= :since AND shownAt < :until ORDER BY shownAt ASC")
    abstract suspend fun getActionEventsBetween(since: Long, until: Long): List<ActionEventEntity>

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

    @Query("DELETE FROM action_event")
    abstract suspend fun clearActionEvents(): Int

    @Query("DELETE FROM saved_reel")
    abstract suspend fun clearSavedReels(): Int

    @Query("DELETE FROM model_state")
    abstract suspend fun clearModelStates(): Int

    @Query("DELETE FROM scroll_events WHERE timestamp < :cutoff")
    abstract suspend fun deleteOldScrollEvents(cutoff: Long): Int

    @Query("DELETE FROM click_events WHERE timestamp < :cutoff")
    abstract suspend fun deleteOldClickEvents(cutoff: Long): Int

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

    @Query("DELETE FROM click_events")
    abstract suspend fun clearClickEvents(): Int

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
            deleteOldClickEvents(cutoff) +
            deleteOldTextSnapshots(cutoff) +
            deleteOldAppSessions(cutoff) +
            deleteOldOcrSnapshots(cutoff) +
            deleteOldReelViews(cutoff)
    }

    @Transaction
    open suspend fun clearAll() {
        clearScrollEvents()
        clearClickEvents()
        clearTextSnapshots()
        clearAppSessions()
        clearOcrSnapshots()
        clearReelViews()
        clearReelDigests()
        clearWordStats()
        clearWordAuthors()
        clearWordPairs()
        clearNudgeEvents()
        clearActionEvents()
        clearSavedReels()
        clearModelStates()
    }
}
