package com.hiittimer.app.domain.timer

import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.SoundCue
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhaseType
import com.hiittimer.app.domain.model.WorkoutSessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutSessionEngineTest {
    private fun TestScope.newEngine(
        cues: MutableList<SoundCue> = mutableListOf(),
        onComplete: () -> Unit = {},
    ): WorkoutSessionEngine {
        val timeSource = ElapsedTimeSource { testScheduler.currentTime }
        return WorkoutSessionEngine(
            timeSource = timeSource,
            scope = this,
            onCue = { cues += it },
            onComplete = onComplete,
        )
    }

    @Test
    fun `five sets drives sessionState through full phase-set sequence and reaches COMPLETE`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            var completed = 0
            val engine = newEngine(cues) { completed++ }
            val states = mutableListOf<WorkoutSessionState>()
            val job = launch { engine.sessionState.collect { states += it } }

            engine.start(WorkoutConfig(sets = 5, prepSeconds = 10, workSeconds = 30, restSeconds = 15))
            runCurrent()
            advanceUntilIdle()

            assertEquals(1, completed)
            assertEquals(SessionStatus.COMPLETE, states.last().status)

            // Collapse consecutive ticks of the same phase into a single entry, in order.
            val collapsed = mutableListOf<Pair<WorkoutPhaseType?, Int?>>()
            for (p in states
                .filter {
                    it.status != SessionStatus.COMPLETE
                }.map { it.currentPhaseType to it.currentSetNumber }) {
                if (collapsed.lastOrNull() != p) collapsed += p
            }
            assertEquals(
                listOf(
                    WorkoutPhaseType.PREPARATION to null,
                    WorkoutPhaseType.WORK to 1,
                    WorkoutPhaseType.REST to 1,
                    WorkoutPhaseType.WORK to 2,
                    WorkoutPhaseType.REST to 2,
                    WorkoutPhaseType.WORK to 3,
                    WorkoutPhaseType.REST to 3,
                    WorkoutPhaseType.WORK to 4,
                    WorkoutPhaseType.REST to 4,
                    WorkoutPhaseType.WORK to 5,
                ),
                collapsed,
            )
            job.cancel()
        }

    @Test
    fun `one set reaches COMPLETE after prep plus one work with no rest phase observed`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            var completed = 0
            val engine = newEngine(cues) { completed++ }
            val states = mutableListOf<WorkoutSessionState>()
            val job = launch { engine.sessionState.collect { states += it } }

            engine.start(WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 30, restSeconds = 15))
            advanceUntilIdle()

            assertEquals(1, completed)
            assertTrue(states.none { it.currentPhaseType == WorkoutPhaseType.REST })
            assertEquals(SessionStatus.COMPLETE, states.last().status)
            job.cancel()
        }

    @Test
    fun `phase auto-advances at zero remaining with no external input`() =
        runTest {
            val engine = newEngine()
            engine.start(WorkoutConfig(sets = 2, prepSeconds = 5, workSeconds = 5, restSeconds = 5))

            assertEquals(WorkoutPhaseType.PREPARATION, engine.sessionState.value.currentPhaseType)
            advanceTimeBy(5_100)
            runCurrent()
            assertEquals(WorkoutPhaseType.WORK, engine.sessionState.value.currentPhaseType)
        }

    @Test
    fun `zero prep seconds skips preparation without a countdown but still fires PREP_START`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            val engine = newEngine(cues)
            engine.start(WorkoutConfig(sets = 1, prepSeconds = 0, workSeconds = 10, restSeconds = 0))
            runCurrent()

            assertEquals(WorkoutPhaseType.WORK, engine.sessionState.value.currentPhaseType)
            assertEquals(listOf(SoundCue.PREP_START, SoundCue.WORK_START), cues)
        }

    @Test
    fun `countdown fires a fixed number of seconds before a phase boundary`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            val engine = newEngine(cues)
            engine.start(WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0))

            // Just before the 3s countdown window: no COUNTDOWN yet.
            advanceTimeBy(6_800)
            runCurrent()
            assertFalse(cues.contains(SoundCue.COUNTDOWN))

            // Crossing into the final 3s of the 10s prep phase.
            advanceTimeBy(300)
            runCurrent()
            assertTrue(cues.contains(SoundCue.COUNTDOWN))
        }

    @Test
    fun `countdown longer than the phase caps to that phase start with no overlap`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            val engine = newEngine(cues)
            // Work phase (1s) shorter than the fixed 3s countdown length.
            engine.start(WorkoutConfig(sets = 2, prepSeconds = 2, workSeconds = 1, restSeconds = 2))
            runCurrent()

            // Countdown for the short work phase's own end-boundary must fire immediately at its start,
            // i.e. by the time we've ticked past prep, WORK_START and its capped COUNTDOWN should both be present.
            advanceTimeBy(2_200)
            runCurrent()
            val workStartIndex = cues.indexOf(SoundCue.WORK_START)
            assertTrue(workStartIndex >= 0)
            // The countdown for this 1s phase must appear at/after WORK_START, capped to the phase's own start.
            val countdownAfterWork = cues.drop(workStartIndex).contains(SoundCue.COUNTDOWN)
            assertTrue(countdownAfterWork)
        }

    @Test
    fun `pausing mid-countdown suspends cue scheduling and resuming re-schedules from preserved time`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            val engine = newEngine(cues)
            engine.start(WorkoutConfig(sets = 1, prepSeconds = 10, workSeconds = 10, restSeconds = 0))

            // 8s into a 10s prep phase: still 2s before the boundary, past the 3s countdown window start.
            advanceTimeBy(8_000)
            runCurrent()
            engine.pause()
            val remainingAtPause = engine.sessionState.value.remainingSeconds

            val cueCountAtPause = cues.size
            advanceTimeBy(5_000) // time passes while paused
            runCurrent()
            assertEquals(cueCountAtPause, cues.size) // no new cues fired while paused
            assertEquals(remainingAtPause, engine.sessionState.value.remainingSeconds)

            engine.resume()
            assertEquals(SessionStatus.RUNNING, engine.sessionState.value.status)
            advanceTimeBy((remainingAtPause * 1000).toLong())
            runCurrent()
            assertTrue(cues.contains(SoundCue.COUNTDOWN))
            assertEquals(WorkoutPhaseType.WORK, engine.sessionState.value.currentPhaseType)
        }

    @Test
    fun `stop discards the session`() =
        runTest {
            val engine = newEngine()
            engine.start(WorkoutConfig(sets = 3, prepSeconds = 5, workSeconds = 5, restSeconds = 5))
            engine.stop()

            assertEquals(SessionStatus.IDLE, engine.sessionState.value.status)
            assertEquals(null, engine.sessionState.value.currentPhaseType)
        }

    @Test
    fun `non-final work end fires REST_START while final work end fires WORKOUT_COMPLETE`() =
        runTest {
            val cues = mutableListOf<SoundCue>()
            var completed = 0
            val engine = newEngine(cues) { completed++ }
            engine.start(WorkoutConfig(sets = 2, prepSeconds = 0, workSeconds = 5, restSeconds = 5))
            runCurrent()

            // End of work #1 (non-final): expect REST_START, no WORKOUT_COMPLETE yet.
            advanceTimeBy(5_100)
            runCurrent()
            assertTrue(cues.contains(SoundCue.REST_START))
            assertFalse(cues.contains(SoundCue.WORKOUT_COMPLETE))
            assertEquals(0, completed)

            // End of work #2 (final): expect WORKOUT_COMPLETE, status COMPLETE, no further phase.
            advanceTimeBy(10_100)
            runCurrent()
            assertTrue(cues.contains(SoundCue.WORKOUT_COMPLETE))
            assertEquals(SessionStatus.COMPLETE, engine.sessionState.value.status)
            assertEquals(1, completed)
        }
}
