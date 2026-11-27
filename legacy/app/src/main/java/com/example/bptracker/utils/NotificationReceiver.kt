package com.example.bptracker.utils

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.bptracker.MainActivity

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("EXTRA_TITLE") ?: "Напоминание об измерении АД"
        val message = intent.getStringExtra("EXTRA_MESSAGE") ?: "Пора измерить давление и внести данные в дневник."
        val reminderId = intent.getIntExtra("EXTRA_REMINDER_ID", 1001)

        NotificationHelper.createNotificationChannel(context)

        // Intent to open app
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            reminderId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_input_add,
                "Внести замер",
                openAppPendingIntent
            )

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(reminderId, builder.build())

        // Reschedule for next day if periodic
        if (intent.getBooleanExtra("EXTRA_RECURRING", true)) {
            val hour = intent.getIntExtra("EXTRA_HOUR", 8)
            val minute = intent.getIntExtra("EXTRA_MINUTE", 0)
            NotificationHelper.scheduleExactAlarm(context, hour, minute, reminderId, title, message)
        }
    }
}
