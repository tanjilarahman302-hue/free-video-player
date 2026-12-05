package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MediaRecordEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        SafTreeEntity::class,
        ImportedMediaEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FreeVideoDatabase : RoomDatabase() {
    abstract fun mediaRecordDao(): MediaRecordDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun librarySourcesDao(): LibrarySourcesDao

    companion object {
        @Volatile
        private var INSTANCE: FreeVideoDatabase? = null

        fun getInstance(context: Context): FreeVideoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FreeVideoDatabase::class.java,
                    "free_video_database"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
