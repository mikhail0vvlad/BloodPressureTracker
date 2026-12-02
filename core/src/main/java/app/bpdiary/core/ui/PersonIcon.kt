package app.bpdiary.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.Person

private class PersonPalette(val hair: Color, val face: Color, val light: Color, val deep: Color)

private val MotherPalette = PersonPalette(
    hair = Color(0xFF8E2450), face = Color(0xFFF2A0BC), light = Color(0xFFF07FA6), deep = Color(0xFFC2185B),
)
private val FatherPalette = PersonPalette(
    hair = Color(0xFF173E6E), face = Color(0xFF9CC2EE), light = Color(0xFF6FA4E0), deep = Color(0xFF2A62A8),
)

private fun Person.palette() = when (this) {
    Person.MOTHER -> MotherPalette
    Person.FATHER -> FatherPalette
}

/** Цвет подписи человека: розовый у мамы, синий у папы. В тёмной теме светлее. */
@Composable
fun personAccent(person: Person): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (person) {
        Person.MOTHER -> if (dark) Color(0xFFF7A1C0) else Color(0xFFAD1457)
        Person.FATHER -> if (dark) Color(0xFF9FC4F2) else Color(0xFF1F5596)
    }
}

/** Мягкий фон под выбранного человека. */
@Composable
fun personContainer(person: Person): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (person) {
        Person.MOTHER -> if (dark) Color(0xFF4A1F30) else Color(0xFFFCE4EC)
        Person.FATHER -> if (dark) Color(0xFF1B314D) else Color(0xFFE1ECF9)
    }
}

/** Рисованный портрет: женщина с длинными волосами или мужчина с короткой стрижкой. Декоративный. */
@Composable
fun PersonIcon(person: Person, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Canvas(modifier.size(size)) {
        when (person) {
            Person.MOTHER -> drawWoman(person.palette())
            Person.FATHER -> drawMan(person.palette())
        }
    }
}

private fun DrawScope.drawWoman(p: PersonPalette) {
    val w = size.minDimension
    val head = Offset(w * 0.5f, w * 0.33f)
    val r = w * 0.16f
    // Платье: узкие плечи, расширяется книзу.
    val dress = Path().apply {
        moveTo(w * 0.36f, w * 0.63f)
        quadraticTo(w * 0.5f, w * 0.58f, w * 0.64f, w * 0.63f)
        quadraticTo(w * 0.74f, w * 0.67f, w * 0.78f, w * 0.79f)
        lineTo(w * 0.85f, w)
        lineTo(w * 0.15f, w)
        lineTo(w * 0.22f, w * 0.79f)
        quadraticTo(w * 0.26f, w * 0.67f, w * 0.36f, w * 0.63f)
        close()
    }
    drawPath(dress, Brush.verticalGradient(listOf(p.light, p.deep), startY = w * 0.58f, endY = w))
    // Длинные волосы: пышная макушка и две пряди, которые ложатся на плечи.
    drawCircle(p.hair, radius = r * 1.22f, center = head - Offset(0f, r * 0.05f))
    for (side in listOf(-1f, 1f)) {
        val inner = head.x + side * r * 0.45f
        val outer = head.x + side * r * 1.3f
        drawRoundRect(
            p.hair,
            topLeft = Offset(minOf(inner, outer), head.y),
            size = Size(r * 0.85f, r * 2.05f),
            cornerRadius = CornerRadius(r * 0.42f, r * 0.42f),
        )
    }
    drawHead(p, head, r)
}

private fun DrawScope.drawMan(p: PersonPalette) {
    val w = size.minDimension
    val head = Offset(w * 0.5f, w * 0.32f)
    val r = w * 0.17f
    // Широкие плечи, скруглены только сверху.
    val shoulders = Path().apply {
        val corner = CornerRadius(w * 0.24f, w * 0.24f)
        addRoundRect(
            RoundRect(
                Rect(Offset(w * 0.14f, w * 0.6f), Offset(w * 0.86f, w)),
                topLeft = corner, topRight = corner, bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero,
            ),
        )
    }
    drawPath(shoulders, Brush.verticalGradient(listOf(p.light, p.deep), startY = w * 0.58f, endY = w))
    // Воротник.
    val collar = Path().apply {
        moveTo(w * 0.4f, w * 0.6f)
        lineTo(w * 0.5f, w * 0.73f)
        lineTo(w * 0.6f, w * 0.6f)
        close()
    }
    drawPath(collar, p.face)
    drawHead(p, head, r)
}

/** Голова: макушка волос и лицо, чуть смещённое вниз, чтобы волосы читались шапочкой. */
private fun DrawScope.drawHead(p: PersonPalette, center: Offset, r: Float) {
    drawCircle(p.hair, radius = r * 1.06f, center = center - Offset(0f, r * 0.1f))
    drawCircle(p.face, radius = r * 0.9f, center = center + Offset(0f, r * 0.12f))
}

/**
 * Переключатель «Мама / Папа» с плашкой, которая переезжает под выбранного человека.
 */
@Composable
fun PersonSwitch(
    selected: Person,
    onSelect: (Person) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    iconSize: Dp = 30.dp,
    fontSize: TextUnit = 18.sp,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(height).background(colors.surfaceContainerHighest, shape).padding(5.dp),
    ) {
        val half = maxWidth / 2
        val offset by animateDpAsState(
            if (selected == Person.MOTHER) 0.dp else half,
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "personIndicator",
        )
        val indicator by animateColorAsState(personContainer(selected), label = "personIndicatorColor")
        Box(
            Modifier.offset(x = offset).width(half).fillMaxHeight()
                .shadow(3.dp, shape)
                .background(colors.surfaceContainerLowest, shape)
                .background(indicator.copy(alpha = 0.85f), shape),
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
            Person.entries.forEach { person ->
                val isSelected = person == selected
                val textColor by animateColorAsState(
                    if (isSelected) personAccent(person) else colors.onSurfaceVariant,
                    label = "personText",
                )
                Row(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!isSelected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(person)
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PersonIcon(person, Modifier.alpha(if (isSelected) 1f else 0.55f), size = iconSize)
                    Text(
                        person.labelRu,
                        fontSize = fontSize,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                    )
                }
            }
        }
    }
}
