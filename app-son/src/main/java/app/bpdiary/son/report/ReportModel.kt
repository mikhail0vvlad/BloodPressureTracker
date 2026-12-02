package app.bpdiary.son.report

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class SlotAverage(val systolic: Int, val diastolic: Int, val pulse: Int)
data class ReportRow(val slot: TimeSlot, val measurement: Measurement?)
data class ReportDay(val date: LocalDate, val rows: List<ReportRow>)

data class Report(
    val patientName: String,
    val person: Person,
    val period: ReportPeriod,
    val averages: Map<TimeSlot, SlotAverage?>,
    val max: Measurement?,
    val min: Measurement?,
    val filledSlots: Int,
    val expectedSlots: Int,
    val days: List<ReportDay>,
    val zone: ZoneId,
)

fun buildReport(
    all: List<Measurement>,
    period: ReportPeriod,
    zone: ZoneId,
    patientName: String,
    person: Person = Person.DEFAULT,
): Report {
    val byDate = all.asSequence()
        .filter { it.person == person }
        .map { it.takenAt.atZone(zone).toLocalDate() to it }
        .filter { (date, _) -> date in period.from..period.to }
        .groupBy({ it.first }, { it.second })
    val readings = byDate.values.flatten()
    val bySlot = readings.groupBy(Measurement::slot)
    val averages = TimeSlot.entries.associateWith { slot ->
        bySlot[slot]?.let { group ->
            SlotAverage(
                group.map(Measurement::systolic).average().roundToInt(),
                group.map(Measurement::diastolic).average().roundToInt(),
                group.map(Measurement::pulse).average().roundToInt(),
            )
        }
    }
    val pressure = compareBy(Measurement::systolic, Measurement::diastolic)
    var filledSlots = 0
    val days = buildList {
        var date = period.from
        while (true) {
            val daySlots = byDate[date].orEmpty().sortedBy(Measurement::takenAt).groupBy(Measurement::slot)
            filledSlots += daySlots.size
            val rows = TimeSlot.entries.flatMap { slot ->
                daySlots[slot]?.map { ReportRow(slot, it) } ?: listOf(ReportRow(slot, null))
            }
            add(ReportDay(date, rows))
            if (date == period.to) break
            date = date.plusDays(1)
        }
    }
    return Report(
        patientName, person, period, averages, readings.maxWithOrNull(pressure), readings.minWithOrNull(pressure),
        filledSlots, days.size * TimeSlot.entries.size, days, zone,
    )
}
