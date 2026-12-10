package com.ehmarquez.ehlauncher

import android.app.Application
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ehmarquez.ehlauncher.data.AppEntry
import com.ehmarquez.ehlauncher.data.AppRepository
import com.ehmarquez.ehlauncher.data.UsageStore
import com.ehmarquez.ehlauncher.home.HomeLayout
import com.ehmarquez.ehlauncher.home.HomeStore
import com.ehmarquez.ehlauncher.search.AppSearch
import com.ehmarquez.ehlauncher.search.LetterIndex
import com.ehmarquez.ehlauncher.search.Letters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the drawer shows. With no search it is the A to Z list plus its letter index;
 * while searching it is the ranked matches and there is no letter index.
 */
data class DrawerState(val items: List<AppEntry>, val letterIndex: LetterIndex?)

/** Whether the app drawer is covering the home screen, and whether it opened for searching. */
enum class DrawerMode { Closed, Browse, Search }

/** Home layout plus the apps its keys point to. Keys of uninstalled apps have no entry and are not shown. */
data class HomeState(val layout: HomeLayout, val apps: Map<String, AppEntry>)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore(app)
    private val homeStore = HomeStore(app)

    private val _drawer = MutableStateFlow(DrawerMode.Closed)
    val drawer: StateFlow<DrawerMode> = _drawer.asStateFlow()

    val home: StateFlow<HomeState> =
        combine(homeStore.layout, repository.apps) { layout, apps ->
            HomeState(layout, apps.associateBy { it.key })
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, HomeState(HomeLayout(), emptyMap()))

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
        seedHomeOnFirstRun()
    }

    /** First run: put the phone, messages, browser and camera apps on the empty home screen. */
    private fun seedHomeOnFirstRun() {
        if (homeStore.seeded) return
        viewModelScope.launch(Dispatchers.IO) {
            val apps = repository.apps.first { it.isNotEmpty() }
            val pm = getApplication<Application>().packageManager
            val probes = listOf(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            )
            for (probe in probes) {
                val pkg = pm.resolveActivity(probe, 0)?.activityInfo?.packageName ?: continue
                apps.firstOrNull { it.packageName == pkg }?.let { homeStore.add(it.key) }
            }
            homeStore.seeded = true
        }
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    /** Home pressed: back to the plain home screen with the search cleared. Never raises the keyboard. */
    fun onHome() {
        _query.value = ""
        _drawer.value = DrawerMode.Closed
    }

    /** Swipe up on the home screen. The keyboard stays down. */
    fun openDrawer() {
        _drawer.value = DrawerMode.Browse
    }

    /** Tap on the page dots, or on the search bar in the drawer: open with search focused and the keyboard up. */
    fun openSearch() {
        _drawer.value = DrawerMode.Search
    }

    fun closeDrawer() {
        _query.value = ""
        _drawer.value = DrawerMode.Closed
    }

    fun addToHome(entry: AppEntry) = homeStore.add(entry.key)

    fun removeFromHome(entry: AppEntry) = homeStore.remove(entry.key)

    fun moveOnHome(key: String, page: Int, col: Int, row: Int) = homeStore.move(key, page, col, row)

    fun launch(entry: AppEntry, bounds: Rect? = null) {
        if (repository.launch(entry, bounds)) {
            usage.recordLaunch(entry.key)
            // Coming back should show the home screen, not a stale search.
            closeDrawer()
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
