package com.hiittimer.app.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeElapsedTimeSource(
    var nowMs: Long = 0L,
) : ElapsedTimeSource {
    override fun elapsedRealtimeMs(): Long = nowMs
}

class WorkoutClockTest {
    @Test
    fun `remaining time derives from elapsed-realtime anchor`() {
        val timeSource = FakeElapsedTimeSource(nowMs = 1_000L)
        val clock = WorkoutClock(timeSource)

        clock.startPhase(durationMillis = 10_000L)
        assertEquals(10_000L, clock.remainingMillis())

        timeSource.nowMs += 4_000L
        assertEquals(6_000L, clock.remainingMillis())
    }

    @Test
    fun `pause captures remaining millis and resume recomputes anchor from it`() {
        val timeSource = FakeElapsedTimeSource(nowMs = 0L)
        val clock = WorkoutClock(timeSource)

        clock.startPhase(durationMillis = 10_000L)
        timeSource.nowMs += 3_000L
        clock.pause()
        assertTrue(clock.isPaused)
        assertEquals(7_000L, clock.remainingMillis())

        // Time passes while paused; remaining must not change.
        timeSource.nowMs += 5_000L
        assertEquals(7_000L, clock.remainingMillis())

        clock.resume()
        assertFalse(clock.isPaused)
        assertEquals(7_000L, clock.remainingMillis())

        timeSource.nowMs += 2_000L
        assertEquals(5_000L, clock.remainingMillis())
    }
}
