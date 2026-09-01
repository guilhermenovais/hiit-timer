package com.hiittimer.app.service

import androidx.test.core.app.ApplicationProvider
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.SoundCue
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.timer.ElapsedTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkoutTimerServiceCompletionTest {
    private val scheduler = TestCoroutineScheduler()
    private val cues = mutableListOf<SoundCue>()

    private fun createService(): WorkoutTimerService {
        WorkoutTimerService.testTimeSourceOverride = ElapsedTimeSource { scheduler.currentTime }
        WorkoutTimerService.testDispatcherOverride = StandardTestDispatcher(scheduler)
        WorkoutTimerService.testTickIntervalMsOverride = 200L
        WorkoutTimerService.testCueSinkOverride = { cues += it }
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
    fun `a non-final work phase ending fires the normal rest-transition cue`() {
        val service = createService()
        val config = WorkoutConfig(sets = 3, prepSeconds = 0, workSeconds = 5, restSeconds = 5)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceTimeBy(5_100)
        scheduler.runCurrent()

        assertTrue(cues.contains(SoundCue.REST_START))
        assertTrue(cues.contains(SoundCue.COUNTDOWN))
        assertFalse(cues.contains(SoundCue.WORKOUT_COMPLETE))
        assertEquals(SessionStatus.RUNNING, service.sessionState.value.status)
    }

    @Test
    fun `the final work phase ending fires WORKOUT_COMPLETE instead of a transition cue and enters no further phase`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 0, workSeconds = 5, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceUntilIdle()

        assertTrue(cues.contains(SoundCue.WORKOUT_COMPLETE))
        assertFalse(cues.contains(SoundCue.REST_START))
        assertEquals(SessionStatus.COMPLETE, service.sessionState.value.status)
        assertEquals(null, service.sessionState.value.currentPhaseType)
    }
}
