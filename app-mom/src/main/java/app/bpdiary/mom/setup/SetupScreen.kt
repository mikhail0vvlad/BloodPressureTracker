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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
        Column {
            TextButton(onClick = { login = false }) { Text("Назад") }
            LoginScreen(auth::signIn, "Вход в семейный аккаунт")
        }
        return
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Настройка дневника", style = MaterialTheme.typography.headlineMedium)
        SetupStep("Семейный аккаунт", "Войдите, чтобы замеры появились на втором телефоне.", signedIn, "Войти") {
            login = true
        }
        SetupStep("Уведомления", "Разрешите показывать напоминания о замерах.", permissionState.notifications) {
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
        SetupStep("Точное время", "Разрешите отправлять напоминания в выбранное время.", permissionState.exactAlarms) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri), Intent(Settings.ACTION_SETTINGS))
            }
        }
        SetupStep(
            "Работа в фоне",
            "Разрешите работу в фоне. На Samsung проверьте «Батарея → Приложения без ограничений».",
            permissionState.batteryExempt,
        ) {
            openSettings(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Готово") }
    }
}

@Composable
private fun SetupStep(title: String, detail: String, done: Boolean, action: String = "Открыть", onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (done) "✓  $title" else title, style = MaterialTheme.typography.titleMedium)
        if (!done) {
            Text(detail)
            OutlinedButton(onClick = onOpen) { Text(action) }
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
