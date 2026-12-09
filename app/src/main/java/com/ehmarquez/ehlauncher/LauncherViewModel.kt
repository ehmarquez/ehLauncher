package com.ehmarquez.ehlauncher

import android.app.Application
import android.graphics.Rect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ehmarquez.ehlauncher.data.AppEntry
import com.ehmarquez.ehlauncher.data.AppRepository
import com.ehmarquez.ehlauncher.data.UsageStore
import com.ehmarquez.ehlauncher.search.AppSearch
import com.ehmarquez.ehlauncher.search.LetterIndex
import com.ehmarquez.ehlauncher.search.Letters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * What the drawer shows. With no search it is the A to Z list plus its letter index;
 * while searching it is the ranked matches and there is no letter index.
 */
data class DrawerState(val items: List<AppEntry>, val letterIndex: LetterIndex?)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore(app)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val state: StateFlow<DrawerState> =
        combine(repository.apps, _query, usage.version) { apps, q, _ ->
            if (q.isBlank()) {
                val sorted = Letters.sortForDrawer(apps) { it.label }
                DrawerState(sorted, LetterIndex(sorted.map { Letters.sectionOf(it.label) }))
            } else {
                val now = System.currentTimeMillis()
                DrawerState(AppSearch.rank(apps, q, { it.label }, { usage.score(it.key, now) }), null)
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, DrawerState(emptyList(), null))

    init {
        repository.start()
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    /** Home pressed: reset the search. Never raises the keyboard. */
    fun onHome() {
        _query.value = ""
    }

    fun launch(entry: AppEntry, bounds: Rect? = null) {
        if (repository.launch(entry, bounds)) {
            usage.recordLaunch(entry.key)
        }
    }

    /** Enter on the keyboard launches the best match. */
    fun launchTop() {
        state.value.items.firstOrNull()?.let { launch(it) }
    }

    override fun onCleared() {
        repository.stop()
    }
}
