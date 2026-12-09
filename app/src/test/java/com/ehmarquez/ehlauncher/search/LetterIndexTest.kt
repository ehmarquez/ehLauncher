package com.ehmarquez.ehlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterIndexTest {

    private val names = listOf("Zoom", "1Password", "Camera", "Éditeur", "Maps", "(Beta) Tool", "Calendar", "Chrome", "apple", "Gmail")

    private val sorted = Letters.sortForDrawer(names) { it }
    private val index = LetterIndex(sorted.map(Letters::sectionOf))

    @Test fun sections() {
        assertEquals('#', Letters.sectionOf("1Password"))
        assertEquals('#', Letters.sectionOf("(Beta) Tool"))
        assertEquals('#', Letters.sectionOf(""))
        assertEquals('E', Letters.sectionOf("Éditeur"))
        assertEquals('A', Letters.sectionOf("apple"))
    }

    @Test fun hashGroupIsFirstThenAtoZ() {
        assertEquals(
            listOf("(Beta) Tool", "1Password", "apple", "Calendar", "Camera", "Chrome", "Éditeur", "Gmail", "Maps", "Zoom"),
            sorted,
        )
    }

    @Test fun jumpsToFirstItemOfLetter() {
        assertEquals(0, index.indexFor('#'))
        assertEquals(2, index.indexFor('A'))
        assertEquals(3, index.indexFor('C'))
        assertEquals(sorted.indexOf("Maps"), index.indexFor('M'))
    }

    @Test fun emptyLetterGoesToNextLetterWithApps() {
        assertEquals(index.indexFor('C'), index.indexFor('B'))
        assertEquals(index.indexFor('G'), index.indexFor('F'))
    }

    @Test fun emptyLetterPastTheEndGoesToLastLetter() {
        assertEquals(sorted.indexOf("Zoom"), index.indexFor('Z'))
        val noZ = LetterIndex(Letters.sortForDrawer(listOf("Maps", "Gmail")) { it }.map(Letters::sectionOf))
        assertEquals(1, noZ.indexFor('Z'))
    }

    @Test fun hasApps() {
        assertTrue(index.hasApps('#'))
        assertTrue(index.hasApps('E'))
        assertFalse(index.hasApps('B'))
    }

    @Test fun emptyListAndUnknownLetter() {
        assertNull(LetterIndex(emptyList()).indexFor('A'))
        assertNull(index.indexFor('!'))
    }

    @Test fun letterAtPosition() {
        assertEquals('#', index.letterAt(0))
        assertEquals('M', index.letterAt(sorted.indexOf("Maps")))
        assertNull(index.letterAt(99))
    }
}
