package com.example.bptracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bptracker.data.model.BpCategory
import com.example.bptracker.data.model.TimeOfDay
import com.example.bptracker.ui.viewmodel.BpViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataEntryScreen(
    viewModel: BpViewModel,
    onRecordSaved: () -> Unit = {}
) {
    val formState by viewModel.formState.collectAsState()
    val scrollState = rememberScrollState()
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val sysVal = formState.systolic.toIntOrNull() ?: 120
    val diaVal = formState.diastolic.toIntOrNull() ?: 80
    val currentCategory = BpCategory.classify(sysVal, diaVal)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        // Header Banner matching physical form style
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = if (formState.editingRecordId != null) Color(0xFFF57C00) else Color(0xFF0288D1)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Red,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (formState.editingRecordId != null) Icons.Default.EditNote else Icons.Default.Favorite,
                            contentDescription = "Heart",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Дневник самоконтроля",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (formState.editingRecordId != null) "Редактирование записи №${formState.editingRecordId}" else "Внесение нового измерения",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp
                    )
                }
                if (formState.editingRecordId != null) {
                    IconButton(onClick = { viewModel.resetForm() }) {
                        Icon(Icons.Default.Close, contentDescription = "Отмена", tint = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Success / Error message banners
        if (formState.successMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Success", tint = Color(0xFF2E7D32))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formState.successMessage!!,
                        color = Color(0xFF1B5E20),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (formState.errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formState.errorMessage!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Section 1: Date and Time of Day
        Text("1. Дата и время измерения", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = formState.date,
                onValueChange = { viewModel.onDateChange(it) },
                label = { Text("Дата (ГГГГ-ММ-ДД)") },
                leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = "Date") },
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = formState.time,
                onValueChange = { viewModel.onTimeChange(it) },
                label = { Text("Время (ЧЧ:ММ)") },
                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = "Time") },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text("Время суток:", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = formState.timeOfDay == TimeOfDay.MORNING,
                onClick = { viewModel.onTimeOfDayChange(TimeOfDay.MORNING) },
                label = { Text("Утро") },
                leadingIcon = { Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = formState.timeOfDay == TimeOfDay.EVENING,
                onClick = { viewModel.onTimeOfDayChange(TimeOfDay.EVENING) },
                label = { Text("Вечер") },
                leadingIcon = { Icon(Icons.Default.NightsStay, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = formState.timeOfDay == TimeOfDay.CUSTOM,
                onClick = { viewModel.onTimeOfDayChange(TimeOfDay.CUSTOM) },
                label = { Text("Другое") },
                leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section 2: Blood Pressure & Pulse
        Text("2. Показатели давления и пульса", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = formState.systolic,
                onValueChange = { viewModel.onSystolicChange(it) },
                label = { Text("САД (Верхнее)") },
                suffix = { Text("мм рт.ст.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFE53935)),
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = formState.diastolic,
                onValueChange = { viewModel.onDiastolicChange(it) },
                label = { Text("ДАД (Нижнее)") },
                suffix = { Text("мм рт.ст.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF1E88E5)),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = formState.pulse,
            onValueChange = { viewModel.onPulseChange(it) },
            label = { Text("Пульс (ЧСС)") },
            suffix = { Text("уд/мин") },
            leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = "Pulse", tint = Color.Red) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Category assessment badge card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(currentCategory.colorHex).copy(alpha = 0.15f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(Color(currentCategory.colorHex), RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Категория: ${currentCategory.titleRu}",
                        fontWeight = FontWeight.Bold,
                        color = Color(currentCategory.colorHex)
                    )
                    Text(
                        text = currentCategory.descriptionRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section 3: Comments & Notes
        Text("3. Комментарии и заметки", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = formState.comment,
            onValueChange = { viewModel.onCommentChange(it) },
            label = { Text("Самочувствие, принятые лекарства, физическая активность") },
            placeholder = { Text("Например: Принял Эналаприл 10мг, легкое недомогание") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Action buttons
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (formState.editingRecordId != null) {
                    OutlinedButton(
                        onClick = { viewModel.resetForm() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Отмена")
                    }
                }

                Button(
                    onClick = {
                        viewModel.saveRecord {
                            onRecordSaved()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (formState.editingRecordId != null) Color(0xFFF57C00) else Color(0xFF0288D1))
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (formState.editingRecordId != null) "Обновить" else "Сохранить")
                }
            }

            if (formState.editingRecordId != null) {
                TextButton(
                    onClick = { showDeleteConfirmDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Удалить эту запись из истории")
                }
            }
        }
    }

    // Delete confirm dialog inside form when in edit mode
    if (showDeleteConfirmDialog && formState.editingRecordId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Удалить редактируемую запись?") },
            text = { Text("Запись от ${formState.date} (${formState.time}) будет навсегда удалена из истории.") },
            confirmButton = {
                Button(
                    onClick = {
                        val recordId = formState.editingRecordId
                        if (recordId != null) {
                            viewModel.deleteRecordById(recordId) {
                                showDeleteConfirmDialog = false
                                onRecordSaved()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}
