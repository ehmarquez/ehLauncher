package com.ehmarquez.ehlauncher.data

import android.content.Context
import com.ehmarquez.ehlauncher.search.AppSearch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Launch history for ranking. Each app keeps a decaying score and the time it
 * was last updated, so recording a launch and reading a score are both O(1).
 */
class UsageStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE)
    private val entries = HashMap<String, Pair<Double, Long>>()

    /** Bumps on every launch so the list re-ranks. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    init {
        for ((key, value) in prefs.all) {
            val parts = (value as? String)?.split('|') ?: continue
            val score = parts.getOrNull(0)?.toDoubleOrNull() ?: continue
            val last = parts.getOrNull(1)?.toLongOrNull() ?: continue
            entries[key] = score to last
        }
    }

    @Synchronized
    fun score(key: String, now: Long = System.currentTimeMillis()): Double {
        val (score, last) = entries[key] ?: return 0.0
        return AppSearch.decayedScore(score, last, now)
    }

    @Synchronized
    fun recordLaunch(key: String, now: Long = System.currentTimeMillis()) {
        val updated = score(key, now) + 1.0
        entries[key] = updated to now
        prefs.edit().putString(key, "$updated|$now").apply()
        _version.value++
    }
}
