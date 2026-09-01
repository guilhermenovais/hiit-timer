package com.hiittimer.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import com.hiittimer.app.R
import com.hiittimer.app.domain.model.SoundCue

/**
 * Preloads the fixed built-in cue set at construction so cues can fire back-to-back
 * (e.g. a countdown tail overlapping a phase-start cue) without playback latency (research.md §3).
 *
 * Audio focus is requested once and held for the lifetime of the player, but cues are always
 * attempted regardless of the current focus state: a transient loss (e.g. an incoming phone call)
 * must not permanently silence cues once focus is available again (spec Edge Cases).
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
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener { /* no-op: cues keep firing regardless of focus changes */ }
            .build()

    init {
        audioManager.requestAudioFocus(focusRequest)
    }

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
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        audioManager.abandonAudioFocusRequest(focusRequest)
        soundPool.release()
    }
}
