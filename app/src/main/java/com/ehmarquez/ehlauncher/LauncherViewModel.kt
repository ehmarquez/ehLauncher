package com.ehmarquez.ehlauncher

import android.app.Application
import android.graphics.Rect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ehmarquez.ehlauncher.data.AppEntry
import com.ehmarquez.ehlauncher.data.AppRepository
import com.ehmarquez.ehlauncher.data.UsageStore
import com.ehmarquez.ehlauncher.search.AppSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore(app)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Fires when the keyboard should open, e.g. on pressing Home. */
    private val _focusRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val focusRequests = _focusRequests.asSharedFlow()

    val results: StateFlow<List<AppEntry>> =
        combine(repository.apps, _query, usage.version) { apps, q, _ ->
            val now = System.currentTimeMillis()
            AppSearch.rank(apps, q, { it.label }, { usage.score(it.key, now) })
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        repository.start()
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun onHome() {
        _query.value = ""
        if (OPEN_KEYBOARD_ON_HOME) _focusRequests.tryEmit(Unit)
    }

    fun launch(entry: AppEntry, bounds: Rect? = null) {
        if (repository.launch(entry, bounds)) {
            usage.recordLaunch(entry.key)
        }
    }

    /** Enter on the keyboard launches the best match. */
    fun launchTop() {
        results.value.firstOrNull()?.let { launch(it) }
    }

    override fun onCleared() {
        repository.stop()
    }

    companion object {
        /** Open the keyboard every time Home is pressed, so typing starts at once. */
        const val OPEN_KEYBOARD_ON_HOME = true
    }
}
