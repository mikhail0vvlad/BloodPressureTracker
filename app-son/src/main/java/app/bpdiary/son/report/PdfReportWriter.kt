package app.bpdiary.son.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.withTranslation
import app.bpdiary.core.ui.Format
import java.io.OutputStream

object PdfReportWriter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val WIDTH = PAGE_WIDTH - 2 * MARGIN
    private const val FIRST_TABLE_TOP = 165f
    private const val LATER_TABLE_TOP = 36f
    private const val TABLE_BOTTOM = 780f
    private const val HEADER_HEIGHT = 24f
    private const val ROW_HEIGHT = 24f
    private const val RED = 0xFFA52020.toInt()
    private const val MUTED = 0xFF46525D.toInt()
    private const val FILL = 0xFFF1F4F6.toInt()
    private const val ZEBRA = 0xFFF8FAFB.toInt()
    private const val FAINT = 0xFFA3ABB3.toInt()

    private val headers = listOf("Дата", "Время суток", "Время", "АД, мм рт. ст.", "Пульс", "Примечание")
    private val edges = floatArrayOf(0f, .17f, .31f, .42f, .59f, .70f, 1f)
        .map { MARGIN + it * WIDTH }

    fun write(report: Report, out: OutputStream) {
        val first = capacity(FIRST_TABLE_TOP)
        val later = capacity(LATER_TABLE_TOP)
        val layout = paginate(report.days.map { it.rows.size }, first, later)
        val pages = expandLargeDays(layout, report.days, first, later)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, days ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
                try {
                    PageDrawer(page.canvas).draw(report, days, index, pages.size)
                } finally {
                    document.finishPage(page)
                }
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun capacity(top: Float): Int = ((TABLE_BOTTOM - top - HEADER_HEIGHT) / ROW_HEIGHT).toInt()

    private fun expandLargeDays(
        layout: List<List<Int>>,
        days: List<ReportDay>,
        first: Int,
        later: Int,
    ): List<List<ReportDay>> = buildList {
        for (indexes in layout) {
            val pageDays = indexes.map(days::get)
            val day = pageDays.singleOrNull()
            var capacity = if (isEmpty()) first else later
            if (day == null || day.rows.size <= capacity) {
                add(pageDays)
            } else {
                var start = 0
                while (start < day.rows.size) {
                    val end = minOf(day.rows.size, start + capacity)
                    add(listOf(day.copy(rows = day.rows.subList(start, end))))
                    start = end
                    capacity = later
                }
            }
        }
    }

    private class PageDrawer(private val canvas: Canvas) {
        private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val lines = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF282D32.toInt()
            strokeWidth = .45f
            style = Paint.Style.STROKE
        }
        private val fill = Paint().apply { color = FILL }
        private val zebra = Paint().apply { color = ZEBRA }

        fun draw(report: Report, days: List<ReportDay>, index: Int, total: Int) {
            val top = if (index == 0) {
                header(report)
                FIRST_TABLE_TOP
            } else LATER_TABLE_TOP
            table(report, days, top)
            text(ELEVATED_NOTE, MARGIN, 799f, 9f, color = MUTED, align = Paint.Align.LEFT)
            text("стр. ${index + 1} из $total", PAGE_WIDTH - MARGIN, 799f, 9f, color = MUTED, align = Paint.Align.RIGHT)
        }

        private fun header(report: Report) {
            text(REPORT_TITLE, PAGE_WIDTH / 2f, 43f, 16f, bold = true)
            if (report.patientName.isNotBlank()) {
                text("Пациент: ${report.patientName}", PAGE_WIDTH / 2f, 63f, 11f, maxWidth = WIDTH)
            }
            val periodY = if (report.patientName.isBlank()) 65f else 78f
            text(report.periodLine(), PAGE_WIDTH / 2f, periodY, 11f)

            val gap = 5f
            val width = (WIDTH - 2 * gap) / 3f
            report.summary().forEachIndexed { index, cell ->
                val left = MARGIN + (index % 3) * (width + gap)
                val top = 90f + (index / 3) * 34f
                canvas.drawRect(left, top, left + width, top + 30f, fill)
                text(cell.label, left + 8f, top + 8.5f, 9f, color = MUTED, align = Paint.Align.LEFT)
                text(
                    cell.value, left + 8f, top + 21f, 11f,
                    bold = true, color = if (cell.elevated) RED else Color.BLACK,
                    align = Paint.Align.LEFT,
                )
            }
        }

        private fun table(report: Report, days: List<ReportDay>, top: Float) {
            canvas.drawRect(edges.first(), top, edges.last(), top + HEADER_HEIGHT, fill)
            headers.forEachIndexed { column, header ->
                border(column, top, top + HEADER_HEIGHT)
                text(header, midpoint(column), top + HEADER_HEIGHT / 2, 10f, bold = true)
            }

            var y = top + HEADER_HEIGHT
            for (day in days) {
                val end = y + ROW_HEIGHT * day.rows.size
                // Чередующаяся подложка помогает глазу держать день целиком.
                if (day.date.toEpochDay() % 2 == 0L) canvas.drawRect(edges.first(), y, edges.last(), end, zebra)
                border(0, y, end)
                text(Format.reportDay(day.date), midpoint(0), (y + end) / 2, 10f)
                for (row in day.rows) {
                    val m = row.measurement
                    val time = m?.let { Format.time(it.takenAt.atZone(report.zone).toLocalTime()) } ?: MISSING_VALUE
                    val pressure = m?.let { "${it.systolic}/${it.diastolic}" } ?: MISSING_VALUE
                    val pulse = m?.pulse?.toString() ?: MISSING_VALUE
                    for (column in 1..5) border(column, y, y + ROW_HEIGHT)
                    val center = y + ROW_HEIGHT / 2
                    // Пустые слоты приглушены, чтобы настоящие замеры читались сразу.
                    val ink = if (m == null) FAINT else Color.BLACK
                    text(row.slot.labelRu, midpoint(1), center, 10f, color = ink)
                    text(time, midpoint(2), center, 10f, color = ink)
                    text(pressure, midpoint(3), center, 10f, m?.isElevated == true, if (m?.isElevated == true) RED else ink)
                    text(pulse, midpoint(4), center, 10f, color = ink)
                    val note = m?.note?.takeIf(String::isNotBlank)
                    drawNote(note ?: MISSING_VALUE, edges[5] + 5f, center, (edges[6] - edges[5] - 10f).toInt(), if (note == null) FAINT else Color.BLACK)
                    y += ROW_HEIGHT
                }
            }
        }

        private fun border(column: Int, top: Float, bottom: Float) {
            canvas.drawRect(edges[column], top, edges[column + 1], bottom, lines)
        }

        private fun midpoint(column: Int) = (edges[column] + edges[column + 1]) / 2

        private fun drawNote(note: String, left: Float, center: Float, width: Int, color: Int) {
            font(9f, false, color, Paint.Align.LEFT)
            val layout = StaticLayout.Builder.obtain(note, 0, note.length, paint, width)
                .setIncludePad(false).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build()
            canvas.withTranslation(left, center - layout.height / 2f) { layout.draw(this) }
        }

        private fun text(
            value: String,
            x: Float,
            center: Float,
            size: Float,
            bold: Boolean = false,
            color: Int = Color.BLACK,
            align: Paint.Align = Paint.Align.CENTER,
            maxWidth: Float? = null,
        ) {
            font(size, bold, color, align)
            val line = if (maxWidth == null) value else TextUtils.ellipsize(value, paint, maxWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(line, x, center - (paint.ascent() + paint.descent()) / 2f, paint)
        }

        private fun font(size: Float, bold: Boolean, color: Int, align: Paint.Align) {
            paint.textSize = size
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.textAlign = align
            paint.color = color
        }
    }
}
