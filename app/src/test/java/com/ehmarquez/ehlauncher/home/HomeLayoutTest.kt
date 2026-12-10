package com.ehmarquez.ehlauncher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {

    private val small = HomeLayout(columns = 2, rows = 2)

    @Test fun emptyLayoutHasOnePage() {
        assertEquals(1, small.pageCount)
    }

    @Test fun appsFillCellsInReadingOrder() {
        val l = small.withApp("a").withApp("b").withApp("c")
        assertEquals(HomeItem("a", 0, 0, 0), l.itemAt(0, 0, 0))
        assertEquals(HomeItem("b", 0, 1, 0), l.itemAt(0, 1, 0))
        assertEquals(HomeItem("c", 0, 0, 1), l.itemAt(0, 0, 1))
        assertNull(l.itemAt(0, 1, 1))
    }

    @Test fun fullPageSpillsToNextPage() {
        val l = small.withApp("a").withApp("b").withApp("c").withApp("d").withApp("e")
        assertEquals(2, l.pageCount)
        assertEquals(HomeItem("e", 1, 0, 0), l.itemAt(1, 0, 0))
    }

    @Test fun addingTwiceDoesNothing() {
        val l = small.withApp("a")
        assertSame(l, l.withApp("a"))
    }

    @Test fun removingFreesTheCellForNextApp() {
        val l = small.withApp("a").withApp("b").without("a").withApp("c")
        assertFalse(l.contains("a"))
        assertEquals(HomeItem("c", 0, 0, 0), l.itemAt(0, 0, 0))
    }

    @Test fun removingLastAppOfLastPageDropsThePage() {
        val l = small.withApp("a").withApp("b").withApp("c").withApp("d").withApp("e").without("e")
        assertEquals(1, l.pageCount)
    }

    @Test fun serializeThenParseRoundTrips() {
        val l = small.withApp("p/c#0").withApp("q/d#10").withApp("r/e#0")
        assertEquals(l, HomeLayout.parse(l.serialize(), 2, 2))
        assertTrue(HomeLayout.parse("", 2, 2).items.isEmpty())
    }

    @Test fun parseSkipsBadOutOfGridAndDuplicateLines() {
        val text = listOf(
            "a\t0\t0\t0",
            "junk",
            "b\tx\t0\t0",
            "c\t0\t5\t0", // column outside the grid
            "d\t0\t0\t0", // same cell as a
            "e\t1\t1\t1",
        ).joinToString("\n")
        val l = HomeLayout.parse(text, 2, 2)
        assertEquals(listOf("a", "e"), l.items.map { it.key })
    }
}
