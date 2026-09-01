package com.hiittimer.app.data.db

import android.database.sqlite.SQLiteConstraintException
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.Flow

sealed interface PresetSaveResult {
    data class Success(
        val id: Long,
    ) : PresetSaveResult

    data object NameConflict : PresetSaveResult
}

class PresetRepository(
    private val presetDao: PresetDao,
) {
    fun observePresets(): Flow<List<WorkoutPresetEntity>> = presetDao.observeAll()

    suspend fun create(
        name: String,
        config: WorkoutConfig,
    ): PresetSaveResult {
        val entity =
            WorkoutPresetEntity(
                name = name,
                sets = config.sets,
                prepSeconds = config.prepSeconds,
                workSeconds = config.workSeconds,
                restSeconds = config.restSeconds,
                createdAt = System.currentTimeMillis(),
            )
        return try {
            PresetSaveResult.Success(presetDao.insert(entity))
        } catch (e: SQLiteConstraintException) {
            PresetSaveResult.NameConflict
        }
    }

    suspend fun rename(
        preset: WorkoutPresetEntity,
        newName: String,
    ): PresetSaveResult =
        try {
            presetDao.update(preset.copy(name = newName))
            PresetSaveResult.Success(preset.id)
        } catch (e: SQLiteConstraintException) {
            PresetSaveResult.NameConflict
        }

    suspend fun delete(preset: WorkoutPresetEntity) {
        presetDao.delete(preset)
    }
}
