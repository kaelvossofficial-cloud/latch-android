package com.latch.btguard.service

import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.util.TileSyncManager

/**
 * Quick Settings Tile: LATCH Bus
 * Auto-turns OFF immediately whenever Bus Mode is stopped in-app, via widget, on claim/timeout, or BT OFF.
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
        TileSyncManager.syncAll(applicationContext)
        syncTileUi()
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val state = BusModeStateHolder.busState.value
        val btEnabled = runCatching {
            (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
        }.getOrDefault(false)

        tile.label = "LATCH Bus"
        when {
            !btEnabled -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "BT Off"
            }
            state.isArmed -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val shortName = state.targetName?.take(12) ?: "Target"
                    tile.subtitle = "${state.remainingSec}s · $shortName"
                }
            }
            state.targetConnected -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val pct = state.targetBatteryPct
                    tile.subtitle = if (pct != null) "$pct% · Connected" else "Connected"
                }
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "Ready"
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
