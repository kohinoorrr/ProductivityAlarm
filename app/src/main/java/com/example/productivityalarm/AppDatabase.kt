package com.example.productivityalarm

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [UsageEvent::class, AppClassification::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    // This is a correct DAO accessor
    abstract fun usageEventDao(): UsageEventDao

    // This is also a correct DAO accessor
    abstract fun appClassificationDao(): AppClassificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}