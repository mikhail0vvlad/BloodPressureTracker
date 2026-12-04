package app.bpdiary.son

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.BpTheme
import app.bpdiary.core.ui.SlotIcon

/** Debug-only: иконки времени суток так, как они стоят в приложениях. */
class SlotIconPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BpTheme(if (isSystemInDarkTheme()) sonDarkColors else sonColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.safeDrawingPadding().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        for (slot in TimeSlot.entries) {
                            // Плашка с маминого экрана (цвета маминой темы).
                            Row(
                                Modifier.background(Color(0xFFCDEBD8), RoundedCornerShape(50))
                                    .padding(start = 22.dp, end = 30.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SlotIcon(slot, size = 46.dp)
                                Text(slot.labelRu, fontSize = 46.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B3A24))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            for (slot in TimeSlot.entries) {
                                Box(
                                    Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { SlotIcon(slot, size = 30.dp) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (slot in TimeSlot.entries) SlotIcon(slot, size = 104.dp)
                        }
                    }
                }
            }
        }
    }
}
