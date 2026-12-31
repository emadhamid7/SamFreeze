package com.samfreeze.app.quickstop

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.samfreeze.app.SamFreezeApp
import kotlinx.coroutines.launch

/** Quick panel button that stops the Quick stop list. */
class QuickStopTileService : TileService() {

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        val app = applicationContext as SamFreezeApp
        app.scope.launch { QuickStop.runWithToast(app) }
    }
}
