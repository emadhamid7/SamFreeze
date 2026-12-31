package com.samfreeze.app.model

enum class AppState { ACTIVE, FROZEN, UNKNOWN }

/** Snapshot of one installed app. Icons are loaded separately, row by row. */
data class AppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val state: AppState,
    val versionName: String?,
    val uid: Int,
    val installedAt: Long = 0L,
    /** Folder the APK lives in, such as /system/priv-app/Foo. */
    val apkPath: String? = null,
    val isFavorite: Boolean = false,
    val isRunning: Boolean = false,
    /** Set when the debloat list knows this package. */
    val uadInfo: UadPackageInfo? = null
) {
    val isFrozen: Boolean get() = state == AppState.FROZEN
}

/** On-disk size of one app, split the way Settings shows it. */
data class AppStorage(val appBytes: Long, val dataBytes: Long, val cacheBytes: Long) {
    val total: Long get() = appBytes + dataBytes
}

enum class AppFilter { USER, SYSTEM, ALL, FROZEN, FAVORITES, RUNNING, SELECTED }

enum class SortOrder { NAME, SIZE, LAST_USED, INSTALLED }
