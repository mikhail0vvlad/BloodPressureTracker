package app.bpdiary.mom

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import app.bpdiary.core.auth.AuthRepository
import app.bpdiary.core.data.FirestoreMeasurementRepository
import app.bpdiary.mom.outbox.DataStoreOutboxStore
import app.bpdiary.mom.outbox.Outbox
import app.bpdiary.mom.settings.MomSettings
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private val Context.settingsStore by preferencesDataStore("mom_settings")
private val Context.outboxStore by preferencesDataStore("measurement_outbox")

class MomApplication : Application() {
    val settings by lazy { MomSettings(settingsStore) }
    val services by lazy {
        FirebaseApp.getApps(this).firstOrNull()?.let { firebase ->
            val auth = AuthRepository(FirebaseAuth.getInstance(firebase))
            val repo = FirestoreMeasurementRepository(FirebaseFirestore.getInstance(firebase))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            MomServices(auth, repo, Outbox(repo, DataStoreOutboxStore(outboxStore), auth.signedIn, scope))
        }
    }
}

data class MomServices(
    val auth: AuthRepository,
    val repo: FirestoreMeasurementRepository,
    val outbox: Outbox,
)
