package app.bpdiary.mom

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.mom.entry.EntryScreen
import app.bpdiary.mom.entry.EntryViewModel
import app.bpdiary.mom.entry.SavedScreen
import app.bpdiary.mom.settings.HiddenSettingsScreen
import app.bpdiary.mom.settings.MomSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.ZoneId

private val momColors = lightColorScheme(
    primary = Color(0xFF17633F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4EFDE),
    onPrimaryContainer = Color(0xFF103C29),
    surface = Color(0xFFFAFCF8),
    onSurface = Color(0xFF14241B),
    onSurfaceVariant = Color(0xFF46544A),
)

@Composable
fun MomApp(application: MomApplication) {
    MaterialTheme(colorScheme = momColors) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) {
                val services = application.services
                if (services == null) {
                    Text("Для первого запуска нужна настройка Firebase.", Modifier.padding(24.dp))
                } else {
                    val setupDone by application.settings.setupDone.collectAsState(initial = null)
                    val signedIn by services.auth.signedIn.collectAsState()
                    LaunchedEffect(setupDone, signedIn) {
                        if (setupDone == false && signedIn) application.settings.finishSetup()
                    }
                    when (setupDone) {
                        true -> MomEntry(services, application.settings)
                        false -> if (!signedIn) LoginScreen(services.auth::signIn, "Настройка дневника")
                        null -> Unit
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun MomEntry(services: MomServices, settings: MomSettings) {
    val scope = rememberCoroutineScope()
    val vm = remember(services) {
        val remote = services.auth.signedIn.flatMapLatest { signedIn ->
            if (signedIn) services.repo.observeLatest().catch { emit(null) } else flowOf(null)
        }
        val latest = combine(remote, services.outbox.loadedPending) { last, pending ->
            (pending + listOfNotNull(last)).maxByOrNull(Measurement::takenAt)
        }
        EntryViewModel(
            services.repo, services.outbox, services.outbox, Clock.systemUTC(), ZoneId.systemDefault(), scope,
            latest = latest,
        )
    }
    val state by vm.state.collectAsState()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm) {
        while (true) {
            vm.tick()
            delay(30_000)
        }
    }
    val saved = state.saved
    BackHandler(saved != null && !showSettings) { if (!state.busy) vm.backToEntry() }
    when {
        showSettings -> HiddenSettingsScreen(settings, services, onClose = { showSettings = false })
        saved == null -> EntryScreen(state, vm, onOpenSettings = { showSettings = true })
        else -> SavedScreen(saved, state, vm::undo)
    }
}
