package app.bpdiary.son.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import app.bpdiary.core.ui.BpScreen
import app.bpdiary.core.ui.SectionCard
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import app.bpdiary.core.model.Person
import app.bpdiary.core.ui.PersonIcon
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: SonSettings,
    patientNames: Map<Person, String>?,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    BpScreen("Настройки", onBack = onClose) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (patientNames != null) {
                SectionCard(title = "Пациенты") {
                    var motherName by rememberSaveable { mutableStateOf(patientNames.getValue(Person.MOTHER)) }
                    var fatherName by rememberSaveable { mutableStateOf(patientNames.getValue(Person.FATHER)) }
                    NameField(Person.MOTHER, motherName, enabled = !saving) { motherName = it; failed = false }
                    NameField(Person.FATHER, fatherName, enabled = !saving) { fatherName = it; failed = false }
                    if (failed) Text("Не получилось сохранить ФИО.", color = MaterialTheme.colorScheme.error)
                    Button(enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), onClick = click@{
                        if (saving) return@click
                        saving = true
                        scope.launch {
                            try {
                                settings.setPatientNames(mapOf(Person.MOTHER to motherName, Person.FATHER to fatherName))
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
            }
            SectionCard(title = "Аккаунт") {
                OutlinedButton(
                    enabled = !saving,
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Выйти из аккаунта")
                }
            }
        }
    }
}

@Composable
private fun NameField(person: Person, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("ФИО ${person.genitiveRu}") },
        supportingText = { Text("Попадёт в шапку отчёта для врача") },
        leadingIcon = { PersonIcon(person, size = 26.dp) },
        enabled = enabled,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}
