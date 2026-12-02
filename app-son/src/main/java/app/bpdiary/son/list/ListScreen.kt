package app.bpdiary.son.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.Format
import app.bpdiary.core.ui.PersonIcon
import app.bpdiary.core.ui.SlotIcon
import app.bpdiary.core.ui.personAccent
import app.bpdiary.core.ui.personContainer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val HeartRed = Color(0xFFD9534F)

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
    val today = now.atZone(zone).toLocalDate()
    val days = remember(state.measurements, zone) {
        state.measurements.groupBy { it.takenAt.atZone(zone).toLocalDate() }.toList()
    }
    BpScreen(
        title = "Дневник давления",
        onBack = null,
        actions = {
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Настройки") }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onReport,
                icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                text = { Text("Отчёт для врача") },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.failed) {
                    item(key = "failed") { FailedCard(onRetry) }
                }
                if (state.measurements.isNotEmpty()) {
                    item(key = "status") { StatusCard(Modifier.animateItem(), state.measurements.first().takenAt, now, state.measurements.size) }
                } else if (!state.loading && !state.failed) {
                    item(key = "empty") { EmptyState() }
                }
                days.forEach { (day, measurements) ->
                    item(key = "day-$day") { DayHeader(day, today, Modifier.animateItem()) }
                    items(measurements, key = Measurement::id) { measurement ->
                        MeasurementCard(measurement, zone, Modifier.animateItem()) { onEdit(measurement) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(modifier: Modifier, last: Instant, now: Instant, total: Int) {
    val stale = Duration.between(last, now).toHours() >= 24
    val colors = MaterialTheme.colorScheme
    val container = if (stale) colors.errorContainer else colors.tertiaryContainer
    val content = if (stale) colors.onErrorContainer else colors.onTertiaryContainer
    Row(
        modifier.fillMaxWidth().background(container, MaterialTheme.shapes.large).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (stale) Icons.Filled.Warning else Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(28.dp),
        )
        Column {
            Text(ListFormat.lastEntryAgo(last, now), style = MaterialTheme.typography.titleMedium, color = content)
            Text(
                if (stale) "Похоже, мама давно не записывала — или нет связи" else "Всего замеров: $total",
                style = MaterialTheme.typography.bodyMedium,
                color = content.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun FailedCard(onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.errorContainer, MaterialTheme.shapes.large).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.onErrorContainer)
        Text("Не получилось загрузить замеры.", Modifier.weight(1f), color = colors.onErrorContainer)
        FilledTonalButton(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(top = 72.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = HeartRed, modifier = Modifier.size(44.dp))
        }
        Text("Записей пока нет", style = MaterialTheme.typography.titleLarge)
        Text(
            "Замеры с маминого телефона появятся здесь сразу после сохранения.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DayHeader(day: LocalDate, today: LocalDate, modifier: Modifier) {
    val title = when (day) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> Format.dayTitle(day)
    }
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 6.dp, top = 12.dp),
    )
}

@Composable
private fun MeasurementCard(measurement: Measurement, zone: ZoneId, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val time = Format.time(measurement.takenAt.atZone(zone).toLocalTime())
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp)) {
                Box(
                    Modifier.size(48.dp).background(colors.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    SlotIcon(measurement.slot, size = 30.dp)
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).size(26.dp)
                        .background(colors.surfaceContainerLowest, CircleShape).padding(2.dp)
                        .background(personContainer(measurement.person), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    PersonIcon(measurement.person, size = 20.dp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = personAccent(measurement.person), fontWeight = FontWeight.Bold)) {
                            append(measurement.person.labelRu)
                        }
                        append(" · ${measurement.slot.labelRu} · $time")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${measurement.systolic}/${measurement.diastolic}",
                        color = if (measurement.isElevated) colors.error else colors.onSurface,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (measurement.isElevated) {
                        Text(
                            "повышено",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onErrorContainer,
                            modifier = Modifier.background(colors.errorContainer, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                if (measurement.note.isNotBlank()) {
                    Text(
                        measurement.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Favorite, contentDescription = "пульс", tint = HeartRed, modifier = Modifier.size(18.dp))
                Text("${measurement.pulse}", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
