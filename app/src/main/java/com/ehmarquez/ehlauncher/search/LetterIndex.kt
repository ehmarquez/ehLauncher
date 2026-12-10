package com.ehmarquez.ehlauncher.search

/**
 * Drawer sections: "#" first (names starting with a digit or symbol), then A to Z.
 * Pure Kotlin so the jump logic can be unit tested without a device.
 */
object Letters {
    const val OTHER = '#'
    val ALL: List<Char> = listOf(OTHER) + ('A'..'Z').toList()

    /** Section of a label: its first character after accents are stripped, or "#". */
    fun sectionOf(label: String): Char {
        val c = AppSearch.normalize(label).firstOrNull() ?: return OTHER
        return if (c in 'a'..'z') c.uppercaseChar() else OTHER
    }

    /** Drawer order: "#" group first, then A to Z, each group sorted by name. */
    fun <T> sortForDrawer(items: List<T>, label: (T) -> String): List<T> =
        items.sortedWith(
            compareBy<T> { ALL.indexOf(sectionOf(label(it))) }
                .thenBy { AppSearch.normalize(label(it)) }
        )
}

/**
 * Maps each section letter to the position of its first item in a list already
 * sorted with [Letters.sortForDrawer]. Built once per list change, so a rail tap
 * or drag step is one array lookup.
 */
class LetterIndex(private val sections: List<Char>) {

    private val letters = Letters.ALL
    private val first = IntArray(letters.size) { -1 }

    init {
        for ((i, c) in sections.withIndex()) {
            val k = letters.indexOf(c)
            if (k >= 0 && first[k] < 0) first[k] = i
        }
    }

    fun hasApps(letter: Char): Boolean = letters.indexOf(letter).let { it >= 0 && first[it] >= 0 }

    /**
     * Position to jump to for [letter]. A letter with no apps goes to the next
     * letter that has some; past the last used letter it goes to that last one.
     * Null only when the list is empty.
     */
    fun indexFor(letter: Char): Int? {
        val k = letters.indexOf(letter)
        if (k < 0) return null
        for (j in k until letters.size) if (first[j] >= 0) return first[j]
        for (j in letters.indices.reversed()) if (first[j] >= 0) return first[j]
        return null
    }

    /** Section of the item at [position], to highlight on the rail while scrolling. */
    fun letterAt(position: Int): Char? = sections.getOrNull(position)
}
