package com.example.bptracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bptracker.data.model.BpCategory
import com.example.bptracker.data.model.PressureRecord

@Composable
fun BloodPressureTrendChart(
    records: List<PressureRecord>,
    modifier: Modifier = Modifier.fillMaxWidth().height(240.dp)
) {
    if (records.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("Нет данных для графика", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    // Sort chronologically for chart
    val sorted = records.sortedBy { "${it.date} ${it.time}" }.takeLast(15)

    val sysColor = Color(0xFFE53935) // Red
    val diaColor = Color(0xFF1E88E5) // Blue
    val gridColor = Color.LightGray.copy(alpha = 0.5f)
    val normalZoneColor = Color(0xFF4CAF50).copy(alpha = 0.1f)

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Динамика АД (последние ${sorted.size} изм.)", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendItem("САД (верхнее)", sysColor)
                    LegendItem("ДАД (нижнее)", diaColor)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Canvas(modifier = modifier) {
                val width = size.width
                val height = size.height

                val minY = 40f
                val maxY = 200f
                val rangeY = maxY - minY

                // Normal range shaded box (SYS 120-129, DIA 80-84)
                val normalSysTop = height - ((130f - minY) / rangeY * height)
                val normalSysBottom = height - ((120f - minY) / rangeY * height)
                drawRect(
                    color = normalZoneColor,
                    topLeft = Offset(0f, normalSysTop),
                    size = Size(width, normalSysBottom - normalSysTop)
                )

                // Grid lines (80, 120, 140, 180)
                val gridValues = listOf(60, 90, 120, 140, 180)
                gridValues.forEach { valY ->
                    val yPos = height - ((valY - minY) / rangeY * height)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, yPos),
                        end = Offset(width, yPos),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val stepX = if (sorted.size > 1) width / (sorted.size - 1) else width / 2

                val sysPath = Path()
                val diaPath = Path()

                sorted.forEachIndexed { index, rec ->
                    val x = if (sorted.size == 1) width / 2 else index * stepX
                    val sysY = height - ((rec.systolic.toFloat() - minY) / rangeY * height)
                    val diaY = height - ((rec.diastolic.toFloat() - minY) / rangeY * height)

                    if (index == 0) {
                        sysPath.moveTo(x, sysY)
                        diaPath.moveTo(x, diaY)
                    } else {
                        sysPath.lineTo(x, sysY)
                        diaPath.lineTo(x, diaY)
                    }

                    // Draw points
                    drawCircle(color = sysColor, radius = 5.dp.toPx(), center = Offset(x, sysY))
                    drawCircle(color = diaColor, radius = 5.dp.toPx(), center = Offset(x, diaY))
                }

                drawPath(path = sysPath, color = sysColor, style = Stroke(width = 3.dp.toPx()))
                drawPath(path = diaPath, color = diaColor, style = Stroke(width = 3.dp.toPx()))
            }
        }
    }
}

@Composable
fun CategoryDistributionPieChart(
    distribution: Map<BpCategory, Int>,
    modifier: Modifier = Modifier.fillMaxWidth().height(200.dp)
) {
    if (distribution.isEmpty()) return

    val total = distribution.values.sum().toFloat()

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Категории АД (распределение)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(modifier = Modifier.size(140.dp)) {
                    var startAngle = -90f
                    val outerRadius = size.minDimension / 2
                    val innerRadius = outerRadius * 0.55f

                    distribution.forEach { (cat, count) ->
                        val sweepAngle = (count / total) * 360f
                        drawArc(
                            color = Color(cat.colorHex),
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = true,
                            size = Size(outerRadius * 2, outerRadius * 2)
                        )
                        startAngle += sweepAngle
                    }

                    // Donut hole
                    drawCircle(
                        color = Color.White,
                        radius = innerRadius,
                        center = center
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    distribution.forEach { (cat, count) ->
                        val percent = ((count / total) * 100).toInt()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(Color(cat.colorHex), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${cat.titleRu}: $count ($percent%)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
