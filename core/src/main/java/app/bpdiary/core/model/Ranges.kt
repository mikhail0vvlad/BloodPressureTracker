package app.bpdiary.core.model

data class Reading(val systolic: Int, val diastolic: Int, val pulse: Int)

object Ranges {
    val SYSTOLIC = 70..250
    val DIASTOLIC = 40..150
    val PULSE = 35..200
    val DEFAULT = Reading(120, 80, 60)
}

/** Последний замер этого человека среди [recent]. */
fun List<Measurement>.latestOf(person: Person): Measurement? =
    filter { it.person == person }.maxByOrNull(Measurement::takenAt)

fun initialReading(last: Measurement?): Reading =
    if (last == null) Ranges.DEFAULT
    else Reading(
        last.systolic.coerceIn(Ranges.SYSTOLIC),
        last.diastolic.coerceIn(Ranges.DIASTOLIC),
        last.pulse.coerceIn(Ranges.PULSE),
    )
