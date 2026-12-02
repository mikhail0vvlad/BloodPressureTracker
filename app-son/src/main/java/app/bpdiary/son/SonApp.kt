package app.bpdiary.son

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.bpdiary.core.auth.AuthRepository
import app.bpdiary.core.data.MeasurementRepository
import app.bpdiary.core.data.FirestoreMeasurementRepository
import app.bpdiary.core.model.Person
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.son.edit.EditScreen
import app.bpdiary.son.edit.EditViewModel
import app.bpdiary.son.list.ListScreen
import app.bpdiary.son.list.ListViewModel
import app.bpdiary.son.report.ReportScreen
import app.bpdiary.son.settings.SettingsScreen
import app.bpdiary.son.settings.SonSettings
import app.bpdiary.son.settings.sonSettingsStore
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

internal val sonColors = lightColorScheme(
    primary = Color(0xFF2B5C8F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E3F4),
    onPrimaryContainer = Color(0xFF0E2B48),
    secondary = Color(0xFF52606F),
    secondaryContainer = Color(0xFFDDE6F1),
    onSecondaryContainer = Color(0xFF16212D),
    tertiary = Color(0xFF2E7D5B),
    tertiaryContainer = Color(0xFFD3EEDF),
    onTertiaryContainer = Color(0xFF0B3523),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF161C24),
    surface = Color(0xFFF3F5F9),
    onSurface = Color(0xFF161C24),
    surfaceVariant = Color(0xFFE0E6EE),
    onSurfaceVariant = Color(0xFF55606E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFEDF1F6),
    surfaceContainerHigh = Color(0xFFE7ECF2),
    surfaceContainerHighest = Color(0xFFE1E7EE),
    outline = Color(0xFF7A8594),
    outlineVariant = Color(0xFFD3DAE3),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFADEDC),
    onErrorContainer = Color(0xFF5C1210),
)

internal val sonDarkColors = darkColorScheme(
    primary = Color(0xFFA4C8F0),
    onPrimary = Color(0xFF0B3050),
    primaryContainer = Color(0xFF1E4670),
    onPrimaryContainer = Color(0xFFD5E3F4),
    secondary = Color(0xFFB9C7D8),
    secondaryContainer = Color(0xFF2C3846),
    onSecondaryContainer = Color(0xFFDDE6F1),
    tertiary = Color(0xFF8FD5B2),
    tertiaryContainer = Color(0xFF15402C),
    onTertiaryContainer = Color(0xFFC6F0D9),
    background = Color(0xFF0F1318),
    onBackground = Color(0xFFE1E5EB),
    surface = Color(0xFF0F1318),
    onSurface = Color(0xFFE1E5EB),
    surfaceVariant = Color(0xFF333B45),
    onSurfaceVariant = Color(0xFFAEB8C4),
    surfaceContainerLowest = Color(0xFF1A2028),
    surfaceContainerLow = Color(0xFF161B21),
    surfaceContainer = Color(0xFF222932),
    surfaceContainerHigh = Color(0xFF29313A),
    surfaceContainerHighest = Color(0xFF313943),
    outline = Color(0xFF87919D),
    outlineVariant = Color(0xFF3A434E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A16),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun SonApp(firebase: FirebaseApp?) {
    BpTheme(if (isSystemInDarkTheme()) sonDarkColors else sonColors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.safeDrawingPadding()) {
                if (firebase == null) {
                    Text("Для первого запуска нужна настройка Firebase.", Modifier.padding(24.dp))
                } else {
                    val auth = remember(firebase) { AuthRepository(FirebaseAuth.getInstance(firebase)) }
                    val repo = remember(firebase) { FirestoreMeasurementRepository(FirebaseFirestore.getInstance(firebase)) }
                    DisposableEffect(auth) { onDispose(auth::close) }
                    val signedIn by auth.signedIn.collectAsState()
                    if (signedIn) Diary(repo, auth::signOut) else LoginScreen(auth::signIn, "Давление — отчёты")
                }
            }
        }
    }
}

private enum class Screen { LIST, EDIT, REPORT, SETTINGS }

@Composable
private fun Diary(repo: MeasurementRepository, onSignOut: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val settings = remember(context) { SonSettings(context.sonSettingsStore) }
    val patientNames by settings.patientNames.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val vm = remember(repo) { ListViewModel(repo, scope) }
    val state by vm.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
    // Живёт выше экрана отчёта, чтобы выбор не сбрасывался после перехода в настройки за ФИО.
    var reportPerson by rememberSaveable { mutableStateOf(Person.DEFAULT) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(Instant.now()) }
    val zone = ZoneId.systemDefault()
    val back = { screen = Screen.LIST }
    BackHandler(screen != Screen.LIST, onBack = back)

    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(60_000)
        }
    }

    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            val forward = initialState == Screen.LIST || (initialState == Screen.REPORT && targetState == Screen.SETTINGS)
            val enter = slideInHorizontally(tween(300)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(300))
            val exit = slideOutHorizontally(tween(300)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(200))
            enter togetherWith exit
        },
        label = "sonScreen",
    ) { target ->
        when (target) {
            Screen.LIST -> ListScreen(
                state, now, zone,
                onEdit = { selectedId = it.id; screen = Screen.EDIT },
                onReport = { screen = Screen.REPORT },
                onSettings = { screen = Screen.SETTINGS },
                onRetry = vm::retry,
            )
            Screen.EDIT -> {
                val found = state.measurements.find { it.id == selectedId }
                val kept = remember(selectedId) { mutableStateOf(found) }
                if (found != null) kept.value = found
                // Пока экран уезжает после удаления, показываем последнюю версию записи.
                val selected = if (target == screen) found else kept.value
                if (selected == null) {
                    Placeholder(if (state.loading) "Загружаем замер…" else "Замер недоступен", back)
                } else {
                    val editor = remember(selected.id) { EditViewModel(repo, selected, zone) }
                    EditScreen(editor, back)
                }
            }
            Screen.REPORT -> ReportScreen(
                state, patientNames, reportPerson, { reportPerson = it }, zone,
                onOpenSettings = { screen = Screen.SETTINGS },
                onClose = back,
                today = now.atZone(zone).toLocalDate(),
            )
            Screen.SETTINGS -> SettingsScreen(settings, patientNames, onSignOut, back)
        }
    }
}

@Composable
private fun Placeholder(title: String, onClose: () -> Unit) {
    BpScreen("", onBack = onClose) { padding ->
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(padding).padding(20.dp))
    }
}
