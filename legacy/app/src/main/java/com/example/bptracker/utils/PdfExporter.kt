package com.example.bptracker.utils

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.bptracker.data.model.PressureRecord
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    fun exportToPdf(context: Context, records: List<PressureRecord>): String? {
        if (records.isEmpty()) return null

        return try {
            val pdfDocument = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 page size
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val primaryPaint = Paint().apply {
                color = Color.rgb(2, 136, 209)
                textSize = 18f
                isFakeBoldText = true
            }

            val titlePaint = Paint().apply {
                color = Color.rgb(33, 33, 33)
                textSize = 14f
                isFakeBoldText = true
            }

            val bodyPaint = Paint().apply {
                color = Color.rgb(66, 66, 66)
                textSize = 10f
            }

            val headerTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 10f
                isFakeBoldText = true
            }

            val headerBgPaint = Paint().apply {
                color = Color.rgb(2, 136, 209)
            }

            val borderLinePaint = Paint().apply {
                color = Color.rgb(220, 220, 220)
                strokeWidth = 1f
            }

            val redAccentPaint = Paint().apply {
                color = Color.rgb(229, 57, 53)
                textSize = 10f
                isFakeBoldText = true
            }

            // Header Banner
            canvas.drawRect(35f, 35f, 560f, 75f, headerBgPaint)
            canvas.drawText("ОТЧЕТ ДЛЯ ЛЕЧАЩЕГО ВРАЧА", 45f, 60f, headerTextPaint.apply { textSize = 14f })

            // Subtitle
            val sorted = records.sortedBy { it.date }
            val startDate = sorted.firstOrNull()?.date ?: ""
            val endDate = sorted.lastOrNull()?.date ?: ""

            canvas.drawText("Дневник самоконтроля артериального давления", 35f, 95f, primaryPaint)
            canvas.drawText("Период наблюдений: с $startDate по $endDate  |  Всего замеров: ${records.size}", 35f, 112f, bodyPaint)

            // Medical Stats Summary Box
            val avgSys = records.map { it.systolic }.average().toInt()
            val avgDia = records.map { it.diastolic }.average().toInt()
            val avgPulse = records.map { it.pulse }.average().toInt()
            val maxSys = records.maxOf { it.systolic }
            val maxDia = records.maxOf { it.diastolic }

            val boxBgPaint = Paint().apply { color = Color.rgb(245, 247, 250) }
            canvas.drawRect(35f, 125f, 560f, 175f, boxBgPaint)

            canvas.drawText("СВОДКА ДЛЯ ВРАЧА:", 45f, 142f, titlePaint.apply { textSize = 11f })
            canvas.drawText("Среднее АД: $avgSys/$avgDia мм рт.ст.   |   Средний пульс: $avgPulse уд/мин", 45f, 160f, bodyPaint)
            canvas.drawText("Максимальное АД: $maxSys/$maxDia мм рт.ст.", 320f, 160f, redAccentPaint)

            // Table Header Y
            var startY = 190f
            val colX = floatArrayOf(35f, 115f, 185f, 265f, 335f, 435f, 560f)

            // Draw Table Header
            canvas.drawRect(35f, startY, 560f, startY + 22f, headerBgPaint)

            canvas.drawText("Дата", colX[0] + 5, startY + 15f, headerTextPaint)
            canvas.drawText("Время", colX[1] + 5, startY + 15f, headerTextPaint)
            canvas.drawText("АД (САД/ДАД)", colX[2] + 5, startY + 15f, headerTextPaint)
            canvas.drawText("Пульс", colX[3] + 5, startY + 15f, headerTextPaint)
            canvas.drawText("Категория", colX[4] + 5, startY + 15f, headerTextPaint)
            canvas.drawText("Комментарий / Препараты", colX[5] + 5, startY + 15f, headerTextPaint)

            startY += 22f

            records.forEachIndexed { index, record ->
                if (startY > 780f) {
                    pdfDocument.finishPage(page)
                    val newPageInfo = PdfDocument.PageInfo.Builder(595, 842, pdfDocument.pages.size + 1).create()
                    page = pdfDocument.startPage(newPageInfo)
                    canvas = page.canvas
                    startY = 40f

                    // Redraw Table Header on new page
                    canvas.drawRect(35f, startY, 560f, startY + 22f, headerBgPaint)
                    canvas.drawText("Дата", colX[0] + 5, startY + 15f, headerTextPaint)
                    canvas.drawText("Время", colX[1] + 5, startY + 15f, headerTextPaint)
                    canvas.drawText("АД (САД/ДАД)", colX[2] + 5, startY + 15f, headerTextPaint)
                    canvas.drawText("Пульс", colX[3] + 5, startY + 15f, headerTextPaint)
                    canvas.drawText("Категория", colX[4] + 5, startY + 15f, headerTextPaint)
                    canvas.drawText("Комментарий / Препараты", colX[5] + 5, startY + 15f, headerTextPaint)
                    startY += 22f
                }

                val rowBg = if (index % 2 == 0) Color.WHITE else Color.rgb(248, 249, 250)
                canvas.drawRect(35f, startY, 560f, startY + 20f, Paint().apply { color = rowBg })

                canvas.drawText(record.date, colX[0] + 5, startY + 14f, bodyPaint)
                canvas.drawText("${record.time} (${record.timeOfDay.labelRu})", colX[1] + 5, startY + 14f, bodyPaint)

                val valPaint = if (record.systolic >= 140 || record.diastolic >= 90) redAccentPaint else bodyPaint
                canvas.drawText("${record.systolic}/${record.diastolic}", colX[2] + 5, startY + 14f, valPaint)

                canvas.drawText("${record.pulse}", colX[3] + 5, startY + 14f, bodyPaint)
                
                val shortCat = if (record.category.titleRu.length > 14) record.category.titleRu.take(12) + ".." else record.category.titleRu
                canvas.drawText(shortCat, colX[4] + 5, startY + 14f, bodyPaint)

                val shortComment = if (record.comment.length > 22) record.comment.take(20) + "..." else record.comment
                canvas.drawText(shortComment, colX[5] + 5, startY + 14f, bodyPaint)

                canvas.drawLine(35f, startY + 20f, 560f, startY + 20f, borderLinePaint)
                startY += 20f
            }

            // Footer
            val footerText = "Москва — столица здоровья  |  Сформировано автоматически из приложения «Дневник АД»"
            canvas.drawText(footerText, 35f, 815f, Paint().apply { color = Color.GRAY; textSize = 8f })

            pdfDocument.finishPage(page)

            val exportDir = File(context.getExternalFilesDir(null), "reports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val file = File(exportDir, "ОТЧЕТ_ВРАЧУ_АД_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.close()

            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
