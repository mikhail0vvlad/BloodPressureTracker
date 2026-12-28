package app.bpdiary.mom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.mom.entry.EntryScreen
import app.bpdiary.mom.entry.EntryViewModel
import app.bpdiary.mom.entry.SavedScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** Debug-only: экран ввода с переключателем «Мама / Папа» на тестовых данных. */
class EntryPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BpTheme(momColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val scope = rememberCoroutineScope()
                        val vm = remember {
                            val repo = PreviewRepository()
                            EntryViewModel(
                                repo, repo::put, repo::delete, Clock.systemUTC(), ZoneId.systemDefault(), scope,
                            )
                        }
                        val state by vm.state.collectAsState()
                        val saved = state.saved
                        BackHandler(saved != null) { if (!state.busy) vm.backToEntry() }
                        if (saved == null) EntryScreen(state, vm, onOpenSettings = {}) else SavedScreen(saved, state, vm::undo)
                    }
                }
            }
        }
    }
}

private class PreviewRepository : MeasurementRepository {
    private val now = Instant.now()
    private val recent = MutableStateFlow(listOf(
        Measurement("dad", 142, 91, 77, now.minusSeconds(3_600), TimeSlot.MORNING, person = Person.FATHER),
        Measurement("mom", 128, 79, 66, now.minusSeconds(7_200), TimeSlot.MORNING),
    ))
    override fun newId() = UUID.randomUUID().toString()
    override fun put(m: Measurement) = recent.update { listOf(m) + it }
    override fun delete(id: String) = recent.update { list -> list.filterNot { it.id == id } }
    override fun observeAll() = recent
    override suspend fun cachedBetween(from: Instant, to: Instant) = emptyList<Measurement>()
    override suspend fun awaitPendingWrites(timeoutMs: Long) = true
}
