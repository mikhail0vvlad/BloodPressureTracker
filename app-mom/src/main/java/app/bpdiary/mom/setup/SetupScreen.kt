package app.bpdiary.mom.setup

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.SectionCard
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.bpdiary.core.auth.AuthRepository
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.mom.reminders.REMINDER_CHANNEL
import app.bpdiary.mom.reminders.ReminderScheduler

@Composable
fun SetupScreen(auth: AuthRepository, onDone: () -> Unit) {
    val context = LocalContext.current
    val signedIn by auth.signedIn.collectAsState()
    var login by rememberSaveable { mutableStateOf(false) }
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    var permissionState by remember { mutableStateOf(permissions(context)) }
    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permissionState = permissions(context)
    }
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionState = permissions(context)
    }
    val appUri = Uri.fromParts("package", context.packageName, null)

    fun openSettings(intent: Intent, fallback: Intent) {
        try {
            systemSettings.launch(intent)
        } catch (_: ActivityNotFoundException) {
            systemSettings.launch(fallback)
        }
    }

    if (login && !signedIn) {
        BackHandler { login = false }
        BpScreen("", onBack = { login = false }) { padding ->
            Box(Modifier.padding(padding)) { LoginScreen(auth::signIn, "Вход в семейный аккаунт") }
        }
        return
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Настройка дневника", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Пройдите шаги один раз. Дальше на этом телефоне будет только экран записи давления.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SetupStep(1, "Семейный аккаунт", "Войдите, чтобы замеры появились на втором телефоне.", signedIn, "Войти") {
            login = true
        }
        SetupStep(2, "Уведомления", "Разрешите показывать напоминания о замерах.", permissionState.notifications) {
            if (!notificationPermissionRequested && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionRequested = true
                requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openSettings(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri),
                )
            }
        }
        SetupStep(3, "Точное время", "Разрешите отправлять напоминания в выбранное время.", permissionState.exactAlarms) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri), Intent(Settings.ACTION_SETTINGS))
            }
        }
        SetupStep(
            4,
            "Работа в фоне",
            "Разрешите работу в фоне. На Samsung проверьте «Батарея → Приложения без ограничений».",
            permissionState.batteryExempt,
        ) {
            openSettings(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Готово", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SetupStep(number: Int, title: String, detail: String, done: Boolean, action: String = "Открыть", onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(36.dp).background(if (done) colors.primary else colors.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = "Готово", tint = colors.onPrimary, modifier = Modifier.size(22.dp))
                } else {
                    Text("$number", style = MaterialTheme.typography.titleMedium, color = colors.onSecondaryContainer)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                if (done) {
                    Text("Сделано", color = colors.primary)
                } else {
                    Text(detail, color = colors.onSurfaceVariant)
                    FilledTonalButton(onClick = onOpen) { Text(action) }
                }
            }
        }
    }
}

private data class SetupPermissions(val notifications: Boolean, val exactAlarms: Boolean, val batteryExempt: Boolean)

private fun permissions(context: Context): SetupPermissions {
    val notifications = context.getSystemService(NotificationManager::class.java)
    return SetupPermissions(
        notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(REMINDER_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE,
        ReminderScheduler.canScheduleExactly(context),
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
    )
}
