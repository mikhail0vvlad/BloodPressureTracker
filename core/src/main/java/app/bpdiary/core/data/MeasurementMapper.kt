package app.bpdiary.core.data

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.time.Instant
import java.util.Date

object MeasurementMapper {
    fun toMap(m: Measurement, isNew: Boolean): Map<String, Any?> = buildMap {
        put("systolic", m.systolic)
        put("diastolic", m.diastolic)
        put("pulse", m.pulse)
        put("takenAt", Date.from(m.takenAt))
        put("slot", m.slot.firestoreValue)
        put("note", m.note)
        put("person", m.person.firestoreValue)
        if (isNew) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun fromMap(id: String, data: Map<String, Any?>): Measurement? {
        val systolic = integer(data["systolic"]) ?: return null
        val diastolic = integer(data["diastolic"]) ?: return null
        val pulse = integer(data["pulse"]) ?: return null
        val takenAt = when (val value = data["takenAt"]) {
            is Timestamp -> Instant.ofEpochSecond(value.seconds, value.nanoseconds.toLong())
            is Date -> value.toInstant()
            else -> return null
        }
        val slot = TimeSlot.entries.find { it.firestoreValue == data["slot"] } ?: return null
        val note = data["note"]?.let { it as? String ?: return null }.orEmpty()
        val person = Person.fromFirestore(data["person"]) ?: return null
        return Measurement(id, systolic, diastolic, pulse, takenAt, slot, note, person)
    }

    private fun integer(value: Any?): Int? = when (value) {
        is Int -> value
        is Long -> value.toInt().takeIf { it.toLong() == value }
        else -> null
    }
}
