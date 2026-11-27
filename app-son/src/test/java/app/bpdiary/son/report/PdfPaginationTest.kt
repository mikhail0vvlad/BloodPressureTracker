package app.bpdiary.son.report

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPaginationTest {
    @Test fun fitsOnOnePage() {
        assertEquals(listOf(listOf(0, 1)), paginate(listOf(3, 3), 10, 20))
    }

    @Test fun dayNotSplit() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), paginate(listOf(3, 3, 3, 3), 10, 20))
    }

    @Test fun oversizedDayAlone() {
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), paginate(listOf(3, 25, 3), 10, 20))
    }

    @Test fun keepsFirstDayTogetherOnLaterPage() {
        assertEquals(listOf(emptyList(), listOf(0)), paginate(listOf(15), 10, 20))
    }

    @Test fun oversizedFirstDayStartsOnFirstPage() {
        assertEquals(listOf(listOf(0), listOf(1)), paginate(listOf(25, 3), 10, 20))
    }

    @Test fun emptyReportOnePage() {
        assertEquals(listOf(emptyList<Int>()), paginate(emptyList(), 10, 20))
    }
}
