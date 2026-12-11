package com.dynobyte.mindscroll.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ScrollEvent::class,
        ClickEvent::class,
        TextSnapshot::class,
        AppSession::class,
        OcrSnapshot::class,
        ReelView::class,
        NudgeEvent::class,
        DailySummary::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MindScrollDatabase : RoomDatabase() {
    abstract fun dao(): MindScrollDao

    companion object {
        @Volatile
        private var instance: MindScrollDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
        }

        fun get(context: Context): MindScrollDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MindScrollDatabase::class.java,
                    "mindscroll.db"
                )
                    // Non-destructive upgrades preserve existing local rows across v3 -> v4 -> v5.
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
