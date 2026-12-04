package app.bpdiary.son.list

import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListState(
    val measurements: List<Measurement> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
)

class ListViewModel(private val repo: MeasurementRepository, private val scope: CoroutineScope) {
    private val mutableState = MutableStateFlow(ListState())
    val state = mutableState.asStateFlow()
    private var listener: Job? = null

    init {
        retry()
    }

    fun retry() {
        listener?.cancel()
        mutableState.update { it.copy(loading = true, failed = false) }
        listener = scope.launch {
            repo.observeAll().catch {
                mutableState.update { it.copy(loading = false, failed = true) }
            }.collect { measurements ->
                mutableState.value = ListState(measurements, loading = false)
            }
        }
    }
}
