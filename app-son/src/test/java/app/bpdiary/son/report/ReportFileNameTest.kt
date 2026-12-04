package app.bpdiary.son.report

import app.bpdiary.core.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReportFileNameTest {
    @Test fun fileName() {
        val period = ReportPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 27))
        assertEquals("Дневник_АД_Мама_2026-11-01_2026-11-27.pdf", reportFileName(period, "pdf", Person.MOTHER))
        assertEquals("Дневник_АД_Папа_2026-11-01_2026-11-27.xlsx", reportFileName(period, "xlsx", Person.FATHER))
    }
}
