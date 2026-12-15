package com.gamenight.scorer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** The on-device SQLite database. Lives in the app's private storage; nothing leaves the phone. */
@Database(
    entities = [
        EventEntity::class, TeamEntity::class, GameEntity::class,
        EventGameEntity::class, ScoreEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "gamenight.db",
            ).build().also { instance = it }
        }
    }
}
