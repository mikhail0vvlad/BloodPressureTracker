package app.bpdiary.mom.outbox

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class OutboxTest {
    private val measurement = Measurement("a", 135, 85, 72, Instant.EPOCH, TimeSlot.MORNING)
    private val signedIn = MutableStateFlow(false)
    private val store = MemoryStore()
    private val repo = RecordingRepository()

    @Test fun offlineReadingIsAvailableBeforeFirstRemoteResult() = runTest {
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        val history = queue.withPending(MutableSharedFlow()).stateIn(
            backgroundScope, SharingStarted.Eagerly, emptyList(),
        )
        runCurrent()
        assertEquals(listOf(measurement), history.value)
    }

    @Test fun undoneReadingIsHiddenWhileCachedCopyStillExists() = runTest {
        val previous = measurement.copy(id = "old", systolic = 124, takenAt = Instant.EPOCH.minusSeconds(60))
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.removeLocally(measurement.id)
        val history = queue.withPending(flowOf(listOf(measurement, previous)))
        assertEquals(listOf(previous), history.first { it.isNotEmpty() })
    }

    @Test fun signedInWritesThrough() = runTest {
        signedIn.value = true
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        runCurrent()
        assertEquals(listOf(measurement), repo.puts)
        assertTrue(store.items.isEmpty())
    }

    @Test fun signedOutQueues() = runTest {
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        runCurrent()
        assertTrue(repo.puts.isEmpty())
        assertEquals(listOf(measurement), queue.pending.value)
        assertEquals(measurement, store.items.single().measurement)
    }

    @Test fun queueFlushedOnSignIn() = runTest {
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        queue.saveLocally(measurement.copy(id = "b"))
        signedIn.value = true
        runCurrent()
        assertEquals(listOf("a", "b"), repo.puts.map { it.id })
        assertTrue(store.items.isEmpty())
    }

    @Test fun queueSurvivesRestart() = runTest {
        Outbox(repo, store, signedIn, backgroundScope).saveLocally(measurement)
        val restored = Outbox(repo, store, signedIn, backgroundScope)
        runCurrent()
        assertEquals(measurement, restored.latestPending())
    }

    @Test fun removePendingDropsFromQueue() = runTest {
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        queue.removeLocally(measurement.id)
        assertTrue(repo.deletes.isEmpty())
        assertTrue(store.items.isEmpty())
    }

    @Test fun removeSyncedDeletesInRepo() = runTest {
        signedIn.value = true
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        runCurrent()
        queue.removeLocally(measurement.id)
        runCurrent()
        assertEquals(listOf(measurement.id), repo.deletes)
        assertTrue(store.items.isEmpty())
    }

    @Test fun repeatingAnOfflineDeleteKeepsItQueued() = runTest {
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.removeLocally(measurement.id)
        queue.removeLocally(measurement.id)
        assertEquals(listOf(OutboxItem(measurement.id, null)), store.items)
        signedIn.value = true
        runCurrent()
        assertEquals(listOf(measurement.id), repo.deletes)
    }

    @Test fun unacknowledgedWriteStaysOnDiskAndCanBeUndone() = runTest {
        signedIn.value = true
        val ack = CompletableDeferred<Unit>()
        repo.acknowledge = ack
        val queue = Outbox(repo, store, signedIn, backgroundScope)
        queue.saveLocally(measurement)
        runCurrent()
        assertEquals(listOf(measurement), repo.puts)
        assertEquals(measurement, store.items.single().measurement)
        queue.removeLocally(measurement.id)
        runCurrent()
        assertTrue(queue.pending.value.isEmpty())
        assertEquals(measurement.id, store.items.single().id)
        assertNull(store.items.single().measurement)
        ack.complete(Unit)
        runCurrent()
        assertEquals(listOf(measurement.id), repo.deletes)
        assertTrue(store.items.isEmpty())
    }

    private class MemoryStore : OutboxStore {
        var items = emptyList<OutboxItem>()
        override suspend fun load() = items
        override suspend fun save(items: List<OutboxItem>) { this.items = items }
    }

    private class RecordingRepository : MeasurementRepository {
        val puts = mutableListOf<Measurement>()
        val deletes = mutableListOf<String>()
        var acknowledge: CompletableDeferred<Unit>? = null
        override fun newId() = "a"
        override fun put(m: Measurement) { puts.add(m) }
        override suspend fun confirmPut(m: Measurement, retry: Boolean) {
            put(m)
            acknowledge?.await()
        }
        override fun delete(id: String) { deletes.add(id) }
        override fun observeAll() = MutableStateFlow(emptyList<Measurement>())
        override suspend fun cachedBetween(from: Instant, to: Instant) = emptyList<Measurement>()
        override suspend fun awaitPendingWrites(timeoutMs: Long) = true
    }
}
