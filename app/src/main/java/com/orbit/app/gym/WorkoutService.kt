package com.orbit.app.gym

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.notify.Reminders

/** Keeps the app alive during a workout and shows the running timer in a notification. */
class WorkoutService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = container.workout.state.value
        if (state == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, WorkoutNotifications.ONGOING_ID, WorkoutNotifications.ongoing(this, state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        return START_NOT_STICKY
    }

    companion object {
        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
        fun stop(context: Context) {
            context.stopService(Intent(context, WorkoutService::class.java))
        }
    }
}

/** Fires when a rest countdown ends: moves the workout on and buzzes. */
class RestEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val engine = context.container.workout
        if (engine.tick()) WorkoutNotifications.restAlert(context, engine.state.value)
    }
}

object WorkoutNotifications {
    const val ONGOING_ID = 4242
    private const val ALERT_ID = 4243
    private const val CHANNEL_ONGOING = "workout"
    private const val CHANNEL_ALERT = "workout_alerts"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, context.getString(R.string.gym_channel_ongoing), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, context.getString(R.string.gym_channel_alerts), NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
            }
        )
    }

    private fun openWorkout(context: Context) = PendingIntent.getActivity(
        context, 4242,
        Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(Reminders.EXTRA_ROUTE, "gym/workout"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun ongoing(context: Context, s: WorkoutState): Notification {
        val progress = context.getString(R.string.gym_set_of, s.setNumber, s.current.sets)
        val b = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(s.current.name)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(openWorkout(context))
        when (s.phase) {
            Phase.WORKING -> b.setContentText(context.getString(R.string.gym_notif_working, progress))
                .setUsesChronometer(true).setWhen(s.setStartedAt).setShowWhen(true)
            Phase.RESTING -> b.setContentText(context.getString(R.string.gym_notif_resting, progress))
                .setUsesChronometer(true).setChronometerCountDown(true).setWhen(s.restEndsAt).setShowWhen(true)
            Phase.READY -> b.setContentText(context.getString(R.string.gym_notif_ready, progress)).setShowWhen(false)
        }
        return b.build()
    }

    fun updateOngoing(context: Context, s: WorkoutState?) {
        if (s == null || !Reminders.canNotify(context)) return
        try {
            NotificationManagerCompat.from(context).notify(ONGOING_ID, ongoing(context, s))
        } catch (_: SecurityException) {
        }
    }

    fun restAlert(context: Context, s: WorkoutState?) {
        if (s == null || !Reminders.canNotify(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.gym_rest_over))
            .setContentText(context.getString(R.string.gym_rest_over_text, s.current.name, s.setNumber, s.current.sets))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(openWorkout(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ALERT_ID, n)
        } catch (_: SecurityException) {
        }
    }

    fun cancelRestAlert(context: Context) = NotificationManagerCompat.from(context).cancel(ALERT_ID)
}
