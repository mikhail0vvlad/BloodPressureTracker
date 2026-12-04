package app.bpdiary.son.edit

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.SectionCard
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.Format
import app.bpdiary.core.ui.PersonSwitch
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun EditScreen(vm: EditViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var confirm by remember { mutableStateOf(false) }
    // Текст держим прямо в Compose: асинхронный StateFlow сбивает набор у клавиатур с подсказками.
    var note by rememberSaveable { mutableStateOf(state.note) }

    BpScreen("Правка замера", onBack = onClose) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard(title = "Чей замер") {
                PersonSwitch(state.person, onSelect = { person -> vm.update { it.copy(person = person) } })
            }
            SectionCard(title = "Когда") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = {
                        val date = state.date
                        DatePickerDialog(context, { _, year, month, day ->
                            vm.update { it.copy(date = LocalDate.of(year, month + 1, day)) }
                        }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(Format.date(state.date))
                    }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = {
                        val time = state.time
                        TimePickerDialog(context, { _, hour, minute ->
                            vm.update { it.copy(time = LocalTime.of(hour, minute)) }
                        }, time.hour, time.minute, true).show()
                    }) { Text(Format.time(state.time)) }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TimeSlot.entries.forEachIndexed { index, slot ->
                        SegmentedButton(
                            selected = slot == state.slot,
                            onClick = { vm.update { it.copy(slot = slot) } },
                            shape = SegmentedButtonDefaults.itemShape(index, TimeSlot.entries.size),
                        colors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent),
                        ) { Text(slot.labelRu) }
                    }
                }
            }
            SectionCard(title = "Показатели") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReadingField("Верхнее", state.systolic, Ranges.SYSTOLIC, Modifier.weight(1f)) { value ->
                        vm.update { it.copy(systolic = value) }
                    }
                    ReadingField("Нижнее", state.diastolic, Ranges.DIASTOLIC, Modifier.weight(1f)) { value ->
                        vm.update { it.copy(diastolic = value) }
                    }
                    ReadingField("Пульс", state.pulse, Ranges.PULSE, Modifier.weight(1f)) { value ->
                        vm.update { it.copy(pulse = value) }
                    }
                }
            }
            SectionCard(title = "Заметка") {
                OutlinedTextField(
                    value = note,
                    onValueChange = { value -> note = value; vm.update { it.copy(note = value) } },
                    placeholder = { Text("Например: после лекарства") },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
            Button(
                onClick = { if (vm.save()) onClose() },
                enabled = state.valid,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Сохранить", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = { confirm = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Удалить запись")
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text("Удалить запись?") },
            text = { Text("Запись пропадёт и у мамы, и из отчётов.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.delete(); onClose() }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ReadingField(label: String, value: String, range: IntRange, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) onChange(it) },
        label = { Text(label) },
        supportingText = { Text("${range.first}–${range.last}") },
        isError = value.isNotEmpty() && value.toIntOrNull() !in range,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    )
}
