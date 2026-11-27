package com.example.bptracker.data.local

import androidx.room.*
import com.example.bptracker.data.model.PressureRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface PressureDao {

    @Query("SELECT * FROM pressure_records ORDER BY date DESC, time DESC, id DESC")
    fun getAllRecords(): Flow<List<PressureRecord>>

    @Query("SELECT * FROM pressure_records WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC, time ASC")
    fun getRecordsBetweenDates(startDate: String, endDate: String): Flow<List<PressureRecord>>

    @Query("SELECT * FROM pressure_records WHERE id = :id")
    suspend fun getRecordById(id: Long): PressureRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: PressureRecord): Long

    @Update
    suspend fun updateRecord(record: PressureRecord)

    @Delete
    suspend fun deleteRecord(record: PressureRecord)

    @Query("DELETE FROM pressure_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("SELECT AVG(systolic) FROM pressure_records")
    fun getAvgSystolic(): Flow<Float?>

    @Query("SELECT AVG(diastolic) FROM pressure_records")
    fun getAvgDiastolic(): Flow<Float?>

    @Query("SELECT AVG(pulse) FROM pressure_records")
    fun getAvgPulse(): Flow<Float?>
}
