package com.orbit.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Event
import com.orbit.app.data.Todo
import com.orbit.app.ui.components.Fmt
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch

object Reminders {
    const val CHANNEL_ID = "reminders"
    const val EXTRA_ROUTE = "route"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_TEXT = "text"
    private const val EXTRA_NOTIFICATION_ID = "nid"
    /** All-day events are reminded relative to this time of day. */
    val ALL_DAY_REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_reminders),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.notification_channel_desc) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun scheduleEvent(context: Context, event: Event) {
        cancelEvent(context, event.id)
        val before = event.reminderMinutes ?: return
        val startTime = if (event.allDay || event.startMinute == null) ALL_DAY_REMINDER_TIME
        else LocalTime.of(event.startMinute / 60, event.startMinute % 60)
        val at = millisOf(event.localDate, startTime) - before * 60_000L
        if (at < System.currentTimeMillis()) return
        val text = if (event.allDay || event.startMinute == null) {
            Fmt.relativeDay(context, event.localDate) + " · " + context.getString(R.string.all_day)
        } else {
            Fmt.relativeDay(context, event.localDate) + " · " + Fmt.timeRange(context, event.startMinute, event.endMinute)
        }
        set(context, at, intent(context, "event", event.id).apply {
            putExtra(EXTRA_TITLE, event.title)
            putExtra(EXTRA_TEXT, text)
            putExtra(EXTRA_ROUTE, "event?id=${event.id}&date=${event.date}")
            putExtra(EXTRA_NOTIFICATION_ID, (event.id * 2).toInt())
        })
    }

    fun scheduleTodo(context: Context, todo: Todo) {
        cancelTodo(context, todo.id)
        val day = todo.localDueDate ?: return
        val minute = todo.dueMinute ?: return
        if (!todo.remind || todo.done) return
        val at = millisOf(day, LocalTime.of(minute / 60, minute % 60))
        if (at < System.currentTimeMillis()) return
        set(context, at, intent(context, "todo", todo.id).apply {
            putExtra(EXTRA_TITLE, todo.title)
            putExtra(EXTRA_TEXT, context.getString(R.string.notif_todo_due, Fmt.time(context, minute)))
            putExtra(EXTRA_ROUTE, "todo")
            putExtra(EXTRA_NOTIFICATION_ID, (todo.id * 2 + 1).toInt())
        })
    }

    fun cancelEvent(context: Context, id: Long) = cancel(context, "event", id)
    fun cancelTodo(context: Context, id: Long) = cancel(context, "todo", id)

    private fun millisOf(date: LocalDate, time: LocalTime): Long =
        date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun intent(context: Context, kind: String, id: Long) =
        Intent(context, ReminderReceiver::class.java).setData(Uri.parse("orbit://$kind/$id"))

    private fun set(context: Context, at: Long, intent: Intent) {
        val pi = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancel(context: Context, kind: String, id: Long) {
        val pi = PendingIntent.getBroadcast(
            context, 0, intent(context, kind, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    internal fun show(context: Context, intent: Intent) {
        if (!canNotify(context)) return
        val nid = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val open = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_ROUTE, intent.getStringExtra(EXTRA_ROUTE))
        val contentIntent = PendingIntent.getActivity(
            context, nid, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(intent.getStringExtra(EXTRA_TITLE))
            .setContentText(intent.getStringExtra(EXTRA_TEXT))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(nid, notification)
        } catch (_: SecurityException) {
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.show(context, intent)
}

/** Alarms are lost on reboot or when the clock changes, so schedule them again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val c = context.container
        c.appScope.launch {
            try {
                c.repo.rescheduleAllReminders()
                c.health.rescheduleMedications()
            } finally {
                pending.finish()
            }
        }
    }
}
