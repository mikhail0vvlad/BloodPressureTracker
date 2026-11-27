package app.bpdiary.son.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

internal val Context.sonSettingsStore by preferencesDataStore("son_settings")

class SonSettings(private val dataStore: DataStore<Preferences>) {
    private val nameKey = stringPreferencesKey("patient_name")
    val patientName = dataStore.data.map { it[nameKey].orEmpty() }

    suspend fun setPatientName(value: String) {
        dataStore.edit { it[nameKey] = value.trim() }
    }
}
