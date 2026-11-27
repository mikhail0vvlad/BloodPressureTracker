package app.bpdiary.core.model

import java.time.LocalTime

enum class TimeSlot(val firestoreValue: String, val labelRu: String) {
    MORNING("morning", "Утро"),
    DAY("day", "День"),
    EVENING("evening", "Вечер");

    fun next(): TimeSlot = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(time: LocalTime): TimeSlot = when {
            time < LocalTime.NOON -> MORNING
            time < LocalTime.of(18, 0) -> DAY
            else -> EVENING
        }

        fun fromFirestore(v: String): TimeSlot =
            entries.firstOrNull { it.firestoreValue == v }
                ?: throw IllegalArgumentException("Unknown slot: $v")
    }
}
