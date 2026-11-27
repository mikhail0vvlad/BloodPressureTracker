package app.bpdiary.mom.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.bpdiary.core.model.TimeSlot
import kotlinx.coroutines.flow.map
import java.time.LocalTime

val defaultReminderTimes = mapOf(
    TimeSlot.MORNING to LocalTime.of(9, 0),
    TimeSlot.DAY to LocalTime.of(14, 0),
    TimeSlot.EVENING to LocalTime.of(20, 0),
)

class MomSettings(private val dataStore: DataStore<Preferences>) {
    private val setupKey = booleanPreferencesKey("setup_done")
    val setupDone = dataStore.data.map { it[setupKey] ?: false }

    suspend fun finishSetup() {
        dataStore.edit { it[setupKey] = true }
    }

    private val keys = TimeSlot.entries.associateWith { stringPreferencesKey("reminder_${it.firestoreValue}") }
    val reminderTimes = dataStore.data.map { prefs ->
        defaultReminderTimes.mapValues { (slot, default) ->
            prefs[keys.getValue(slot)]?.let(LocalTime::parse) ?: default
        }
    }

    suspend fun setReminderTime(slot: TimeSlot, time: LocalTime) {
        dataStore.edit { it[keys.getValue(slot)] = time.toString() }
    }
}
