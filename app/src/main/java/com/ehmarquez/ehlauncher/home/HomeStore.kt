package com.ehmarquez.ehlauncher.home

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Saves the home screen layout to a small file so it survives restarts. */
class HomeStore(context: Context) {

    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "home.tsv")
    private val prefs = appContext.getSharedPreferences("home", Context.MODE_PRIVATE)

    private val _layout = MutableStateFlow(load())
    val layout: StateFlow<HomeLayout> = _layout.asStateFlow()

    /** True once the first-run starter apps have been placed, so they are never re-added. */
    var seeded: Boolean
        get() = prefs.getBoolean("seeded", false)
        set(value) = prefs.edit().putBoolean("seeded", value).apply()

    fun add(key: String) = update(_layout.value.withApp(key))

    fun remove(key: String) = update(_layout.value.without(key))

    fun move(key: String, page: Int, col: Int, row: Int) = update(_layout.value.moved(key, page, col, row))

    private fun update(next: HomeLayout) {
        if (next == _layout.value) return
        _layout.value = next
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(next.serialize())
            tmp.renameTo(file)
        }
    }

    private fun load(): HomeLayout =
        runCatching { if (file.exists()) HomeLayout.parse(file.readText()) else HomeLayout() }
            .getOrDefault(HomeLayout())
}
