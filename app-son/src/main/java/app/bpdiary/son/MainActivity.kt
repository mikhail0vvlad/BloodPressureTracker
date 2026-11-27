package app.bpdiary.son

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.bpdiary.core.ui.withRussianLocale
import com.google.firebase.FirebaseApp

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withRussianLocale())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val firebase = FirebaseApp.getApps(this).firstOrNull()
        setContent { SonApp(firebase) }
    }
}
