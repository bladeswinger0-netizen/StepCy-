package com.ayplus.stepcy.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Schema changes must ship with an explicit Migration. Destructive migration is
 * deliberately not enabled: user history must never be silently dropped.
 */
@Database(
    entities = [DailyActivityEntity::class, CheckpointEntity::class, DataGapEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class StepCyDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    companion object {
        fun create(context: Context): StepCyDatabase =
            Room.databaseBuilder(context, StepCyDatabase::class.java, "stepcy.db").build()
    }
}
