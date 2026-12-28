package com.latch.btguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.service.BusModeService
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.service.GuardFirewallTileService
import com.latch.btguard.service.GuardStandbyService
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.widget.LatchWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles one-tap Approve Once, Trust Forever, Cancel/Toggle Bus Mode, and Toggle Guard
 * actions from both Top Shade notifications and Home Screen Widgets.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext

        when (action) {
            ACTION_CANCEL_BUS_MODE -> {
                BusModeService.stop(appContext)
                LatchWidgetUpdater.updateAll(appContext)
                return
            }
            ACTION_TOGGLE_BUS_MODE -> {
                if (BusModeStateHolder.busState.value.isArmed) {
                    BusModeService.stop(appContext)
                } else {
                    BusModeService.start(appContext)
                }
                LatchWidgetUpdater.updateAll(appContext)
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
                        GuardStandbyService.sync(appContext, next || st.statusBarControlsEnabled)
                        GuardFirewallTileService.requestSync(appContext)
                        LatchWidgetUpdater.updateAll(appContext)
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
                LatchWidgetUpdater.updateAll(appContext)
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
        const val EXTRA_MAC = "extra_mac"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}
