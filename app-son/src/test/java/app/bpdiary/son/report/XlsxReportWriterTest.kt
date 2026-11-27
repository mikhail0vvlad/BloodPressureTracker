package app.bpdiary.son.report

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class XlsxReportWriterTest {
    private val day = LocalDate.of(2026, 11, 27)
    private val zone = ZoneId.of("Europe/Moscow")
    private val reading = Measurement("a", 135, 90, 72, day.atTime(8, 14).atZone(zone).toInstant(), TimeSlot.MORNING, "a<b & c")
    private val report = buildReport(listOf(reading), ReportPeriod(day, day), zone, "Иванова М. П.")

    @Test fun hasAllParts() {
        val expected = setOf(
            "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels",
            "xl/styles.xml", "xl/worksheets/sheet1.xml",
        )
        val parts = unpack(report)
        assertEquals(expected, parts.keys)
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        parts.values.forEach { parser.parse(ByteArrayInputStream(it.toByteArray(Charsets.UTF_8))) }
    }

    @Test fun containsValuesAsNumbers() {
        val sheet = sheet(report)
        assertTrue(sheet.contains("""<c r="D10" s="5"><v>135</v></c>"""))
        assertTrue(sheet.contains("""<c r="E10" s="5"><v>90</v></c>"""))
        assertTrue(sheet.contains("""<c r="F10" s="4"><v>72</v></c>"""))
        assertTrue(sheet.contains("""<c r="A10" s="7"><v>46353</v></c>"""))
    }

    @Test fun escapesXml() {
        assertTrue(sheet(report).contains("a&lt;b &amp; c"))
    }

    @Test fun mergesDateCells() {
        assertTrue(sheet(report).contains("""<mergeCell ref="A10:A12"/>"""))
    }

    @Test fun cyrillicUtf8() {
        assertTrue(sheet(report).contains("Иванова"))
    }

    @Test fun emptyReportValid() {
        val empty = buildReport(emptyList(), ReportPeriod(day, day.plusDays(1)), zone, "")
        val sheet = sheet(empty)
        assertTrue(sheet.contains("0 из 6"))
        assertTrue(sheet.contains("""<mergeCell ref="A10:A12"/>"""))
        assertTrue(sheet.contains("""<mergeCell ref="A13:A15"/>"""))
        for (row in 10..15) {
            assertTrue(sheet.contains("""<c r="D$row" s="4" t="inlineStr"><is><t xml:space="preserve">—</t>"""))
        }
    }

    private fun sheet(report: Report) = unpack(report).getValue("xl/worksheets/sheet1.xml")

    private fun unpack(report: Report): Map<String, String> {
        val bytes = ByteArrayOutputStream().also { XlsxReportWriter.write(report, it) }.toByteArray()
        return ZipInputStream(bytes.inputStream()).use { zip ->
            buildMap {
                while (true) {
                    val part = zip.nextEntry ?: break
                    put(part.name, zip.readBytes().toString(Charsets.UTF_8))
                }
            }
        }
    }
}
