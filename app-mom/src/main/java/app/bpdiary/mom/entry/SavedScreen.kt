package app.bpdiary.mom.entry

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.ui.PersonIcon
import app.bpdiary.core.ui.personAccent
import app.bpdiary.core.ui.personContainer

@Composable
fun SavedScreen(measurement: Measurement, state: EntryState, onUndo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val pop = remember { Animatable(0.5f) }
    val undoLeft = remember(measurement.id) { Animatable(1f) }
    LaunchedEffect(measurement.id) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(measurement.id) {
        undoLeft.animateTo(0f, tween(durationMillis = 60_000, easing = LinearEasing))
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(184.dp).scale(pop.value).background(colors.primaryContainer, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(136.dp).shadow(6.dp, CircleShape).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(88.dp))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Записано", fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier.background(personContainer(measurement.person), RoundedCornerShape(50))
                    .padding(start = 14.dp, end = 22.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PersonIcon(measurement.person, size = 40.dp)
                Text(
                    measurement.person.labelRu,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = personAccent(measurement.person),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth()
                .shadow(2.dp, RoundedCornerShape(28.dp))
                .background(colors.surfaceContainerLowest, RoundedCornerShape(28.dp))
                .padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "${measurement.systolic} / ${measurement.diastolic}",
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Favorite, contentDescription = null, tint = HeartRed,
                    modifier = Modifier.padding(end = 8.dp).size(26.dp),
                )
                Text("пульс ${measurement.pulse}", fontSize = 26.sp, color = colors.onSurfaceVariant)
            }
        }
        if (state.localError) {
            Text("Не получилось отменить запись.", fontSize = 22.sp, color = colors.error, textAlign = TextAlign.Center)
        }
        if (state.undoAvailable) {
            Column(
                Modifier.fillMaxWidth(0.7f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    enabled = !state.busy,
                    onClick = onUndo,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.heightIn(min = 64.dp).fillMaxWidth(),
                ) { Text("Отменить", fontSize = 24.sp) }
                LinearProgressIndicator(
                    progress = { undoLeft.value },
                    modifier = Modifier.fillMaxWidth(0.6f).height(4.dp).clearAndSetSemantics {},
                    color = colors.primary.copy(alpha = 0.45f),
                    trackColor = colors.outlineVariant.copy(alpha = 0.4f),
                    drawStopIndicator = {},
                )
            }
        }
    }
}

private val HeartRed = Color(0xFFD9534F)
