package com.hiittimer.app.domain.timer

import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhase
import com.hiittimer.app.domain.model.WorkoutPhaseType

object PhaseSequencer {
    fun buildPhases(config: WorkoutConfig): List<WorkoutPhase> {
        val phases = mutableListOf<WorkoutPhase>()
        phases +=
            WorkoutPhase(
                type = WorkoutPhaseType.PREPARATION,
                durationSeconds = config.prepSeconds,
                setNumber = null,
            )
        for (set in 1..config.sets) {
            val isFinalWork = set == config.sets
            phases +=
                WorkoutPhase(
                    type = WorkoutPhaseType.WORK,
                    durationSeconds = config.workSeconds,
                    setNumber = set,
                    isFinalWork = isFinalWork,
                )
            if (set < config.sets) {
                phases +=
                    WorkoutPhase(
                        type = WorkoutPhaseType.REST,
                        durationSeconds = config.restSeconds,
                        setNumber = set,
                    )
            }
        }
        return phases
    }
}
