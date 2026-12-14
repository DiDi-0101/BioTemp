package com.example.bodytemp3.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.bodytemp3.MainActivity
import com.example.bodytemp3.R
import com.example.bodytemp3.data.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val prefs = UserPreferencesRepository(context).preferencesFlow.first()
                        ReminderScheduler.applySchedule(context, prefs.reminderSchedule)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SCAN_REMINDER -> {
                val slotIndex = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT_INDEX, 0)
                val minutes = intent.getIntExtra(ReminderScheduler.EXTRA_MINUTES, 8 * 60)

                // Re-arm for tomorrow so daily reminders continue reliably
                ReminderScheduler.scheduleSlot(context, slotIndex, minutes)
                showReminderNotification(context, slotIndex)
            }
        }
    }

    private fun showReminderNotification(context: Context, slotIndex: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ReminderScheduler.ensureNotificationChannel(context)

        val (title, body) = when (slotIndex) {
            0 -> "BioTemp • Morning Scan (1/3)" to "Tap your NTAG 5 patch or log your morning temperature."
            1 -> "BioTemp • Afternoon Scan (2/3)" to "Time for your midday temperature check-in."
            else -> "BioTemp • Evening Scan (3/3)" to "Complete today's 3x circadian temperature log."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            4200 + slotIndex,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(4300 + slotIndex, notification)
        } catch (_: SecurityException) {
            // Notification permission revoked
        }
    }

    companion object {
        const val ACTION_SCAN_REMINDER = "com.example.bodytemp3.ACTION_SCAN_REMINDER"
    }
}
