package com.example.bptracker.utils

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

object NotificationHelper {

    const val CHANNEL_ID = "bp_reminders_channel"
    private const val CHANNEL_NAME = "Напоминания утреннего и вечернего АД"
    private const val PREFS_NAME = "bp_reminders_prefs"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "Регулярные пуш-уведомления для контроля артериального давления (утро/вечер)"
                enableVibration(true)
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun isRemindersEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("reminders_enabled", true)
    }

    fun setRemindersEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("reminders_enabled", enabled).apply()

        if (enabled) {
            restoreAllReminders(context)
        } else {
            cancelAllReminders(context)
        }
    }

    fun getMorningTime(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getInt("morning_hour", 8), prefs.getInt("morning_minute", 0))
    }

    fun setMorningTime(context: Context, hour: Int, minute: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt("morning_hour", hour).putInt("morning_minute", minute).apply()
        if (isRemindersEnabled(context)) {
            scheduleMorningReminder(context, hour, minute)
        }
    }

    fun getEveningTime(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Pair(prefs.getInt("evening_hour", 20), prefs.getInt("evening_minute", 0))
    }

    fun setEveningTime(context: Context, hour: Int, minute: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt("evening_hour", hour).putInt("evening_minute", minute).apply()
        if (isRemindersEnabled(context)) {
            scheduleEveningReminder(context, hour, minute)
        }
    }

    fun restoreAllReminders(context: Context) {
        if (!isRemindersEnabled(context)) return

        createNotificationChannel(context)

        val (mHour, mMin) = getMorningTime(context)
        scheduleMorningReminder(context, mHour, mMin)

        val (eHour, eMin) = getEveningTime(context)
        scheduleEveningReminder(context, eHour, eMin)
    }

    fun scheduleMorningReminder(context: Context, hour: Int, minute: Int) {
        scheduleExactAlarm(
            context = context,
            hour = hour,
            minute = minute,
            reminderId = 1001,
            title = "Утреннее измерение АД",
            message = "Доброе утро! Пора измерить утреннее артериальное давление и пульс."
        )
    }

    fun scheduleEveningReminder(context: Context, hour: Int, minute: Int) {
        scheduleExactAlarm(
            context = context,
            hour = hour,
            minute = minute,
            reminderId = 1002,
            title = "Вечернее измерение АД",
            message = "Добрый вечер! Пора измерить вечернее артериальное давление и занести данные в дневник."
        )
    }

    fun scheduleExactAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        reminderId: Int,
        title: String,
        message: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("EXTRA_REMINDER_ID", reminderId)
            putExtra("EXTRA_TITLE", title)
            putExtra("EXTRA_MESSAGE", message)
            putExtra("EXTRA_HOUR", hour)
            putExtra("EXTRA_MINUTE", minute)
            putExtra("EXTRA_RECURRING", true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cancelAllReminders(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, NotificationReceiver::class.java)
        val p1 = PendingIntent.getBroadcast(context, 1001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val p2 = PendingIntent.getBroadcast(context, 1002, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        alarmManager.cancel(p1)
        alarmManager.cancel(p2)
    }

    fun sendTestNotification(context: Context) {
        createNotificationChannel(context)

        val openAppIntent = Intent(context, com.example.bptracker.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            9999,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Тестовое напоминание АД")
            .setContentText("Уведомления настроены и работают корректно! Пора внести замер.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openAppPendingIntent)
            .addAction(android.R.drawable.ic_input_add, "Открыть дневник", openAppPendingIntent)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(9999, builder.build())
    }
}
