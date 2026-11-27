package com.ayplus.stepcy.tracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ayplus.stepcy.MainActivity
import com.ayplus.stepcy.R

object TrackingNotification {
    const val ID = 1001
    private const val CHANNEL = "tracking_status"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.channel_tracking),
            NotificationManager.IMPORTANCE_LOW,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** [steps] is null until today's total is known. */
    fun build(context: Context, steps: Long?, goal: Int): Notification {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pause = PendingIntent.getService(
            context, 1,
            Intent(context, StepTrackingService::class.java).setAction(StepTrackingService.ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_step)
            .setContentTitle(if (steps == null) "Step tracking is on" else "%,d steps today".format(steps))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Pause", pause)
        if (steps != null) {
            builder.setContentText("Goal %,d".format(goal))
            builder.setProgress(goal, steps.coerceAtMost(goal.toLong()).toInt(), false)
        }
        return builder.build()
    }
}
