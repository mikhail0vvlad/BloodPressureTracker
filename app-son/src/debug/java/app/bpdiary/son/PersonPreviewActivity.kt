package app.bpdiary.son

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.Person
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.son.list.ListScreen
import app.bpdiary.son.list.ListState
import app.bpdiary.son.report.ReportScreen
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Debug-only: список и отчёт на тестовых данных мамы и папы, без входа в семейный аккаунт.
 * `--es screen report` открывает сразу отчёт.
 */
class PersonPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startWithReport = intent.getStringExtra("screen") == "report"
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val measurements = (0 until 6).flatMap { day ->
            val base = now.truncatedTo(ChronoUnit.HOURS).minus(day.toLong(), ChronoUnit.DAYS)
            listOf(
                Measurement("m$day", 128 + day * 3, 80 + day, 66, base.minusSeconds(3_600), TimeSlot.MORNING),
                Measurement("f$day", 138 + day, 88 + day, 74, base.minusSeconds(1_800), TimeSlot.MORNING, person = Person.FATHER),
            )
        }.sortedByDescending(Measurement::takenAt)
        setContent {
            BpTheme(if (isSystemInDarkTheme()) sonDarkColors else sonColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        var report by remember { mutableStateOf(startWithReport) }
                        var person by remember { mutableStateOf(Person.DEFAULT) }
                        val state = ListState(measurements, loading = false)
                        if (report) {
                            ReportScreen(
                                state, mapOf(Person.MOTHER to "Иванова Мария Петровна", Person.FATHER to ""),
                                person, { person = it }, zone,
                                onOpenSettings = {}, onClose = { report = false },
                            )
                        } else {
                            ListScreen(state, now, zone, onEdit = {}, onReport = { report = true }, onSettings = {}, onRetry = {})
                        }
                    }
                }
            }
        }
    }
}
