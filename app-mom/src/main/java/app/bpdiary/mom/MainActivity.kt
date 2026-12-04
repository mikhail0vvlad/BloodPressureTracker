package app.bpdiary.mom

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.withRussianLocale
import app.bpdiary.mom.reminders.EXTRA_SLOT
import app.bpdiary.mom.reminders.ReminderScheduler
import app.bpdiary.mom.reminders.createReminderChannel
import kotlinx.coroutines.launch

internal class ReminderOpen(val slot: TimeSlot)

class MainActivity : ComponentActivity() {
    private var reminder by mutableStateOf<ReminderOpen?>(null)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withRussianLocale())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        createReminderChannel(this)
        acceptReminder(intent)
        val mom = application as MomApplication
        setContent { MomApp(mom, reminder) }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { ReminderScheduler.scheduleAll(this@MainActivity) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptReminder(intent)
    }

    private fun acceptReminder(intent: Intent) {
        val value = intent.getStringExtra(EXTRA_SLOT)
        TimeSlot.entries.find { it.firestoreValue == value }?.let { reminder = ReminderOpen(it) }
    }
}
