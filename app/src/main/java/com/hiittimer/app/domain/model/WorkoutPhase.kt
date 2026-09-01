package com.hiittimer.app.domain.model

enum class WorkoutPhaseType {
    PREPARATION,
    WORK,
    REST,
}

data class WorkoutPhase(
    val type: WorkoutPhaseType,
    val durationSeconds: Int,
    val setNumber: Int?,
    val isFinalWork: Boolean = false,
)

enum class SessionStatus {
    RUNNING,
    PAUSED,
    COMPLETE,
    IDLE,
}
