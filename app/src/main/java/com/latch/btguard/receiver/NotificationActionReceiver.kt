package com.latch.btguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.service.BusModeService
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.service.GuardStandbyService
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.SingleBudController
import com.latch.btguard.util.TileSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles one-tap actions from Top Shade notifications and DOT-style Home Screen Widgets,
 * keeping all Quick Settings tiles and widgets synced automatically.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext

        when (action) {
            ACTION_CANCEL_BUS_MODE -> {
                BusModeService.stop(appContext)
                TileSyncManager.syncAll(appContext)
                return
            }
            ACTION_TOGGLE_BUS_MODE -> {
                if (BusModeStateHolder.busState.value.isArmed) {
                    BusModeService.stop(appContext)
                } else {
                    BusModeService.start(appContext)
                }
                TileSyncManager.syncAll(appContext)
                return
            }
            ACTION_TOGGLE_GUARD -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        val store = WhitelistStore(appContext)
                        val st = store.snapshot()
                        val next = !st.guardEnabled
                        store.setGuardEnabled(next)
                        GuardStandbyService.sync(appContext, st.statusBarControlsEnabled)
                        TileSyncManager.syncAll(appContext)
                    } finally {
                        pending.finish()
                    }
                }
                return
            }
            ACTION_TOGGLE_SINGLE_BUD -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        val store = WhitelistStore(appContext)
                        val st = store.snapshot()
                        val next = !st.singleBudModeEnabled
                        store.setSingleBudModeEnabled(next)
                        SingleBudController.applySingleBudState(appContext, next, st.singleBudSafeVolumePct)
                        TileSyncManager.syncAll(appContext)
                    } finally {
                        pending.finish()
                    }
                }
                return
            }
        }

        val mac = intent.getStringExtra(EXTRA_MAC) ?: return
        val name = intent.getStringExtra(EXTRA_NAME) ?: mac
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)

        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val store = WhitelistStore(appContext)
                when (action) {
                    ACTION_APPROVE_ONCE -> {
                        store.approveOnce(mac, name)
                        BusModeStateHolder.dismissBanner()
                    }
                    ACTION_TRUST_FOREVER -> {
                        store.addManualDevice(name, mac)
                        store.appendLog(
                            type = "claimed",
                            deviceName = name,
                            macAddress = mac,
                            detail = "Added to Trusted Whitelist"
                        )
                        BusModeStateHolder.dismissBanner()
                    }
                }
                TileSyncManager.syncAll(appContext)
                if (notifId > 0) {
                    NotificationHelper.cancelNotification(appContext, notifId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_APPROVE_ONCE = "com.latch.btguard.action.APPROVE_ONCE"
        const val ACTION_TRUST_FOREVER = "com.latch.btguard.action.TRUST_FOREVER"
        const val ACTION_CANCEL_BUS_MODE = "com.latch.btguard.action.CANCEL_BUS_MODE"
        const val ACTION_TOGGLE_BUS_MODE = "com.latch.btguard.action.TOGGLE_BUS_MODE"
        const val ACTION_TOGGLE_GUARD = "com.latch.btguard.action.TOGGLE_GUARD"
        const val ACTION_TOGGLE_SINGLE_BUD = "com.latch.btguard.action.TOGGLE_SINGLE_BUD"
        const val EXTRA_MAC = "extra_mac"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
