package com.dynobyte.mindscroll.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScrollEvent::class,
        TextSnapshot::class,
        AppSession::class,
        OcrSnapshot::class,
        ReelView::class,
        DailySummary::class,
        ReelDigestEntity::class,
        WordStatEntity::class,
        WordAuthorEntity::class,
        WordPairEntity::class,
        NudgeEventEntity::class,
        SavedReelEntity::class,
        ModelStateEntity::class,
        SparkLedgerEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class MindScrollDatabase : RoomDatabase() {
    abstract fun dao(): MindScrollDao

    companion object {
        @Volatile
        private var instance: MindScrollDatabase? = null

        fun get(context: Context): MindScrollDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MindScrollDatabase::class.java,
                    "mindscroll.db"
                )
                    // Versions 3->4->5->6 are additive and idempotent across both branches;
                    // 6->7 drops bandit action_event and ModelStateEntity.banditJson;
                    // 7->8 drops click_events and nudge_history, and drops engaged/engagementClickCount;
                    // 8->9 adds spark_ledger.
                    // Versions 1 and 2 predate the current schema and reset local data.
                    .addMigrations(
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
