package com.dayblock.app.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.dayblock.app.MainActivity
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.ReminderItem
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    const val CHANNEL_ID = "dayblock_reminders_v2"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "DAYBLOCK Daily Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Exact alarms for everyday habits and reminders"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 150, 250)
                    setSound(soundUri, attrs)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun areNotificationsAllowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun scheduleAll(context: Context, reminders: List<ReminderItem>) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        reminders.filter { it.active }.forEach { rem ->
            rem.times.forEachIndexed { idx, hhmm ->
                val parts = hhmm.split(":")
                if (parts.size != 2) return@forEachIndexed
                val hour = parts[0].toIntOrNull() ?: return@forEachIndexed
                val min = parts[1].toIntOrNull() ?: return@forEachIndexed

                val nextTriggerMs = findNextDueTimestamp(rem, hour, min) ?: return@forEachIndexed
                val reqCode = (rem.id + "_" + idx).hashCode()
                val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                    action = ReminderAlarmReceiver.ACTION_TRIGGER
                    putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, rem.id)
                    putExtra(ReminderAlarmReceiver.EXTRA_TITLE, rem.title)
                    putExtra(ReminderAlarmReceiver.EXTRA_NOTES, rem.notes)
                    putExtra(ReminderAlarmReceiver.EXTRA_TIME, hhmm)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleAtExactOrFallback(context, am, nextTriggerMs, pi, reqCode)
            }
        }
    }

    fun scheduleDelayedTestAlarm(context: Context, delaySeconds: Int = 10) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMs = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TRIGGER
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, "test_delayed")
            putExtra(ReminderAlarmReceiver.EXTRA_TITLE, "Background Alarm Test (${delaySeconds}s)")
            putExtra(ReminderAlarmReceiver.EXTRA_NOTES, "Exact background wakeup works!")
            putExtra(ReminderAlarmReceiver.EXTRA_TIME, DateUtils.nowHHMM())
        }
        val reqCode = "test_delayed".hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAtExactOrFallback(context, am, triggerMs, pi, reqCode)
    }

    fun scheduleSnooze(context: Context, remId: String, title: String, notes: String, minutes: Int) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMs = System.currentTimeMillis() + minutes * 60_000L
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TRIGGER
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, remId)
            putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title)
            putExtra(ReminderAlarmReceiver.EXTRA_NOTES, notes)
            putExtra(ReminderAlarmReceiver.EXTRA_TIME, "Snoozed ${minutes}m")
        }
        val reqCode = ("snooze_$remId").hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAtExactOrFallback(context, am, triggerMs, pi, reqCode)
    }

    private fun scheduleAtExactOrFallback(
        context: Context,
        am: AlarmManager,
        triggerMs: Long,
        pi: PendingIntent,
        reqCode: Int
    ) {
        val showIntent = PendingIntent.getActivity(
            context,
            reqCode,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExact(context)) {
                // setAlarmClock wakes even aggressive OEM Doze modes (ColorOS/OxygenOS/MIUI/Samsung) at the exact second.
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMs, showIntent), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    private fun findNextDueTimestamp(rem: ReminderItem, hour: Int, min: Int): Long? {
        val nowMs = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        for (offset in 0L..14L) {
            val d = today.plusDays(offset)
            val dateStr = d.toString()
            if (!DateUtils.isReminderDueOnDate(rem, dateStr)) continue
            val zdt = d.atTime(LocalTime.of(hour, min)).atZone(zone)
            val millis = zdt.toInstant().toEpochMilli()
            if (millis > nowMs + 1000) return millis
        }
        return null
    }
}
