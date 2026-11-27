package app.bpdiary.mom.reminders

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ReminderLogicTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val today = LocalDate.of(2026, 11, 27)
    private val morning = TimeSlot.MORNING
    private val atNine = LocalTime.of(9, 0)

    @Test fun nextTriggerLaterToday() {
        assertEquals(today.atTime(atNine).atZone(zone), ReminderLogic.nextTrigger(today.atTime(8, 0).atZone(zone), atNine))
    }

    @Test fun nextTriggerTomorrow() {
        assertEquals(today.plusDays(1).atTime(atNine).atZone(zone), ReminderLogic.nextTrigger(today.atTime(atNine).atZone(zone), atNine))
    }

    @Test fun notifyWhenSlotEmpty() {
        assertTrue(ReminderLogic.shouldNotify(morning, today, zone, listOf(entry(today, 14, TimeSlot.DAY))))
    }

    @Test fun skipWhenSlotFilled() {
        assertFalse(ReminderLogic.shouldNotify(morning, today, zone, listOf(entry(today, 8, morning))))
    }

    @Test fun yesterdayDoesNotCount() {
        assertTrue(ReminderLogic.shouldNotify(morning, today, zone, listOf(entry(today.minusDays(1), 8, morning))))
    }

    @Test fun lateEveningLocalDate() {
        val evening = TimeSlot.EVENING
        val entry = entry(today, 23, evening)
        assertFalse(ReminderLogic.shouldNotify(evening, today, zone, listOf(entry)))
        assertTrue(ReminderLogic.shouldNotify(evening, today.plusDays(1), zone, listOf(entry)))
        val (start, end) = ReminderLogic.dayBounds(today, zone)
        assertTrue(entry.takenAt >= start && entry.takenAt < end)
    }

    @Test fun dayBoundsFollowDaylightSavingTime() {
        val (start, end) = ReminderLogic.dayBounds(LocalDate.of(2026, 3, 29), ZoneId.of("Europe/Berlin"))
        assertEquals(23 * 60 * 60L, end.epochSecond - start.epochSecond)
    }

    private fun entry(date: LocalDate, hour: Int, slot: TimeSlot) =
        Measurement("a", 135, 85, 72, date.atTime(hour, 30).atZone(zone).toInstant(), slot)
}
