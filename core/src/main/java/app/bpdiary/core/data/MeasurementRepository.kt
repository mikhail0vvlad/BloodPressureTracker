package app.bpdiary.core.data

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import java.time.Instant

/** Полноту страницы определяем до пропуска нераспознанных документов. */
data class MeasurementPage(val measurements: List<Measurement>, val isFull: Boolean)

interface MeasurementRepository {
    fun newId(): String
    fun put(m: Measurement)
    fun update(m: Measurement) = put(m)
    suspend fun confirmPut(m: Measurement, retry: Boolean) = put(m)
    suspend fun confirmDelete(id: String) = delete(id)
    fun delete(id: String)
    fun observeAll(): Flow<List<Measurement>>
    fun observeRecent(limit: Int): Flow<MeasurementPage> = observeAll().map {
        MeasurementPage(it.take(limit), isFull = it.size >= limit)
    }
    suspend fun cachedBetween(from: Instant, to: Instant): List<Measurement>
    suspend fun awaitPendingWrites(timeoutMs: Long): Boolean
}

/** Если один человек давно не записывал давление, его замер может быть за пределами первой страницы. */
fun MeasurementRepository.observeEntryHistory(): Flow<List<Measurement>> = flow {
    val pageSize = 60
    val recent = observeRecent(pageSize).takeWhile { page ->
        !page.isFull || Person.entries.all { person -> page.measurements.any { it.person == person } }
    }
    emitAll(recent.map { it.measurements })
    // Короткая подписка завершилась. Продолжаем следить и за правками более старых замеров.
    emitAll(observeAll())
}
