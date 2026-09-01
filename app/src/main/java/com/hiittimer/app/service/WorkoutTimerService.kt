package com.hiittimer.app.service

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.hiittimer.app.audio.SoundCuePlayer
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutSessionState
import com.hiittimer.app.domain.timer.ElapsedTimeSource
import com.hiittimer.app.domain.timer.WorkoutSessionEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Thin Android wrapper around [WorkoutSessionEngine]: owns the foreground-service lifecycle,
 * audio playback, and persistent notification, while all phase-sequencing/timing logic lives in
 * the plain-Kotlin engine (contracts/workout-timer-service.md).
 */
class WorkoutTimerService : Service() {
    companion object {
        const val ACTION_START = "com.hiittimer.app.action.START"
        const val ACTION_PAUSE = "com.hiittimer.app.action.PAUSE"
        const val ACTION_RESUME = "com.hiittimer.app.action.RESUME"
        const val ACTION_STOP = "com.hiittimer.app.action.STOP"

        const val EXTRA_SETS = "extra_sets"
        const val EXTRA_PREP_SECONDS = "extra_prep_seconds"
        const val EXTRA_WORK_SECONDS = "extra_work_seconds"
        const val EXTRA_REST_SECONDS = "extra_rest_seconds"

        /** Test-only seams so Robolectric tests can drive the engine with virtual time. */
        @VisibleForTesting
        var testTimeSourceOverride: ElapsedTimeSource? = null

        @VisibleForTesting
        var testDispatcherOverride: CoroutineDispatcher? = null

        @VisibleForTesting
        var testTickIntervalMsOverride: Long? = null

        @VisibleForTesting
        var testCueSinkOverride: ((com.hiittimer.app.domain.model.SoundCue) -> Unit)? = null

        fun startIntent(
            context: android.content.Context,
            config: WorkoutConfig,
        ): Intent =
            Intent(context, WorkoutTimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SETS, config.sets)
                .putExtra(EXTRA_PREP_SECONDS, config.prepSeconds)
                .putExtra(EXTRA_WORK_SECONDS, config.workSeconds)
                .putExtra(EXTRA_REST_SECONDS, config.restSeconds)
    }

    inner class LocalBinder :
        Binder(),
        WorkoutTimerServiceApi {
        override val sessionState: StateFlow<WorkoutSessionState> get() = engine.sessionState

        override fun start(config: WorkoutConfig) = startWorkout(config)

        override fun pause() = engine.pause()

        override fun resume() = engine.resume()

        override fun stop() = stopWorkout()
    }

    private val binder = LocalBinder()

    private var soundCuePlayer: SoundCuePlayer? = null
    private var serviceScope: CoroutineScope? = null
    private lateinit var engine: WorkoutSessionEngine

    val sessionState: StateFlow<WorkoutSessionState> get() = engine.sessionState

    override fun onCreate() {
        super.onCreate()
        soundCuePlayer = SoundCuePlayer(applicationContext)
        WorkoutNotificationBuilder.ensureChannel(applicationContext)

        val timeSource = testTimeSourceOverride ?: ElapsedTimeSource { SystemClock.elapsedRealtime() }
        val dispatcher = testDispatcherOverride ?: Dispatchers.Default
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        serviceScope = scope

        engine =
            WorkoutSessionEngine(
                timeSource = timeSource,
                scope = scope,
                onCue = { cue ->
                    soundCuePlayer?.play(cue)
                    testCueSinkOverride?.invoke(cue)
                },
                onComplete = {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                },
                tickIntervalMs = testTickIntervalMsOverride ?: 200L,
            )

        scope.launch {
            engine.sessionState.collect { state -> updateNotification(state) }
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                val config =
                    WorkoutConfig(
                        sets = intent.getIntExtra(EXTRA_SETS, 0),
                        prepSeconds = intent.getIntExtra(EXTRA_PREP_SECONDS, 0),
                        workSeconds = intent.getIntExtra(EXTRA_WORK_SECONDS, 0),
                        restSeconds = intent.getIntExtra(EXTRA_REST_SECONDS, 0),
                    )
                startWorkout(config)
            }
            ACTION_PAUSE -> engine.pause()
            ACTION_RESUME -> engine.resume()
            ACTION_STOP -> stopWorkout()
        }
        return START_NOT_STICKY
    }

    private fun startWorkout(config: WorkoutConfig) {
        if (config.validate() != null) return
        startForeground(
            WorkoutNotificationBuilder.NOTIFICATION_ID,
            WorkoutNotificationBuilder.build(applicationContext, engine.sessionState.value),
        )
        engine.start(config)
    }

    private fun stopWorkout() {
        engine.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification(state: WorkoutSessionState) {
        if (state.status !in setOf(SessionStatus.RUNNING, SessionStatus.PAUSED)) return
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager.notify(
            WorkoutNotificationBuilder.NOTIFICATION_ID,
            WorkoutNotificationBuilder.build(applicationContext, state),
        )
    }

    override fun onDestroy() {
        serviceScope?.cancel()
        soundCuePlayer?.release()
        super.onDestroy()
    }
}
