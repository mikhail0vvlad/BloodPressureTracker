package app.bpdiary.mom.entry

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Reading
import app.bpdiary.core.model.TimeSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class EntryViewModelTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val start = Instant.parse("2026-11-27T08:58:00Z")
    private val clock = TestClock(start, zone)
    private val saved = mutableListOf<Measurement>()
    private val removed = mutableListOf<String>()
    private val repo = TestRepository()

    @Test fun defaultsWhenNoHistory() = runTest {
        assertEquals(Reading(120, 80, 60), vm(backgroundScope).state.value.reading)
    }

    @Test fun wheelsStartAtLastMeasurement() = runTest {
        repo.latest.value = Measurement("last", 135, 85, 72, start, TimeSlot.MORNING)
        val vm = vm(backgroundScope)
        runCurrent()
        assertEquals(Reading(135, 85, 72), vm.state.value.reading)
    }

    @Test fun lateHistoryDoesNotOverwriteInput() = runTest {
        val vm = vm(backgroundScope)
        vm.setSystolic(132)
        repo.latest.value = Measurement("last", 135, 85, 72, start, TimeSlot.MORNING)
        runCurrent()
        assertEquals(Reading(132, 85, 72), vm.state.value.reading)
    }

    @Test fun slotFollowsClockUntilManual() = runTest {
        val vm = vm(backgroundScope)
        assertEquals(TimeSlot.MORNING, vm.state.value.slot)
        clock.now = Instant.parse("2026-11-27T09:01:00Z")
        vm.tick()
        assertEquals(TimeSlot.DAY, vm.state.value.slot)
        vm.cycleSlot()
        vm.cycleSlot()
        clock.now = Instant.parse("2026-11-27T15:30:00Z")
        vm.tick()
        assertEquals(TimeSlot.MORNING, vm.state.value.slot)
    }

    @Test fun savedTakenAtIsSaveMoment() = runTest {
        val vm = vm(backgroundScope)
        clock.now = Instant.parse("2026-11-27T09:01:00Z")
        vm.save()
        assertEquals(clock.now, saved.single().takenAt)
        assertEquals(TimeSlot.DAY, saved.single().slot)
    }

    @Test fun doubleSaveCreatesOneRecord() = runTest {
        val vm = vm(backgroundScope)
        vm.save()
        vm.save()
        assertEquals(1, saved.size)
    }

    @Test fun saveDoesNotWaitForNetwork() = runTest {
        val vm = vm(backgroundScope)
        vm.save()
        assertEquals(saved.single(), vm.state.value.saved)
        assertTrue(vm.state.value.undoAvailable)
    }

    @Test fun undoRemovesAndReturns() = runTest {
        val vm = vm(backgroundScope)
        vm.setPulse(73)
        vm.save()
        vm.undo()
        assertEquals(listOf(saved.single().id), removed)
        assertNull(vm.state.value.saved)
        assertEquals(73, vm.state.value.reading.pulse)
    }

    @Test fun undoExpiresAfter60s() = runTest {
        val vm = vm(backgroundScope)
        vm.save()
        advanceTimeBy(59_999)
        assertTrue(vm.state.value.undoAvailable)
        advanceTimeBy(2)
        assertFalse(vm.state.value.undoAvailable)
        assertNull(vm.state.value.saved)
    }

    @Test fun notificationSlotStaysManualAtSave() = runTest {
        val vm = EntryViewModel(
            repo, { saved.add(it) }, { removed.add(it) }, clock, zone, backgroundScope,
            initialSlot = TimeSlot.EVENING,
        )
        assertTrue(vm.state.value.slotManual)
        assertEquals(TimeSlot.EVENING, vm.state.value.slot)
        vm.tick()
        vm.save()
        assertEquals(TimeSlot.EVENING, saved.single().slot)
    }

    private fun vm(scope: CoroutineScope) =
        EntryViewModel(repo, { saved.add(it) }, { removed.add(it) }, clock, zone, scope)

    private class TestRepository : MeasurementRepository {
        val latest = MutableStateFlow<Measurement?>(null)
        override fun newId() = "new"
        override fun put(m: Measurement) = Unit
        override fun delete(id: String) = Unit
        override fun observeAll() = MutableStateFlow(emptyList<Measurement>())
        override fun observeLatest() = latest
        override suspend fun cachedBetween(from: Instant, to: Instant) = emptyList<Measurement>()
        override suspend fun awaitPendingWrites(timeoutMs: Long) = false
    }

    private class TestClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun instant() = now
        override fun getZone() = zone
        override fun withZone(zone: ZoneId) = TestClock(now, zone)
    }
}
