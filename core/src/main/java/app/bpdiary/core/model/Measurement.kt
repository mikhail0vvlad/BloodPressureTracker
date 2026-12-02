package app.bpdiary.core.model

import java.time.Instant

data class Measurement(
    val id: String,
    val systolic: Int,
    val diastolic: Int,
    val pulse: Int,
    val takenAt: Instant,
    val slot: TimeSlot,
    val note: String = "",
    val person: Person = Person.DEFAULT,
) {
    val isElevated: Boolean get() = systolic >= 140 || diastolic >= 90
}
