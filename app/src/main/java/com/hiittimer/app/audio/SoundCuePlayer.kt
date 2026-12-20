package com.hiittimer.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import com.hiittimer.app.R
import com.hiittimer.app.domain.model.SoundCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Preloads the fixed built-in cue set at construction so cues can fire back-to-back
 * (e.g. a countdown tail overlapping a phase-start cue) without playback latency (research.md §3).
 *
 * Audio focus is held only around each cue (spec 002): other apps are ducked while a cue is
 * audible and return to normal volume shortly after, never for the whole workout. Cues are always
 * attempted regardless of focus state: a denied request or a transient loss (e.g. an incoming
 * phone call) must not silence cues (spec 001 Edge Cases, spec 002 FR-005).
 */
class SoundCuePlayer(
    context: Context,
) {
    private val audioAttributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    private val soundPool: SoundPool =
        SoundPool
            .Builder()
            .setMaxStreams(2)
            .setAudioAttributes(audioAttributes)
            .build()

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusRequest =
        AudioFocusRequest
            // Must stay MAY_DUCK: AUDIOFOCUS_GAIN / AUDIOFOCUS_GAIN_TRANSIENT pause other apps (FR-004).
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener { /* no-op: cues keep firing regardless of focus changes */ }
            .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val focusController =
        CueAudioFocusController(AudioManagerFocusGate(audioManager, focusRequest), scope)

    private val soundIds: Map<SoundCue, Int> =
        mapOf(
            SoundCue.COUNTDOWN to soundPool.load(context, R.raw.cue_countdown, 1),
            SoundCue.PREP_START to soundPool.load(context, R.raw.cue_prep_start, 1),
            SoundCue.WORK_START to soundPool.load(context, R.raw.cue_work_start, 1),
            SoundCue.REST_START to soundPool.load(context, R.raw.cue_rest_start, 1),
            SoundCue.WORKOUT_COMPLETE to soundPool.load(context, R.raw.cue_workout_complete, 1),
        )

    fun play(cue: SoundCue) {
        val soundId = soundIds[cue] ?: return
        // Focus first so the duck is under way as the cue starts; the cue plays whatever the result.
        focusController.onCueStart(CUE_DURATIONS_MS.getValue(cue) + TAIL_MS)
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        focusController.release()
        scope.cancel()
        soundPool.release()
    }

    internal companion object {
        /** Covers SoundPool start latency and the system duck fade; keep ≤ 300 ms (FR-003). */
        const val TAIL_MS = 300L

        /** Measured lengths of the bundled cue assets (research.md §3). */
        val CUE_DURATIONS_MS: Map<SoundCue, Long> =
            mapOf(
                SoundCue.COUNTDOWN to 90L,
                SoundCue.PREP_START to 300L,
                SoundCue.WORK_START to 390L,
                SoundCue.REST_START to 350L,
                SoundCue.WORKOUT_COMPLETE to 680L,
            )
    }
}

private class AudioManagerFocusGate(
    private val audioManager: AudioManager,
    private val focusRequest: AudioFocusRequest,
) : AudioFocusGate {
    override fun request(): Boolean =
        audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

    override fun abandon() {
        audioManager.abandonAudioFocusRequest(focusRequest)
    }
}
