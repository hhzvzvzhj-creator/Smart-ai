package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        FavoriteNewsEntity::class,
        ImageHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SmartAiDatabase : RoomDatabase() {
    abstract fun dao(): SmartAiDao

    companion object {
        @Volatile
        private var INSTANCE: SmartAiDatabase? = null

        fun getInstance(context: Context): SmartAiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartAiDatabase::class.java,
                    "smart_ai_local.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
