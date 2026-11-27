package app.bpdiary.mom.reminders

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object ReminderLogic {
    fun nextTrigger(now: ZonedDateTime, at: LocalTime): ZonedDateTime {
        val date = now.toLocalDate()
        val today = date.atTime(at).atZone(now.zone)
        return if (today.isAfter(now)) today else date.plusDays(1).atTime(at).atZone(now.zone)
    }

    fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Instant, Instant> =
        date.atStartOfDay(zone).toInstant() to date.plusDays(1).atStartOfDay(zone).toInstant()

    fun shouldNotify(slot: TimeSlot, date: LocalDate, zone: ZoneId, entries: List<Measurement>): Boolean =
        entries.none { it.slot == slot && it.takenAt.atZone(zone).toLocalDate() == date }
}
