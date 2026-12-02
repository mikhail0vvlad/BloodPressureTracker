package app.bpdiary.mom.outbox

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

interface OutboxStore {
    suspend fun load(): List<OutboxItem>
    suspend fun save(items: List<OutboxItem>)
}

class DataStoreOutboxStore(private val dataStore: DataStore<Preferences>) : OutboxStore {
    private val key = stringPreferencesKey("pending_changes")

    override suspend fun load(): List<OutboxItem> {
        val array = JSONArray(dataStore.data.first()[key] ?: "[]")
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val id = item.getString("id")
            val measurement = item.optJSONObject("measurement")?.let { data ->
                Measurement(
                    id, data.getInt("systolic"), data.getInt("diastolic"), data.getInt("pulse"),
                    Instant.parse(data.getString("takenAt")), TimeSlot.fromFirestore(data.getString("slot")),
                    data.getString("note"),
                    // Очередь, записанная до разделения на маму и папу, — мамина.
                    Person.fromFirestore(if (data.has("person")) data.getString("person") else null) ?: Person.DEFAULT,
                )
            }
            OutboxItem(id, measurement, item.optBoolean("submitted"))
        }
    }

    override suspend fun save(items: List<OutboxItem>) {
        val array = JSONArray()
        for (item in items) {
            val json = JSONObject().put("id", item.id).put("submitted", item.submitted)
            item.measurement?.let { reading ->
                json.put("measurement", JSONObject()
                    .put("systolic", reading.systolic)
                    .put("diastolic", reading.diastolic)
                    .put("pulse", reading.pulse)
                    .put("takenAt", reading.takenAt.toString())
                    .put("slot", reading.slot.firestoreValue)
                    .put("note", reading.note)
                    .put("person", reading.person.firestoreValue))
            }
            array.put(json)
        }
        dataStore.edit { it[key] = array.toString() }
    }
}
