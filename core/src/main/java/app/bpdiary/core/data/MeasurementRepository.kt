package app.bpdiary.core.data

import app.bpdiary.core.model.Measurement
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface MeasurementRepository {
    fun newId(): String
    fun put(m: Measurement)
    fun update(m: Measurement) = put(m)
    suspend fun confirmPut(m: Measurement, retry: Boolean) = put(m)
    suspend fun confirmDelete(id: String) = delete(id)
    fun delete(id: String)
    fun observeAll(): Flow<List<Measurement>>
    /** Последние замеры обоих людей, от новых к старым. Хватает, чтобы найти последний замер каждого. */
    fun observeRecent(): Flow<List<Measurement>>
    suspend fun cachedBetween(from: Instant, to: Instant): List<Measurement>
    suspend fun awaitPendingWrites(timeoutMs: Long): Boolean
}
