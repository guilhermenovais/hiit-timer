package com.hiittimer.app.audio

import com.hiittimer.app.domain.model.SoundCue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Records every [AudioFocusGate] call together with the time (from [clock]) at which it happened.
 */
private class FakeAudioFocusGate(
    private val clock: () -> Long,
    var granted: Boolean = true,
) : AudioFocusGate {
    val requests = mutableListOf<Long>()
    val abandons = mutableListOf<Long>()

    val totalCalls: Int get() = requests.size + abandons.size

    override fun request(): Boolean {
        requests += clock()
        return granted
    }

    override fun abandon() {
        abandons += clock()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CueAudioFocusControllerTest {
    private fun TestScope.newGate(granted: Boolean = true) =
        FakeAudioFocusGate(clock = { testScheduler.currentTime }, granted = granted)

    private fun TestScope.newController(gate: AudioFocusGate) =
        CueAudioFocusController(
            gate = gate,
            scope = backgroundScope,
            nowMs = { testScheduler.currentTime },
        )

    /** Advances virtual time to exactly [targetMs], running tasks scheduled at [targetMs] too. */
    private fun TestScope.advanceTo(targetMs: Long) {
        advanceTimeBy(targetMs - testScheduler.currentTime)
        runCurrent()
    }

    /**
     * Advances virtual time 10 s (beyond any hold) so a stray pending abandon would fire.
     * `advanceUntilIdle()` would not do this: it does not run work in `backgroundScope`.
     */
    private fun TestScope.advanceWellPastAnyDeadline() = advanceTo(testScheduler.currentTime + 10_000)

    /** Advances to just before [targetMs] without running tasks scheduled at [targetMs]. */
    private fun TestScope.advanceToJustBefore(targetMs: Long) {
        advanceTimeBy(targetMs - testScheduler.currentTime)
    }

    @Test
    fun `C1 onCueStart from idle requests focus synchronously and abandons at t plus hold`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)

            // Synchronous request, before any scheduler advance.
            assertEquals(listOf(0L), gate.requests)
            assertEquals(emptyList<Long>(), gate.abandons)

            advanceToJustBefore(390)
            assertEquals(emptyList<Long>(), gate.abandons)

            runCurrent()
            assertEquals(listOf(390L), gate.abandons)
            assertEquals(listOf(0L), gate.requests)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(390L), gate.abandons)
        }

    @Test
    fun `C2 onCueStart while holding extends the deadline without a new request`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)
            advanceTo(200)
            controller.onCueStart(390)

            assertEquals(listOf(0L), gate.requests)

            advanceToJustBefore(590)
            assertEquals(emptyList<Long>(), gate.abandons)

            runCurrent()
            assertEquals(listOf(590L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(590L), gate.abandons)
        }

    @Test
    fun `C2 onCueStart while holding never shortens the deadline`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(980)
            advanceTo(100)
            controller.onCueStart(390)

            assertEquals(listOf(0L), gate.requests)

            advanceToJustBefore(980)
            assertEquals(emptyList<Long>(), gate.abandons)

            runCurrent()
            assertEquals(listOf(980L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(980L), gate.abandons)
        }

    @Test
    fun `C3 reaching the deadline abandons once and a later cue requests focus again`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)
            advanceTo(390)
            assertEquals(listOf(390L), gate.abandons)

            advanceTo(1_000)
            assertEquals(listOf(390L), gate.abandons)
            assertEquals(listOf(0L), gate.requests)

            controller.onCueStart(390)
            assertEquals(listOf(0L, 1_000L), gate.requests)

            advanceTo(1_390)
            assertEquals(listOf(390L, 1_390L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L, 1_000L), gate.requests)
            assertEquals(listOf(390L, 1_390L), gate.abandons)
        }

    @Test
    fun `C4 release while holding abandons immediately and cancels the pending abandon`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(980)
            advanceTo(100)
            controller.release()

            assertEquals(listOf(100L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(100L), gate.abandons)
        }

    @Test
    fun `C5 release on an idle controller makes no gate calls`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.release()
            advanceWellPastAnyDeadline()

            assertEquals(0, gate.totalCalls)
        }

    @Test
    fun `C6 after release onCueStart and release make no gate calls`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)
            advanceTo(100)
            controller.release()
            val callsAfterRelease = gate.totalCalls

            controller.onCueStart(390)
            controller.release()
            assertEquals(callsAfterRelease, gate.totalCalls)

            advanceWellPastAnyDeadline()
            assertEquals(callsAfterRelease, gate.totalCalls)
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(100L), gate.abandons)
        }

    @Test
    fun `C6 released idle controller ignores onCueStart and release`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.release()
            controller.onCueStart(390)
            controller.release()
            advanceWellPastAnyDeadline()

            assertEquals(0, gate.totalCalls)
        }

    @Test
    fun `C7 denied focus request still schedules abandon at t plus hold`() =
        runTest {
            val gate = newGate(granted = false)
            val controller = newController(gate)

            controller.onCueStart(390)
            assertEquals(listOf(0L), gate.requests)

            advanceToJustBefore(390)
            assertEquals(emptyList<Long>(), gate.abandons)

            runCurrent()
            assertEquals(listOf(390L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(390L), gate.abandons)
        }

    @Test
    fun `everySoundCueHasADuration`() {
        for (cue in SoundCue.entries) {
            val duration = SoundCuePlayer.CUE_DURATIONS_MS[cue]
            assertNotNull("Missing duration for $cue", duration)
            assertTrue("Duration for $cue must be > 0 but was $duration", duration!! > 0)
        }
        assertTrue(
            "TAIL_MS must be <= 300 but was ${SoundCuePlayer.TAIL_MS}",
            SoundCuePlayer.TAIL_MS <= 300,
        )
    }

    @Test
    fun `countdownTailIntoPhaseStartIsOneDip countdown beeps one second apart do not overlap`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)
            advanceTo(1_000)
            controller.onCueStart(390)
            advanceTo(2_000)
            controller.onCueStart(390)

            advanceTo(2_390)
            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L, 1_000L, 2_000L), gate.requests)
            assertEquals(listOf(390L, 1_390L, 2_390L), gate.abandons)
        }

    @Test
    fun `countdownTailIntoPhaseStartIsOneDip phase start during countdown tail extends the single dip`() =
        runTest {
            val gate = newGate()
            val controller = newController(gate)

            controller.onCueStart(390)
            advanceTo(100)
            controller.onCueStart(690)

            advanceToJustBefore(790)
            assertEquals(emptyList<Long>(), gate.abandons)

            runCurrent()
            assertEquals(listOf(790L), gate.abandons)

            advanceWellPastAnyDeadline()
            assertEquals(listOf(0L), gate.requests)
            assertEquals(listOf(790L), gate.abandons)
        }
}
