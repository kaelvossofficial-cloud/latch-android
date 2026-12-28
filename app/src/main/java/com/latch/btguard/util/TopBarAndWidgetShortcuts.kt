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
import com.latch.btguard.widget.LatchCompactWidgetProvider
import com.latch.btguard.widget.LatchControlWidgetProvider

/**
 * Helpers for 1-tap adding LATCH Quick Settings tiles to the phone's top bar (Android 13+)
 * and 1-tap pinning Nothing-style LATCH widgets to the home screen.
 */
object TopBarAndWidgetShortcuts {

    fun requestAddBusModeTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(
            context = context,
            serviceClass = BusModeTileService::class.java,
            label = "LATCH Bus Mode",
            iconRes = R.drawable.ic_qs_latch,
            onResult = onResult
        )
    }

    fun requestAddGuardTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(
            context = context,
            serviceClass = GuardFirewallTileService::class.java,
            label = "LATCH Guard",
            iconRes = R.drawable.ic_qs_shield,
            onResult = onResult
        )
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

    fun requestPinCompactWidget(context: Context): Boolean {
        return requestPinWidget(context, LatchCompactWidgetProvider::class.java)
    }

    fun requestPinControlWidget(context: Context): Boolean {
        return requestPinWidget(context, LatchControlWidgetProvider::class.java)
    }

    private fun requestPinWidget(context: Context, providerClass: Class<*>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
    }
}
