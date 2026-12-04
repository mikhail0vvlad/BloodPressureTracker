package app.bpdiary.son.edit

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.model.TimeSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class EditState(
    val date: LocalDate,
    val time: LocalTime,
    val slot: TimeSlot,
    val systolic: String,
    val diastolic: String,
    val pulse: String,
    val note: String,
    val person: Person = Person.DEFAULT,
) {
    val valid: Boolean
        get() = systolic.toIntOrNull() in Ranges.SYSTOLIC &&
            diastolic.toIntOrNull() in Ranges.DIASTOLIC && pulse.toIntOrNull() in Ranges.PULSE
}

class EditViewModel(
    private val repo: MeasurementRepository,
    private val measurement: Measurement,
    private val zone: ZoneId,
) {
    private val original = measurement.takenAt.atZone(zone)
    private val mutableState = MutableStateFlow(
        EditState(
            original.toLocalDate(), original.toLocalTime().withSecond(0).withNano(0), measurement.slot,
            measurement.systolic.toString(), measurement.diastolic.toString(), measurement.pulse.toString(),
            measurement.note, measurement.person,
        ),
    )
    val state = mutableState.asStateFlow()

    fun update(block: (EditState) -> EditState) = mutableState.update(block)

    fun save(): Boolean {
        val current = state.value
        if (!current.valid) return false
        val originalMinute = original.toLocalTime().withSecond(0).withNano(0)
        val takenAt = if (current.date == original.toLocalDate() && current.time == originalMinute) {
            measurement.takenAt
        } else {
            current.date.atTime(current.time).atZone(zone).toInstant()
        }
        repo.update(measurement.copy(
            systolic = current.systolic.toInt(),
            diastolic = current.diastolic.toInt(),
            pulse = current.pulse.toInt(),
            takenAt = takenAt,
            slot = current.slot,
            note = current.note.trim(),
            person = current.person,
        ))
        return true
    }

    fun delete() = repo.delete(measurement.id)
}
