package com.example.bptracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime

enum class TimeOfDay(val labelRu: String) {
    MORNING("утро"),
    EVENING("вечер"),
    CUSTOM("другое")
}

enum class BpCategory(
    val titleRu: String,
    val descriptionRu: String,
    val colorHex: Long
) {
    OPTIMAL("Оптимальное", "САД < 120 и ДАД < 80", 0xFF2E7D32),
    NORMAL("Нормальное", "САД 120-129 и/или ДАД 80-84", 0xFF4CAF50),
    HIGH_NORMAL("Высокое нормальное", "САД 130-139 и/или ДАД 85-89", 0xFFFBC02D),
    STAGE_1("Гипертония 1 степени", "САД 140-159 и/или ДАД 90-99", 0xFFFB8C00),
    STAGE_2("Гипертония 2 степени", "САД 160-179 и/или ДАД 100-109", 0xFFE53935),
    STAGE_3("Гипертония 3 степени", "САД >= 180 и/или ДАД >= 110", 0xFFB71C1C),
    HYPOTENSION("Гипотония", "САД < 90 или ДАД < 60", 0xFF1E88E5);

    companion object {
        fun classify(systolic: Int, diastolic: Int): BpCategory {
            return when {
                systolic < 90 || diastolic < 60 -> HYPOTENSION
                systolic >= 180 || diastolic >= 110 -> STAGE_3
                systolic >= 160 || diastolic >= 100 -> STAGE_2
                systolic >= 140 || diastolic >= 90 -> STAGE_1
                systolic >= 130 || diastolic >= 85 -> HIGH_NORMAL
                systolic >= 120 || diastolic >= 80 -> NORMAL
                else -> OPTIMAL
            }
        }
    }
}

@Entity(tableName = "pressure_records")
data class PressureRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val time: String, // HH:mm
    val timeOfDay: TimeOfDay, // MORNING, EVENING, CUSTOM
    val systolic: Int, // Верхнее давление (мм рт. ст.)
    val diastolic: Int, // Нижнее давление (мм рт. ст.)
    val pulse: Int, // Пульс (уд/мин)
    val comment: String = "", // Комментарии
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val category: BpCategory
        get() = BpCategory.classify(systolic, diastolic)
}
