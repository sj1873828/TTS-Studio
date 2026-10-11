package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ExportedAudioEntity::class, SavedArticleEntity::class, PlaybackHistoryEntity::class, WebHistoryEntity::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exportedAudioDao(): ExportedAudioDao
    abstract fun savedArticleDao(): SavedArticleDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun webHistoryDao(): WebHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tts_studio_database.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
