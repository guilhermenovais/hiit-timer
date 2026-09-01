package com.hiittimer.app.ui.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiittimer.app.data.db.PresetRepository
import com.hiittimer.app.data.db.PresetSaveResult
import com.hiittimer.app.data.db.WorkoutPresetEntity
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PresetsViewModel(
    private val repository: PresetRepository,
) : ViewModel() {
    val presets: StateFlow<List<WorkoutPresetEntity>> =
        repository
            .observePresets()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    fun clearError() {
        _errorMessage.value = null
    }

    fun createFromConfig(
        name: String,
        config: WorkoutConfig,
    ) {
        viewModelScope.launch {
            when (repository.create(name, config)) {
                is PresetSaveResult.NameConflict -> _errorMessage.value = "Name already in use"
                is PresetSaveResult.Success -> Unit
            }
        }
    }

    fun rename(
        preset: WorkoutPresetEntity,
        newName: String,
    ) {
        viewModelScope.launch {
            when (repository.rename(preset, newName)) {
                is PresetSaveResult.NameConflict -> _errorMessage.value = "Name already in use"
                is PresetSaveResult.Success -> Unit
            }
        }
    }

    fun delete(preset: WorkoutPresetEntity) {
        viewModelScope.launch { repository.delete(preset) }
    }
}
