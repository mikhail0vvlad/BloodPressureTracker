package app.bpdiary.son.report

import java.time.LocalDate

data class ReportPeriod(val from: LocalDate, val to: LocalDate) {
    init {
        require(!to.isBefore(from))
    }

    companion object {
        fun week(today: LocalDate) = ReportPeriod(today.minusDays(6), today)
        fun month(today: LocalDate) = ReportPeriod(today.minusDays(29), today)
    }
}
