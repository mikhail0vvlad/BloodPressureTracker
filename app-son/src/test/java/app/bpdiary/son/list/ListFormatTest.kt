package app.bpdiary.son.list

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class ListFormatTest {
    private val now = Instant.parse("2026-11-27T05:14:00Z")
    private val zone = ZoneId.of("Europe/Moscow")

    @Test fun rowFormat() {
        val reading = Measurement("a", 135, 85, 72, now, TimeSlot.MORNING)
        assertEquals("27 ноя, утро, 08:14 — 135/85, пульс 72", ListFormat.row(reading, zone))
    }

    @Test fun agoNone() {
        assertEquals("Записей пока нет", ListFormat.lastEntryAgo(null, now))
    }

    @Test fun agoMinutes() {
        assertEquals("Последняя запись меньше часа назад", ListFormat.lastEntryAgo(now.minus(30, ChronoUnit.MINUTES), now))
    }

    @Test fun agoHours() {
        assertEquals("Последняя запись 5 ч назад", ListFormat.lastEntryAgo(now.minus(5, ChronoUnit.HOURS), now))
    }

    @Test fun agoDays() {
        assertEquals("Последняя запись 3 дн. назад", ListFormat.lastEntryAgo(now.minus(3, ChronoUnit.DAYS), now))
    }
}
