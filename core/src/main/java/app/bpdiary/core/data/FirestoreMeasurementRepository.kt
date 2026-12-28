package app.bpdiary.core.data

import android.util.Log
import app.bpdiary.core.model.Measurement
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.Date

class FirestoreMeasurementRepository(
    private val firestore: FirebaseFirestore,
) : MeasurementRepository {
    private val collection = firestore.collection("measurements")
    private val newestFirst = collection.orderBy("takenAt", Query.Direction.DESCENDING)

    override fun newId(): String = collection.document().id

    override fun put(m: Measurement) {
        create(m).logFailure()
    }

    override suspend fun confirmPut(m: Measurement, retry: Boolean) {
        if (!retry) {
            create(m).await()
            return
        }
        // A replay must preserve any edits made after the first write reached the server.
        val document = collection.document(m.id)
        firestore.runTransaction { transaction ->
            if (!transaction.get(document).exists()) {
                transaction.set(document, MeasurementMapper.toMap(m, isNew = true))
            }
        }.await()
    }

    override fun update(m: Measurement) {
        collection.document(m.id).update(MeasurementMapper.toMap(m, isNew = false)).logFailure()
    }

    override fun delete(id: String) {
        collection.document(id).delete().logFailure()
    }

    override suspend fun confirmDelete(id: String) {
        collection.document(id).delete().await()
    }

    override fun observeAll(): Flow<List<Measurement>> = observe(newestFirst).map { it.measurements() }

    override fun observeRecent(limit: Int): Flow<MeasurementPage> =
        observe(newestFirst.limit(limit.toLong())).map { snapshot ->
            MeasurementPage(snapshot.measurements(), isFull = snapshot.size() == limit)
        }

    suspend fun cachedAll(): List<Measurement> =
        newestFirst.get(Source.CACHE).await().measurements()

    override suspend fun cachedBetween(from: Instant, to: Instant): List<Measurement> =
        collection.whereGreaterThanOrEqualTo("takenAt", Date.from(from))
            .whereLessThan("takenAt", Date.from(to))
            .get(Source.CACHE).await().measurements()

    override suspend fun awaitPendingWrites(timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) {
            try {
                firestore.waitForPendingWrites().await()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        } ?: false

    private fun create(m: Measurement) =
        collection.document(m.id).set(MeasurementMapper.toMap(m, isNew = true), SetOptions.merge())

    private fun observe(query: Query): Flow<QuerySnapshot> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) close(error)
            else if (snapshot != null) trySend(snapshot)
        }
        awaitClose { registration.remove() }
    }

    private fun QuerySnapshot.measurements(): List<Measurement> = documents.mapNotNull { doc ->
        doc.data?.let { MeasurementMapper.fromMap(doc.id, it) }
    }

    private fun Task<Void>.logFailure() {
        addOnFailureListener { Log.w("BloodPressureDiary", "Firestore write failed", it) }
    }
}
