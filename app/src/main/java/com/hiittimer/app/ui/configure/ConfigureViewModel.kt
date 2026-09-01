package com.hiittimer.app.ui.configure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiittimer.app.data.prefs.LastUsedConfigStore
import com.hiittimer.app.domain.model.ConfigField
import com.hiittimer.app.domain.model.ConfigValidationError
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConfigureUiState(
    val sets: String = "5",
    val prepSeconds: String = "10",
    val workSeconds: String = "30",
    val restSeconds: String = "15",
    val invalidField: ConfigField? = null,
    val invalidFieldMessage: String? = null,
) {
    val startEnabled: Boolean get() = invalidField == null
}

class ConfigureViewModel(
    private val lastUsedConfigStore: LastUsedConfigStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ConfigureUiState())
    val uiState: StateFlow<ConfigureUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            lastUsedConfigStore.config.collect { config ->
                if (config != null) {
                    _uiState.update {
                        it.copy(
                            sets = config.sets.toString(),
                            prepSeconds = config.prepSeconds.toString(),
                            workSeconds = config.workSeconds.toString(),
                            restSeconds = config.restSeconds.toString(),
                        )
                    }
                    revalidate()
                }
            }
        }
    }

    fun onSetsChanged(value: String) = updateField { it.copy(sets = value) }

    fun onPrepSecondsChanged(value: String) = updateField { it.copy(prepSeconds = value) }

    fun onWorkSecondsChanged(value: String) = updateField { it.copy(workSeconds = value) }

    fun onRestSecondsChanged(value: String) = updateField { it.copy(restSeconds = value) }

    private fun updateField(mutate: (ConfigureUiState) -> ConfigureUiState) {
        _uiState.update(mutate)
        revalidate()
    }

    private fun revalidate() {
        val error = firstFieldError()
        _uiState.update { it.copy(invalidField = error?.field, invalidFieldMessage = error?.message) }
    }

    private fun firstFieldError(): ConfigValidationError? {
        val state = _uiState.value
        val sets = state.sets.toIntOrNull()
        if (sets == null) return ConfigValidationError(ConfigField.SETS, "Number of sets must be a whole number")
        val prep = state.prepSeconds.toIntOrNull()
        if (prep == null) {
            return ConfigValidationError(ConfigField.PREP_SECONDS, "Preparation time must be a whole number")
        }
        val work = state.workSeconds.toIntOrNull()
        if (work == null) {
            return ConfigValidationError(ConfigField.WORK_SECONDS, "Work time must be a whole number")
        }
        val rest = state.restSeconds.toIntOrNull()
        if (rest == null) {
            return ConfigValidationError(ConfigField.REST_SECONDS, "Rest time must be a whole number")
        }
        return WorkoutConfig(sets, prep, work, rest).validate()
    }

    fun buildConfigOrNull(): WorkoutConfig? {
        if (firstFieldError() != null) return null
        val state = _uiState.value
        return WorkoutConfig(
            sets = state.sets.toInt(),
            prepSeconds = state.prepSeconds.toInt(),
            workSeconds = state.workSeconds.toInt(),
            restSeconds = state.restSeconds.toInt(),
        )
    }

    fun persistAsLastUsed(config: WorkoutConfig) {
        viewModelScope.launch { lastUsedConfigStore.save(config) }
    }

    fun loadPreset(config: WorkoutConfig) {
        _uiState.update {
            it.copy(
                sets = config.sets.toString(),
                prepSeconds = config.prepSeconds.toString(),
                workSeconds = config.workSeconds.toString(),
                restSeconds = config.restSeconds.toString(),
            )
        }
        revalidate()
    }
}
