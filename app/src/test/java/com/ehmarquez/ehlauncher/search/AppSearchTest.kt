package com.ehmarquez.ehlauncher.search

import com.ehmarquez.ehlauncher.search.AppSearch.Tier
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSearchTest {

    @Test fun tiers() {
        assertEquals(Tier.EXACT, AppSearch.tier("maps", "Maps"))
        assertEquals(Tier.PREFIX, AppSearch.tier("you", "YouTube"))
        assertEquals(Tier.WORD_PREFIX, AppSearch.tier("tube", "YouTube"))
        assertEquals(Tier.WORD_PREFIX, AppSearch.tier("maps", "Google Maps"))
        assertEquals(Tier.INITIALS, AppSearch.tier("yt", "YouTube"))
        assertEquals(Tier.INITIALS, AppSearch.tier("gm", "Google Maps"))
        assertEquals(Tier.SUBSTRING, AppSearch.tier("ube", "YouTube"))
        assertEquals(Tier.SUBSEQUENCE, AppSearch.tier("ytb", "YouTube"))
        assertEquals(Tier.NONE, AppSearch.tier("zz", "YouTube"))
        assertEquals(Tier.NONE, AppSearch.tier("   ", "YouTube"))
    }

    @Test fun accentsAndCase() {
        assertEquals(Tier.EXACT, AppSearch.tier("CAFE", "Café"))
        assertEquals(Tier.PREFIX, AppSearch.tier("caf", "Café Finder"))
    }

    @Test fun wordStarts() {
        assertEquals(listOf(0, 3), AppSearch.wordStarts("YouTube"))
        assertEquals(listOf(0, 7), AppSearch.wordStarts("Google Maps"))
        assertEquals("gm", AppSearch.initials("Google Maps"))
    }

    data class App(val label: String, val score: Double)

    private val apps = listOf(
        App("Messages", 1.0),
        App("Maps", 5.0),
        App("Gmail", 0.0),
        App("Google Maps", 0.5),
        App("Calendar", 2.0),
    )

    private fun rank(q: String) = AppSearch.rank(apps, q, { it.label }, { it.score }).map { it.label }

    @Test fun blankQueryShowsMostUsedFirst() {
        assertEquals(listOf("Maps", "Calendar", "Messages", "Google Maps", "Gmail"), rank(""))
    }

    @Test fun betterTierBeatsUsage() {
        // prefix > word prefix > substring > subsequence, regardless of usage.
        assertEquals(listOf("Maps", "Google Maps", "Gmail", "Messages"), rank("ma"))
    }

    @Test fun usageBreaksTiesWithinTier() {
        assertEquals(listOf("Maps", "Messages"), rank("m").take(2))
    }

    @Test fun decay() {
        val day = 86_400_000L
        assertEquals(1.0, AppSearch.decayedScore(2.0, 0L + day, 8 * day), 1e-9)
        assertEquals(2.0, AppSearch.decayedScore(2.0, 0L, 8 * day), 1e-9)
    }
}
