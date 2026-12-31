package com.latch.btguard.util

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.latch.btguard.service.BusModeTileService
import com.latch.btguard.service.GuardFirewallTileService
import com.latch.btguard.service.SingleBudTileService
import com.latch.btguard.widget.LatchWidgetUpdater

/**
 * Centralized sync hub so Android Quick Settings (top navbar) tiles and Home Screen Widgets
 * automatically turn OFF/ON in lockstep with every in-app toggle, timeout, or Bluetooth state change.
 */
object TileSyncManager {

    fun syncAll(context: Context) {
        val app = context.applicationContext
        requestTile(app, BusModeTileService::class.java)
        requestTile(app, GuardFirewallTileService::class.java)
        requestTile(app, SingleBudTileService::class.java)
        LatchWidgetUpdater.updateAll(app)
    }

    private fun requestTile(context: Context, cls: Class<out TileService>) {
        runCatching {
            TileService.requestListeningState(context, ComponentName(context, cls))
        }
    }
}
