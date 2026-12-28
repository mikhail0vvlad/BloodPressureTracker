package app.bpdiary.mom.entry

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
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
        repo.recent.value = listOf(Measurement("last", 135, 85, 72, start, TimeSlot.MORNING))
        val vm = vm(backgroundScope)
        runCurrent()
        assertEquals(Reading(135, 85, 72), vm.state.value.reading)
    }

    @Test fun lateHistoryDoesNotOverwriteInput() = runTest {
        val vm = vm(backgroundScope)
        vm.setSystolic(132)
        repo.recent.value = listOf(Measurement("last", 135, 85, 72, start, TimeSlot.MORNING))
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

    @Test fun startsWithMotherAndHerLastReading() = runTest {
        repo.recent.value = listOf(
            Measurement("dad", 150, 95, 80, start, TimeSlot.MORNING, person = Person.FATHER),
            Measurement("mom", 128, 78, 66, start.minusSeconds(3600), TimeSlot.MORNING),
        )
        val vm = vm(backgroundScope)
        runCurrent()
        assertEquals(Person.MOTHER, vm.state.value.person)
        assertEquals(Reading(128, 78, 66), vm.state.value.reading)
    }

    @Test fun switchingPersonLoadsTheirLastReading() = runTest {
        repo.recent.value = listOf(
            Measurement("dad", 150, 95, 80, start, TimeSlot.MORNING, person = Person.FATHER),
            Measurement("mom", 128, 78, 66, start, TimeSlot.MORNING),
        )
        val vm = vm(backgroundScope)
        runCurrent()
        vm.setSystolic(140)
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(150, 95, 80), vm.state.value.reading)
        vm.selectPerson(Person.MOTHER)
        assertEquals(Reading(128, 78, 66), vm.state.value.reading)
    }

    @Test fun parentWithInfrequentReadingsKeepsTheirLastMeasurement() = runTest {
        repo.recent.value = List(65) { index ->
            Measurement("mom-$index", 128, 78, 66, start.minusSeconds(index.toLong()), TimeSlot.MORNING)
        } + listOf(
            Measurement("dad", 147, 92, 71, start.minusSeconds(100), TimeSlot.DAY, person = Person.FATHER),
            Measurement("older", 141, 90, 78, start.minusSeconds(200), TimeSlot.EVENING, person = Person.FATHER),
        )
        val vm = vm(backgroundScope)
        runCurrent()
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(147, 92, 71), vm.state.value.reading)
        vm.selectPerson(Person.MOTHER)
        assertEquals(Reading(128, 78, 66), vm.state.value.reading)
        repo.recent.value = repo.recent.value.filterNot { it.id == "dad" }
        runCurrent()
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(141, 90, 78), vm.state.value.reading)
    }

    @Test fun returningBeforeHistoryRefreshShowsTheJustSavedReading() = runTest {
        val vm = vm(backgroundScope)
        runCurrent()
        vm.selectPerson(Person.FATHER)
        vm.setSystolic(139)
        vm.setDiastolic(83)
        vm.setPulse(72)
        vm.save()
        vm.backToEntry()
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(139, 83, 72), vm.state.value.reading)
    }

    @Test fun undoRestoresPreviousReadingOnNextSelection() = runTest {
        repo.recent.value = listOf(
            Measurement("dad", 140, 89, 70, start.minusSeconds(60), TimeSlot.DAY, person = Person.FATHER),
        )
        val vm = vm(backgroundScope)
        runCurrent()
        vm.selectPerson(Person.FATHER)
        vm.setSystolic(151)
        vm.save()
        vm.undo()
        vm.selectPerson(Person.MOTHER)
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(140, 89, 70), vm.state.value.reading)
    }

    @Test fun lateHistoryFillsOnlyUntouchedWheelsForSelectedParent() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.setPulse(79)
        repo.recent.value = listOf(
            Measurement("mom", 128, 78, 66, start, TimeSlot.MORNING),
            Measurement("dad", 142, 91, 77, start.minusSeconds(60), TimeSlot.DAY, person = Person.FATHER),
        )
        runCurrent()
        assertEquals(Reading(142, 91, 79), vm.state.value.reading)
        vm.selectPerson(Person.MOTHER)
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(142, 91, 77), vm.state.value.reading)
    }

    @Test fun personWithoutHistoryGetsDefaults() = runTest {
        repo.recent.value = listOf(Measurement("mom", 128, 78, 66, start, TimeSlot.MORNING))
        val vm = vm(backgroundScope)
        runCurrent()
        vm.selectPerson(Person.FATHER)
        assertEquals(Reading(120, 80, 60), vm.state.value.reading)
    }

    @Test fun saveRecordsChosenPerson() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.save()
        assertEquals(Person.FATHER, saved.single().person)
        assertEquals(Person.FATHER, vm.state.value.saved?.person)
    }

    @Test fun personCannotChangeWhileSaved() = runTest {
        val vm = vm(backgroundScope)
        vm.save()
        vm.selectPerson(Person.FATHER)
        assertEquals(Person.MOTHER, vm.state.value.person)
    }

    @Test fun returnAfterSaveGoesBackToMother() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.save()
        advanceTimeBy(60_001)
        assertNull(vm.state.value.saved)
        assertEquals(Person.MOTHER, vm.state.value.person)
    }

    @Test fun undoKeepsPerson() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.save()
        vm.undo()
        assertEquals(Person.FATHER, vm.state.value.person)
    }

    @Test fun reopeningAppStartsWithMother() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.onHidden()
        clock.now = start.plusSeconds(30)
        vm.onShown()
        assertEquals("short absence keeps choice", Person.FATHER, vm.state.value.person)
        vm.onHidden()
        clock.now = start.plusSeconds(30 + 60)
        vm.onShown()
        assertEquals(Person.MOTHER, vm.state.value.person)
    }

    @Test fun reminderStartsWithMother() = runTest {
        val vm = vm(backgroundScope)
        vm.selectPerson(Person.FATHER)
        vm.selectReminderSlot(TimeSlot.EVENING)
        assertEquals(Person.MOTHER, vm.state.value.person)
    }

    private fun vm(scope: CoroutineScope) =
        EntryViewModel(repo, { saved.add(it) }, { removed.add(it) }, clock, zone, scope)

    private class TestRepository : MeasurementRepository {
        val recent = MutableStateFlow(emptyList<Measurement>())
        override fun newId() = "new"
        override fun put(m: Measurement) = Unit
        override fun delete(id: String) = Unit
        override fun observeAll() = recent
        override suspend fun cachedBetween(from: Instant, to: Instant) = emptyList<Measurement>()
        override suspend fun awaitPendingWrites(timeoutMs: Long) = false
    }

    private class TestClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun instant() = now
        override fun getZone() = zone
        override fun withZone(zone: ZoneId) = TestClock(now, zone)
    }
}
