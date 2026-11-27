package app.bpdiary.mom.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Measurement

@Composable
fun SavedScreen(measurement: Measurement, state: EntryState, onUndo: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(116.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text("✓", fontSize = 70.sp, color = MaterialTheme.colorScheme.onPrimary)
        }
        Text("Записано", fontSize = 42.sp, fontWeight = FontWeight.Bold)
        Text(
            "${measurement.systolic} / ${measurement.diastolic}, пульс ${measurement.pulse}",
            textAlign = TextAlign.Center,
            fontSize = 25.sp,
        )
        if (state.localError) {
            Text("Не получилось отменить запись.", fontSize = 22.sp)
        }
        if (state.undoAvailable) {
            OutlinedButton(enabled = !state.busy, onClick = onUndo) { Text("Отменить", fontSize = 22.sp) }
        }
    }
}
