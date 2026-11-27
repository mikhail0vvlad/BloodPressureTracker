package app.bpdiary.mom.settings

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.SectionCard
import app.bpdiary.core.ui.SlotIcon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.Format
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.mom.MomServices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime

@Composable
fun HiddenSettingsScreen(
    settings: MomSettings,
    services: MomServices,
    onClose: () -> Unit,
    onOpenPermissions: () -> Unit,
    onReminderChange: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val times by settings.reminderTimes.collectAsState(defaultReminderTimes)
    val signedIn by services.auth.signedIn.collectAsState()
    val pending by services.outbox.pendingCount.collectAsState()
    val needsSignIn by services.outbox.needsSignIn.collectAsState()
    var login by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val close = { if (login && !signedIn) login = false else onClose() }

    BackHandler(onBack = close)
    if (login && !signedIn) {
        BpScreen("", onBack = close) { padding ->
            Box(Modifier.padding(padding)) { LoginScreen(services.auth::signIn, "Вход в семейный аккаунт") }
        }
    } else {
        BpScreen("Скрытые настройки", onBack = onClose) { padding ->
            Column(
                Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SectionCard(title = "Напоминания") {
                    for (slot in TimeSlot.entries) {
                        val time = times.getValue(slot)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SlotIcon(slot, size = 28.dp)
                                Text(slot.labelRu, style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalButton(onClick = {
                                TimePickerDialog(context, { _, hour, minute ->
                                    scope.launch {
                                        settings.setReminderTime(slot, LocalTime.of(hour, minute))
                                        onReminderChange()
                                    }
                                }, time.hour, time.minute, true).show()
                            }) { Text(Format.time(time), style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                    OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Разрешения для напоминаний")
                    }
                }
                SectionCard(title = "Семейный аккаунт") {
                    val warning = !signedIn || needsSignIn
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (warning) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        Text(when {
                            !signedIn -> "Не выполнен вход — записи копятся на телефоне: $pending"
                            needsSignIn -> "Не удалось подтвердить доступ к базе. Выйдите и снова войдите в семейный аккаунт."
                            else -> "Вход выполнен"
                        })
                    }
                    if (signedIn && pending > 0) Text("Ожидают отправки: $pending", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (signedIn) {
                        OutlinedButton(
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            onClick = {
                                busy = true
                                scope.launch {
                                    try {
                                        val synced = withTimeoutOrNull(10_000) {
                                            services.outbox.awaitEmpty()
                                            services.repo.awaitPendingWrites(10_000)
                                        } == true
                                        if (synced) services.auth.signOut() else confirm = true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        confirm = true
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) { Text(if (busy) "Проверяем отправку…" else "Выйти") }
                    } else {
                        Button(onClick = { login = true }, modifier = Modifier.fillMaxWidth()) { Text("Войти") }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text("Не все записи отправлены. Всё равно выйти?") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    services.auth.signOut()
                }) { Text("Выйти") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Остаться") } },
        )
    }
}
