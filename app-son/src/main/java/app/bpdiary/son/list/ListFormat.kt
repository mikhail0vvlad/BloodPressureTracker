package app.bpdiary.son.list

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.ui.Format
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

object ListFormat {
    fun whenTaken(m: Measurement, zone: ZoneId): String {
        val local = m.takenAt.atZone(zone)
        val slot = m.slot.labelRu.lowercase(Locale.ROOT)
        return "${Format.shortDate(local.toLocalDate())}, $slot, ${Format.time(local.toLocalTime())}"
    }

    fun row(m: Measurement, zone: ZoneId): String =
        "${whenTaken(m, zone)} — ${m.systolic}/${m.diastolic}, пульс ${m.pulse}"

    fun lastEntryAgo(last: Instant?, now: Instant): String {
        if (last == null) return "Записей пока нет"
        val elapsed = Duration.between(last, now)
        val relative = when {
            elapsed.toHours() < 1 -> "меньше часа"
            elapsed.toHours() < 48 -> "${elapsed.toHours()} ч"
            else -> "${elapsed.toDays()} дн."
        }
        return "Последняя запись $relative назад"
    }
}
