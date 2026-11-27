package app.bpdiary.mom.entry

import androidx.compose.foundation.gestures.detectTapGestures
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 24.dp),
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
        ) {
            Text(state.slot.labelRu, fontSize = 46.sp, fontWeight = FontWeight.Bold)
            Text(
                Format.dayHeader(state.now),
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WheelPicker(Ranges.SYSTOLIC, state.reading.systolic, vm::setSystolic, "Верхнее", Modifier.weight(1f)) {
                wheelsScrolling[0] = it
            }
            WheelPicker(Ranges.DIASTOLIC, state.reading.diastolic, vm::setDiastolic, "Нижнее", Modifier.weight(1f)) {
                wheelsScrolling[1] = it
            }
            WheelPicker(Ranges.PULSE, state.reading.pulse, vm::setPulse, "Пульс", Modifier.weight(1f)) {
                wheelsScrolling[2] = it
            }
        }
        if (state.localError) {
            Text("Не получилось сохранить на телефоне. Попробуйте ещё раз.", fontSize = 22.sp)
        }
        Button(
            enabled = !state.busy && wheelsScrolling.none { it },
            onClick = vm::save,
            modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
        ) {
            Text("Сохранить", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}
