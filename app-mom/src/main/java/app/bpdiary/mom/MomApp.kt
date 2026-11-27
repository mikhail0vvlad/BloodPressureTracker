package app.bpdiary.mom

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.bpdiary.core.auth.AuthRepository
import app.bpdiary.core.data.FirestoreMeasurementRepository
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.mom.entry.EntryScreen
import app.bpdiary.mom.entry.EntryViewModel
import app.bpdiary.mom.entry.SavedScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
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
fun MomApp(firebase: FirebaseApp?) {
    MaterialTheme(colorScheme = momColors) {
        Surface(Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Box(Modifier.safeDrawingPadding()) {
                if (firebase == null) {
                    Text("Для первого запуска нужна настройка Firebase.", Modifier.padding(24.dp))
                } else {
                    val auth = remember(firebase) { AuthRepository(FirebaseAuth.getInstance(firebase)) }
                    val repo = remember(firebase) { FirestoreMeasurementRepository(FirebaseFirestore.getInstance(firebase)) }
                    DisposableEffect(auth) { onDispose(auth::close) }
                    val signedIn by auth.signedIn.collectAsState()
                    if (signedIn) MomEntry(repo) else LoginScreen(auth::signIn, "Настройка дневника")
                }
            }
        }
    }
}

@Composable
private fun MomEntry(repo: FirestoreMeasurementRepository) {
    val scope = rememberCoroutineScope()
    val vm = remember(repo) {
        EntryViewModel(repo, repo::put, repo::delete, Clock.systemUTC(), ZoneId.systemDefault(), scope)
    }
    val state by vm.state.collectAsState()
    LaunchedEffect(vm) {
        while (true) {
            vm.tick()
            delay(30_000)
        }
    }
    val saved = state.saved
    BackHandler(saved != null, onBack = vm::backToEntry)
    if (saved == null) EntryScreen(state, vm) else SavedScreen(saved, state.undoAvailable, vm::undo)
}
