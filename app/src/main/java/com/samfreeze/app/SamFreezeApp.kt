package com.samfreeze.app

import android.app.Application
import com.samfreeze.app.data.PackageRepository
import com.samfreeze.app.data.PreferencesRepository
import com.samfreeze.app.data.UadListRepository
import com.samfreeze.app.root.RootShell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Owns the single instance of each repository. */
class SamFreezeApp : Application() {

    val rootShell by lazy { RootShell() }
    val packages by lazy { PackageRepository(this, rootShell) }
    val preferences by lazy { PreferencesRepository(this) }
    val uadList by lazy { UadListRepository(this) }

    /** For work that has to outlive the screen, widget or tile that started it. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Loads the debloat list, and fetches the full one the first time the app has a connection. */
    fun prepareDebloatList() {
        scope.launch {
            uadList.load()
            if (!preferences.uadAutoDownloadDone.first() && uadList.downloadLatest().isSuccess) {
                preferences.setUadAutoDownloadDone()
            }
        }
    }
}
