package com.dayblock.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.dayblock.app.MainActivity
import com.dayblock.app.R
import com.dayblock.app.data.DateUtils
import com.dayblock.app.data.DayblockStore

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val store = DayblockStore(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                ReminderScheduler.scheduleAll(context, store.state.value.reminders)
            }
            ACTION_DONE_TODAY -> {
                val remId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
                store.toggleReminderLog(remId, DateUtils.todayStr(), forceValue = true)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(remId.hashCode())
            }
            ACTION_SNOOZE_5 -> {
                val remId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "DAYBLOCK Reminder"
                val notes = intent.getStringExtra(EXTRA_NOTES) ?: ""
                ReminderScheduler.scheduleSnooze(context, remId, title, notes, 5)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(remId.hashCode())
            }
            else -> {
                val remId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: "test"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Daily Reminder"
                val notes = intent.getStringExtra(EXTRA_NOTES) ?: ""
                val timeLabel = intent.getStringExtra(EXTRA_TIME) ?: DateUtils.nowHHMM()

                // Skip notification if already completed today
                val todayDone = store.state.value.reminderLogs[DateUtils.todayStr()]?.get(remId) == true
                if (!todayDone) {
                    showNotification(context, remId, title, notes, timeLabel)
                }
                // Schedule the next occurrence
                ReminderScheduler.scheduleAll(context, store.state.value.reminders)
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "com.dayblock.app.ACTION_TRIGGER"
        const val ACTION_DONE_TODAY = "com.dayblock.app.ACTION_DONE_TODAY"
        const val ACTION_SNOOZE_5 = "com.dayblock.app.ACTION_SNOOZE_5"
        const val EXTRA_REMINDER_ID = "rem_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_NOTES = "notes"
        const val EXTRA_TIME = "time"

        fun showNotification(
            context: Context,
            remId: String,
            title: String,
            notes: String,
            timeLabel: String
        ) {
            ReminderScheduler.ensureChannel(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                remId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val doneIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_DONE_TODAY
                putExtra(EXTRA_REMINDER_ID, remId)
            }
            val donePi = PendingIntent.getBroadcast(
                context,
                ("done_$remId").hashCode(),
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ACTION_SNOOZE_5
                putExtra(EXTRA_REMINDER_ID, remId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_NOTES, notes)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                ("snz_$remId").hashCode(),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_dayblock)
                .setContentTitle("DAYBLOCK ($timeLabel) · $title")
                .setContentText(notes.ifBlank { "Tap Done Today to keep your streak alive!" })
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, "Done Today", donePi)
                .addAction(0, "Snooze 5m", snoozePi)

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(remId.hashCode(), builder.build())
        }
    }
}
