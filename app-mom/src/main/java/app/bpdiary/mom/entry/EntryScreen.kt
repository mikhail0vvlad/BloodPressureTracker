package app.bpdiary.mom.entry

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import app.bpdiary.core.ui.emoji
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.ui.Format
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun EntryScreen(state: EntryState, vm: EntryViewModel, onOpenSettings: () -> Unit) {
    val openSettings by rememberUpdatedState(onOpenSettings)
    val wheelsScrolling = remember { mutableStateListOf(false, false, false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().pointerInput(vm) {
                detectTapGestures(onPress = {
                    when (withTimeoutOrNull(3_000) { tryAwaitRelease() }) {
                        true -> vm.cycleSlot()
                        null -> openSettings()
                        false -> Unit
                    }
                })
            }.semantics {
                onClick(label = "Сменить время суток") { vm.cycleSlot(); true }
            }.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50))
                    .padding(start = 22.dp, end = 30.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(state.slot.emoji, fontSize = 36.sp)
                Text(
                    state.slot.labelRu,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                Format.dayHeader(state.now),
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WheelPicker(Ranges.SYSTOLIC, state.reading.systolic, vm::setSystolic, "Верхнее", Modifier.weight(1f), unit = "мм рт. ст.") {
                wheelsScrolling[0] = it
            }
            WheelPicker(Ranges.DIASTOLIC, state.reading.diastolic, vm::setDiastolic, "Нижнее", Modifier.weight(1f), unit = "мм рт. ст.") {
                wheelsScrolling[1] = it
            }
            WheelPicker(Ranges.PULSE, state.reading.pulse, vm::setPulse, "Пульс", Modifier.weight(1f), unit = "уд/мин") {
                wheelsScrolling[2] = it
            }
        }
        if (state.localError) {
            Text(
                "Не получилось сохранить на телефоне. Попробуйте ещё раз.",
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(20.dp))
                    .padding(16.dp),
            )
        }
        Button(
            enabled = !state.busy && wheelsScrolling.none { it },
            onClick = vm::save,
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
            shape = RoundedCornerShape(30.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(12.dp))
            Text("Сохранить", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}
