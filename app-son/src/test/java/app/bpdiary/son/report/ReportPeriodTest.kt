package app.bpdiary.son.report

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReportPeriodTest {
    @Test fun weekAndMonth() {
        val today = LocalDate.of(2026, 11, 27)
        assertEquals(ReportPeriod(LocalDate.of(2026, 11, 21), today), ReportPeriod.week(today))
        assertEquals(ReportPeriod(LocalDate.of(2026, 10, 29), today), ReportPeriod.month(today))
    }

    @Test(expected = IllegalArgumentException::class)
    fun reversePeriodFails() {
        val start = LocalDate.of(2026, 11, 27)
        ReportPeriod(start, start.minusDays(1))
    }
}
