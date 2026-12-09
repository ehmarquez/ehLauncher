package com.ehmarquez.ehlauncher.data

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Source of truth for the app list.
 *
 * Speed strategy:
 *  1. On start, emit the list saved on disk last time, so the drawer is full
 *     before PackageManager has answered.
 *  2. Then query LauncherApps once in the background and save the result.
 *  3. After that, only re-query when Android tells us a package changed.
 *  4. Icons load lazily per row and stay in an in-memory LRU cache.
 */
class AppRepository(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val cacheFile = File(appContext.filesDir, "apps.tsv")

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    @Volatile private var infos: Map<String, LauncherActivityInfo> = emptyMap()
    private val icons = object : LruCache<String, Bitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private var refreshJob: Job? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            packageNames.forEach(::changed)
    }

    fun start() {
        scope.launch(Dispatchers.IO) {
            readCache()?.let { if (_apps.value.isEmpty()) _apps.value = it }
            refreshNow()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    private fun changed(packageName: String) {
        synchronized(icons) {
            icons.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { icons.remove(it) }
        }
        // Installs often fire several callbacks in a row; coalesce them.
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.IO) {
            delay(300)
            refreshNow()
        }
    }

    private fun refreshNow() {
        val newInfos = HashMap<String, LauncherActivityInfo>()
        val list = ArrayList<AppEntry>()
        for (user in userManager.userProfiles) {
            val serial = userManager.getSerialNumberForUser(user)
            for (info in launcherApps.getActivityList(null, user)) {
                if (info.componentName.packageName == appContext.packageName) continue
                val entry = AppEntry(
                    packageName = info.componentName.packageName,
                    className = info.componentName.className,
                    label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName },
                    userSerial = serial,
                )
                newInfos[entry.key] = info
                list += entry
            }
        }
        infos = newInfos
        if (list != _apps.value) {
            _apps.value = list
            writeCache(list)
        }
    }

    /** Returns a cached icon or null; call [loadIcon] off the main thread on a miss. */
    fun cachedIcon(entry: AppEntry): Bitmap? = synchronized(icons) { icons.get(entry.key) }

    fun loadIcon(entry: AppEntry, sizePx: Int): Bitmap? {
        cachedIcon(entry)?.let { return it }
        val info = infos[entry.key] ?: return null
        val bitmap = runCatching {
            info.getBadgedIcon(0).toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null
        synchronized(icons) { icons.put(entry.key, bitmap) }
        return bitmap
    }

    private fun userFor(entry: AppEntry): UserHandle? = userManager.getUserForSerialNumber(entry.userSerial)

    fun launch(entry: AppEntry, sourceBounds: Rect?): Boolean = runCatching {
        launcherApps.startMainActivity(entry.component, userFor(entry) ?: return false, sourceBounds, null)
        true
    }.getOrDefault(false)

    fun openAppInfo(entry: AppEntry) {
        runCatching {
            launcherApps.startAppDetailsActivity(entry.component, userFor(entry) ?: return, null, null)
        }
    }

    // Tab-separated: package, class, user serial, label. Labels never contain tabs or newlines
    // after sanitising, so no escaping is needed.
    private fun writeCache(list: List<AppEntry>) {
        runCatching {
            val tmp = File(cacheFile.path + ".tmp")
            tmp.bufferedWriter().use { w ->
                for (e in list) {
                    val label = e.label.replace('\t', ' ').replace('\n', ' ')
                    w.append(e.packageName).append('\t').append(e.className).append('\t')
                        .append(e.userSerial.toString()).append('\t').append(label).append('\n')
                }
            }
            tmp.renameTo(cacheFile)
        }
    }

    private fun readCache(): List<AppEntry>? = runCatching {
        if (!cacheFile.exists()) return null
        cacheFile.readLines().mapNotNull { line ->
            val p = line.split('\t', limit = 4)
            if (p.size < 4) null else AppEntry(p[0], p[1], p[3], p[2].toLongOrNull() ?: return@mapNotNull null)
        }
    }.getOrNull()
}
