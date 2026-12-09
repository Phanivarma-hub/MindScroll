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
        ReelView::class
    ],
    version = 3,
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
                    // Version 2 changes every stored timestamp to epoch ms and adds
                    // reel_views. Version 3 adds reel correlation and OCR checkpoint
                    // columns. Existing rows cannot be linked retroactively, so both
                    // upgrades intentionally clear all local data. Exports keep working.
                    // Feasibility prototype: schema changes intentionally reset local data.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
