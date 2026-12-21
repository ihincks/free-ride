package io.ride.trainer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.ride.trainer.data.nextReminderAt
import io.ride.trainer.data.reminderFor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The morning reminder (PLAN-30 to PLAN-33). One alarm is set for the next reminder time; when it goes off,
 * the reminder is worked out from the active plan as it is then (PLAN-33), and the next alarm is set.
 */
object Reminders {
    private const val CHANNEL = "plan-reminder"
    private const val NOTIFICATION_ID = 1
    private const val ACTION_FIRE = "io.ride.trainer.REMINDER"
    const val EXTRA_RUN = "reminder_run"
    const val EXTRA_KEY = "reminder_key"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Plan reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A morning reminder on days your training plan has a workout"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** PLAN-30: notifications are allowed for Ride (PLAT-10). */
    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** PLAN-33: sets the alarm for the next reminder, or clears it if the reminder is off. */
    fun schedule(context: Context) {
        val app = context.applicationContext as RideApp
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = alarmIntent(context)
        if (!app.settings.reminderOn.value) {
            alarms.cancel(pending)
            return
        }
        val zone = ZoneId.systemDefault()
        val at = nextReminderAt(LocalDateTime.now(zone), app.settings.reminderMinutes.value)
            .atZone(zone).toInstant().toEpochMilli()
        // PLAT-10: exact, so it comes on time when the phone is idle; inexact if exact alarms aren't allowed.
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    /** PLAN-31: posts today's reminder if the active plan has workouts not done today. */
    fun post(context: Context) {
        val app = context.applicationContext as RideApp
        if (!app.settings.reminderOn.value || !allowed(context)) return
        val today = LocalDate.now(ZoneId.systemDefault())
        val r = reminderFor(app.plans.active(today), today) ?: return
        // PLAN-32: tapping opens the app, which shows the day's preview or Home.
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_RUN, r.runId)
            .putExtra(EXTRA_KEY, r.single)
        val tap = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(r.title)
            .setContentText(r.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Permission withdrawn between the check and the post.
        }
    }

    /** PLAN-31: the reminder goes away once today's workouts are all done. */
    fun clearIfDone(context: Context) {
        val app = context.applicationContext as RideApp
        val today = LocalDate.now(ZoneId.systemDefault())
        if (reminderFor(app.plans.active(today), today) == null) NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** PLAN-32. */
    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun isFire(intent: Intent) = intent.action == ACTION_FIRE
}

/**
 * PLAN-33: the reminder alarm going off, and the events after which the alarm has to be set again:
 * a restart, an app update, and a change of time or time zone.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Reminders.isFire(intent)) Reminders.post(context)
        Reminders.schedule(context)
    }
}
