package com.hiittimer.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [WorkoutPresetEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
}
