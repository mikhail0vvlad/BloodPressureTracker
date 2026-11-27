package com.example.bptracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bptracker.data.model.PressureRecord

@Composable
fun RecordItemCard(
    record: PressureRecord,
    onEdit: () -> Unit,
    onQuickEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = record.category
    val categoryColor = Color(category.colorHex)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(categoryColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${record.systolic}/${record.diastolic}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "пульс ${record.pulse}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${record.date} ${record.time} · ${record.timeOfDay.labelRu}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    category.titleRu,
                    style = MaterialTheme.typography.labelMedium,
                    color = categoryColor,
                    fontWeight = FontWeight.SemiBold
                )
                if (record.comment.isNotBlank()) {
                    Text(
                        record.comment,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }
            }
            IconButton(onClick = onQuickEdit) {
                Icon(Icons.Default.FlashOn, contentDescription = "Быстрая правка")
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Редактировать")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun QuickEditDialog(
    record: PressureRecord,
    onDismiss: () -> Unit,
    onSave: (PressureRecord) -> Unit
) {
    var sys by remember { mutableStateOf(record.systolic.toString()) }
    var dia by remember { mutableStateOf(record.diastolic.toString()) }
    var pulse by remember { mutableStateOf(record.pulse.toString()) }
    var comment by remember { mutableStateOf(record.comment) }

    val sysInt = sys.toIntOrNull()
    val diaInt = dia.toIntOrNull()
    val pulseInt = pulse.toIntOrNull()
    val valid = sysInt in 40..300 && diaInt in 30..200 && pulseInt in 30..250

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Быстрая правка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sys,
                        onValueChange = { sys = it.filter(Char::isDigit).take(3) },
                        label = { Text("САД") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dia,
                        onValueChange = { dia = it.filter(Char::isDigit).take(3) },
                        label = { Text("ДАД") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pulse,
                        onValueChange = { pulse = it.filter(Char::isDigit).take(3) },
                        label = { Text("Пульс") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Комментарий") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = {
                    onSave(
                        record.copy(
                            systolic = sysInt!!,
                            diastolic = diaInt!!,
                            pulse = pulseInt!!,
                            comment = comment.trim()
                        )
                    )
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
