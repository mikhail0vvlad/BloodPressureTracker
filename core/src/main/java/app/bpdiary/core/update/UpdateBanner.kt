package app.bpdiary.core.update

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Плашка «Есть новая версия» сверху экрана. Сама проверяет обновления при каждом
 * открытии приложения; пока обновлений нет, места не занимает.
 * [assetName] — имя APK этого приложения в релизе на GitHub.
 */
@Composable
fun UpdateBanner(assetName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val state by AppUpdater.state.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        scope.launch { AppUpdater.check(context.applicationContext, assetName) }
    }
    // Окно установки открываем только с экрана на переднем плане: из фона Android его не покажет.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            AppUpdater.confirmation.filterNotNull().collect { confirm ->
                AppUpdater.confirmation.value = null
                try {
                    context.startActivity(confirm)
                } catch (e: ActivityNotFoundException) {
                    Log.w("UpdateBanner", "Нет окна установки", e)
                }
            }
        }
    }

    AnimatedVisibility(state != UpdateState.None, modifier) {
        val install: () -> Unit = { scope.launch { AppUpdater.install(context) } }
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (val s = state) {
                    is UpdateState.Available -> Action("Есть новая версия ${s.release.versionName}", "Обновить", install)
                    is UpdateState.Downloading -> {
                        Text("Загружаем обновление…", style = MaterialTheme.typography.titleMedium)
                        val progress = s.progress
                        if (progress == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    is UpdateState.Confirming -> Action("Нажмите «Обновить» в окне Android", "Ещё раз", install)
                    is UpdateState.Failed -> Action(s.message, "Повторить", install)
                    UpdateState.None -> Unit
                }
            }
        }
    }
}

@Composable
private fun Action(text: String, button: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Button(onClick, Modifier.heightIn(min = 48.dp)) { Text(button) }
    }
}
