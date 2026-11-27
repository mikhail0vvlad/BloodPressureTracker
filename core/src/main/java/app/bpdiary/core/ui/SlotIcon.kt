package app.bpdiary.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.TimeSlot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Рисованная иконка времени суток: восход, солнце или месяц. Декоративная, подпись рядом. */
@Composable
fun SlotIcon(slot: TimeSlot, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Canvas(modifier.size(size)) {
        when (slot) {
            TimeSlot.MORNING -> drawSunrise()
            TimeSlot.DAY -> drawSun()
            TimeSlot.EVENING -> drawMoon()
        }
    }
}

private val SunLight = Color(0xFFFFD45C)
private val SunDeep = Color(0xFFF5A524)
private val DawnLight = Color(0xFFFFC266)
private val DawnDeep = Color(0xFFF2753F)
private val MoonLight = Color(0xFFC3CCFF)
private val MoonDeep = Color(0xFF6F7FE3)

private fun DrawScope.ray(from: Float, to: Float, angleDeg: Float, origin: Offset, color: Color, width: Float) {
    val a = angleDeg * PI.toFloat() / 180f
    val dir = Offset(cos(a), sin(a))
    drawLine(color, origin + dir * from, origin + dir * to, strokeWidth = width, cap = StrokeCap.Round)
}

private fun DrawScope.drawSun() {
    val w = size.minDimension
    val c = center
    for (i in 0 until 8) ray(w * 0.34f, w * 0.46f, i * 45f, c, SunDeep, w * 0.08f)
    val r = w * 0.24f
    drawCircle(
        Brush.radialGradient(listOf(SunLight, SunDeep), center = c - Offset(r * 0.4f, r * 0.4f), radius = r * 1.7f),
        radius = r,
        center = c,
    )
}

private fun DrawScope.drawSunrise() {
    val w = size.width
    val h = size.height
    val horizon = h * 0.7f
    val c = Offset(w / 2f, horizon)
    val r = w * 0.3f
    clipRect(bottom = horizon) {
        drawCircle(
            Brush.radialGradient(listOf(DawnLight, DawnDeep), center = c - Offset(0f, r * 0.6f), radius = r * 1.5f),
            radius = r,
            center = c,
        )
    }
    for (angle in listOf(205f, 240f, 270f, 300f, 335f)) ray(r * 1.3f, r * 1.7f, angle, c, DawnDeep, w * 0.08f)
    drawLine(DawnDeep, Offset(w * 0.06f, horizon), Offset(w * 0.94f, horizon), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    drawLine(
        DawnDeep.copy(alpha = 0.55f), Offset(w * 0.28f, h * 0.87f), Offset(w * 0.72f, h * 0.87f),
        strokeWidth = w * 0.065f, cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMoon() {
    val w = size.minDimension
    val c = Offset(size.width * 0.46f, size.height * 0.54f)
    val disc = Path().apply { addOval(Rect(c, w * 0.38f)) }
    val bite = Path().apply { addOval(Rect(c + Offset(w * 0.22f, -w * 0.17f), w * 0.31f)) }
    val crescent = Path().apply { op(disc, bite, PathOperation.Difference) }
    drawPath(
        crescent,
        Brush.linearGradient(listOf(MoonLight, MoonDeep), start = Offset(0f, 0f), end = Offset(size.width, size.height)),
    )
    sparkle(Offset(size.width * 0.8f, size.height * 0.3f), w * 0.12f, MoonDeep)
    drawCircle(MoonDeep, radius = w * 0.04f, center = Offset(size.width * 0.64f, size.height * 0.12f))
}

/** Четырёхлучевая искорка. */
private fun DrawScope.sparkle(at: Offset, radius: Float, color: Color) {
    val k = radius * 0.22f
    val path = Path().apply {
        moveTo(at.x, at.y - radius)
        quadraticTo(at.x + k, at.y - k, at.x + radius, at.y)
        quadraticTo(at.x + k, at.y + k, at.x, at.y + radius)
        quadraticTo(at.x - k, at.y + k, at.x - radius, at.y)
        quadraticTo(at.x - k, at.y - k, at.x, at.y - radius)
        close()
    }
    drawPath(path, color)
}
