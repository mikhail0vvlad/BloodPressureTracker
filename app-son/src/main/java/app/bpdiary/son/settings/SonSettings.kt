package app.bpdiary.son.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.bpdiary.core.model.Person
import kotlinx.coroutines.flow.map

internal val Context.sonSettingsStore by preferencesDataStore("son_settings")

class SonSettings(private val dataStore: DataStore<Preferences>) {
    // Ключ `patient_name` остался с тех пор, когда пациент был один, — это мама.
    private fun nameKey(person: Person) = stringPreferencesKey(
        when (person) {
            Person.MOTHER -> "patient_name"
            Person.FATHER -> "patient_name_father"
        },
    )

    val patientNames = dataStore.data.map { prefs -> Person.entries.associateWith { prefs[nameKey(it)].orEmpty() } }

    suspend fun setPatientNames(names: Map<Person, String>) {
        dataStore.edit { prefs -> names.forEach { (person, name) -> prefs[nameKey(person)] = name.trim() } }
    }
}
