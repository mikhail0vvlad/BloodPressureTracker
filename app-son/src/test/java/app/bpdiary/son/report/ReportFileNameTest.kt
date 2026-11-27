package app.bpdiary.son.report

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReportFileNameTest {
    @Test fun fileName() {
        val period = ReportPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 27))
        assertEquals("Дневник_АД_2026-11-01_2026-11-27.pdf", reportFileName(period, "pdf"))
        assertEquals("Дневник_АД_2026-11-01_2026-11-27.xlsx", reportFileName(period, "xlsx"))
    }
}
