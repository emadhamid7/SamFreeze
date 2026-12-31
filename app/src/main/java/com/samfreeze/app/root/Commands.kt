package com.samfreeze.app.root

import android.os.Process
import com.samfreeze.app.util.PackageUtils

/**
 * The only place that builds shell commands. Package names are validated
 * before they go anywhere near a command string, and there is no generic
 * "run this" entry point.
 */
object Commands {

    /** The Android user this copy of the app runs as (0 for the owner). */
    val userId: Int get() = Process.myUid() / 100_000

    private fun safe(pkg: String): String {
        require(PackageUtils.isValidPackageName(pkg)) { "Invalid package name: $pkg" }
        return pkg
    }

    fun checkRootId() = "id"

    fun disable(pkg: String) = "pm disable-user --user $userId ${safe(pkg)}"

    fun enable(pkg: String) = "pm enable --user $userId ${safe(pkg)}"

    fun forceStop(pkg: String) = "am force-stop --user $userId ${safe(pkg)}"

    /** One round trip for the whole list, which keeps the widget and tile quick. */
    fun forceStopAll(pkgs: Collection<String>) = pkgs.joinToString("\n") { forceStop(it) }.ifEmpty { "true" }

    fun uninstallForUser(pkg: String) = "pm uninstall --user $userId ${safe(pkg)}"

    fun installExisting(pkg: String) = "pm install-existing --user $userId ${safe(pkg)}"

    fun listRunningProcesses() = "ps -A -o NAME"

    fun getBackgroundMode(pkg: String) = "cmd appops get --user $userId ${safe(pkg)} RUN_ANY_IN_BACKGROUND"

    fun setBackgroundAllowed(pkg: String, allowed: Boolean) =
        "cmd appops set --user $userId ${safe(pkg)} RUN_ANY_IN_BACKGROUND ${if (allowed) "allow" else "ignore"}"

    /** Lets this app read storage sizes and last-used times without sending the user to Settings. */
    fun grantUsageAccess(ownPackage: String) =
        "cmd appops set --user $userId ${safe(ownPackage)} GET_USAGE_STATS allow"

    /**
     * Updates this app. Installing closes it, so the work runs in a session of
     * its own that carries on and can open the new version.
     */
    fun installUpdate(apk: String, ownPackage: String, reopen: Boolean): String {
        require('\'' !in apk) { "Unexpected path: $apk" }
        val pkg = safe(ownPackage)
        val copy = "/data/local/tmp/samfreeze-update.apk" // The installer cannot read an app's private files.
        val start = if (reopen) "am start --user $userId -n $pkg/com.samfreeze.app.ui.MainActivity >/dev/null 2>&1; " else ""
        return "cp '$apk' $copy && chmod 644 $copy && " +
            "setsid sh -c 'pm install -r $copy; code=\$?; rm -f $copy; if [ \$code = 0 ]; then ${start}exit 0; fi; exit \$code'"
    }

    // Only what is inside the cache folders is deleted, never the folders:
    // they carry an owner, group and SELinux label that apps rely on.
    private fun emptyDirs(vararg globs: String) =
        "for d in ${globs.joinToString(" ")}; do [ -d \"\$d\" ] && find \"\$d\" -mindepth 1 -delete 2>/dev/null; done; true"

    private fun appCacheDirs(pkgOrGlob: String) = arrayOf(
        "/data/user/$userId/$pkgOrGlob/cache",
        "/data/user/$userId/$pkgOrGlob/code_cache",
        "/data/user_de/$userId/$pkgOrGlob/cache",
        "/data/user_de/$userId/$pkgOrGlob/code_cache",
        "/data/media/$userId/Android/data/$pkgOrGlob/cache"
    )

    private val systemLogDirs = arrayOf("/data/tombstones", "/data/system/dropbox")

    fun clearAppCache(pkg: String) = emptyDirs(*appCacheDirs(safe(pkg)))

    /** Every app's cache plus old crash logs. App data, logins and compiled code are left alone. */
    fun clearAllCaches() = emptyDirs(*appCacheDirs("*"), *systemLogDirs)

    /** One line per folder, each starting with its size in KB. */
    fun cacheSizes() = "du -sk ${(appCacheDirs("*") + systemLogDirs).joinToString(" ")} 2>/dev/null; true"
}
