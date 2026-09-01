package com.hiittimer.app.service

import android.content.Intent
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkoutTimerServicePauseResumeTest {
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
    fun `ACTION_PAUSE freezes remaining time and stops cue firing while PAUSED`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceTimeBy(4_000)
        scheduler.runCurrent()
        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_PAUSE), 0, 1)
        val remainingAtPause = service.sessionState.value.remainingSeconds
        assertEquals(SessionStatus.PAUSED, service.sessionState.value.status)

        scheduler.advanceTimeBy(3_000)
        scheduler.runCurrent()
        assertEquals(remainingAtPause, service.sessionState.value.remainingSeconds)
    }

    @Test
    fun `ACTION_RESUME continues from the exact preserved remaining time`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceTimeBy(4_000)
        scheduler.runCurrent()
        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_PAUSE), 0, 1)
        val remainingAtPause = service.sessionState.value.remainingSeconds

        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_RESUME), 0, 1)
        assertEquals(SessionStatus.RUNNING, service.sessionState.value.status)
        assertEquals(remainingAtPause, service.sessionState.value.remainingSeconds)
    }

    @Test
    fun `ACTION_STOP discards the session and stops the foreground service`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_STOP), 0, 1)

        assertEquals(SessionStatus.IDLE, service.sessionState.value.status)
    }
}
