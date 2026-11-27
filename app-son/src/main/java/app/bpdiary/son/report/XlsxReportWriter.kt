package app.bpdiary.son.report

import java.io.OutputStream
import java.io.Writer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxReportWriter {
    private const val SHEET_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val PACKAGE_RELS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val OFFICE_RELS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""

    private const val PLAIN = 0
    private const val TITLE = 1
    private const val LABEL = 2
    private const val HEADER = 3
    private const val BODY = 4
    private const val ELEVATED = 5
    private const val NOTE = 6
    private const val DATE = 7
    private const val TIME = 8
    private const val ELEVATED_SUMMARY = 9
    private const val FOOTER = 10

    private val headers = listOf("Дата", "Время суток", "Время", "Верхнее", "Нижнее", "Пульс", "Примечание")
    private val columns = listOf(21, 17, 14, 20, 15, 12, 38)
    private val excelEpoch = LocalDate.of(1899, 12, 31)
    private val excelLeapDayCutoff = LocalDate.of(1900, 3, 1)
    private val encodedLiteral = Regex("_x[0-9A-Fa-f]{4}_")

    fun write(report: Report, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.part("[Content_Types].xml", """
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>
            """)
            zip.part("_rels/.rels", """
                <Relationships xmlns="$PACKAGE_RELS">
                  <Relationship Id="rId1" Type="$OFFICE_RELS/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>
            """)
            zip.part("xl/workbook.xml", """
                <workbook xmlns="$SHEET_NS" xmlns:r="$OFFICE_RELS">
                  <bookViews><workbookView/></bookViews>
                  <sheets><sheet name="Дневник" sheetId="1" r:id="rId1"/></sheets>
                </workbook>
            """)
            zip.part("xl/_rels/workbook.xml.rels", """
                <Relationships xmlns="$PACKAGE_RELS">
                  <Relationship Id="rId1" Type="$OFFICE_RELS/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="$OFFICE_RELS/styles" Target="styles.xml"/>
                </Relationships>
            """)
            zip.part("xl/styles.xml", styles)
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sheet = zip.bufferedWriter(Charsets.UTF_8)
            writeSheet(sheet, report)
            sheet.flush()
            zip.closeEntry()
        }
    }

    private fun writeSheet(out: Writer, report: Report) {
        out.append(XML).append("""<worksheet xmlns="$SHEET_NS">""")
        out.append("""<sheetViews><sheetView showGridLines="0" workbookViewId="0"/></sheetViews>""")
        out.append("""<sheetFormatPr defaultRowHeight="19"/><cols>""")
        columns.forEachIndexed { index, width ->
            out.append("""<col min="${index + 1}" max="${index + 1}" width="$width" customWidth="1"/>""")
        }
        out.append("</cols><sheetData>")

        val merges = mutableListOf("A1:G1", "A2:G2", "A3:G3")
        out.row(1, height = 26) { string("A1", REPORT_TITLE, TITLE) }
        out.row(2) { string("A2", "Пациент: ${report.patientName.ifBlank { MISSING_VALUE }}") }
        out.row(3) { string("A3", report.periodLine()) }

        report.summary().chunked(2).forEachIndexed { index, (left, right) ->
            val number = 5 + index
            out.row(number) {
                string("A$number", left.label, LABEL)
                string("B$number", left.value, if (left.elevated) ELEVATED_SUMMARY else PLAIN)
                string("D$number", right.label, LABEL)
                string("E$number", right.value, if (right.elevated) ELEVATED_SUMMARY else PLAIN)
            }
            merges.add("B$number:C$number")
            merges.add("E$number:G$number")
        }

        out.row(9, height = 25) {
            headers.forEachIndexed { index, title -> string("${'A' + index}9", title, HEADER) }
        }
        var number = 10
        for (day in report.days) {
            val first = number
            day.rows.forEachIndexed { index, row ->
                val m = row.measurement
                val note = m?.note?.takeIf(String::isNotBlank) ?: MISSING_VALUE
                val noteLines = note.lineSequence().sumOf { (it.length / 32 + 1) }.coerceIn(1, 24)
                out.row(number, height = if (noteLines > 1) noteLines * 15 + 4 else null) {
                    if (index == 0) number("A$number", serial(day.date), DATE) else blank("A$number", DATE)
                    string("B$number", row.slot.labelRu, BODY)
                    if (m == null) {
                        for (col in 'C'..'F') string("$col$number", MISSING_VALUE, BODY)
                    } else {
                        val time = m.takenAt.atZone(report.zone).toLocalTime().toSecondOfDay() / 86_400.0
                        val pressureStyle = if (m.isElevated) ELEVATED else BODY
                        number("C$number", time, TIME)
                        number("D$number", m.systolic, pressureStyle)
                        number("E$number", m.diastolic, pressureStyle)
                        number("F$number", m.pulse, BODY)
                    }
                    string("G$number", note, NOTE)
                }
                number++
            }
            if (number - first > 1) merges.add("A$first:A${number - 1}")
        }
        out.row(number + 1) { string("A${number + 1}", ELEVATED_NOTE, FOOTER) }
        merges.add("A${number + 1}:G${number + 1}")

        out.append("""</sheetData><mergeCells count="${merges.size}">""")
        for (merge in merges) out.append("""<mergeCell ref="$merge"/>""")
        out.append("</mergeCells></worksheet>")
    }

    private fun serial(date: LocalDate): Long =
        ChronoUnit.DAYS.between(excelEpoch, date) + if (date >= excelLeapDayCutoff) 1 else 0

    private fun Writer.row(index: Int, height: Int? = null, body: Writer.() -> Unit) {
        append("""<row r="$index"""")
        if (height != null) append(""" ht="$height" customHeight="1"""")
        append(">")
        body()
        append("</row>")
    }

    private fun Writer.string(ref: String, text: String, style: Int = PLAIN) {
        append("""<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">""")
        append(escape(text)).append("</t></is></c>")
    }

    private fun Writer.number(ref: String, value: Number, style: Int) {
        append("""<c r="$ref" s="$style"><v>$value</v></c>""")
    }

    private fun Writer.blank(ref: String, style: Int) {
        append("""<c r="$ref" s="$style"/>""")
    }

    private fun escape(value: String): String = buildString {
        val text = encodedLiteral.replace(value.take(32_767)) { "_x005F_${it.value.drop(1)}" }
        var index = 0
        while (index < text.length) {
            val code = text.codePointAt(index)
            when (code) {
                '&'.code -> append("&amp;")
                '<'.code -> append("&lt;")
                '>'.code -> append("&gt;")
                '\r'.code -> append("&#13;")
                '\n'.code, '\t'.code, in 0x20..0xD7FF, in 0xE000..0xFFFD, in 0x10000..0x10FFFF -> appendCodePoint(code)
                else -> append('\uFFFD')
            }
            index += Character.charCount(code)
        }
    }

    private fun ZipOutputStream.part(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write((XML + content.trimIndent()).toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private val styles = """
        <styleSheet xmlns="$SHEET_NS">
          <numFmts count="2">
            <numFmt numFmtId="164" formatCode="dd.mm.yyyy"/>
            <numFmt numFmtId="165" formatCode="hh:mm"/>
          </numFmts>
          <fonts count="5">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFA52020"/><name val="Calibri"/></font>
            <font><b/><sz val="16"/><name val="Calibri"/></font>
            <font><sz val="10"/><color rgb="FF46525D"/><name val="Calibri"/></font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFF1F4F6"/><bgColor indexed="64"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border><left style="thin"/><right style="thin"/><top style="thin"/><bottom style="thin"/><diagonal/></border>
          </borders>
          <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
          <cellXfs count="11">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center" wrapText="1"/>
            </xf>
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="0" fontId="2" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1">
              <alignment vertical="center" wrapText="1"/>
            </xf>
            <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1">
              <alignment horizontal="center" vertical="center"/>
            </xf>
            <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1"/>
          </cellXfs>
          <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
        </styleSheet>
    """
}
