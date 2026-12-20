package com.hiittimer.app.audio

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Seam between the cue focus-hold logic and Android's [android.media.AudioManager].
 *
 * The production implementation wraps a single [android.media.AudioFocusRequest] built with
 * `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, so other apps' media is ducked rather than paused.
 * It must never use `AUDIOFOCUS_GAIN` or `AUDIOFOCUS_GAIN_TRANSIENT`, which pause other apps.
 */
interface AudioFocusGate {
    /**
     * Requests transient may-duck focus. The return value (granted or not) is informational
     * only: callers play cues regardless.
     */
    fun request(): Boolean

    /** Abandons the focus request. Must be harmless when focus is not currently held. */
    fun abandon()
}

/**
 * Holds audio focus only around cue playback (spec 002), so other apps are ducked only while a
 * cue is audible instead of for the whole workout.
 *
 * - From idle, [onCueStart] requests focus and schedules an abandon `holdMs` later.
 * - While holding, [onCueStart] only pushes the abandon out to `max(current, now + holdMs)`, so
 *   back-to-back cues (countdown tail into a phase-start cue) produce one continuous dip rather
 *   than a pumping abandon/re-request.
 * - [release] abandons immediately if holding and ignores every later call (idempotent).
 *
 * See `specs/002-fix-media-ducking/contracts/cue-audio-focus.md` (C1–C7).
 *
 * @param scope where the delayed abandon runs; cancelling it cancels any pending abandon.
 * @param nowMs monotonic clock in ms; injectable so tests can drive virtual time.
 */
class CueAudioFocusController(
    private val gate: AudioFocusGate,
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private enum class State { IDLE, HOLDING, RELEASED }

    // play() runs on the service's coroutine, release() on the main thread, and the abandon on
    // [scope]: every state change goes through this lock.
    private val lock = Any()
    private var state = State.IDLE
    private var releaseAtMs = 0L
    private var pendingRelease: Job? = null

    /** Call immediately BEFORE starting a cue's playback. The cue should play whatever happens here. */
    fun onCueStart(holdMs: Long) {
        synchronized(lock) {
            val now = nowMs()
            when (state) {
                State.RELEASED -> return
                State.IDLE -> {
                    gate.request() // Result is informational only: cues play regardless (C7).
                    releaseAtMs = now + holdMs
                    state = State.HOLDING
                }
                State.HOLDING -> releaseAtMs = maxOf(releaseAtMs, now + holdMs)
            }
            pendingRelease?.cancel()
            pendingRelease = scheduleRelease(releaseAtMs - now)
        }
    }

    /** Cancels any pending abandon, abandons if holding, and ignores later [onCueStart] calls. */
    fun release() {
        synchronized(lock) {
            pendingRelease?.cancel()
            pendingRelease = null
            if (state == State.HOLDING) gate.abandon()
            state = State.RELEASED
        }
    }

    private fun scheduleRelease(delayMs: Long): Job =
        scope.launch {
            delay(delayMs)
            val self = coroutineContext[Job]
            synchronized(lock) {
                // A job cancelled after its delay elapsed may still reach here: only the current
                // pending job may abandon.
                if (state == State.HOLDING && pendingRelease === self) {
                    gate.abandon()
                    state = State.IDLE
                    pendingRelease = null
                }
            }
        }
}
