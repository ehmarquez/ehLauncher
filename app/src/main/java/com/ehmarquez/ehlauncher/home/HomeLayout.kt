package com.ehmarquez.ehlauncher.home

/** One icon placed on the home screen. [key] is an AppEntry.key. */
data class HomeItem(val key: String, val page: Int, val col: Int, val row: Int)

/**
 * The home screen grid: pages of [columns] by [rows] cells, each holding at most one app.
 * Immutable and pure Kotlin so placement and saving can be unit tested on a computer.
 */
data class HomeLayout(
    val columns: Int = DEFAULT_COLUMNS,
    val rows: Int = DEFAULT_ROWS,
    val items: List<HomeItem> = emptyList(),
) {
    /** Always at least one page, so an empty home still shows a page. */
    val pageCount: Int get() = (items.maxOfOrNull { it.page } ?: 0) + 1

    fun contains(key: String): Boolean = items.any { it.key == key }

    fun itemAt(page: Int, col: Int, row: Int): HomeItem? =
        items.firstOrNull { it.page == page && it.col == col && it.row == row }

    /** Adds [key] in the first free cell, reading left to right, top to bottom, adding a page if all are full. */
    fun withApp(key: String): HomeLayout {
        if (contains(key)) return this
        val taken = items.mapTo(HashSet()) { Triple(it.page, it.col, it.row) }
        var page = 0
        while (true) {
            for (row in 0 until rows) for (col in 0 until columns) {
                if (Triple(page, col, row) !in taken) {
                    return copy(items = items + HomeItem(key, page, col, row))
                }
            }
            page++
        }
    }

    fun without(key: String): HomeLayout = copy(items = items.filterNot { it.key == key })

    /** One line per icon: key, page, column, row, tab separated. App keys never contain tabs. */
    fun serialize(): String =
        items.joinToString("\n") { "${it.key}\t${it.page}\t${it.col}\t${it.row}" }

    companion object {
        const val DEFAULT_COLUMNS = 5
        const val DEFAULT_ROWS = 7

        /** Reads [serialize] output. Bad lines and out-of-grid or duplicate cells are skipped. */
        fun parse(text: String, columns: Int = DEFAULT_COLUMNS, rows: Int = DEFAULT_ROWS): HomeLayout {
            val seen = HashSet<Triple<Int, Int, Int>>()
            val items = ArrayList<HomeItem>()
            for (line in text.lineSequence()) {
                val p = line.split('\t')
                if (p.size != 4) continue
                val page = p[1].toIntOrNull() ?: continue
                val col = p[2].toIntOrNull() ?: continue
                val row = p[3].toIntOrNull() ?: continue
                if (page < 0 || col !in 0 until columns || row !in 0 until rows) continue
                if (!seen.add(Triple(page, col, row))) continue
                items += HomeItem(p[0], page, col, row)
            }
            return HomeLayout(columns, rows, items)
        }
    }
}
