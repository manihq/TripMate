package com.manihq.tripmate.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import com.manihq.tripmate.shared.R
import com.manihq.tripmate.domain.platform.TripReminder
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Schedules trip reminders with AlarmManager. Inexact, battery-friendly alarms are used, so no exact-alarm
 * permission is needed; a reminder may arrive a few minutes late. A reboot clears alarms, so the app's
 * RescheduleRemindersReceiver schedules them again on BOOT_COMPLETED (and after an app update or a
 * time-zone or clock change, since trigger times are absolute instants).
 */
class AndroidTripReminderScheduler(private val context: Context) : TripReminderScheduler {

    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun replaceAll(reminders: List<TripReminder>) {
        cancelAll()
        val now = System.currentTimeMillis()
        val scheduled = mutableSetOf<String>()
        reminders.forEach { reminder ->
            val triggerAt = LocalDateTime.of(reminder.date.year, reminder.date.monthNumber, reminder.date.dayOfMonth, reminder.hour, reminder.minute)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (triggerAt <= now) return@forEach
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(reminder))
            scheduled += reminder.id
        }
        prefs.edit().putStringSet(KEY_IDS, scheduled).apply()
        Logger.withTag("Reminders").i { "Scheduled ${scheduled.size} trip reminders" }
    }

    override fun cancelAll() {
        prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().forEach { id ->
            alarms.cancel(
                PendingIntent.getBroadcast(context, id.hashCode(), Intent(context, TripReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        }
        prefs.edit().remove(KEY_IDS).apply()
    }

    private fun pendingIntent(reminder: TripReminder): PendingIntent {
        val intent = Intent(context, TripReminderReceiver::class.java)
            .putExtra(EXTRA_ID, reminder.id)
            .putExtra(EXTRA_TITLE, reminder.title)
            .putExtra(EXTRA_BODY, reminder.body)
        return PendingIntent.getBroadcast(context, reminder.id.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        private const val PREFS = "trip_reminders"
        private const val KEY_IDS = "scheduled_ids"
        internal const val EXTRA_ID = "id"
        internal const val EXTRA_TITLE = "title"
        internal const val EXTRA_BODY = "body"
        internal const val CHANNEL_ID = "trip_reminders"
    }
}

/** Posts the reminder notification when its alarm fires. */
class TripReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AndroidTripReminderScheduler.EXTRA_ID) ?: return
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(AndroidTripReminderScheduler.CHANNEL_ID, "Trip reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A reminder the day before each trip starts" },
        )
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launch?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val notification = NotificationCompat.Builder(context, AndroidTripReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_trip_notification)
            .setContentTitle(intent.getStringExtra(AndroidTripReminderScheduler.EXTRA_TITLE))
            .setContentText(intent.getStringExtra(AndroidTripReminderScheduler.EXTRA_BODY))
            .setStyle(NotificationCompat.BigTextStyle().bigText(intent.getStringExtra(AndroidTripReminderScheduler.EXTRA_BODY)))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
        } catch (e: SecurityException) {
            Logger.withTag("Reminders").w(e) { "Notification permission revoked" }
        }
    }
}
