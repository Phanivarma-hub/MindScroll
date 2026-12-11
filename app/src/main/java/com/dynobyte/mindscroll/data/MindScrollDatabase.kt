package com.dynobyte.mindscroll.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScrollEvent::class,
        ClickEvent::class,
        TextSnapshot::class,
        AppSession::class,
        OcrSnapshot::class,
        ReelView::class,
        ReelDigestEntity::class,
        WordStatEntity::class,
        WordAuthorEntity::class,
        WordPairEntity::class,
        NudgeEventEntity::class,
        ActionEventEntity::class,
        SavedReelEntity::class,
        ModelStateEntity::class
    ],
    version = 4,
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
                    // Version 3 -> 4 is additive (MIGRATION_3_4). Versions 1 and 2
                    // predate the current schema and cannot be linked retroactively,
                    // so those installs intentionally reset local data. Exports keep working.
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
