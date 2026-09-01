package com.hiittimer.app.service

import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutSessionState
import kotlinx.coroutines.flow.StateFlow

interface WorkoutTimerServiceApi {
    val sessionState: StateFlow<WorkoutSessionState>

    fun start(config: WorkoutConfig)

    fun pause()

    fun resume()

    fun stop()
}
