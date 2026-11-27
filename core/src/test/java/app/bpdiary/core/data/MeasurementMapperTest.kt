package app.bpdiary.core.data

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class MeasurementMapperTest {
    private val sample = Measurement(
        "id1", 135, 85, 72, Instant.parse("2026-11-27T05:14:00Z"), TimeSlot.MORNING, "x",
    )

    @Test fun roundTrip() {
        val map = MeasurementMapper.toMap(sample, isNew = true)
        assertEquals(sample, MeasurementMapper.fromMap(sample.id, map))
    }

    @Test fun newDocHasCreatedAt() {
        val created = MeasurementMapper.toMap(sample, isNew = true)
        val updated = MeasurementMapper.toMap(sample, isNew = false)
        assertNotNull(created["createdAt"])
        assertNotNull(created["updatedAt"])
        assertFalse("createdAt" in updated)
        assertNotNull(updated["updatedAt"])
    }

    @Test fun malformedIsNull() {
        val valid = MeasurementMapper.toMap(sample, isNew = false)
        assertNull(MeasurementMapper.fromMap("x", mapOf("systolic" to 120L)))
        assertNull(MeasurementMapper.fromMap("x", valid + ("slot" to "night")))
        assertNull(MeasurementMapper.fromMap("x", valid + ("pulse" to Long.MAX_VALUE)))
        assertNull(MeasurementMapper.fromMap("x", valid + ("pulse" to 60.5)))
    }

    @Test fun longsFromFirestoreAccepted() {
        val instant = sample.takenAt.plusNanos(123_000)
        val map = mapOf(
            "systolic" to 135L, "diastolic" to 85L, "pulse" to 72L,
            "takenAt" to Timestamp(instant.epochSecond, instant.nano), "slot" to "morning",
        )
        assertEquals(sample.copy(takenAt = instant, note = ""), MeasurementMapper.fromMap(sample.id, map))
    }
}
