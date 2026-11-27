package app.bpdiary.son.edit

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.Format
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun EditScreen(vm: EditViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var confirm by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose) { Text("Назад") }
        Text("Правка замера", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val date = state.date
                DatePickerDialog(context, { _, year, month, day ->
                    vm.update { it.copy(date = LocalDate.of(year, month + 1, day)) }
                }, date.year, date.monthValue - 1, date.dayOfMonth).show()
            }) { Text("Дата · ${Format.date(state.date)}") }
            OutlinedButton(onClick = {
                val time = state.time
                TimePickerDialog(context, { _, hour, minute ->
                    vm.update { it.copy(time = LocalTime.of(hour, minute)) }
                }, time.hour, time.minute, true).show()
            }) { Text("Время · ${Format.time(state.time)}") }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            TimeSlot.entries.forEachIndexed { index, slot ->
                SegmentedButton(
                    selected = slot == state.slot,
                    onClick = { vm.update { it.copy(slot = slot) } },
                    shape = SegmentedButtonDefaults.itemShape(index, TimeSlot.entries.size),
                ) { Text(slot.labelRu) }
            }
        }

        ReadingField("Верхнее", state.systolic, Ranges.SYSTOLIC) { value -> vm.update { it.copy(systolic = value) } }
        ReadingField("Нижнее", state.diastolic, Ranges.DIASTOLIC) { value -> vm.update { it.copy(diastolic = value) } }
        ReadingField("Пульс", state.pulse, Ranges.PULSE) { value -> vm.update { it.copy(pulse = value) } }
        OutlinedTextField(
            value = state.note,
            onValueChange = { value -> vm.update { it.copy(note = value) } },
            label = { Text("Заметка") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        Button(onClick = { if (vm.save()) onClose() }, enabled = state.valid, modifier = Modifier.fillMaxWidth()) {
            Text("Сохранить")
        }
        TextButton(onClick = { confirm = true }) {
            Text("Удалить", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Удалить запись?") },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.delete(); onClose() }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ReadingField(label: String, value: String, range: IntRange, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) onChange(it) },
        label = { Text(label) },
        supportingText = { Text("${range.first}–${range.last}") },
        isError = value.isNotEmpty() && value.toIntOrNull() !in range,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
