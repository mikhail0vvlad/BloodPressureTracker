package app.bpdiary.mom.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.mom.MainActivity
import app.bpdiary.mom.MomApplication
import app.bpdiary.mom.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime

internal const val REMINDER_CHANNEL = "daily_measurements"

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = TimeSlot.entries.find { it.firestoreValue == intent.getStringExtra(EXTRA_SLOT) } ?: return
        val scheduledDate = intent.getStringExtra(EXTRA_SCHEDULED_DATE)
        runReminderWork {
            val app = context.applicationContext as MomApplication
            val now = ZonedDateTime.now()
            val today = now.toLocalDate()
            val times = app.settings.reminderTimes.first()
            ReminderScheduler.schedule(app, slot, times.getValue(slot), now)
            if (scheduledDate != today.toString()) return@runReminderWork

            val services = app.services ?: return@runReminderWork
            val (from, to) = ReminderLogic.dayBounds(today, now.zone)
            val cached = withTimeoutOrNull(2_500) {
                try {
                    services.repo.cachedBetween(from, to)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }.orEmpty()
            val queue = services.outbox.pendingChanges()
            val undone = queue.filter { it.measurement == null }.mapTo(HashSet()) { it.id }
            // Напоминания мамины: замер папы в этот слот их не отменяет.
            val readings = (cached.filterNot { it.id in undone } + queue.mapNotNull { it.measurement })
                .filter { it.person == Person.MOTHER }
            if (ReminderLogic.shouldNotify(slot, today, now.zone, readings)) showNotification(app, slot)
        }
    }

    private fun showNotification(context: Context, slot: TimeSlot) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        createReminderChannel(context)
        val tap = PendingIntent.getActivity(
            context, slot.ordinal,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_SLOT, slot.firestoreValue),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setColor(context.getColor(R.color.mom_primary))
            .setContentTitle("${slot.labelRu}: пора измерить давление")
            .setContentText("Нажмите, чтобы записать замер")
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        manager.notify(slot.ordinal, notification)
    }
}

internal fun createReminderChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(REMINDER_CHANNEL, "Напоминания о замерах", NotificationManager.IMPORTANCE_DEFAULT),
    )
}

internal fun BroadcastReceiver.runReminderWork(work: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            withTimeoutOrNull(8_000) { work() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("BloodPressureDiary", "Reminder operation failed", error)
        } finally {
            pending.finish()
        }
    }
}
