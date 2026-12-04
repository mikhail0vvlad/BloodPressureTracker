package app.bpdiary.core.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val weekdays = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
    private val shortWeekdays = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val months = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
    private val shortMonths = listOf("янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
    private val hoursMinutes = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT)
    private val monthDay = DateTimeFormatter.ofPattern("dd.MM", Locale.ROOT)

    fun dayHeader(at: ZonedDateTime): String =
        "${weekdays[at.dayOfWeek.value - 1]}, ${at.dayOfMonth} ${months[at.monthValue - 1]} · ${time(at.toLocalTime())}"

    fun dayTitle(d: LocalDate): String = "${weekdays[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${months[d.monthValue - 1]}"

    fun shortDate(d: LocalDate): String = "${d.dayOfMonth} ${shortMonths[d.monthValue - 1]}"
    fun time(t: LocalTime): String = t.format(hoursMinutes)
    fun date(d: LocalDate): String = d.format(dateFormatter)
    fun reportDay(d: LocalDate): String = "${d.format(monthDay)}, ${shortWeekdays[d.dayOfWeek.value - 1]}"
    fun dayAndMonth(d: LocalDate): String = d.format(monthDay)
}
