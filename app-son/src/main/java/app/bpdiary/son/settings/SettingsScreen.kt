package app.bpdiary.son.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: SonSettings,
    patientName: String?,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose) { Text("Назад") }
        Text("Настройки", style = MaterialTheme.typography.headlineMedium)
        if (patientName != null) {
            var name by rememberSaveable { mutableStateOf(patientName) }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; failed = false },
                label = { Text("ФИО пациента") },
                enabled = !saving,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (failed) Text("Не получилось сохранить ФИО.", color = MaterialTheme.colorScheme.error)
            Button(enabled = !saving, onClick = {
                saving = true
                scope.launch {
                    try {
                        settings.setPatientName(name)
                        onClose()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed = true
                    } finally {
                        saving = false
                    }
                }
            }) { Text("Сохранить") }
        }
        TextButton(enabled = !saving, onClick = onSignOut) { Text("Выйти") }
    }
}
