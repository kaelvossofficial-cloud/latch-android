package com.latch.btguard.util

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import com.latch.btguard.R
import com.latch.btguard.service.BusModeTileService
import com.latch.btguard.service.GuardFirewallTileService
import com.latch.btguard.service.SingleBudTileService
import com.latch.btguard.widget.LatchCompactWidgetProvider
import com.latch.btguard.widget.LatchControlWidgetProvider
import com.latch.btguard.widget.LatchPodWidgetProvider

/**
 * Helpers for 1-tap adding LATCH Quick Settings tiles (Android 13+) and pinning DOT-style widgets.
 */
object TopBarAndWidgetShortcuts {

    fun requestAddBusModeTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(context, BusModeTileService::class.java, "LATCH Bus", R.drawable.ic_qs_latch, onResult)
    }

    fun requestAddGuardTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(context, GuardFirewallTileService::class.java, "LATCH Guard", R.drawable.ic_qs_shield, onResult)
    }

    fun requestAddMonoTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(context, SingleBudTileService::class.java, "LATCH Mono", R.drawable.ic_qs_mono, onResult)
    }

    private fun requestAddTile(
        context: Context,
        serviceClass: Class<*>,
        label: String,
        iconRes: Int,
        onResult: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                runCatching {
                    sbm.requestAddTileService(
                        ComponentName(context, serviceClass),
                        label,
                        Icon.createWithResource(context, iconRes),
                        context.mainExecutor
                    ) { resultCode ->
                        val msg = when (resultCode) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "$label added to your top Quick Settings bar."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "$label is already in your top Quick Settings bar."
                            else -> "Swipe down twice → Edit tiles → drag \"$label\" to your top bar."
                        }
                        onResult(msg)
                    }
                    return
                }
            }
        }
        onResult("Swipe down twice → tap Edit tiles → drag \"$label\" into your top Quick Settings bar.")
    }

    fun requestPinPodWidget(context: Context): Boolean = requestPinWidget(context, LatchPodWidgetProvider::class.java)

    fun requestPinCompactWidget(context: Context): Boolean = requestPinWidget(context, LatchCompactWidgetProvider::class.java)

    fun requestPinControlWidget(context: Context): Boolean = requestPinWidget(context, LatchControlWidgetProvider::class.java)

    private fun requestPinWidget(context: Context, providerClass: Class<*>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
    }
}
