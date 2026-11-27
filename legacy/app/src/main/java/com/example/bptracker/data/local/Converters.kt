package com.example.bptracker.data.local

import androidx.room.TypeConverter
import com.example.bptracker.data.model.TimeOfDay

class Converters {
    @TypeConverter
    fun fromTimeOfDay(value: TimeOfDay): String {
        return value.name
    }

    @TypeConverter
    fun toTimeOfDay(value: String): TimeOfDay {
        return try {
            TimeOfDay.valueOf(value)
        } catch (e: Exception) {
            TimeOfDay.CUSTOM
        }
    }
}
