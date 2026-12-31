package com.latch.btguard.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.util.SingleBudController
import com.latch.btguard.util.TileSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile: LATCH Mono (Single-Bud Mode)
 * Auto-syncs with in-app toggle and 4x2 Fleet Deck widget.
 */
class SingleBudTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        CoroutineScope(Dispatchers.Default).launch {
            val st = WhitelistStore(applicationContext).snapshot()
            syncTile(st.singleBudModeEnabled, st.singleBudSafeVolumePct)
        }
    }

    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.Default).launch {
            val store = WhitelistStore(applicationContext)
            val current = store.snapshot()
            val next = !current.singleBudModeEnabled
            store.setSingleBudModeEnabled(next)
            SingleBudController.applySingleBudState(applicationContext, next, current.singleBudSafeVolumePct)
            syncTile(next, current.singleBudSafeVolumePct)
            TileSyncManager.syncAll(applicationContext)
        }
    }

    private fun syncTile(enabled: Boolean, safeVolPct: Int) {
        val tile = qsTile ?: return
        tile.label = "LATCH Mono"
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (enabled) "1-Bud · ${safeVolPct}% Cap" else "Stereo"
        }
        tile.updateTile()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, SingleBudTileService::class.java)
                )
            }
        }
    }
}
