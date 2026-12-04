package com.example.bptracker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bptracker.data.local.AppDatabase
import com.example.bptracker.data.model.BpCategory
import com.example.bptracker.data.model.PressureRecord
import com.example.bptracker.data.model.TimeOfDay
import com.example.bptracker.data.repository.PressureRepository
import com.example.bptracker.widget.BpAppWidgetProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class FormState(
    val date: String = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
    val time: String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    val systolic: String = "120",
    val diastolic: String = "80",
    val pulse: String = "70",
    val comment: String = "",
    val editingRecordId: Long? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

data class DashboardStats(
    val totalCount: Int = 0,
    val avgSystolic: Int = 0,
    val avgDiastolic: Int = 0,
    val avgPulse: Int = 0,
    val minSystolic: Int = 0,
    val maxSystolic: Int = 0,
    val categoryDistribution: Map<BpCategory, Int> = emptyMap(),
    val morningVsEvening: MorningVsEveningStats = MorningVsEveningStats()
)

data class MorningVsEveningStats(
    val avgMorningSys: Int = 0,
    val avgMorningDia: Int = 0,
    val avgEveningSys: Int = 0,
    val avgEveningDia: Int = 0
)

class BpViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PressureRepository
    val records: StateFlow<List<PressureRecord>>

    private val _formState = MutableStateFlow(FormState())
    val formState: StateFlow<FormState> = _formState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTimeFilter = MutableStateFlow<TimeOfDay?>(null)
    val selectedTimeFilter: StateFlow<TimeOfDay?> = _selectedTimeFilter.asStateFlow()

    private var lastDeletedRecord: PressureRecord? = null

    val filteredRecords: StateFlow<List<PressureRecord>>
    val dashboardStats: StateFlow<DashboardStats>

    init {
        val dao = AppDatabase.getDatabase(application).pressureDao()
        repository = PressureRepository(dao)

        records = repository.allRecords.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        filteredRecords = combine(records, searchQuery, selectedTimeFilter) { list, query, filter ->
            list.filter { rec ->
                val matchesQuery = query.isEmpty() ||
                        rec.date.contains(query, ignoreCase = true) ||
                        rec.comment.contains(query, ignoreCase = true) ||
                        rec.systolic.toString().contains(query) ||
                        rec.diastolic.toString().contains(query)
                val matchesFilter = filter == null || rec.timeOfDay == filter
                matchesQuery && matchesFilter
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        dashboardStats = records.map { list ->
            calculateStats(list)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DashboardStats()
        )
    }

    private fun calculateStats(list: List<PressureRecord>): DashboardStats {
        if (list.isEmpty()) return DashboardStats()

        val totalCount = list.size
        val avgSys = list.map { it.systolic }.average().toInt()
        val avgDia = list.map { it.diastolic }.average().toInt()
        val avgPulse = list.map { it.pulse }.average().toInt()
        val minSys = list.minOf { it.systolic }
        val maxSys = list.maxOf { it.systolic }

        val dist = list.groupingBy { it.category }.eachCount()

        val morningList = list.filter { it.timeOfDay == TimeOfDay.MORNING }
        val eveningList = list.filter { it.timeOfDay == TimeOfDay.EVENING }

        val morningSysAvg = if (morningList.isNotEmpty()) morningList.map { it.systolic }.average().toInt() else 0
        val morningDiaAvg = if (morningList.isNotEmpty()) morningList.map { it.diastolic }.average().toInt() else 0
        val eveningSysAvg = if (eveningList.isNotEmpty()) eveningList.map { it.systolic }.average().toInt() else 0
        val eveningDiaAvg = if (eveningList.isNotEmpty()) eveningList.map { it.diastolic }.average().toInt() else 0

        return DashboardStats(
            totalCount = totalCount,
            avgSystolic = avgSys,
            avgDiastolic = avgDia,
            avgPulse = avgPulse,
            minSystolic = minSys,
            maxSystolic = maxSys,
            categoryDistribution = dist,
            morningVsEvening = MorningVsEveningStats(
                avgMorningSys = morningSysAvg,
                avgMorningDia = morningDiaAvg,
                avgEveningSys = eveningSysAvg,
                avgEveningDia = eveningDiaAvg
            )
        )
    }

    fun onDateChange(date: String) {
        _formState.update { it.copy(date = date) }
    }

    fun onTimeChange(time: String) {
        _formState.update { it.copy(time = time) }
    }

    fun onTimeOfDayChange(timeOfDay: TimeOfDay) {
        _formState.update { it.copy(timeOfDay = timeOfDay) }
    }

    fun onSystolicChange(sys: String) {
        _formState.update { it.copy(systolic = sys) }
    }

    fun onDiastolicChange(dia: String) {
        _formState.update { it.copy(diastolic = dia) }
    }

    fun onPulseChange(pulse: String) {
        _formState.update { it.copy(pulse = pulse) }
    }

    fun onCommentChange(comment: String) {
        _formState.update { it.copy(comment = comment) }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterTimeOfDay(filter: TimeOfDay?) {
        _selectedTimeFilter.value = filter
    }

    fun editRecord(record: PressureRecord) {
        _formState.value = FormState(
            date = record.date,
            time = record.time,
            timeOfDay = record.timeOfDay,
            systolic = record.systolic.toString(),
            diastolic = record.diastolic.toString(),
            pulse = record.pulse.toString(),
            comment = record.comment,
            editingRecordId = record.id
        )
    }

    fun resetForm() {
        _formState.value = FormState()
    }

    fun saveRecord(onSuccess: () -> Unit = {}) {
        val state = _formState.value
        val sysInt = state.systolic.toIntOrNull()
        val diaInt = state.diastolic.toIntOrNull()
        val pulseInt = state.pulse.toIntOrNull()

        if (sysInt == null || sysInt !in 40..300) {
            _formState.update { it.copy(errorMessage = "Введите корректное систолическое давление (40-300)") }
            return
        }
        if (diaInt == null || diaInt !in 30..200) {
            _formState.update { it.copy(errorMessage = "Введите корректное диастолическое давление (30-200)") }
            return
        }
        if (pulseInt == null || pulseInt !in 30..250) {
            _formState.update { it.copy(errorMessage = "Введите корректную частоту пульса (30-250)") }
            return
        }

        viewModelScope.launch {
            val record = PressureRecord(
                id = state.editingRecordId ?: 0,
                date = state.date,
                time = state.time,
                timeOfDay = state.timeOfDay,
                systolic = sysInt,
                diastolic = diaInt,
                pulse = pulseInt,
                comment = state.comment.trim()
            )

            if (state.editingRecordId != null) {
                repository.updateRecord(record)
                _formState.update { it.copy(successMessage = "Запись от ${record.date} успешно обновлена!") }
            } else {
                repository.insertRecord(record)
                _formState.update { it.copy(successMessage = "Новое измерение успешно сохранено!") }
            }

            BpAppWidgetProvider.updateAllWidgets(getApplication())
            resetForm()
            onSuccess()
        }
    }

    fun quickUpdateRecord(record: PressureRecord, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateRecord(record)
            BpAppWidgetProvider.updateAllWidgets(getApplication())
            onSuccess()
        }
    }

    fun deleteRecord(record: PressureRecord) {
        lastDeletedRecord = record
        viewModelScope.launch {
            repository.deleteRecord(record)
            BpAppWidgetProvider.updateAllWidgets(getApplication())
            if (_formState.value.editingRecordId == record.id) {
                resetForm()
            }
        }
    }

    fun deleteRecordById(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRecordById(id)
            BpAppWidgetProvider.updateAllWidgets(getApplication())
            if (_formState.value.editingRecordId == id) {
                resetForm()
            }
            onDone()
        }
    }

    fun undoDelete() {
        val record = lastDeletedRecord ?: return
        viewModelScope.launch {
            repository.insertRecord(record)
            BpAppWidgetProvider.updateAllWidgets(getApplication())
            lastDeletedRecord = null
        }
    }

    fun clearMessages() {
        _formState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
