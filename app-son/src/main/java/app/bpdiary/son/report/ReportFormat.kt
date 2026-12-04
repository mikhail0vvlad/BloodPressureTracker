package app.bpdiary.son.report

import app.bpdiary.core.model.Measurement
import app.bpdiary.core.model.TimeSlot
import app.bpdiary.core.ui.Format

internal const val REPORT_TITLE = "Дневник самоконтроля артериального давления"
internal const val MISSING_VALUE = "—"
internal const val ELEVATED_NOTE = "Значения от 140/90 и выше выделены"

internal data class SummaryCell(val label: String, val value: String, val elevated: Boolean = false)

internal fun Report.periodLine() = "Период: ${Format.date(period.from)} — ${Format.date(period.to)}"

internal fun Report.summary(): List<SummaryCell> {
    val labels = listOf("Среднее за утро", "Среднее за день", "Среднее за вечер")
    val bySlot = TimeSlot.entries.mapIndexed { index, slot ->
        val value = averages[slot]?.let { "${it.systolic}/${it.diastolic}, п. ${it.pulse}" } ?: MISSING_VALUE
        SummaryCell(labels[index], value)
    }
    fun extreme(label: String, m: Measurement?): SummaryCell {
        val value = m?.let {
            "${it.systolic}/${it.diastolic} · ${Format.dayAndMonth(it.takenAt.atZone(zone).toLocalDate())}"
        } ?: MISSING_VALUE
        return SummaryCell(label, value, m?.isElevated == true)
    }
    return bySlot + listOf(extreme("Макс.", max), extreme("Мин.", min), SummaryCell("Замеров", "$filledSlots из $expectedSlots"))
}
