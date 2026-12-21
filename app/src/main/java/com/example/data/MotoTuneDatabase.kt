package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SavedBuildEntity::class], version = 2, exportSchema = false)
abstract class MotoTuneDatabase : RoomDatabase() {
    abstract fun savedBuildDao(): SavedBuildDao

    companion object {
        @Volatile
        private var INSTANCE: MotoTuneDatabase? = null

        fun getInstance(context: Context): MotoTuneDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MotoTuneDatabase::class.java,
                    "mototune_garage.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
