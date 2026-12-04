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
        val today = now.atZone(zone).toLocalDate()
        // Правдоподобный дневник за две недели: утро и вечер у обоих, иногда день и заметки.
        val measurements = (0 until 14).flatMap { day ->
            val date = today.minusDays(day.toLong())
            fun at(hour: Int, minute: Int) = date.atTime(hour, minute).atZone(zone).toInstant()
            val wave = listOf(0, 4, -3, 7, 2, -5, 9, 1, -2, 5, 3, -4, 6, 0)[day]
            listOf(
                Measurement("m-am-$day", 126 + wave, 79 + wave / 2, 64 + day % 5, at(8, 10 + day), TimeSlot.MORNING),
                Measurement("f-am-$day", 134 + wave / 2, 86 + day % 4, 71 + day % 6, at(7, 40 + day), TimeSlot.MORNING, person = Person.FATHER),
                Measurement(
                    "m-pm-$day", 133 + wave, 82 + wave / 3, 68 + day % 4, at(20, 30 + day), TimeSlot.EVENING,
                    note = if (day == 1) "после прогулки" else "",
                ),
                Measurement("f-pm-$day", 141 + wave / 2, 90 + day % 3, 75 + day % 5, at(21, 5 + day), TimeSlot.EVENING, person = Person.FATHER),
            ) + if (day % 3 == 2) {
                listOf(Measurement("m-day-$day", 129 + wave, 80, 70, at(14, 20), TimeSlot.DAY, note = "после лекарства"))
            } else {
                emptyList()
            }
        }.filter { it.takenAt <= now }.sortedByDescending(Measurement::takenAt)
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
