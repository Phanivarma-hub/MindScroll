package com.dynobyte.mindscroll.data

import androidx.room.Dao
import androidx.room.Insert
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
    }
}
