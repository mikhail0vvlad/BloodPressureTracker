package app.bpdiary.mom.outbox

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.mom.entry.Remover
import app.bpdiary.mom.entry.Saver
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class OutboxItem(val id: String, val measurement: Measurement?, val submitted: Boolean = false)

class Outbox(
    private val repo: MeasurementRepository,
    private val store: OutboxStore,
    signedIn: StateFlow<Boolean>,
    private val scope: CoroutineScope,
) : Saver, Remover {
    private val lock = Mutex()
    private val items = MutableStateFlow<List<OutboxItem>?>(null)
    private val loadedPending = items.filterNotNull().map { it.mapNotNull(OutboxItem::measurement) }
    val pending: StateFlow<List<Measurement>> = loadedPending.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val pendingCount: StateFlow<Int> = items.map { it?.size ?: 0 }
        .stateIn(scope, SharingStarted.Eagerly, 0)
    private val authorizationFailed = MutableStateFlow(false)
    val needsSignIn = authorizationFailed.asStateFlow()

    /** Очередь доступна до ответа Firestore. Отмена скрывает замер даже из старого снимка кеша. */
    fun withPending(stored: Flow<List<Measurement>>): Flow<List<Measurement>> =
        combine(stored.onStart { emit(emptyList()) }, items.filterNotNull()) { rows, changes ->
            if (changes.isEmpty()) return@combine rows
            val changedIds = changes.mapTo(mutableSetOf(), OutboxItem::id)
            changes.mapNotNull(OutboxItem::measurement) + rows.filterNot { it.id in changedIds }
        }

    init {
        scope.launch {
            signedIn.collectLatest { authorized ->
                authorizationFailed.value = false
                while (true) {
                    try {
                        lock.withLock { load() }
                        if (!authorized) break
                        items.filterNotNull().first { it.isNotEmpty() }
                        sendNext()
                        authorizationFailed.value = false
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        val code = (error as? FirebaseFirestoreException)?.code
                        authorizationFailed.value = code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                            code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        delay(10_000)
                    }
                }
            }
        }
    }

    override fun save(m: Measurement) {
        scope.launch { saveLocally(m) }
    }

    override suspend fun saveLocally(m: Measurement) = withContext(NonCancellable) {
        lock.withLock {
            val current = load()
            if (current.none { it.id == m.id }) persist(current + OutboxItem(m.id, m))
        }
    }

    override fun remove(id: String) {
        scope.launch { removeLocally(id) }
    }

    override suspend fun removeLocally(id: String) = withContext(NonCancellable) {
        lock.withLock {
            val current = load()
            val entry = current.find { it.id == id }
            val rest = current.filterNot { it.id == id }
            val needsRemoteDelete = entry == null || entry.measurement == null || entry.submitted
            persist(if (needsRemoteDelete) rest + OutboxItem(id, null) else rest)
        }
    }

    fun latestPending(): Measurement? = items.value.orEmpty().mapNotNull(OutboxItem::measurement)
        .maxByOrNull(Measurement::takenAt)

    suspend fun pendingChanges(): List<OutboxItem> = lock.withLock { load() }

    suspend fun awaitEmpty() {
        lock.withLock { load() }
        items.filterNotNull().first { it.isEmpty() }
    }

    private suspend fun sendNext() {
        val entry = lock.withLock {
            val current = load()
            val first = current.firstOrNull() ?: return
            if (!first.submitted && first.measurement != null) {
                persist(listOf(first.copy(submitted = true)) + current.drop(1))
            }
            first
        }
        val measurement = entry.measurement
        if (measurement == null) repo.confirmDelete(entry.id) else repo.confirmPut(measurement, entry.submitted)
        lock.withLock {
            val current = load()
            val sent = if (measurement == null) entry else entry.copy(submitted = true)
            if (sent in current) persist(current - sent)
        }
    }

    private suspend fun load(): List<OutboxItem> =
        items.value ?: store.load().also { items.value = it }

    private suspend fun persist(updated: List<OutboxItem>) = withContext(NonCancellable) {
        store.save(updated)
        items.value = updated
    }
}
