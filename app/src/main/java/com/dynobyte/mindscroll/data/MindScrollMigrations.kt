package com.dynobyte.mindscroll.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Additive Room 3 -> 4 migration.
 *
 * Every statement only creates new tables or indices. Existing tables and rows are
 * untouched. The generated index names must match Room's default naming
 * (`index_<table>_<column>`) so schema validation passes after the migration.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reel_digest` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `reelId` INTEGER NOT NULL,
                `packageName` TEXT NOT NULL,
                `topic` TEXT,
                `topicConfidence` REAL NOT NULL,
                `author` TEXT NOT NULL,
                `place` TEXT,
                `hashtags` TEXT NOT NULL,
                `topPhrases` TEXT NOT NULL,
                `wantedWeight` REAL NOT NULL,
                `rawWords` INTEGER NOT NULL,
                `keptWords` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_digest_reelId` ON `reel_digest` (`reelId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_digest_createdAt` ON `reel_digest` (`createdAt`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `word_stat` (
                `word` TEXT PRIMARY KEY NOT NULL,
                `df` INTEGER NOT NULL,
                `stayHits` INTEGER NOT NULL,
                `skipHits` INTEGER NOT NULL,
                `users` INTEGER NOT NULL,
                `firstSeen` INTEGER NOT NULL,
                `lastSeen` INTEGER NOT NULL,
                `score` REAL NOT NULL,
                `decision` TEXT NOT NULL,
                `modelVersion` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_stat_lastSeen` ON `word_stat` (`lastSeen`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_stat_decision` ON `word_stat` (`decision`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `word_author` (
                `word` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `count` INTEGER NOT NULL,
                PRIMARY KEY(`word`, `author`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_author_word` ON `word_author` (`word`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_author_author` ON `word_author` (`author`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `word_pair` (
                `wordA` TEXT NOT NULL,
                `wordB` TEXT NOT NULL,
                `count` INTEGER NOT NULL,
                PRIMARY KEY(`wordA`, `wordB`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_pair_wordA` ON `word_pair` (`wordA`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_word_pair_wordB` ON `word_pair` (`wordB`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `nudge_event` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionId` INTEGER NOT NULL,
                `atEpoch` INTEGER NOT NULL,
                `p` REAL NOT NULL,
                `shown` INTEGER NOT NULL,
                `dismissed` INTEGER NOT NULL,
                `acted` INTEGER NOT NULL,
                `modelVersion` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_nudge_event_sessionId` ON `nudge_event` (`sessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_nudge_event_atEpoch` ON `nudge_event` (`atEpoch`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `action_event` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `reelId` INTEGER NOT NULL,
                `arm` TEXT NOT NULL,
                `shownAt` INTEGER NOT NULL,
                `tappedAt` INTEGER,
                `returnDwellMs` INTEGER,
                `reward` REAL NOT NULL,
                `modelVersion` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_action_event_arm` ON `action_event` (`arm`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_action_event_shownAt` ON `action_event` (`shownAt`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `saved_reel` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `reelId` INTEGER NOT NULL,
                `packageName` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `topic` TEXT,
                `topPhrases` TEXT NOT NULL,
                `savedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_reel_reelId` ON `saved_reel` (`reelId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_reel_savedAt` ON `saved_reel` (`savedAt`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `model_state` (
                `key` TEXT PRIMARY KEY NOT NULL,
                `version` INTEGER NOT NULL,
                `weightsJson` TEXT NOT NULL,
                `muJson` TEXT NOT NULL,
                `sdJson` TEXT NOT NULL,
                `banditJson` TEXT NOT NULL,
                `samples` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `prevWeightsJson` TEXT
            )
            """.trimIndent()
        )
    }
}
