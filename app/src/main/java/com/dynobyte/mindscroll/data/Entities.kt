package com.dynobyte.mindscroll.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@Entity(
    tableName = "scroll_events",
    indices = [Index("timestamp"), Index("packageName"), Index("reelId")]
)
data class ScrollEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val gapMs: Long?,
    val scrollDeltaY: Float?,
    val fromIndex: Int?,
    val toIndex: Int?,
    val itemCount: Int?,
    val countedAsReel: Boolean = false,
    val rawScrollSeq: Long = 0,
    val reelId: Long? = null
)

@Entity(
    tableName = "reel_views",
    indices = [
        Index("startEpoch"),
        Index("packageName"),
        Index("reelSessionId"),
        Index("reelId")
    ]
)
data class ReelView(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val reelKey: String,
    val author: String,
    val startEpoch: Long,
    val endEpoch: Long,
    val dwellMs: Long,
    val dwellClass: String,
    val likeCountText: String?,
    val indexAtStart: Int?,
    val direction: String,
    val commentsOpen: Boolean,
    val engaged: Boolean,
    val reelSessionId: Long,
    val reelId: Long = 0
)

@Entity(
    tableName = "click_events",
    indices = [Index("timestamp"), Index("packageName"), Index("reelId")]
)
data class ClickEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val contentDescription: String?,
    val text: String?,
    val viewId: String?,
    val isEngagement: Boolean,
    val reelId: Long? = null
)

@Entity(
    tableName = "text_snapshots",
    indices = [Index("timestamp"), Index("packageName"), Index("reelId")]
)
data class TextSnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val itemsJson: String,
    val itemCount: Int,
    val hash: String,
    val hashtags: String,
    val caption: String?,
    val reelId: Long? = null
)

@Entity(
    tableName = "app_sessions",
    indices = [Index("startTime"), Index("packageName")]
)
data class AppSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val startTime: Long,
    val endTime: Long,
    val durationMs: Long,
    val isWatched: Boolean
)

@Entity(
    tableName = "ocr_snapshots",
    indices = [Index("timestamp"), Index("packageName"), Index("reelId")]
)
data class OcrSnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val linesJson: String,
    val lineCount: Int,
    val processingMs: Long,
    val bitmapWidth: Int,
    val bitmapHeight: Int,
    val reelId: Long? = null,
    val checkpointIndex: Int? = null,
    val checkpointElapsedMs: Long? = null
)

@Entity(
    tableName = "nudge_history",
    indices = [Index("triggeredAtMs"), Index("packageName")]
)
data class NudgeEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggeredAtMs: Long,
    val packageName: String,
    val triggerReason: String,
    val headline: String,
    val body: String,
    val suggestion: String? = null,
    val outcome: String = "PENDING",
    val respondedAtMs: Long? = null
)

@Entity(
    tableName = "daily_summary",
    primaryKeys = ["dayStartMs", "packageName"],
    indices = [Index("dayStartMs"), Index("packageName")]
)
data class DailySummary(
    val dayStartMs: Long,
    val packageName: String,
    val sessionCount: Int,
    val sessionDurationMs: Long,
    val reelCount: Int,
    val reelDwellMs: Long,
    val scrollCount: Int,
    val engagementClickCount: Int,
    val lateNightDurationMs: Long,
    val updatedAtMs: Long
)

data class TextItem(
    val text: String,
    val className: String?,
    val viewId: String?
)

data class PackageCount(
    val packageName: String,
    val count: Int
)

data class AllData(
    val scrollEvents: List<ScrollEvent>,
    val clickEvents: List<ClickEvent>,
    val textSnapshots: List<TextSnapshot>,
    val appSessions: List<AppSession>,
    val ocrSnapshots: List<OcrSnapshot>,
    val reelViews: List<ReelView>,
    val reelDigests: List<ReelDigestEntity> = emptyList(),
    val wordStats: List<WordStatEntity> = emptyList(),
    val nudgeEvents: List<NudgeEventEntity> = emptyList(),
    val savedReels: List<SavedReelEntity> = emptyList(),
    val modelStates: List<ModelStateEntity> = emptyList(),
    val dailySummaries: List<DailySummary> = emptyList()
)

object JsonCodec {
    private val gson = Gson()
    private val textItemsType = object : TypeToken<List<TextItem>>() {}.type
    private val linesType = object : TypeToken<List<String>>() {}.type

    fun encodeTextItems(items: List<TextItem>): String = gson.toJson(items)

    fun decodeTextItems(json: String): List<TextItem> =
        runCatching { gson.fromJson<List<TextItem>>(json, textItemsType) }.getOrNull() ?: emptyList()

    fun encodeLines(lines: List<String>): String = gson.toJson(lines)

    fun decodeLines(json: String): List<String> =
        runCatching { gson.fromJson<List<String>>(json, linesType) }.getOrNull() ?: emptyList()
}
