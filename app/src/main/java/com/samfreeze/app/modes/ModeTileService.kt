package com.samfreeze.app.modes

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.model.Mode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quick panel button for the mode that was picked for it. */
class ModeTileService : TileService() {

    private val app get() = applicationContext as SamFreezeApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        scope.launch { refresh() }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        if (working?.isActive == true) return
        val app = app
        // In the app's own scope: the panel may be closed before the last app is done.
        working = app.scope.launch(Dispatchers.Main) {
            val mode = app.preferences.tileModeNow()
            if (mode == null) {
                toast(app, app.getString(R.string.mode_tile_none))
                return@launch
            }
            val freeze = !withContext(Dispatchers.IO) { ModeRunner.isOn(app, mode) }
            show(mode, freeze)
            val outcome = ModeRunner.set(app, mode, freeze)
            toast(
                app,
                when {
                    outcome == null -> app.getString(R.string.no_root_short)
                    outcome.failed > 0 -> app.getString(R.string.some_failed, outcome.changed, outcome.failed)
                    outcome.changed == 0 -> app.getString(R.string.nothing_to_do)
                    else -> app.resources.getQuantityString(
                        if (freeze) R.plurals.apps_frozen else R.plurals.apps_unfrozen, outcome.changed, outcome.changed
                    )
                }
            )
            refresh()
        }
    }

    private suspend fun refresh() {
        val mode = app.preferences.tileModeNow()
        show(mode, mode != null && withContext(Dispatchers.IO) { ModeRunner.isOn(app, mode) })
    }

    private fun show(mode: Mode?, on: Boolean) {
        val tile = qsTile ?: return // Gone once the panel is closed.
        tile.label = mode?.name ?: getString(R.string.mode)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = getString(if (mode == null) R.string.mode_tile_not_set else if (on) R.string.frozen else R.string.off)
        }
        runCatching { tile.updateTile() }
    }

    private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    companion object {
        /** Survives the service, which Android recreates each time the panel opens. */
        private var working: Job? = null

        /** Android 13 and newer can offer to add the button. It stays quiet when it's there already. */
        fun offer(context: Context) {
            if (Build.VERSION.SDK_INT < 33) return
            runCatching {
                context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(context, ModeTileService::class.java),
                    context.getString(R.string.mode),
                    Icon.createWithResource(context, R.drawable.ic_tile_mode),
                    context.mainExecutor
                ) {}
            }
        }
    }
}
