package com.hiittimer.app.service

import androidx.test.core.app.ApplicationProvider
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhaseType
import com.hiittimer.app.domain.timer.ElapsedTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkoutTimerServiceSequencingTest {
    private val scheduler = TestCoroutineScheduler()

    private fun createService(): WorkoutTimerService {
        WorkoutTimerService.testTimeSourceOverride = ElapsedTimeSource { scheduler.currentTime }
        WorkoutTimerService.testDispatcherOverride = StandardTestDispatcher(scheduler)
        WorkoutTimerService.testTickIntervalMsOverride = 200L
        return Robolectric.buildService(WorkoutTimerService::class.java).create().get()
    }

    @After
    fun tearDown() {
        WorkoutTimerService.testTimeSourceOverride = null
        WorkoutTimerService.testDispatcherOverride = null
        WorkoutTimerService.testTickIntervalMsOverride = null
        WorkoutTimerService.testCueSinkOverride = null
    }

    @Test
    fun `ACTION_START with 5 sets drives sessionState through the full sequence and reaches COMPLETE`() {
        val service = createService()
        val config = WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15)
        val intent = WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config)

        service.onStartCommand(intent, 0, 1)
        scheduler.advanceUntilIdle()

        val finalState = service.sessionState.value
        assertEquals(SessionStatus.COMPLETE, finalState.status)
    }

    @Test
    fun `one-set config reaches COMPLETE after prep and one work with no REST phase observed`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 30, restSeconds = 15)
        val intent = WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config)

        val observedPhases = mutableListOf<WorkoutPhaseType?>()
        service.onStartCommand(intent, 0, 1)
        // Sample phase progression by advancing incrementally.
        repeat(250) {
            scheduler.advanceTimeBy(200)
            scheduler.runCurrent()
            observedPhases += service.sessionState.value.currentPhaseType
        }

        assertTrue(observedPhases.none { it == WorkoutPhaseType.REST })
        assertEquals(SessionStatus.COMPLETE, service.sessionState.value.status)
    }

    @Test
    fun `phase auto-advances at zero remaining with no external input`() {
        val service = createService()
        val config = WorkoutConfig(sets = 2, prepSeconds = 5, workSeconds = 5, restSeconds = 5)
        val intent = WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config)

        service.onStartCommand(intent, 0, 1)
        assertEquals(WorkoutPhaseType.PREPARATION, service.sessionState.value.currentPhaseType)

        scheduler.advanceTimeBy(5_100)
        scheduler.runCurrent()
        assertEquals(WorkoutPhaseType.WORK, service.sessionState.value.currentPhaseType)
    }
}
