package com.orbit.app.health

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Medication
import com.orbit.app.notify.Reminders
import com.orbit.app.ui.components.Fmt
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * Daily medication reminders: one exact alarm per medication and time. Each alarm sets the next
 * day's alarm when it fires, so they keep going without a background job.
 */
object MedReminders {
    const val CHANNEL_ID = "medication"
    private const val EXTRA_MED = "med"
    private const val EXTRA_MINUTE = "minute"
    private const val EXTRA_DATE = "date"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.health_med_channel),
            NotificationManager.IMPORTANCE_HIGH,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun alarmIntent(context: Context, medId: Long, minute: Int) =
        Intent(context, MedReminderReceiver::class.java)
            .setData(Uri.parse("orbit://med/$medId/$minute"))
            .putExtra(EXTRA_MED, medId)
            .putExtra(EXTRA_MINUTE, minute)

    fun notificationId(medId: Long, minute: Int) = (2_000_000 + medId * 1440 + minute).toInt()

    fun schedule(context: Context, med: Medication) {
        if (!med.active) return
        med.minutes.forEach { minute -> scheduleNext(context, med.id, minute) }
    }

    fun cancel(context: Context, med: Medication) {
        val am = context.getSystemService(AlarmManager::class.java)
        med.minutes.forEach { minute ->
            PendingIntent.getBroadcast(
                context, 0, alarmIntent(context, med.id, minute), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )?.let { am.cancel(it); it.cancel() }
        }
    }

    internal fun scheduleNext(context: Context, medId: Long, minute: Int) {
        val time = LocalTime.of(minute / 60, minute % 60)
        val now = System.currentTimeMillis()
        var at = LocalDate.now().atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (at <= now) at = LocalDate.now().plusDays(1).atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(
            context, 0, alarmIntent(context, medId, minute), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    internal fun show(context: Context, med: Medication, minute: Int) {
        if (!Reminders.canNotify(context)) return
        val nid = notificationId(med.id, minute)
        val today = LocalDate.now().toEpochDay()
        val open = PendingIntent.getActivity(
            context, nid,
            Intent(context, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(Reminders.EXTRA_ROUTE, "health"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val taken = PendingIntent.getBroadcast(
            context, nid,
            Intent(context, MedTakenReceiver::class.java)
                .setData(Uri.parse("orbit://med-taken/${med.id}/$minute/$today"))
                .putExtra(EXTRA_MED, med.id)
                .putExtra(EXTRA_MINUTE, minute)
                .putExtra(EXTRA_DATE, today),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = listOf(med.dose, Fmt.time(context, minute)).filter { it.isNotBlank() }.joinToString(" · ")
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.health_med_notif_title, med.name))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.health_med_mark_taken), taken)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(nid, notification)
        } catch (_: SecurityException) {
        }
    }
}

class MedReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra("med", 0)
        val minute = intent.getIntExtra("minute", -1)
        val pending = goAsync()
        val app = context.container
        app.appScope.launch {
            try {
                val med = app.health.getMedication(medId)
                // The medication may have been deleted, paused or given other times since.
                if (med != null && med.active && minute in med.minutes) {
                    MedReminders.show(context, med, minute)
                    MedReminders.scheduleNext(context, med.id, minute)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class MedTakenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra("med", 0)
        val minute = intent.getIntExtra("minute", -1)
        val date = intent.getLongExtra("date", LocalDate.now().toEpochDay())
        NotificationManagerCompat.from(context).cancel(MedReminders.notificationId(medId, minute))
        val pending = goAsync()
        val app = context.container
        app.appScope.launch {
            try {
                app.health.setDoseTaken(medId, LocalDate.ofEpochDay(date), minute, taken = true)
            } finally {
                pending.finish()
            }
        }
    }
}
