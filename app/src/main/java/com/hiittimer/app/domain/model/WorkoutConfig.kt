package com.hiittimer.app.domain.model

enum class ConfigField {
    SETS,
    PREP_SECONDS,
    WORK_SECONDS,
    REST_SECONDS,
}

data class ConfigValidationError(
    val field: ConfigField,
    val message: String,
)

data class WorkoutConfig(
    val sets: Int,
    val prepSeconds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
) {
    fun validate(): ConfigValidationError? =
        when {
            sets < 1 -> ConfigValidationError(ConfigField.SETS, "Number of sets must be at least 1")
            workSeconds < 1 -> ConfigValidationError(ConfigField.WORK_SECONDS, "Work time must be greater than 0")
            prepSeconds < 0 -> ConfigValidationError(ConfigField.PREP_SECONDS, "Preparation time cannot be negative")
            restSeconds < 0 -> ConfigValidationError(ConfigField.REST_SECONDS, "Rest time cannot be negative")
            else -> null
        }

    val isValid: Boolean get() = validate() == null
}
