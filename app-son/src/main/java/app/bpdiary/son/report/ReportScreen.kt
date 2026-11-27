package app.bpdiary.son.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.bpdiary.core.ui.Format
import app.bpdiary.son.list.ListState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private enum class PeriodChoice(val label: String) {
    WEEK("Неделя"), MONTH("Месяц"), CUSTOM("Свои даты"),
}

@Composable
fun ReportScreen(
    state: ListState,
    patientName: String?,
    zone: ZoneId,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    today: LocalDate = LocalDate.now(zone),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by rememberSaveable { mutableStateOf(PeriodChoice.WEEK) }
    var format by rememberSaveable { mutableStateOf(ReportFileFormat.PDF) }
    var customStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    var choosingDates by rememberSaveable { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val week = ReportPeriod.week(today)
    val custom = customStart?.let { start ->
        customEnd?.let { end -> ReportPeriod(pickerDate(start), pickerDate(end)) }
    }
    val period = when (choice) {
        PeriodChoice.WEEK -> week
        PeriodChoice.MONTH -> ReportPeriod.month(today)
        PeriodChoice.CUSTOM -> custom ?: week
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose) { Text("Назад") }
        Text("Отчёт", style = MaterialTheme.typography.headlineMedium)
        Text("Период", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PeriodChoice.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = choice == option,
                    onClick = {
                        if (option == PeriodChoice.CUSTOM) choosingDates = true else choice = option
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, PeriodChoice.entries.size),
                    enabled = !writing,
                ) { Text(option.label, maxLines = 1) }
            }
        }
        Text("${Format.date(period.from)} — ${Format.date(period.to)}")
        Text("Формат", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ReportFileFormat.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = format == option,
                    onClick = { format = option },
                    shape = SegmentedButtonDefaults.itemShape(index, ReportFileFormat.entries.size),
                    enabled = !writing,
                ) { Text(option.label) }
            }
        }
        if (patientName?.isBlank() == true) {
            TextButton(onClick = onOpenSettings, enabled = !writing) { Text("Укажите ФИО в настройках") }
        }
        if (state.failed && state.measurements.isEmpty()) {
            Text("Не получилось загрузить замеры. Вернитесь к списку и повторите загрузку.")
        }
        if (failed) {
            Text("Не получилось сформировать или открыть отчёт.", color = MaterialTheme.colorScheme.error)
        }
        Button(
            enabled = !writing && patientName != null && (!state.loading || state.measurements.isNotEmpty()) &&
                (!state.failed || state.measurements.isNotEmpty()),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val selection = format
                writing = true
                failed = false
                scope.launch {
                    try {
                        val file = withContext(Dispatchers.IO) {
                            val report = buildReport(state.measurements, period, zone, patientName.orEmpty())
                            ReportSharer.createFile(context, report, selection)
                        }
                        ReportSharer.share(context, file, selection.mime)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        writing = false
                    }
                }
            },
        ) { Text(if (writing) "Формируем отчёт…" else "Сформировать и отправить") }
    }
    if (choosingDates) {
        ReportDateDialog(period, onDismiss = { choosingDates = false }) { from, to ->
            customStart = from
            customEnd = to
            choice = PeriodChoice.CUSTOM
            choosingDates = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDateDialog(period: ReportPeriod, onDismiss: () -> Unit, onSelect: (Long, Long) -> Unit) {
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = pickerMillis(period.from),
        initialSelectedEndDateMillis = pickerMillis(period.to),
    )
    Dialog(onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onDismiss) { Text("Отмена") }
                    TextButton(
                        enabled = picker.selectedStartDateMillis != null && picker.selectedEndDateMillis != null,
                        onClick = {
                            val from = picker.selectedStartDateMillis
                            val to = picker.selectedEndDateMillis
                            if (from != null && to != null) onSelect(from, to)
                        },
                    ) { Text("Применить") }
                }
                DateRangePicker(state = picker, modifier = Modifier.weight(1f), showModeToggle = true)
            }
        }
    }
}

private fun pickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun pickerDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
