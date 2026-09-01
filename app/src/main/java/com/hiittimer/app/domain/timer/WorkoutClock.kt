package com.hiittimer.app.domain.timer

import kotlin.math.ceil
import kotlin.math.max

/**
 * Abstraction over [android.os.SystemClock.elapsedRealtime] so tests can supply a fake source.
 */
fun interface ElapsedTimeSource {
    fun elapsedRealtimeMs(): Long
}

/**
 * Anchors a phase's countdown to an absolute end time (elapsedRealtime() + remainingMillis) computed
 * once, rather than accumulating tick deltas — avoids compounding scheduling jitter (research.md §1).
 */
class WorkoutClock(
    private val timeSource: ElapsedTimeSource,
) {
    private var phaseEndAtElapsedRealtimeMs: Long = 0L
    private var remainingMillisAtPause: Long? = null

    fun startPhase(durationMillis: Long) {
        remainingMillisAtPause = null
        phaseEndAtElapsedRealtimeMs = timeSource.elapsedRealtimeMs() + durationMillis
    }

    fun remainingMillis(): Long {
        remainingMillisAtPause?.let { return it }
        return max(0L, phaseEndAtElapsedRealtimeMs - timeSource.elapsedRealtimeMs())
    }

    fun remainingSeconds(): Int = ceil(remainingMillis() / 1000.0).toInt()

    fun pause() {
        if (remainingMillisAtPause == null) {
            remainingMillisAtPause = remainingMillis()
        }
    }

    fun resume() {
        val paused = remainingMillisAtPause ?: return
        remainingMillisAtPause = null
        phaseEndAtElapsedRealtimeMs = timeSource.elapsedRealtimeMs() + paused
    }

    val isPaused: Boolean get() = remainingMillisAtPause != null
}
