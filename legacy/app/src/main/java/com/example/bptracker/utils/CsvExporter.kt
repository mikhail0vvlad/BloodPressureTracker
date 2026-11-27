package com.example.bptracker.utils

import android.content.Context
import com.example.bptracker.data.model.PressureRecord
import java.io.File
import java.io.FileOutputStream

object CsvExporter {

    fun exportToCsv(context: Context, records: List<PressureRecord>): String? {
        if (records.isEmpty()) return null

        return try {
            val exportDir = File(context.getExternalFilesDir(null), "reports")
            if (!exportDir.exists()) exportDir.mkdirs()

            val file = File(exportDir, "dnevnik_davleniya_doctor_${System.currentTimeMillis()}.csv")
            val fos = FileOutputStream(file)

            // UTF-8 BOM for Microsoft Excel compatibility
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

            // Title and Summary Section for Doctor
            val sorted = records.sortedBy { it.date }
            val startDate = sorted.firstOrNull()?.date ?: ""
            val endDate = sorted.lastOrNull()?.date ?: ""
            val avgSys = records.map { it.systolic }.average().toInt()
            val avgDia = records.map { it.diastolic }.average().toInt()

            fos.write("ДНЕВНИК САМОКОНТРОЛЯ АРТЕРИАЛЬНОГО ДАВЛЕНИЯ (ОТЧЕТ ДЛЯ ВРАЧА)\n".toByteArray(Charsets.UTF_8))
            fos.write("Период наблюдений:;с $startDate по $endDate\n".toByteArray(Charsets.UTF_8))
            fos.write("Среднее давление:;$avgSys/$avgDia мм рт. ст.\n".toByteArray(Charsets.UTF_8))
            fos.write("Всего записей:;${records.size}\n\n".toByteArray(Charsets.UTF_8))

            // Main Table Header
            val header = "Дата;Время;Время суток;Систолическое (САД, верхнее);Диастолическое (ДАД, нижнее);Пульс (ЧСС);Категория АД;Комментарии / Лекарственные препараты\n"
            fos.write(header.toByteArray(Charsets.UTF_8))

            records.forEach { record ->
                val line = "${record.date};${record.time};${record.timeOfDay.labelRu};${record.systolic};${record.diastolic};${record.pulse};${record.category.titleRu};\"${record.comment.replace("\"", "\"\"")}\"\n"
                fos.write(line.toByteArray(Charsets.UTF_8))
            }

            fos.close()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
