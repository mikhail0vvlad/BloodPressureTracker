package com.example.bptracker.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bptracker.utils.NotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen() {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var remindersEnabled by remember { mutableStateOf(NotificationHelper.isRemindersEnabled(context)) }
    var morningTime by remember { mutableStateOf(NotificationHelper.getMorningTime(context)) }
    var eveningTime by remember { mutableStateOf(NotificationHelper.getEveningTime(context)) }

    var statusBannerMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Banner Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF7B1FA2)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Расписание напоминаний", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Пуш-уведомления 2 раза в день", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (statusBannerMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(statusBannerMessage!!, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { statusBannerMessage = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Master Switch Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Alarm,
                        contentDescription = null,
                        tint = if (remindersEnabled) Color(0xFF7B1FA2) else Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Напоминания о замере", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            if (remindersEnabled) "Уведомления включены" else "Уведомления отключены",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Switch(
                    checked = remindersEnabled,
                    onCheckedChange = { isChecked ->
                        remindersEnabled = isChecked
                        NotificationHelper.setRemindersEnabled(context, isChecked)
                        statusBannerMessage = if (isChecked) "Напоминания успешно включены" else "Напоминания отключены"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (remindersEnabled) {
            Text("Настройка времени замеров", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))

            // Morning Reminder Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WbSunny, contentDescription = null, tint = Color(0xFFF57C00), modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Утреннее измерение", fontWeight = FontWeight.SemiBold)
                            Text(
                                String.format("%02d:%02d", morningTime.first, morningTime.second),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val dialog = TimePickerDialog(
                                context,
                                { _, h, m ->
                                    morningTime = Pair(h, m)
                                    NotificationHelper.setMorningTime(context, h, m)
                                    statusBannerMessage = String.format("Утреннее напоминание установлено на %02d:%02d", h, m)
                                },
                                morningTime.first,
                                morningTime.second,
                                true
                            )
                            dialog.show()
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Изменить")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Evening Reminder Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NightsStay, contentDescription = null, tint = Color(0xFF303F9F), modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Вечернее измерение", fontWeight = FontWeight.SemiBold)
                            Text(
                                String.format("%02d:%02d", eveningTime.first, eveningTime.second),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val dialog = TimePickerDialog(
                                context,
                                { _, h, m ->
                                    eveningTime = Pair(h, m)
                                    NotificationHelper.setEveningTime(context, h, m)
                                    statusBannerMessage = String.format("Вечернее напоминание установлено на %02d:%02d", h, m)
                                },
                                eveningTime.first,
                                eveningTime.second,
                                true
                            )
                            dialog.show()
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Изменить")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Test Notification Button
            Button(
                onClick = {
                    NotificationHelper.sendTestNotification(context)
                    statusBannerMessage = "Тестовое пуш-уведомление отправлено!"
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B1FA2))
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Отправить тестовое пуш-уведомление")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Info Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Важность регулярности", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Согласно рекомендациям врачей-кардиологов, регулярный самоконтроль в фиксированное утреннее и вечернее время позволяет выявить скрытую артериальную гипертензию и оценить эффективность назначаемых препаратов.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
