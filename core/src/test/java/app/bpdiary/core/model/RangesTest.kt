package app.bpdiary.core.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RangesTest {
    private fun m(sys: Int, dia: Int, pulse: Int) =
        Measurement("id", sys, dia, pulse, Instant.EPOCH, TimeSlot.MORNING)

    @Test
    fun defaultsWithoutHistory() {
        assertEquals(Reading(120, 80, 60), initialReading(null))
    }

    @Test
    fun lastValuesUsedAndClamped() {
        assertEquals(Reading(135, 85, 72), initialReading(m(135, 85, 72)))
        assertEquals(Reading(250, 40, 35), initialReading(m(300, 20, 10)))
    }

    @Test
    fun elevated() {
        assertTrue(m(140, 70, 60).isElevated)
        assertTrue(m(120, 90, 60).isElevated)
        assertFalse(m(139, 89, 60).isElevated)
    }
}
