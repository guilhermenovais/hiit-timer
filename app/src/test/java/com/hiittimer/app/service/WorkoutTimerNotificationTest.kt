package com.hiittimer.app.service

import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.timer.ElapsedTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkoutTimerNotificationTest {
    private val scheduler = TestCoroutineScheduler()

    private fun createService(): WorkoutTimerService {
        WorkoutTimerService.testTimeSourceOverride = ElapsedTimeSource { scheduler.currentTime }
        WorkoutTimerService.testDispatcherOverride = StandardTestDispatcher(scheduler)
        WorkoutTimerService.testTickIntervalMsOverride = 200L
        return Robolectric.buildService(WorkoutTimerService::class.java).create().get()
    }

    @After
    fun tearDown() {
        WorkoutTimerService.testTimeSourceOverride = null
        WorkoutTimerService.testDispatcherOverride = null
        WorkoutTimerService.testTickIntervalMsOverride = null
    }

    private fun notificationManager(): NotificationManager =
        ApplicationProvider
            .getApplicationContext<android.app.Application>()
            .getSystemService(NotificationManager::class.java)

    @Test
    fun `notification is shown while RUNNING and PAUSED and removed on COMPLETE`() {
        val service = createService()
        val config = WorkoutConfig(sets = 1, prepSeconds = 2, workSeconds = 2, restSeconds = 0)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        val shadowManager = shadowOf(notificationManager())
        assertNotNull(shadowManager.getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID))
        val runningText =
            shadowManager
                .getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID)
                .extras
                .getCharSequence(android.app.Notification.EXTRA_TEXT)
                .toString()
        assertTrue(runningText.contains("remaining"))

        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_PAUSE), 0, 1)
        assertNotNull(shadowManager.getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID))

        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_RESUME), 0, 1)
        scheduler.advanceUntilIdle()

        assertNull(shadowManager.getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID))
    }

    @Test
    fun `notification is removed on STOP`() {
        val service = createService()
        val config = WorkoutConfig(sets = 3, prepSeconds = 5, workSeconds = 5, restSeconds = 5)
        service.onStartCommand(
            WorkoutTimerService.startIntent(ApplicationProvider.getApplicationContext(), config),
            0,
            1,
        )

        val shadowManager = shadowOf(notificationManager())
        assertNotNull(shadowManager.getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID))

        service.onStartCommand(Intent().setAction(WorkoutTimerService.ACTION_STOP), 0, 1)
        assertNull(shadowManager.getNotification(WorkoutNotificationBuilder.NOTIFICATION_ID))
    }
}
