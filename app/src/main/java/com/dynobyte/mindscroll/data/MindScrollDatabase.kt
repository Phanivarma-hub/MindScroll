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
    version = 2,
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
                    // reel_views. Old rows used AccessibilityEvent.eventTime (uptime),
                    // which cannot be translated after the fact, so this upgrade
                    // intentionally clears all local data. Exports keep working.
                    // Feasibility prototype: schema changes intentionally reset local data.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
