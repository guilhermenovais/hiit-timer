package com.hiittimer.app.service

import androidx.test.core.app.ApplicationProvider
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
class WorkoutTimerServiceCuesTest {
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
    fun `COUNTDOWN fires before each phase boundary and each phase-entry cue is distinct`() {
        val service = createService()
        val config = WorkoutConfig(sets = 2, prepSeconds = 5, workSeconds = 5, restSeconds = 5)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceUntilIdle()

        assertEquals(
            listOf(
                SoundCue.PREP_START,
                SoundCue.WORK_START,
                SoundCue.REST_START,
                SoundCue.WORK_START,
                SoundCue.WORKOUT_COMPLETE,
            ),
            cues.filter { it != SoundCue.COUNTDOWN },
        )
        assertTrue(cues.count { it == SoundCue.COUNTDOWN } >= 3)
        assertTrue(cues.contains(SoundCue.WORKOUT_COMPLETE))
    }

    @Test
    fun `pausing mid-countdown suspends cue scheduling`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        scheduler.advanceTimeBy(8_000)
        scheduler.runCurrent()
        service.onStartCommand(android.content.Intent().setAction(WorkoutTimerService.ACTION_PAUSE), 0, 1)

        val cueCountAtPause = cues.size
        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        assertEquals(cueCountAtPause, cues.size)
        assertFalse(cues.contains(SoundCue.WORK_START))
    }
}
