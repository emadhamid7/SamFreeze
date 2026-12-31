package com.samfreeze.app.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Process
import android.util.Log
import android.util.LruCache
import com.samfreeze.app.model.Access
import com.samfreeze.app.model.AppDetails
import com.samfreeze.app.model.AppInfo
import com.samfreeze.app.model.AppState
import com.samfreeze.app.model.AppStorage
import com.samfreeze.app.model.Origin
import com.samfreeze.app.root.Commands
import com.samfreeze.app.root.RootShell
import com.samfreeze.app.util.ProtectedPackages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "SamFreeze"
private const val ICON_PX = 144

/**
 * Reads installed apps and their real state from PackageManager and changes
 * them through [RootShell]. State is always read back after a change, never
 * assumed.
 */
class PackageRepository(private val context: Context, private val shell: RootShell) {

    sealed class OpResult {
        object Success : OpResult()
        data class Failure(val reason: String) : OpResult()
    }

    private val pm: PackageManager get() = context.packageManager

    // Holds ready-to-draw bitmaps, so scrolling never decodes an icon on the
    // main thread. Bounded by bytes: about 200 icons.
    private val icons = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun installedPackages(flags: Int): List<PackageInfo> = try {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Could not list packages: ${t.message}")
        emptyList()
    }

    private fun labelOf(info: ApplicationInfo): String =
        runCatching { pm.getApplicationLabel(info).toString() }.getOrNull()?.ifBlank { null } ?: info.packageName

    private fun toAppInfo(pkg: PackageInfo): AppInfo? {
        val info = pkg.applicationInfo ?: return null
        return AppInfo(
            packageName = pkg.packageName,
            label = labelOf(info),
            isSystemApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            state = if (info.enabled) AppState.ACTIVE else resolveState(pkg.packageName),
            versionName = pkg.versionName,
            uid = info.uid,
            installedAt = pkg.firstInstallTime,
            apkPath = info.sourceDir?.substringBeforeLast('/')
        )
    }

    /** Every installed app except protected ones. A protected app that is already frozen stays listed. */
    suspend fun loadInstalledApps(): List<AppInfo> = withContext(Dispatchers.Default) {
        val home = ProtectedPackages.homePackage(context)
        installedPackages(0).mapNotNull(::toAppInfo).filter {
            it.isFrozen || !ProtectedPackages.isProtected(context, it.packageName, home)
        }
    }

    /** System apps removed for this user only. Their APK is still there, so they can come back. */
    suspend fun loadUninstalledApps(): List<AppInfo> = withContext(Dispatchers.Default) {
        installedPackages(PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .filter { pkg ->
                val flags = pkg.applicationInfo?.flags ?: return@filter false
                (flags and ApplicationInfo.FLAG_INSTALLED) == 0 && (flags and ApplicationInfo.FLAG_SYSTEM) != 0
            }
            .mapNotNull(::toAppInfo)
            .sortedBy { it.label.lowercase() }
    }

    /** Apps switched off by hand, here or in the phone's Settings. */
    suspend fun disabledByUser(): Set<String> = withContext(Dispatchers.Default) {
        installedPackages(0).map { it.packageName }.filter {
            runCatching { pm.getApplicationEnabledSetting(it) }.getOrNull() == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
        }.toSet()
    }

    fun labelOf(packageName: String): String =
        runCatching { labelOf(pm.getApplicationInfo(packageName, 0)) }.getOrDefault(packageName)

    fun cachedIcon(packageName: String): Bitmap? = icons.get(packageName)

    suspend fun loadIcon(packageName: String): Bitmap? = icons.get(packageName) ?: withContext(Dispatchers.IO) {
        try {
            val drawable = if (Build.VERSION.SDK_INT >= 33) {
                pm.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong())
                ).loadIcon(pm)
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES).loadIcon(pm)
            }
            val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, ICON_PX, ICON_PX)
            drawable.draw(Canvas(bitmap))
            icons.put(packageName, bitmap)
            bitmap
        } catch (t: Throwable) {
            null
        }
    }

    fun resolveState(packageName: String): AppState = try {
        when (pm.getApplicationEnabledSetting(packageName)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> AppState.ACTIVE

            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> AppState.FROZEN

            else -> AppState.UNKNOWN
        }
    } catch (t: Throwable) {
        AppState.UNKNOWN
    }

    fun isProtected(packageName: String): Boolean = ProtectedPackages.isProtected(context, packageName)

    private fun isInstalled(packageName: String): Boolean =
        runCatching { pm.getApplicationInfo(packageName, 0) }.isSuccess

    private suspend fun run(command: () -> String, timeoutMs: Long = 20_000, verify: () -> Boolean): OpResult =
        withContext(Dispatchers.IO) {
            val line = try {
                command()
            } catch (e: IllegalArgumentException) {
                return@withContext OpResult.Failure(e.message.orEmpty())
            }
            val result = shell.execute(line, timeoutMs)
            if (verify()) OpResult.Success else OpResult.Failure(firstLine(result.output))
        }

    /** The line that explains a failure: shell stack traces bury it under "at com.android…" lines. */
    private fun firstLine(output: String): String =
        output.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty().take(200)

    suspend fun freeze(packageName: String): OpResult {
        if (isProtected(packageName)) return OpResult.Failure("This app is protected")
        return run({ Commands.disable(packageName) }) { resolveState(packageName) == AppState.FROZEN }
    }

    suspend fun unfreeze(packageName: String): OpResult =
        run({ Commands.enable(packageName) }) { resolveState(packageName) == AppState.ACTIVE }

    suspend fun uninstallForUser(packageName: String): OpResult {
        if (isProtected(packageName)) return OpResult.Failure("This app is protected")
        return run({ Commands.uninstallForUser(packageName) }, 60_000) { !isInstalled(packageName) }
    }

    suspend fun restore(packageName: String): OpResult =
        run({ Commands.installExisting(packageName) }, 60_000) { isInstalled(packageName) }

    /** Stops every package in [packages] that may be stopped, and returns the ones it was asked to stop. */
    suspend fun forceStop(packages: Collection<String>): Set<String> = withContext(Dispatchers.IO) {
        val targets = packages.filter { !isProtected(it) }
        if (targets.isEmpty()) return@withContext emptySet()
        val result = runCatching { shell.execute(Commands.forceStopAll(targets), 15_000L + targets.size * 1_500L) }
        if (result.getOrNull()?.success == true) targets.toSet() else emptySet()
    }

    suspend fun runningPackages(): Set<String> {
        val result = shell.execute(Commands.listRunningProcesses())
        if (!result.success) return emptySet()
        // Services often run in their own process, named "package:something".
        return result.output.lineSequence().map { it.trim().substringBefore(':') }.filter { '.' in it }.toSet()
    }

    suspend fun isBackgroundAllowed(packageName: String): Boolean {
        val result = shell.execute(Commands.getBackgroundMode(packageName))
        val mode = result.output.lineSequence().firstOrNull { it.trim().startsWith("RUN_ANY_IN_BACKGROUND") }.orEmpty()
        return !(mode.contains("ignore") || mode.contains("deny"))
    }

    suspend fun setBackgroundAllowed(packageName: String, allowed: Boolean): Boolean =
        shell.execute(Commands.setBackgroundAllowed(packageName, allowed)).success

    /** Permissions, origin and the rest of what the app's own page shows. */
    suspend fun details(packageName: String): AppDetails? = withContext(Dispatchers.IO) {
        val everything = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or PackageManager.MATCH_DISABLED_COMPONENTS
        // A few apps have so many parts that Android refuses to send them all at once.
        val pkg = packageInfo(packageName, everything) ?: packageInfo(packageName, PackageManager.GET_PERMISSIONS)
            ?: return@withContext null
        val info = pkg.applicationInfo ?: return@withContext null

        val flags = pkg.requestedPermissionsFlags
        val permissions = pkg.requestedPermissions.orEmpty().mapIndexed { i, name ->
            name to (((flags?.getOrNull(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0)
        }.distinctBy { it.first }
        val granted = permissions.filter { it.second }.mapTo(HashSet()) { it.first }
        val asked = permissions.mapTo(HashSet()) { it.first }
        val (has, wants) = Access.values().filter { a -> a.permissions.any { it in asked } }
            .partition { a -> a.permissions.any { it in granted } }

        AppDetails(
            ownDescription = runCatching { info.loadDescription(pm)?.toString()?.trim() }.getOrNull()?.ifEmpty { null },
            granted = has,
            denied = wants.filter { it.sensitive },
            permissions = permissions.sortedWith(compareBy({ !it.second }, { it.first })),
            origin = originOf(info),
            partOfSystem = info.uid % 100_000 < Process.FIRST_APPLICATION_UID,
            installer = installerOf(packageName),
            updatedAt = pkg.lastUpdateTime,
            targetSdk = info.targetSdkVersion,
            screens = pkg.activities?.size ?: 0,
            services = pkg.services?.size ?: 0
        )
    }

    private fun packageInfo(packageName: String, flags: Int): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
    }.getOrNull()

    private fun originOf(info: ApplicationInfo): Origin {
        val path = info.sourceDir.orEmpty()
        return when {
            (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0 -> Origin.INSTALLED
            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0 -> Origin.UPDATED_SYSTEM
            path.startsWith("/prism") || path.startsWith("/optics") || path.startsWith("/odm") -> Origin.REGION
            path.startsWith("/vendor") -> Origin.VENDOR
            "/priv-app/" in path -> Origin.SYSTEM_PRIVILEGED
            path.startsWith("/product") -> Origin.PRODUCT
            else -> Origin.SYSTEM
        }
    }

    private fun installerOf(packageName: String): String? = runCatching {
        val installer = if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
        installer?.let { name -> runCatching { labelOf(pm.getApplicationInfo(name, 0)) }.getOrDefault(name) }
    }.getOrNull()

    fun launchIntent(packageName: String): Intent? =
        runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()

    // ---- Storage and usage ----

    suspend fun grantUsageAccess() {
        shell.execute(Commands.grantUsageAccess(context.packageName))
    }

    suspend fun storageOf(packageName: String): AppStorage? = withContext(Dispatchers.IO) {
        runCatching {
            val manager = context.getSystemService(StorageStatsManager::class.java)
            val uuid = pm.getApplicationInfo(packageName, 0).storageUuid
            val stats = manager.queryStatsForPackage(uuid, packageName, Process.myUserHandle())
            // Android counts the cache as part of the data size.
            AppStorage(stats.appBytes, (stats.dataBytes - stats.cacheBytes).coerceAtLeast(0), stats.cacheBytes)
        }.getOrNull()
    }

    suspend fun storageOfAll(packages: List<String>): Map<String, AppStorage> {
        val out = HashMap<String, AppStorage>(packages.size)
        for (pkg in packages) storageOf(pkg)?.let { out[pkg] = it }
        return out
    }

    /** When each app was last opened, as far back as Android remembers (about a year). */
    suspend fun lastUsedTimes(): Map<String, Long> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            context.getSystemService(UsageStatsManager::class.java)
                .queryAndAggregateUsageStats(now - 365L * 24 * 60 * 60 * 1000, now)
                .mapValues { it.value.lastTimeUsed }
                .filterValues { it > 0 }
        }.getOrDefault(emptyMap())
    }

    // ---- Cache ----

    suspend fun clearCache(packageName: String): Boolean =
        shell.execute(Commands.clearAppCache(packageName), 60_000).success

    /** Bytes that [clearAllCaches] could free, or null when it could not be measured. */
    suspend fun cacheFootprint(): Long? {
        val result = shell.execute(Commands.cacheSizes(), 90_000)
        if (!result.success) return null
        return result.output.lineSequence().sumOf { it.trim().substringBefore('\t').substringBefore(' ').toLongOrNull() ?: 0L } * 1024
    }

    /** Bytes actually freed, measured before and after, or null when it failed. */
    suspend fun clearAllCaches(): Long? {
        val before = cacheFootprint() ?: return null
        if (!shell.execute(Commands.clearAllCaches(), 180_000).success) return null
        val after = cacheFootprint() ?: return null
        return (before - after).coerceAtLeast(0)
    }
}
