package com.samfreeze.app.util

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Packages SamFreeze refuses to freeze, stop or uninstall, whatever the user
 * taps. Freezing one of these leaves the phone unusable, or leaves no way to
 * undo it (this app and the root manager). They are hidden from the lists,
 * unless something else already froze them, so they can still be unfrozen.
 */
object ProtectedPackages {

    private val CRITICAL = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.samsung.android.permissioncontroller",
        "com.android.shell",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.settings",
        "com.android.providers.telephony",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.google.android.providers.media.module",
        "com.android.externalstorage",
        // Root managers: freezing one takes root away from this app as well.
        "com.topjohnwu.magisk",
        "io.github.vvb2060.magisk",
        "io.github.huskydg.magisk",
        "me.weishu.kernelsu",
        "com.rifsxd.ksunext",
        "com.sukisu.ultra",
        "me.bmax.apatch"
    )

    private val LAUNCHER_PATTERNS = listOf("android.launcher", "sec.android.app.launcher")

    fun isProtected(context: Context, pkg: String, home: String? = homePackage(context)): Boolean =
        pkg in CRITICAL ||
            pkg == context.packageName ||
            pkg == home ||
            LAUNCHER_PATTERNS.any { pkg.contains(it, ignoreCase = true) }

    /** The home screen in use, which may be a third-party launcher. */
    fun homePackage(context: Context): String? = runCatching {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName
    }.getOrNull()

    /** The keyboard in use. It may be frozen, but only after a clear warning. */
    fun keyboardPackage(context: Context): String? = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')
    }.getOrNull()
}
