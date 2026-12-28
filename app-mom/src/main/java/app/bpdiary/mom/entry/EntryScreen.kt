package app.bpdiary.mom.entry

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import app.bpdiary.core.ui.PersonSwitch
import app.bpdiary.core.ui.SlotIcon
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.ui.Format
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun EntryScreen(state: EntryState, vm: EntryViewModel, onOpenSettings: () -> Unit) {
    val openSettings by rememberUpdatedState(onOpenSettings)
    val wheelsScrolling = remember(state.person) { mutableStateListOf(false, false, false) }
    val haptics = LocalHapticFeedback.current
    val saveInteraction = remember { MutableInteractionSource() }
    val savePressed by saveInteraction.collectIsPressedAsState()
    val saveScale by animateFloatAsState(if (savePressed) 0.96f else 1f, label = "saveScale")
    EntryColumn {
        Column(
            Modifier.fillMaxWidth().pointerInput(vm) {
                detectTapGestures(onPress = {
                    when (withTimeoutOrNull(3_000) { tryAwaitRelease() }) {
                        true -> {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        vm.cycleSlot()
                    }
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
                AnimatedContent(
                    targetState = state.slot,
                    transitionSpec = {
                        (slideInVertically(tween(280)) { it / 2 } + fadeIn(tween(280))) togetherWith
                            (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(160))) using
                            SizeTransform(clip = false)
                    },
                    label = "slot",
                ) { slot ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SlotIcon(slot, size = 46.dp)
                        Text(
                            slot.labelRu,
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            Text(
                Format.dayHeader(state.now),
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        PersonSwitch(
            selected = state.person,
            onSelect = vm::selectPerson,
            enabled = !state.busy,
            height = 76.dp,
            iconSize = 46.dp,
            fontSize = 28.sp,
            modifier = Modifier.padding(top = 8.dp).pointerInput(vm, state.busy, rtl) {
                if (state.busy) return@pointerInput
                // Обычный тап обрабатывает selectable. Здесь остаются край плашки и
                // перетягивание между половинами. Прокрутка экрана отменяет жест.
                awaitEachGesture {
                    // До дочерних кнопок DOWN может забрать прокрутка, которая ещё не остановилась.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val stoppedScroll = down.isConsumed
                    awaitPointerEvent(PointerEventPass.Final)
                    val up = if (stoppedScroll) {
                        awaitTapAfterScroll(down)
                    } else {
                        waitForUpOrCancellation()
                    } ?: return@awaitEachGesture
                    if (up.id != down.id || up.position.x !in 0f..size.width.toFloat() ||
                        up.position.y !in 0f..size.height.toFloat()
                    ) return@awaitEachGesture
                    val right = up.position.x >= size.width / 2f
                    val target = if (right != rtl) Person.FATHER else Person.MOTHER
                    if (target != vm.state.value.person) {
                        up.consume()
                        vm.selectPerson(target)
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                }
            },
        )
        // Останавливаем инерцию при смене человека. До перерисовки старый
        // барабан ещё может прислать последнее значение, его отбрасываем.
        key(state.person) {
            fun forPerson(update: (Int) -> Unit): (Int) -> Unit = { value ->
                if (vm.state.value.person == state.person) update(value)
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WheelPicker(
                    Ranges.SYSTOLIC, state.reading.systolic, forPerson(vm::setSystolic),
                    "Верхнее", Modifier.weight(1f), unit = "мм рт. ст.",
                ) {
                    wheelsScrolling[0] = it
                }
                WheelPicker(
                    Ranges.DIASTOLIC, state.reading.diastolic, forPerson(vm::setDiastolic),
                    "Нижнее", Modifier.weight(1f), unit = "мм рт. ст.",
                ) {
                    wheelsScrolling[1] = it
                }
                WheelPicker(
                    Ranges.PULSE, state.reading.pulse, forPerson(vm::setPulse),
                    "Пульс", Modifier.weight(1f), unit = "уд/мин",
                ) {
                    wheelsScrolling[2] = it
                }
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
            interactionSource = saveInteraction,
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).scale(saveScale),
            shape = RoundedCornerShape(30.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(12.dp))
            Text("Сохранить", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// При остановке инерции форма потребляет даже микросдвиг. Разрешаем только короткое
// перемещение одного пальца в той же половине. Отменённое касание не выбирает человека.
private suspend fun AwaitPointerEventScope.awaitTapAfterScroll(down: PointerInputChange): PointerInputChange? {
    var displacement = Offset.Zero
    val right = down.position.x >= size.width / 2f
    while (true) {
        val change = awaitPointerEvent().changes.singleOrNull() ?: return null
        if (change.id != down.id || (change.position.x >= size.width / 2f) != right) return null
        displacement += change.positionChangeIgnoreConsumed()
        if (displacement.getDistance() > viewConfiguration.touchSlop) return null
        if (!change.pressed) return change.takeIf { it.changedToUp() }
    }
}

@Composable
private fun EntryColumn(content: @Composable () -> Unit) {
    // На небольшом экране лёгкое движение пальца не должно отменять нажатие.
    // Меняем порог прокрутки только у внешней колонки, сами барабаны не трогаем.
    val original = LocalViewConfiguration.current
    val threshold = with(LocalDensity.current) { 16.dp.toPx() }
    val scrolling = remember(original, threshold) {
        object : ViewConfiguration by original {
            override val touchSlop = maxOf(original.touchSlop, threshold)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides scrolling) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CompositionLocalProvider(LocalViewConfiguration provides original, content = content)
        }
    }
}
