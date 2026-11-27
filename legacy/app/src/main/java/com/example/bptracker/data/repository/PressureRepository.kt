package com.example.bptracker.data.repository

import com.example.bptracker.data.local.PressureDao
import com.example.bptracker.data.model.PressureRecord
import kotlinx.coroutines.flow.Flow

class PressureRepository(private val dao: PressureDao) {

    val allRecords: Flow<List<PressureRecord>> = dao.getAllRecords()

    fun getRecordsBetweenDates(startDate: String, endDate: String): Flow<List<PressureRecord>> {
        return dao.getRecordsBetweenDates(startDate, endDate)
    }

    suspend fun getRecordById(id: Long): PressureRecord? = dao.getRecordById(id)

    suspend fun insertRecord(record: PressureRecord): Long = dao.insertRecord(record)

    suspend fun updateRecord(record: PressureRecord) = dao.updateRecord(record)

    suspend fun deleteRecord(record: PressureRecord) = dao.deleteRecord(record)

    suspend fun deleteRecordById(id: Long) = dao.deleteRecordById(id)

    val avgSystolic: Flow<Float?> = dao.getAvgSystolic()
    val avgDiastolic: Flow<Float?> = dao.getAvgDiastolic()
    val avgPulse: Flow<Float?> = dao.getAvgPulse()
}
