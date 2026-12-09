package com.ehmarquez.ehlauncher.search

import java.text.Normalizer

/**
 * Pure-Kotlin matcher and ranker for the app list. No Android types here so it
 * can be unit tested on the JVM and stays fast: one pass per app per keystroke.
 */
object AppSearch {

    /** Higher is better. 0 means no match. */
    enum class Tier { NONE, SUBSEQUENCE, SUBSTRING, INITIALS, WORD_PREFIX, PREFIX, EXACT }

    private val diacritics = Regex("\\p{Mn}+")

    /** Lowercase, strip accents, so "Café" matches "cafe". */
    fun normalize(s: String): String =
        diacritics.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase()

    /**
     * Word starts in a label: after a space or punctuation, and at camelCase humps,
     * so "YouTube" gives [0, 3] and "Google Maps" gives [0, 7].
     */
    fun wordStarts(label: String): List<Int> {
        val starts = ArrayList<Int>(4)
        for (i in label.indices) {
            val c = label[i]
            if (!c.isLetterOrDigit()) continue
            val prev = if (i == 0) null else label[i - 1]
            if (prev == null || !prev.isLetterOrDigit() ||
                (c.isUpperCase() && prev.isLowerCase()) ||
                (c.isDigit() && !prev.isDigit())
            ) starts += i
        }
        return starts
    }

    fun initials(label: String): String {
        val n = normalize(label)
        return wordStarts(label).joinToString("") { n.getOrNull(it)?.toString() ?: "" }
    }

    fun tier(query: String, label: String): Tier {
        val q = normalize(query).trim()
        if (q.isEmpty()) return Tier.NONE
        val l = normalize(label)
        if (l == q) return Tier.EXACT
        if (l.startsWith(q)) return Tier.PREFIX
        val starts = wordStarts(label)
        if (starts.any { l.startsWith(q, it) }) return Tier.WORD_PREFIX
        if (q.length >= 2 && initials(label).startsWith(q)) return Tier.INITIALS
        if (l.contains(q)) return Tier.SUBSTRING
        if (isSubsequence(q, l)) return Tier.SUBSEQUENCE
        return Tier.NONE
    }

    private fun isSubsequence(q: String, l: String): Boolean {
        var i = 0
        for (c in l) {
            if (c == q[i]) i++
            if (i == q.length) return true
        }
        return false
    }

    /**
     * Filters and sorts [items]. With a blank query every item is returned, most
     * used first. With a query: best match tier, then most used, then A-Z.
     */
    fun <T> rank(
        items: List<T>,
        query: String,
        label: (T) -> String,
        score: (T) -> Double,
    ): List<T> {
        if (query.isBlank()) {
            return items.sortedWith(
                compareByDescending<T> { score(it) }.thenBy { normalize(label(it)) }
            )
        }
        return items
            .map { it to tier(query, label(it)) }
            .filter { it.second != Tier.NONE }
            .sortedWith(
                compareByDescending<Pair<T, Tier>> { it.second.ordinal }
                    .thenByDescending { score(it.first) }
                    .thenBy { normalize(label(it.first)) }
            )
            .map { it.first }
    }

    /**
     * Frecency: each launch is worth 1 and halves in value every [halfLifeDays].
     * Stored as (score, lastUpdatedMillis) so updating is O(1).
     */
    fun decayedScore(score: Double, lastMillis: Long, nowMillis: Long, halfLifeDays: Double = 7.0): Double {
        if (lastMillis <= 0L) return score
        val days = (nowMillis - lastMillis).coerceAtLeast(0L) / 86_400_000.0
        return score * Math.pow(0.5, days / halfLifeDays)
    }
}
