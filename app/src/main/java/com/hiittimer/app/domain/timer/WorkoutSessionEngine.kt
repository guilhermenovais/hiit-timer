package com.hiittimer.app.domain.timer

import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.SoundCue
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhase
import com.hiittimer.app.domain.model.WorkoutPhaseType
import com.hiittimer.app.domain.model.WorkoutSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pure (no Android dependency) phase-sequencing/timing engine, deliberately separated from
 * [com.hiittimer.app.service.WorkoutTimerService] so it can be unit-tested with a fake
 * [ElapsedTimeSource] and a virtual-time coroutine scope instead of real wall-clock delays.
 */
class WorkoutSessionEngine(
    private val timeSource: ElapsedTimeSource,
    private val scope: CoroutineScope,
    private val onCue: (SoundCue) -> Unit = {},
    private val onComplete: () -> Unit = {},
    private val tickIntervalMs: Long = 200L,
) {
    companion object {
        const val COUNTDOWN_SECONDS = 3
    }

    private val workoutClock = WorkoutClock(timeSource)

    private var phases: List<WorkoutPhase> = emptyList()
    private var currentPhaseIndex: Int = -1
    private var totalSets: Int = 0
    private var countdownFired: Boolean = false
    private var tickJob: Job? = null

    private val _sessionState = MutableStateFlow(WorkoutSessionState())
    val sessionState: StateFlow<WorkoutSessionState> = _sessionState.asStateFlow()

    fun start(config: WorkoutConfig) {
        if (config.validate() != null) return

        phases = PhaseSequencer.buildPhases(config)
        totalSets = config.sets
        currentPhaseIndex = -1

        enterPhase(0)
        startTickLoopIfNeeded()
    }

    fun pause() {
        if (_sessionState.value.status != SessionStatus.RUNNING) return
        workoutClock.pause()
        updateSessionState(status = SessionStatus.PAUSED)
    }

    fun resume() {
        if (_sessionState.value.status != SessionStatus.PAUSED) return
        workoutClock.resume()
        updateSessionState(status = SessionStatus.RUNNING)
    }

    fun stop() {
        tickJob?.cancel()
        tickJob = null
        phases = emptyList()
        currentPhaseIndex = -1
        _sessionState.value = WorkoutSessionState()
    }

    private fun startTickLoopIfNeeded() {
        if (tickJob?.isActive == true) return
        tickJob =
            scope.launch {
                while (isActive) {
                    delay(tickIntervalMs)
                    if (_sessionState.value.status != SessionStatus.RUNNING) continue
                    tick()
                }
            }
    }

    private fun tick() {
        val phase = phases.getOrNull(currentPhaseIndex) ?: return
        val remainingMs = workoutClock.remainingMillis()

        val countdownWindowMs = minOf(COUNTDOWN_SECONDS * 1000L, phase.durationSeconds * 1000L)
        if (!countdownFired && phase.durationSeconds > 0 && remainingMs <= countdownWindowMs) {
            onCue(SoundCue.COUNTDOWN)
            countdownFired = true
        }

        if (remainingMs <= 0) {
            handlePhaseEnd()
        } else {
            updateSessionState()
        }
    }

    private fun handlePhaseEnd() {
        val phase = phases.getOrNull(currentPhaseIndex) ?: return
        if (phase.type == WorkoutPhaseType.WORK && phase.isFinalWork) {
            onCue(SoundCue.WORKOUT_COMPLETE)
            updateSessionState(status = SessionStatus.COMPLETE)
            tickJob?.cancel()
            tickJob = null
            onComplete()
        } else if (currentPhaseIndex + 1 < phases.size) {
            enterPhase(currentPhaseIndex + 1)
        } else {
            updateSessionState(status = SessionStatus.COMPLETE)
            onComplete()
        }
    }

    private fun enterPhase(index: Int) {
        currentPhaseIndex = index
        val phase = phases[index]
        workoutClock.startPhase(phase.durationSeconds * 1000L)
        countdownFired = false

        val entryCue =
            when (phase.type) {
                WorkoutPhaseType.PREPARATION -> SoundCue.PREP_START
                WorkoutPhaseType.WORK -> SoundCue.WORK_START
                WorkoutPhaseType.REST -> SoundCue.REST_START
            }
        onCue(entryCue)

        updateSessionState(status = SessionStatus.RUNNING)

        if (phase.durationSeconds == 0) {
            handlePhaseEnd()
        }
    }

    private fun updateSessionState(status: SessionStatus = _sessionState.value.status) {
        val phase = phases.getOrNull(currentPhaseIndex)
        _sessionState.value =
            if (status == SessionStatus.COMPLETE || phase == null) {
                _sessionState.value.copy(status = status, currentPhaseType = null, remainingSeconds = 0)
            } else {
                WorkoutSessionState(
                    status = status,
                    currentPhaseType = phase.type,
                    currentSetNumber = phase.setNumber,
                    totalSets = totalSets,
                    remainingSeconds = workoutClock.remainingSeconds(),
                )
            }
    }
}
