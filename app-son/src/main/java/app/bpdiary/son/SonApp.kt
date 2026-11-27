package app.bpdiary.son

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

private val sonColors = lightColorScheme(
    primary = Color(0xFF245986),
    onPrimary = Color.White,
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF182434),
    onSurfaceVariant = Color(0xFF485565),
    error = Color(0xFFA52020),
)

@Composable
fun SonApp(firebase: FirebaseApp?) {
    MaterialTheme(colorScheme = sonColors) {
        Surface(Modifier.fillMaxSize()) {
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
    val patientName by settings.patientName.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val vm = remember(repo) { ListViewModel(repo, scope) }
    val state by vm.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(Instant.now()) }
    val zone = ZoneId.systemDefault()
    val back = { screen = Screen.LIST; selectedId = null }
    BackHandler(screen != Screen.LIST, onBack = back)

    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(60_000)
        }
    }

    when (screen) {
        Screen.LIST -> ListScreen(
            state, now, zone,
            onEdit = { selectedId = it.id; screen = Screen.EDIT },
            onReport = { screen = Screen.REPORT },
            onSettings = { screen = Screen.SETTINGS },
            onRetry = vm::retry,
        )
        Screen.EDIT -> {
            val selected = state.measurements.find { it.id == selectedId }
            if (selected == null) {
                Placeholder(if (state.loading) "Загружаем замер…" else "Замер недоступен", back)
            } else {
                val editor = remember(selected.id) { EditViewModel(repo, selected, zone) }
                EditScreen(editor, back)
            }
        }
        Screen.REPORT -> ReportScreen(
            state, patientName, zone,
            onOpenSettings = { screen = Screen.SETTINGS },
            onClose = back,
            today = now.atZone(zone).toLocalDate(),
        )
        Screen.SETTINGS -> SettingsScreen(settings, patientName, onSignOut, back)
    }
}

@Composable
private fun Placeholder(title: String, onClose: () -> Unit) {
    Column(Modifier.padding(20.dp)) {
        TextButton(onClick = onClose) { Text("Назад") }
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}
