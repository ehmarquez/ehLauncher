package com.ehmarquez.ehlauncher.data

import android.content.ComponentName

/** One launchable activity. [userSerial] separates personal and work-profile copies. */
data class AppEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val userSerial: Long,
) {
    val key: String get() = "$packageName/$className#$userSerial"
    val component: ComponentName get() = ComponentName(packageName, className)
}
