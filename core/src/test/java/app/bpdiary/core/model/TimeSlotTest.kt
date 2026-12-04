package app.bpdiary.core.model

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeSlotTest {
    @Test
    fun slotBoundaries() {
        assertEquals(TimeSlot.MORNING, TimeSlot.of(LocalTime.of(0, 0)))
        assertEquals(TimeSlot.MORNING, TimeSlot.of(LocalTime.of(11, 59)))
        assertEquals(TimeSlot.DAY, TimeSlot.of(LocalTime.of(12, 0)))
        assertEquals(TimeSlot.DAY, TimeSlot.of(LocalTime.of(17, 59)))
        assertEquals(TimeSlot.EVENING, TimeSlot.of(LocalTime.of(18, 0)))
    }

    @Test
    fun nextCycles() {
        assertEquals(TimeSlot.DAY, TimeSlot.MORNING.next())
        assertEquals(TimeSlot.EVENING, TimeSlot.DAY.next())
        assertEquals(TimeSlot.MORNING, TimeSlot.EVENING.next())
    }

    @Test
    fun firestoreRoundTrip() {
        TimeSlot.entries.forEach { assertEquals(it, TimeSlot.fromFirestore(it.firestoreValue)) }
    }
}
