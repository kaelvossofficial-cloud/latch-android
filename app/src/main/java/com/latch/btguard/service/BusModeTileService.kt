package com.latch.btguard.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.latch.btguard.util.PermissionHelper

/**
 * Quick Settings Tile sitting in Realme/Android notification shade.
 * Tap once right before opening your earbud case; subtitle displays live countdown ("Armed · 38s" -> "Claimed").
 */
class BusModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        if (!PermissionHelper.hasBluetoothConnect(this)) {
            syncTileUi()
            return
        }
        val state = BusModeStateHolder.busState.value
        if (state.isArmed) {
            BusModeService.stop(applicationContext)
        } else {
            BusModeService.start(applicationContext)
        }
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val state = BusModeStateHolder.busState.value

        tile.label = "LATCH Bus Mode"
        if (state.isArmed) {
            tile.state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Armed · ${state.remainingSec}s"
            }
        } else if (state.targetConnected) {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Claimed"
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Tap before case"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, BusModeTileService::class.java)
                )
            }
        }
    }
}
