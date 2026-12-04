package app.bpdiary.son.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.SectionCard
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.bpdiary.core.model.Person
import app.bpdiary.core.ui.Format
import app.bpdiary.core.ui.PersonIcon
import app.bpdiary.core.ui.PersonSwitch
import app.bpdiary.son.list.ListState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    patientNames: Map<Person, String>?,
    person: Person,
    onPersonChange: (Person) -> Unit,
    zone: ZoneId,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    today: LocalDate = LocalDate.now(zone),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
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

    val patientName = patientNames?.getValue(person)
    val inPeriod = state.measurements.count {
        it.person == person && it.takenAt.atZone(zone).toLocalDate() in period.from..period.to
    }
    BpScreen("Отчёт для врача", onBack = onClose) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard(title = "Чей отчёт") {
                PersonSwitch(person, onSelect = onPersonChange, enabled = !writing)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    PersonIcon(person, size = 26.dp)
                    Text(
                        patientName?.takeIf { it.isNotBlank() } ?: "ФИО не указано",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (patientName.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenSettings, enabled = !writing) {
                        Text(if (patientName.isNullOrBlank()) "Указать" else "Изменить")
                    }
                }
            }
            SectionCard(title = "Период") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    PeriodChoice.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = choice == option,
                            onClick = {
                                if (option == PeriodChoice.CUSTOM) choosingDates = true else choice = option
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, PeriodChoice.entries.size),
                            colors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent),
                            enabled = !writing,
                        ) { Text(option.label, maxLines = 1) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("${Format.date(period.from)} — ${Format.date(period.to)}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Замеров за период: $inPeriod",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            SectionCard(title = "Формат") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ReportFileFormat.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = format == option,
                            onClick = { format = option },
                            shape = SegmentedButtonDefaults.itemShape(index, ReportFileFormat.entries.size),
                            colors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent),
                            enabled = !writing,
                        ) { Text(option.label) }
                    }
                }
            }
            if (state.failed && state.measurements.isEmpty()) {
                Text(
                    "Не получилось загрузить замеры. Вернитесь к списку и повторите загрузку.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (failed) {
                Text("Не получилось сформировать или открыть отчёт.", color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = !writing && patientName != null && (!state.loading || state.measurements.isNotEmpty()) &&
                    (!state.failed || state.measurements.isNotEmpty()),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                onClick = click@{
                    // Кнопка выключается только после перерисовки: нажатие в тот же кадр отсекаем здесь.
                    if (writing) return@click
                    val selection = format
                    val reportPerson = person
                    writing = true
                    failed = false
                    scope.launch {
                        try {
                            val file = withContext(Dispatchers.IO) {
                                val report = buildReport(state.measurements, period, zone, patientName.orEmpty(), reportPerson)
                                ReportSharer.createFile(context, report, selection)
                            }
                            ReportSharer.share(context, file, selection.mime)
                            awaitShareSheet(lifecycle)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            writing = false
                        }
                    }
                },
            ) {
                if (writing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Формируем отчёт…", style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Сформировать и отправить", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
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

/**
 * Окно «Поделиться» открывается с задержкой в несколько сотен миллисекунд, а отчёт готов быстрее.
 * Если включить кнопку сразу, второе нажатие в этот промежуток отправит отчёт ещё раз.
 * Поэтому ждём, пока окно откроется (экран уйдёт с переднего плана) и пользователь вернётся.
 */
private suspend fun awaitShareSheet(lifecycle: Lifecycle) {
    val opened = withTimeoutOrNull(3_000) {
        lifecycle.currentStateFlow.first { !it.isAtLeast(Lifecycle.State.RESUMED) }
    }
    if (opened != null) lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
}

private fun pickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun pickerDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
