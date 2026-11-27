package app.bpdiary.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FormatTest {
    @Test fun dayHeaderRussian() {
        val time = ZonedDateTime.of(2026, 11, 27, 8, 14, 0, 0, ZoneId.of("Europe/Moscow"))
        assertEquals("Пятница, 27 ноября · 08:14", Format.dayHeader(time))
    }

    @Test fun shortDate() {
        assertEquals("27 ноя", Format.shortDate(LocalDate.of(2026, 11, 27)))
    }
}
