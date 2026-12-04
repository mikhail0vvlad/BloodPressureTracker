package app.bpdiary.son.report

fun paginate(dayRowCounts: List<Int>, firstPageRows: Int, otherPageRows: Int): List<List<Int>> {
    require(firstPageRows > 0 && otherPageRows > 0)
    val pages = mutableListOf<List<Int>>()
    val current = mutableListOf<Int>()
    var remaining = firstPageRows

    fun finishPage() {
        pages.add(current.toList())
        current.clear()
        remaining = otherPageRows
    }

    dayRowCounts.forEachIndexed { index, rows ->
        if (rows > remaining && current.isNotEmpty()) finishPage()
        if (pages.isEmpty() && rows > remaining && rows <= otherPageRows) finishPage()
        current.add(index)
        remaining -= rows
        if (remaining <= 0) finishPage()
    }
    if (current.isNotEmpty() || pages.isEmpty()) finishPage()
    return pages
}
