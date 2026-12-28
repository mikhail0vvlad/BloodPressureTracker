package app.bpdiary.mom

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.bpdiary.core.data.observeEntryHistory
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.core.update.UpdateBanner
import app.bpdiary.mom.entry.EntryScreen
import app.bpdiary.mom.entry.EntryViewModel
import app.bpdiary.mom.entry.SavedScreen
import app.bpdiary.mom.reminders.ReminderScheduler
import app.bpdiary.mom.settings.HiddenSettingsScreen
import app.bpdiary.mom.setup.SetupScreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId

internal val momColors = lightColorScheme(
    primary = Color(0xFF1B6B45),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBD8),
    onPrimaryContainer = Color(0xFF0B3A24),
    secondary = Color(0xFF4E6355),
    secondaryContainer = Color(0xFFD9EADF),
    onSecondaryContainer = Color(0xFF13261B),
    background = Color(0xFFF4F8F2),
    onBackground = Color(0xFF15231B),
    surface = Color(0xFFF4F8F2),
    onSurface = Color(0xFF15231B),
    surfaceVariant = Color(0xFFDDE6DD),
    onSurfaceVariant = Color(0xFF4A574E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FBF8),
    surfaceContainer = Color(0xFFEDF2EC),
    surfaceContainerHigh = Color(0xFFE7EDE6),
    surfaceContainerHighest = Color(0xFFE1E8E0),
    outline = Color(0xFF77847A),
    outlineVariant = Color(0xFFD0DAD1),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFADEDC),
    onErrorContainer = Color(0xFF5C1210),
)

@Composable
internal fun MomApp(application: MomApplication, reminder: ReminderOpen?) {
    BpTheme(momColors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val glow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            Column(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(glow, Color.Transparent), endY = 900f))
                    .safeDrawingPadding(),
            ) {
                UpdateBanner("bpdiary-mom.apk")
                Box(Modifier.weight(1f)) { MomContent(application, reminder) }
            }
        }
    }
}

@Composable
private fun MomContent(application: MomApplication, reminder: ReminderOpen?) {
    val services = application.services
    if (services == null) {
        Text("Для первого запуска нужна настройка Firebase.", Modifier.padding(24.dp))
    } else {
        val setupDone by application.settings.setupDone.collectAsState(initial = null)
        val scope = rememberCoroutineScope()
        when (setupDone) {
            true -> MomEntry(application, services, reminder)
            false -> SetupScreen(services.auth) {
                scope.launch {
                    application.settings.finishSetup()
                    ReminderScheduler.scheduleAll(application)
                }
            }
            null -> Unit
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun MomEntry(application: MomApplication, services: MomServices, reminder: ReminderOpen?) {
    val scope = rememberCoroutineScope()
    val vm = remember(services) {
        val remote = services.auth.signedIn.flatMapLatest { signedIn ->
            val cached = flow { emit(services.repo.cachedAll()) }.catch { emit(emptyList()) }
            if (signedIn) {
                services.repo.observeEntryHistory().catch { emitAll(cached) }
            } else {
                cached
            }
        }
        val recent = services.outbox.withPending(remote)
        EntryViewModel(
            services.repo, services.outbox, services.outbox, Clock.systemUTC(), ZoneId.systemDefault(), scope,
            initialSlot = reminder?.slot,
            recent = recent,
        )
    }
    val state by vm.state.collectAsState()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(reminder) {
        if (reminder != null) {
            vm.state.first { !it.busy }
            showPermissions = false
            showSettings = false
            vm.selectReminderSlot(reminder.slot)
        }
    }
    // Каждое открытие приложения начинается с мамы, даже если папа оставил переключатель на себе.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onHidden() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onShown() }
    LaunchedEffect(vm) {
        while (true) {
            vm.tick()
            delay(30_000)
        }
    }
    val saved = state.saved
    BackHandler(showPermissions) { showPermissions = false }
    BackHandler(saved != null && !showSettings && !showPermissions) { if (!state.busy) vm.backToEntry() }
    val screen = when {
        showPermissions -> MomScreen.PERMISSIONS
        showSettings -> MomScreen.SETTINGS
        saved == null -> MomScreen.ENTRY
        else -> MomScreen.SAVED
    }
    var lastSaved by remember { mutableStateOf<Measurement?>(null) }
    if (saved != null) lastSaved = saved
    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            if (targetState == MomScreen.SAVED) {
                (fadeIn(tween(220)) + scaleIn(tween(320), initialScale = 0.92f)) togetherWith fadeOut(tween(160))
            } else {
                fadeIn(tween(260)) togetherWith (fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.96f))
            }
        },
        label = "momScreen",
    ) { target ->
        when (target) {
            MomScreen.PERMISSIONS -> SetupScreen(services.auth) {
                showPermissions = false
                scope.launch { ReminderScheduler.scheduleAll(application) }
            }
            MomScreen.SETTINGS -> HiddenSettingsScreen(
                application.settings,
                services,
                onClose = { showSettings = false },
                onOpenPermissions = { showPermissions = true },
                onReminderChange = { scope.launch { ReminderScheduler.scheduleAll(application) } },
            )
            MomScreen.ENTRY -> EntryScreen(state, vm, onOpenSettings = { showSettings = true })
            MomScreen.SAVED -> lastSaved?.let { SavedScreen(it, state, vm::undo) }
        }
    }
}

private enum class MomScreen { PERMISSIONS, SETTINGS, ENTRY, SAVED }
