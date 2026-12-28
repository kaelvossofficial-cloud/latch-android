package com.latch.btguard.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.ShizukuBridge
import com.latch.btguard.widget.LatchWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Second Quick Settings Tile for the phone's top nav bar:
 * 1-tap toggle for the Bluetooth Whitelist Firewall directly from Quick Settings.
 */
class GuardFirewallTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        CoroutineScope(Dispatchers.Default).launch {
            val settings = WhitelistStore(applicationContext).snapshot()
            syncTile(settings.guardEnabled, settings.preferShizuku && ShizukuBridge.refreshStatus().isReady)
        }
    }

    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.Default).launch {
            val store = WhitelistStore(applicationContext)
            val current = store.snapshot()
            val nextEnabled = !current.guardEnabled
            store.setGuardEnabled(nextEnabled)
            GuardStandbyService.sync(applicationContext, nextEnabled && current.statusBarControlsEnabled)
            LatchWidgetUpdater.updateAll(applicationContext)
            syncTile(nextEnabled, current.preferShizuku && ShizukuBridge.refreshStatus().isReady)
        }
    }

    private fun syncTile(guardEnabled: Boolean, autoKick: Boolean) {
        val tile = qsTile ?: return
        tile.label = "LATCH Guard"
        tile.state = if (guardEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !guardEnabled -> "Paused"
                autoKick -> "Auto-Kick"
                else -> "Alert-Only"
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
