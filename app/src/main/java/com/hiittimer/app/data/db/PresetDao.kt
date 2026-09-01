package com.hiittimer.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY name ASC")
    fun observeAll(): Flow<List<WorkoutPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(preset: WorkoutPresetEntity): Long

    @Update
    suspend fun update(preset: WorkoutPresetEntity)

    @Delete
    suspend fun delete(preset: WorkoutPresetEntity)
}
