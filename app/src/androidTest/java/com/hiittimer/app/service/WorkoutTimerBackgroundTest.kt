package com.hiittimer.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutPhaseType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Validates SC-005 (±1s phase-transition accuracy) using SystemClock.elapsedRealtime() deltas
 * rather than wall-clock sleeps, with no Activity in the foreground — only the bound-but-backgrounded
 * foreground service is driving the countdown.
 */
class WorkoutTimerBackgroundTest {
    @Test
    fun phaseTransitionsFireWithinOneSecondOfScheduleWhileBackgrounded() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val config = WorkoutConfig(sets = 2, prepSeconds = 2, workSeconds = 2, restSeconds = 2)
        context.startForegroundService(WorkoutTimerService.startIntent(context, config))

        var api: WorkoutTimerServiceApi? = null
        val boundLatch = CountDownLatch(1)
        val connection =
            object : ServiceConnection {
                override fun onServiceConnected(
                    name: ComponentName?,
                    binder: IBinder?,
                ) {
                    api = binder as? WorkoutTimerServiceApi
                    boundLatch.countDown()
                }

                override fun onServiceDisconnected(name: ComponentName?) {}
            }
        context.bindService(Intent(context, WorkoutTimerService::class.java), connection, Context.BIND_AUTO_CREATE)
        assertTrue(boundLatch.await(5, TimeUnit.SECONDS))

        val startElapsed = SystemClock.elapsedRealtime()
        val prepDurationMs = config.prepSeconds * 1000L
        val deadline = startElapsed + prepDurationMs + 1_000L

        var reachedWork = false
        var elapsed = SystemClock.elapsedRealtime()
        while (elapsed < deadline) {
            if (api?.sessionState?.value?.currentPhaseType == WorkoutPhaseType.WORK) {
                reachedWork = true
                break
            }
            Thread.sleep(50)
            elapsed = SystemClock.elapsedRealtime()
        }

        val driftMs = SystemClock.elapsedRealtime() - (startElapsed + prepDurationMs)
        assertTrue(
            "Expected phase to reach WORK within 1s of the scheduled prep boundary (drift=${driftMs}ms)",
            reachedWork,
        )
        assertTrue(driftMs in 0..1_000)

        context.unbindService(connection)
        api?.stop()
    }
}
