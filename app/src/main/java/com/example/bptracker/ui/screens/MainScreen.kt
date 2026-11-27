package com.example.bptracker.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.bptracker.ui.screens.DashboardScreen
import com.example.bptracker.ui.screens.DataEntryScreen
import com.example.bptracker.ui.screens.HistoryScreen
import com.example.bptracker.ui.screens.RemindersScreen
import com.example.bptracker.ui.viewmodel.BpViewModel

sealed class NavTab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Entry : NavTab("Ввод", Icons.Default.EditNote)
    object History : NavTab("История", Icons.Default.History)
    object Dashboard : NavTab("Дашборд", Icons.Default.BarChart)
    object Reminders : NavTab("Напоминания", Icons.Default.NotificationsActive)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: BpViewModel) {
    var selectedTab by remember { mutableStateOf<NavTab>(NavTab.Entry) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val tabs = listOf(NavTab.Entry, NavTab.History, NavTab.Dashboard, NavTab.Reminders)
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                NavTab.Entry -> DataEntryScreen(
                    viewModel = viewModel,
                    onRecordSaved = { selectedTab = NavTab.History }
                )
                NavTab.History -> HistoryScreen(
                    viewModel = viewModel,
                    onEditRequested = { selectedTab = NavTab.Entry }
                )
                NavTab.Dashboard -> DashboardScreen(viewModel = viewModel)
                NavTab.Reminders -> RemindersScreen()
            }
        }
    }
}
