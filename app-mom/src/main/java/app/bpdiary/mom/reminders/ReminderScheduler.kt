package app.bpdiary.mom.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.mom.MomApplication
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import java.time.ZonedDateTime

const val EXTRA_SLOT = "slot"
internal const val EXTRA_SCHEDULED_DATE = "scheduled_date"

object ReminderScheduler {
    suspend fun scheduleAll(context: Context) {
        val settings = (context.applicationContext as MomApplication).settings
        if (!settings.setupDone.first()) return
        val now = ZonedDateTime.now()
        for ((slot, time) in settings.reminderTimes.first()) schedule(context, slot, time, now)
    }

    fun canScheduleExactly(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    internal fun schedule(context: Context, slot: TimeSlot, time: LocalTime, now: ZonedDateTime) {
        val next = ReminderLogic.nextTrigger(now, time)
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_SLOT, slot.firestoreValue)
            .putExtra(EXTRA_SCHEDULED_DATE, next.toLocalDate().toString())
        val pending = PendingIntent.getBroadcast(
            context, slot.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val manager = context.getSystemService(AlarmManager::class.java)
        val millis = next.toInstant().toEpochMilli()
        if (canScheduleExactly(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
                return
            } catch (_: SecurityException) {
                // Android can revoke access between the permission check and scheduling.
            }
        }
        manager.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, pending)
    }
}
