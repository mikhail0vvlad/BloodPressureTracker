package app.bpdiary.son

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.core.ui.LoginScreen
import app.bpdiary.core.ui.withRussianLocale
import kotlinx.coroutines.delay

/**
 * Debug-only: показывает экран входа с фиктивным входом, который всегда
 * отклоняет пароль. Запуск: adb shell am start -n app.bpdiary.son/.LoginPreviewActivity
 */
class LoginPreviewActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withRussianLocale())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BpTheme(if (isSystemInDarkTheme()) sonDarkColors else sonColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.safeDrawingPadding()) {
                        LoginScreen(
                            onSignIn = { _, _ ->
                                delay(1_500)
                                Result.failure(IllegalStateException("preview"))
                            },
                            title = "Давление — отчёты",
                        )
                    }
                }
            }
        }
    }
}
