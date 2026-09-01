package com.hiittimer.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.WorkoutPhaseType
import com.hiittimer.app.domain.model.WorkoutSessionState

object WorkoutNotificationBuilder {
    const val CHANNEL_ID = "workout_timer_channel"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "Workout Timer",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows the current phase and time remaining while a workout is running."
                setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
    }

    fun build(
        context: Context,
        state: WorkoutSessionState,
    ): Notification {
        val phaseLabel =
            when (state.currentPhaseType) {
                WorkoutPhaseType.PREPARATION -> "Get ready"
                WorkoutPhaseType.WORK ->
                    "Work" +
                        (state.currentSetNumber?.let { " · Set $it/${state.totalSets}" } ?: "")
                WorkoutPhaseType.REST ->
                    "Rest" +
                        (state.currentSetNumber?.let { " · Set $it/${state.totalSets}" } ?: "")
                null -> "Workout"
            }
        val contentText = "$phaseLabel — ${state.remainingSeconds}s remaining"

        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("HIIT Timer")
                .setContentText(contentText)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)

        if (state.status == SessionStatus.PAUSED) {
            builder.addAction(actionFor(context, "Resume", WorkoutTimerService.ACTION_RESUME))
        } else if (state.status == SessionStatus.RUNNING) {
            builder.addAction(actionFor(context, "Pause", WorkoutTimerService.ACTION_PAUSE))
        }
        builder.addAction(actionFor(context, "Stop", WorkoutTimerService.ACTION_STOP))

        return builder.build()
    }

    private fun actionFor(
        context: Context,
        title: String,
        action: String,
    ): NotificationCompat.Action {
        val intent = Intent(context, WorkoutTimerService::class.java).setAction(action)
        val pendingIntent =
            PendingIntent.getService(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action.Builder(0, title, pendingIntent).build()
    }
}
