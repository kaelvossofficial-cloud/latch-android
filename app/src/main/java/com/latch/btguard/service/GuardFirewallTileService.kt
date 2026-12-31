package com.latch.btguard.service

import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.util.TileSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile: LATCH Guard
 * Auto-turns OFF immediately whenever Firewall is disabled in-app, via widget/notification, or Bluetooth turns OFF.
 */
class GuardFirewallTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        CoroutineScope(Dispatchers.Default).launch {
            val settings = WhitelistStore(applicationContext).snapshot()
            syncTile(settings.guardEnabled)
        }
    }

    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.Default).launch {
            val store = WhitelistStore(applicationContext)
            val current = store.snapshot()
            val nextEnabled = !current.guardEnabled
            store.setGuardEnabled(nextEnabled)
            GuardStandbyService.sync(applicationContext, current.statusBarControlsEnabled)
            syncTile(nextEnabled)
            TileSyncManager.syncAll(applicationContext)
        }
    }

    private fun syncTile(guardEnabled: Boolean) {
        val tile = qsTile ?: return
        val btEnabled = runCatching {
            (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
        }.getOrDefault(false)

        tile.label = "LATCH Guard"
        val isActive = guardEnabled && btEnabled
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !btEnabled -> "BT Off"
                guardEnabled -> "Firewall On"
                else -> "Paused"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, GuardFirewallTileService::class.java)
                )
            }
        }
    }
}
