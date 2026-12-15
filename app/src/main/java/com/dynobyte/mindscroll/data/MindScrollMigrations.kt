package com.dynobyte.mindscroll.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Additive Room migrations:
 * - 3 -> 4 adds the understand / decide / learn tables.
 * - 4 -> 5 adds `nudge_history` and `daily_summary`.
 * - 5 -> 6 idempotently ensures all v4 + v5 tables exist so installs upgrading from
 *   either the pre-merge v4 schema or the UI branch's v5 schema migrate without data loss.
 * - 6 -> 7 drops the legacy `action_event` table and removes `banditJson` from `model_state`.
 * - 7 -> 8 drops `click_events` and `nudge_history`, removes `engaged` from `reel_views`, and
 *   removes `engagementClickCount` from `daily_summary`.
 *
 * Every statement uses `CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS` with
 * Room's default index names (`index_<table>_<column>`).
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createIntelligenceTables(db)
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createUiHistoryAndSummaryTables(db)
    }
}

val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createIntelligenceTables(db)
        createUiHistoryAndSummaryTables(db)
    }
}

val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS `index_action_event_arm`")
        db.execSQL("DROP INDEX IF EXISTS `index_action_event_shownAt`")
        db.execSQL("DROP TABLE IF EXISTS `action_event`")

        db.execSQL("DELETE FROM `model_state` WHERE `key` = 'bandit'")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `model_state_new` (
                `key` TEXT PRIMARY KEY NOT NULL,
                `version` INTEGER NOT NULL,
                `weightsJson` TEXT NOT NULL,
                `muJson` TEXT NOT NULL,
                `sdJson` TEXT NOT NULL,
                `samples` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `prevWeightsJson` TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `model_state_new` (
                `key`, `version`, `weightsJson`, `muJson`, `sdJson`,
                `samples`, `updatedAt`, `prevWeightsJson`
            )
            SELECT
                `key`, `version`, `weightsJson`, `muJson`, `sdJson`,
                `samples`, `updatedAt`, `prevWeightsJson`
            FROM `model_state`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `model_state`")
        db.execSQL("ALTER TABLE `model_state_new` RENAME TO `model_state`")
    }
}

val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS `index_click_events_timestamp`")
        db.execSQL("DROP INDEX IF EXISTS `index_click_events_packageName`")
        db.execSQL("DROP INDEX IF EXISTS `index_click_events_reelId`")
        db.execSQL("DROP TABLE IF EXISTS `click_events`")

        db.execSQL("DROP INDEX IF EXISTS `index_nudge_history_triggeredAtMs`")
        db.execSQL("DROP INDEX IF EXISTS `index_nudge_history_packageName`")
        db.execSQL("DROP TABLE IF EXISTS `nudge_history`")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reel_views_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `packageName` TEXT NOT NULL,
                `reelKey` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `startEpoch` INTEGER NOT NULL,
                `endEpoch` INTEGER NOT NULL,
                `dwellMs` INTEGER NOT NULL,
                `dwellClass` TEXT NOT NULL,
                `likeCountText` TEXT,
                `indexAtStart` INTEGER,
                `direction` TEXT NOT NULL,
                `commentsOpen` INTEGER NOT NULL,
                `reelSessionId` INTEGER NOT NULL,
                `reelId` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `reel_views_new` (
                `id`, `packageName`, `reelKey`, `author`, `startEpoch`, `endEpoch`,
                `dwellMs`, `dwellClass`, `likeCountText`, `indexAtStart`, `direction`,
                `commentsOpen`, `reelSessionId`, `reelId`
            )
            SELECT
                `id`, `packageName`, `reelKey`, `author`, `startEpoch`, `endEpoch`,
                `dwellMs`, `dwellClass`, `likeCountText`, `indexAtStart`, `direction`,
                `commentsOpen`, `reelSessionId`, `reelId`
            FROM `reel_views`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `reel_views`")
        db.execSQL("ALTER TABLE `reel_views_new` RENAME TO `reel_views`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_startEpoch` ON `reel_views` (`startEpoch`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_packageName` ON `reel_views` (`packageName`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_reelSessionId` ON `reel_views` (`reelSessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reel_views_reelId` ON `reel_views` (`reelId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `daily_summary_new` (
                `dayStartMs` INTEGER NOT NULL,
                `packageName` TEXT NOT NULL,
                `sessionCount` INTEGER NOT NULL,
                `sessionDurationMs` INTEGER NOT NULL,
                `reelCount` INTEGER NOT NULL,
                `reelDwellMs` INTEGER NOT NULL,
                `scrollCount` INTEGER NOT NULL,
                `lateNightDurationMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`dayStartMs`, `packageName`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `daily_summary_new` (
                `dayStartMs`, `packageName`, `sessionCount`, `sessionDurationMs`,
                `reelCount`, `reelDwellMs`, `scrollCount`, `lateNightDurationMs`, `updatedAtMs`
            )
            SELECT
                `dayStartMs`, `packageName`, `sessionCount`, `sessionDurationMs`,
                `reelCount`, `reelDwellMs`, `scrollCount`, `lateNightDurationMs`, `updatedAtMs`
            FROM `daily_summary`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `daily_summary`")
        db.execSQL("ALTER TABLE `daily_summary_new` RENAME TO `daily_summary`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_summary_dayStartMs` ON `daily_summary` (`dayStartMs`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_summary_packageName` ON `daily_summary` (`packageName`)")
    }
}

private fun createIntelligenceTables(db: SupportSQLiteDatabase) {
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

private fun createUiHistoryAndSummaryTables(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `nudge_history` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `triggeredAtMs` INTEGER NOT NULL,
            `packageName` TEXT NOT NULL,
            `triggerReason` TEXT NOT NULL,
            `headline` TEXT NOT NULL,
            `body` TEXT NOT NULL,
            `suggestion` TEXT,
            `outcome` TEXT NOT NULL,
            `respondedAtMs` INTEGER
        )
        """.trimIndent()
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_nudge_history_triggeredAtMs` ON `nudge_history` (`triggeredAtMs`)"
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_nudge_history_packageName` ON `nudge_history` (`packageName`)"
    )

    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `daily_summary` (
            `dayStartMs` INTEGER NOT NULL,
            `packageName` TEXT NOT NULL,
            `sessionCount` INTEGER NOT NULL,
            `sessionDurationMs` INTEGER NOT NULL,
            `reelCount` INTEGER NOT NULL,
            `reelDwellMs` INTEGER NOT NULL,
            `scrollCount` INTEGER NOT NULL,
            `engagementClickCount` INTEGER NOT NULL,
            `lateNightDurationMs` INTEGER NOT NULL,
            `updatedAtMs` INTEGER NOT NULL,
            PRIMARY KEY(`dayStartMs`, `packageName`)
        )
        """.trimIndent()
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_daily_summary_dayStartMs` ON `daily_summary` (`dayStartMs`)"
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_daily_summary_packageName` ON `daily_summary` (`packageName`)"
    )
}

internal val CREATE_SPARK_LEDGER_TABLE_SQL: String = """
    CREATE TABLE IF NOT EXISTS `spark_ledger` (
        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        `date` TEXT NOT NULL,
        `kind` TEXT NOT NULL,
        `value` INTEGER NOT NULL,
        `createdAt` INTEGER NOT NULL
    )
""".trimIndent()

internal const val CREATE_SPARK_LEDGER_DATE_INDEX_SQL: String =
    "CREATE INDEX IF NOT EXISTS `index_spark_ledger_date` ON `spark_ledger` (`date`)"

internal const val CREATE_SPARK_LEDGER_KIND_INDEX_SQL: String =
    "CREATE INDEX IF NOT EXISTS `index_spark_ledger_kind` ON `spark_ledger` (`kind`)"

val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(CREATE_SPARK_LEDGER_TABLE_SQL)
        db.execSQL(CREATE_SPARK_LEDGER_DATE_INDEX_SQL)
        db.execSQL(CREATE_SPARK_LEDGER_KIND_INDEX_SQL)
    }
}
