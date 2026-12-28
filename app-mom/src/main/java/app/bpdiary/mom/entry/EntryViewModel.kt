package app.bpdiary.mom.entry

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.data.observeEntryHistory
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.Ranges
import app.bpdiary.core.model.Reading
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.model.initialReading
import app.bpdiary.core.model.latestOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

fun interface Saver {
    fun save(m: Measurement)
    suspend fun saveLocally(m: Measurement) = save(m)
}

fun interface Remover {
    fun remove(id: String)
    suspend fun removeLocally(id: String) = remove(id)
}

data class EntryState(
    val now: ZonedDateTime,
    val slot: TimeSlot,
    val slotManual: Boolean,
    val reading: Reading,
    val person: Person = Person.DEFAULT,
    val saved: Measurement? = null,
    val busy: Boolean = false,
    val localError: Boolean = false,
) {
    val undoAvailable: Boolean get() = saved != null
}

class EntryViewModel(
    private val repo: MeasurementRepository,
    private val saver: Saver,
    private val remover: Remover,
    private val clock: Clock,
    private val zone: ZoneId,
    private val scope: CoroutineScope,
    initialSlot: TimeSlot? = null,
    recent: Flow<List<Measurement>> = repo.observeEntryHistory(),
) {
    private val startedAt = clock.instant().atZone(zone)
    private val mutableState = MutableStateFlow(
        EntryState(startedAt, initialSlot ?: TimeSlot.of(startedAt.toLocalTime()), initialSlot != null, Ranges.DEFAULT),
    )
    val state = mutableState.asStateFlow()

    private var systolicChanged = false
    private var diastolicChanged = false
    private var pulseChanged = false
    private var undoTimer: Job? = null
    private var history: List<Measurement> = emptyList()

    init {
        scope.launch {
            recent.catch { emit(emptyList()) }.collect { list ->
                history = list
                val last = list.latestOf(state.value.person) ?: return@collect
                val initial = initialReading(last)
                mutableState.update { current ->
                    val reading = current.reading
                    current.copy(reading = Reading(
                        if (systolicChanged) reading.systolic else initial.systolic,
                        if (diastolicChanged) reading.diastolic else initial.diastolic,
                        if (pulseChanged) reading.pulse else initial.pulse,
                    ))
                }
            }
        }
    }

    /** Переключает, чей замер вводится. Барабаны встают на последний замер этого человека. */
    fun selectPerson(person: Person) {
        val current = state.value
        if (current.person == person || current.saved != null || current.busy) return
        systolicChanged = false
        diastolicChanged = false
        pulseChanged = false
        mutableState.update { it.copy(person = person, reading = initialReading(history.latestOf(person))) }
    }

    private var hiddenAt: Instant? = null

    fun onHidden() {
        hiddenAt = clock.instant()
    }

    /**
     * Новое открытие приложения начинается с мамы. Короткая отлучка (погас экран, пока папа
     * крутил барабаны) выбор не сбрасывает.
     */
    fun onShown() {
        val since = hiddenAt ?: return
        hiddenAt = null
        if (Duration.between(since, clock.instant()) >= RESET_AFTER && state.value.saved == null) {
            selectPerson(Person.DEFAULT)
        }
    }

    private companion object {
        val RESET_AFTER: Duration = Duration.ofMinutes(1)
    }

    fun setSystolic(v: Int) {
        systolicChanged = true
        mutableState.update { it.copy(reading = it.reading.copy(systolic = v.coerceIn(Ranges.SYSTOLIC))) }
    }

    fun setDiastolic(v: Int) {
        diastolicChanged = true
        mutableState.update { it.copy(reading = it.reading.copy(diastolic = v.coerceIn(Ranges.DIASTOLIC))) }
    }

    fun setPulse(v: Int) {
        pulseChanged = true
        mutableState.update { it.copy(reading = it.reading.copy(pulse = v.coerceIn(Ranges.PULSE))) }
    }

    fun selectReminderSlot(slot: TimeSlot) {
        clearSaved()
        selectPerson(Person.DEFAULT)
        val now = clock.instant().atZone(zone)
        mutableState.update { it.copy(now = now, slot = slot, slotManual = true) }
    }

    fun cycleSlot() {
        tick()
        mutableState.update { it.copy(slot = it.slot.next(), slotManual = true) }
    }

    fun tick() {
        val now = clock.instant().atZone(zone)
        mutableState.update { it.copy(now = now, slot = if (it.slotManual) it.slot else TimeSlot.of(now.toLocalTime())) }
    }

    fun save() {
        val current = state.value
        if (current.saved != null || current.busy) return
        val now = clock.instant().atZone(zone)
        val slot = if (current.slotManual) current.slot else TimeSlot.of(now.toLocalTime())
        val (systolic, diastolic, pulse) = current.reading
        val measurement = Measurement(repo.newId(), systolic, diastolic, pulse, now.toInstant(), slot, person = current.person)
        mutableState.value = current.copy(busy = true, localError = false)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                saver.saveLocally(measurement)
                // Очередь уже записана на диск, а обновление истории может прийти позже.
                history = listOf(measurement) + history.filterNot { it.id == measurement.id }
                systolicChanged = true
                diastolicChanged = true
                pulseChanged = true
                mutableState.update {
                    it.copy(now = now, slot = slot, reading = current.reading, saved = measurement, busy = false)
                }
                undoTimer = scope.launch {
                    delay(60_000)
                    if (!state.value.busy) backToEntry()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(busy = false, localError = true) }
            }
        }
    }

    fun undo() {
        val current = state.value
        val saved = current.saved ?: return
        if (current.busy) return
        mutableState.value = current.copy(busy = true, localError = false)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                remover.removeLocally(saved.id)
                history = history.filterNot { it.id == saved.id }
                clearSaved()
                tick()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (undoTimer?.isActive != true) backToEntry()
                mutableState.update { it.copy(busy = false, localError = true) }
            }
        }
    }

    fun backToEntry() {
        clearSaved()
        mutableState.update { it.copy(slotManual = false) }
        selectPerson(Person.DEFAULT)
        tick()
    }

    private fun clearSaved() {
        undoTimer?.cancel()
        undoTimer = null
        mutableState.update { it.copy(saved = null, busy = false, localError = false) }
    }
}
