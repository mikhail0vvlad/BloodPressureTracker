package app.bpdiary.son.report

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.model.TimeSlot.DAY
import app.bpdiary.core.model.TimeSlot.EVENING
import app.bpdiary.core.model.TimeSlot.MORNING
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReportModelTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val day = LocalDate.of(2026, 11, 27)
    private val single = ReportPeriod(day, day)
    private val patient = "Иванова М. П."

    @Test fun everyDayHasThreeSlotRows() {
        val reading = entry("a", day, 9, MORNING)
        val result = buildReport(listOf(reading), ReportPeriod(day, day.plusDays(1)), zone, patient)
        assertEquals(listOf(day, day.plusDays(1)), result.days.map { it.date })
        assertTrue(result.days.all { it.rows.map(ReportRow::slot) == TimeSlot.entries })
        assertEquals(5, result.days.sumOf { d -> d.rows.count { it.measurement == null } })
    }

    @Test fun twoInOneSlotGiveTwoRows() {
        val early = entry("early", day, 8, MORNING)
        val late = entry("late", day, 9, MORNING)
        val result = buildReport(listOf(late, early), single, zone, patient)
        assertEquals(
            listOf(ReportRow(MORNING, early), ReportRow(MORNING, late), ReportRow(DAY, null), ReportRow(EVENING, null)),
            result.days.single().rows,
        )
    }

    @Test fun averagesRounded() {
        val a = entry("a", day, 8, MORNING, 130, 84, 64)
        val b = entry("b", day, 9, MORNING, 135, 85, 67)
        val result = buildReport(listOf(a, b), single, zone, patient)
        assertEquals(SlotAverage(133, 85, 66), result.averages[MORNING])
        assertNull(result.averages[DAY])
    }

    @Test fun maxMinTieBreak() {
        val a = entry("a", day, 8, MORNING, 135, 80)
        val b = entry("b", day, 9, MORNING, 135, 85)
        val c = entry("c", day, 10, MORNING, 120, 90)
        val d = entry("d", day, 14, DAY, 120, 70)
        val result = buildReport(listOf(c, a, d, b), single, zone, patient)
        assertEquals(b, result.max)
        assertEquals(d, result.min)
    }

    @Test fun filledOfExpected() {
        val entries = listOf(
            entry("a", day, 8, MORNING),
            entry("b", day, 9, MORNING),
            entry("c", day, 14, DAY),
            entry("d", day.plusDays(1), 8, MORNING),
            entry("e", day.plusDays(2), 20, EVENING),
            entry("outside", day.minusDays(1), 20, EVENING, 250),
        )
        val result = buildReport(entries, ReportPeriod(day, day.plusDays(2)), zone, patient)
        assertEquals(4, result.filledSlots)
        assertEquals(9, result.expectedSlots)
        assertEquals(135, result.max?.systolic)
    }

    @Test fun lateEveningStaysOnLocalDate() {
        val reading = entry("late", day, 23, EVENING)
        val result = buildReport(listOf(reading), ReportPeriod(day, day.plusDays(1)), zone, patient)
        assertEquals(reading, result.days.first().rows.last().measurement)
        assertTrue(result.days.last().rows.all { it.measurement == null })
    }

    @Test fun emptyPeriod() {
        val result = buildReport(emptyList(), ReportPeriod(day, day.plusDays(2)), zone, patient)
        assertEquals(3, result.days.size)
        assertTrue(result.days.all { it.rows.size == 3 && it.rows.all { row -> row.measurement == null } })
        assertTrue(result.averages.values.all { it == null })
        assertNull(result.max)
        assertNull(result.min)
        assertEquals(0, result.filledSlots)
        assertEquals(9, result.expectedSlots)
    }

    @Test fun reportHasOnlyChosenPerson() {
        val mother = entry("mother", day, 8, MORNING, systolic = 150)
        val father = entry("father", day, 9, MORNING, systolic = 125).copy(person = Person.FATHER)
        val forFather = buildReport(listOf(mother, father), single, zone, "Иванов П. С.", Person.FATHER)
        assertEquals(Person.FATHER, forFather.person)
        assertEquals(listOf("father"), forFather.days.flatMap { d -> d.rows.mapNotNull { it.measurement?.id } })
        assertEquals(125, forFather.max?.systolic)
        val forMother = buildReport(listOf(mother, father), single, zone, patient, Person.MOTHER)
        assertEquals(listOf("mother"), forMother.days.flatMap { d -> d.rows.mapNotNull { it.measurement?.id } })
        assertEquals(1, forMother.filledSlots)
    }

    private fun entry(
        id: String, date: LocalDate, hour: Int, slot: TimeSlot,
        systolic: Int = 135, diastolic: Int = 85, pulse: Int = 72,
    ) = Measurement(id, systolic, diastolic, pulse, date.atTime(hour, 30).atZone(zone).toInstant(), slot)
}
