package com.example.bptracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.bptracker.ui.screens.MainScreen
import com.example.bptracker.ui.viewmodel.BpViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BpViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val customColorScheme = lightColorScheme(
            primary = Color(0xFF0288D1),
            secondary = Color(0xFF0097A7),
            tertiary = Color(0xFFE53935)
        )

        setContent {
            MaterialTheme(colorScheme = customColorScheme) {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
