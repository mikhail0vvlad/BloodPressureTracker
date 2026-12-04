package com.example.bptracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bptracker.data.model.PressureRecord
import com.example.bptracker.data.model.TimeOfDay
import com.example.bptracker.ui.viewmodel.BpViewModel
import com.example.bptracker.utils.CsvExporter
import com.example.bptracker.utils.FileSharingHelper
import com.example.bptracker.utils.PdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: BpViewModel,
    onEditRequested: (PressureRecord) -> Unit
) {
    val records by viewModel.filteredRecords.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedTimeFilter.collectAsState()
    val context = LocalContext.current

    var recordToDelete by remember { mutableStateOf<PressureRecord?>(null) }
    var recordToQuickEdit by remember { mutableStateOf<PressureRecord?>(null) }
    var showExportDoctorModal by remember { mutableStateOf(false) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Search & Doctor Share Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    placeholder = { Text("Поиск по дате или комментарию...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                // Dedicated Doctor Share Button
                Button(
                    onClick = { showExportDoctorModal = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Врачу", fontWeight = FontWeight.Bold)
                }
            }

            if (exportStatusMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            exportStatusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { exportStatusMessage = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Time Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { viewModel.onFilterTimeOfDay(null) },
                    label = { Text("Все (${records.size})") }
                )
                FilterChip(
                    selected = selectedFilter == TimeOfDay.MORNING,
                    onClick = { viewModel.onFilterTimeOfDay(TimeOfDay.MORNING) },
                    label = { Text("Утро") }
                )
                FilterChip(
                    selected = selectedFilter == TimeOfDay.EVENING,
                    onClick = { viewModel.onFilterTimeOfDay(TimeOfDay.EVENING) },
                    label = { Text("Вечер") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (records.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Записи не найдены", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(records, key = { it.id }) { record ->
                        RecordItemCard(
                            record = record,
                            onEdit = {
                                viewModel.editRecord(record)
                                onEditRequested(record)
                            },
                            onQuickEdit = { recordToQuickEdit = record },
                            onDelete = { recordToDelete = record }
                        )
                    }
                }
            }
        }

        // Doctor Export Modal Dialog
        if (showExportDoctorModal) {
            AlertDialog(
                onDismissRequest = { showExportDoctorModal = false },
                icon = { Icon(Icons.Default.MedicalServices, contentDescription = null, tint = Color(0xFF0288D1)) },
                title = { Text("Отчет для врачей и экспорта") },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Вы можете сформировать официальный медицинский отчет с сводкой давления за весь период и отправкой врачу через Email, Telegram или WhatsApp.",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Button 1: Export PDF
                        OutlinedButton(
                            onClick = {
                                val pdfPath = PdfExporter.exportToPdf(context, records)
                                if (pdfPath != null) {
                                    exportStatusMessage = "PDF отчёт успешно создан: $pdfPath"
                                    FileSharingHelper.shareFile(context, pdfPath, "application/pdf", "Отправить PDF врачу")
                                } else {
                                    exportStatusMessage = "Ошибка при создании PDF"
                                }
                                showExportDoctorModal = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color(0xFFD32F2F))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Сформировать и отправить PDF")
                        }

                        // Button 2: Export Excel / CSV
                        OutlinedButton(
                            onClick = {
                                val csvPath = CsvExporter.exportToCsv(context, records)
                                if (csvPath != null) {
                                    exportStatusMessage = "Excel (CSV) отчет успешно создан: $csvPath"
                                    FileSharingHelper.shareFile(context, csvPath, "text/comma-separated-values", "Отправить Excel врачу")
                                } else {
                                    exportStatusMessage = "Ошибка при создании Excel/CSV"
                                }
                                showExportDoctorModal = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = Color(0xFF388E3C))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Сформировать и отправить Excel (.csv)")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showExportDoctorModal = false }) {
                        Text("Закрыть")
                    }
                }
            )
        }

        // Delete Confirmation Dialog
        if (recordToDelete != null) {
            AlertDialog(
                onDismissRequest = { recordToDelete = null },
                icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("Удалить запись?") },
                text = {
                    Text("Вы уверены, что хотите удалить замер от ${recordToDelete?.date} (${recordToDelete?.time}, ${recordToDelete?.systolic}/${recordToDelete?.diastolic} мм рт.ст.)?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val deleted = recordToDelete
                            if (deleted != null) {
                                viewModel.deleteRecord(deleted)
                            }
                            recordToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Удалить")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { recordToDelete = null }) {
                        Text("Отмена")
                    }
                }
            )
        }

        // Quick Edit Modal Dialog
        if (recordToQuickEdit != null) {
            QuickEditDialog(
                record = recordToQuickEdit!!,
                onDismiss = { recordToQuickEdit = null },
                onSave = { updatedRecord ->
                    viewModel.quickUpdateRecord(updatedRecord)
                    recordToQuickEdit = null
                }
            )
        }
    }
}
