package com.dynobyte.mindscroll.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room v4 tables for the understand / decide / learn loop.
 *
 * All tables are additive. The 3 -> 4 migration creates them without touching any
 * existing row, because the older tables are still the source of truth for raw data.
 */

@Entity(
    tableName = "reel_digest",
    indices = [Index("reelId"), Index("createdAt")]
)
data class ReelDigestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reelId: Long,
    val packageName: String,
    val topic: String?,
    val topicConfidence: Float,
    val author: String,
    val place: String?,
    /** JSON array of hashtag strings. */
    val hashtags: String,
    /** JSON array of phrase strings. */
    val topPhrases: String,
    val wantedWeight: Float,
    val rawWords: Int,
    val keptWords: Int,
    val createdAt: Long
)

@Entity(
    tableName = "word_stat",
    indices = [Index("lastSeen"), Index("decision")]
)
data class WordStatEntity(
    @PrimaryKey val word: String,
    val df: Int,
    val stayHits: Int,
    val skipHits: Int,
    val users: Int,
    val firstSeen: Long,
    val lastSeen: Long,
    val score: Float,
    val decision: String,
    val modelVersion: Int
)

@Entity(
    tableName = "word_author",
    primaryKeys = ["word", "author"],
    indices = [Index("word"), Index("author")]
)
data class WordAuthorEntity(
    val word: String,
    val author: String,
    val count: Int
)

@Entity(
    tableName = "word_pair",
    primaryKeys = ["wordA", "wordB"],
    indices = [Index("wordA"), Index("wordB")]
)
data class WordPairEntity(
    val wordA: String,
    val wordB: String,
    val count: Int
)

@Entity(
    tableName = "nudge_event",
    indices = [Index("sessionId"), Index("atEpoch")]
)
data class NudgeEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val atEpoch: Long,
    val p: Float,
    val shown: Boolean,
    val dismissed: Boolean,
    val acted: Boolean,
    val modelVersion: Int
)

@Entity(
    tableName = "action_event",
    indices = [Index("arm"), Index("shownAt")]
)
data class ActionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reelId: Long,
    val arm: String,
    val shownAt: Long,
    val tappedAt: Long?,
    val returnDwellMs: Long?,
    val reward: Float,
    val modelVersion: Int
)

@Entity(
    tableName = "saved_reel",
    indices = [Index("reelId"), Index("savedAt")]
)
data class SavedReelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reelId: Long,
    val packageName: String,
    val author: String,
    val topic: String?,
    /** JSON array of phrase strings. */
    val topPhrases: String,
    val savedAt: Long
)

@Entity(tableName = "model_state")
data class ModelStateEntity(
    @PrimaryKey val key: String,
    val version: Int,
    val weightsJson: String,
    val muJson: String,
    val sdJson: String,
    val banditJson: String,
    val samples: Int,
    val updatedAt: Long,
    val prevWeightsJson: String?
)
