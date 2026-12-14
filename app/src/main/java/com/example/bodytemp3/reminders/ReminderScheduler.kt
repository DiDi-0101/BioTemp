package com.example.bodytemp3.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.bodytemp3.data.ReminderSchedule
import java.util.Calendar
import java.util.Locale

object ReminderScheduler {

    const val CHANNEL_ID = "biotemp_daily_reminders"
    const val EXTRA_SLOT_INDEX = "extra_slot_index"
    const val EXTRA_MINUTES = "extra_minutes"

    private const val REQUEST_CODE_BASE = 4100

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily 3x Scan Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Morning, afternoon, and evening reminders to scan your body temperature."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun applySchedule(context: Context, schedule: ReminderSchedule) {
        ensureNotificationChannel(context)
        if (!schedule.enabled) {
            cancelAll(context)
            return
        }
        scheduleSlot(context, slotIndex = 0, minutesFromMidnight = schedule.morningMinutes)
        scheduleSlot(context, slotIndex = 1, minutesFromMidnight = schedule.afternoonMinutes)
        scheduleSlot(context, slotIndex = 2, minutesFromMidnight = schedule.eveningMinutes)
    }

    fun scheduleSlot(context: Context, slotIndex: Int, minutesFromMidnight: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(context, slotIndex, minutesFromMidnight)

        val hour = (minutesFromMidnight / 60).coerceIn(0, 23)
        val minute = (minutesFromMidnight % 60).coerceIn(0, 59)

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerCal.timeInMillis,
            pendingIntent
        )
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (slot in 0..2) {
            val pi = buildPendingIntent(context, slot, 0)
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun formatMinutes(minutesFromMidnight: Int): String {
        val h = (minutesFromMidnight / 60).coerceIn(0, 23)
        val m = (minutesFromMidnight % 60).coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun buildPendingIntent(
        context: Context,
        slotIndex: Int,
        minutesFromMidnight: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SCAN_REMINDER
            putExtra(EXTRA_SLOT_INDEX, slotIndex)
            putExtra(EXTRA_MINUTES, minutesFromMidnight)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BASE + slotIndex,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
