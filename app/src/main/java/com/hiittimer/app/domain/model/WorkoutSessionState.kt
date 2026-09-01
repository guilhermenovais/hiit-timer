package com.hiittimer.app.domain.model

data class WorkoutSessionState(
    val status: SessionStatus = SessionStatus.IDLE,
    val currentPhaseType: WorkoutPhaseType? = null,
    val currentSetNumber: Int? = null,
    val totalSets: Int = 0,
    val remainingSeconds: Int = 0,
)
