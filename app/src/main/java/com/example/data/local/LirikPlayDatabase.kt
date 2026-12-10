package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LyricsEntity::class,
        ImportedTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LirikPlayDatabase : RoomDatabase() {
    abstract fun lirikPlayDao(): LirikPlayDao

    companion object {
        @Volatile
        private var instance: LirikPlayDatabase? = null

        fun getInstance(context: Context): LirikPlayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LirikPlayDatabase::class.java,
                    "lirikplay.db",
                ).build().also { instance = it }
            }
        }
    }
}
