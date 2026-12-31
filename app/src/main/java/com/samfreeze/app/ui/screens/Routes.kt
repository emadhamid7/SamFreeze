package com.samfreeze.app.ui.screens

/** Screens are addressed by plain strings, which survive rotation and process death as they are. */
object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val DEBLOAT = "debloat"
    const val FROZEN = "frozen"
    const val UNUSED = "unused"
    const val MODES = "modes"
    const val CACHE = "cache"
    const val REMOVED = "removed"
    const val HISTORY = "history"

    const val DETAILS = "details/"
    const val MODE = "mode/"
    const val NEW_MODE = "new_mode/"

    fun details(packageName: String) = DETAILS + packageName
    fun mode(id: String) = MODE + id
    fun newMode(packages: Set<String>) = NEW_MODE + packages.joinToString(",")
}
