package app.bpdiary.son.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.Measurement
import java.time.Instant
import java.time.ZoneId

@Composable
fun ListScreen(
    state: ListState,
    now: Instant,
    zone: ZoneId,
    onEdit: (Measurement) -> Unit,
    onReport: () -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Замеры", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onReport) { Text("Отчёт") }
                TextButton(onClick = onSettings) { Text("Настройки") }
            }
            if (!state.loading || state.measurements.isNotEmpty()) {
                Text(
                    ListFormat.lastEntryAgo(state.measurements.firstOrNull()?.takenAt, now),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (state.failed) {
                Text("Не получилось загрузить замеры.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onRetry) { Text("Повторить") }
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.measurements, key = Measurement::id) { measurement ->
                Card(onClick = { onEdit(measurement) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(ListFormat.whenTaken(measurement, zone), style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${measurement.systolic}/${measurement.diastolic}",
                                color = if (measurement.isElevated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("пульс ${measurement.pulse}", style = MaterialTheme.typography.bodyLarge)
                        }
                        if (measurement.note.isNotBlank()) {
                            Text(measurement.note, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
