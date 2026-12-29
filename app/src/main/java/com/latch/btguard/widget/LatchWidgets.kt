package com.latch.btguard.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.latch.btguard.MainActivity
import com.latch.btguard.R
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.engine.ShizukuBridge
import com.latch.btguard.receiver.NotificationActionReceiver
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.util.DeviceCategory
import com.latch.btguard.util.DeviceVisualMapper
import com.latch.btguard.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LatchCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LatchWidgetUpdater.updateAll(context)
    }
}

class LatchControlWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LatchWidgetUpdater.updateAll(context)
    }
}

private data class ResolvedWidgetTarget(
    val name: String,
    val category: DeviceCategory,
    val batteryPct: Int?,
    val codec: String?
)

object LatchWidgetUpdater {

    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appContext)
        val compactIds = mgr.getAppWidgetIds(ComponentName(appContext, LatchCompactWidgetProvider::class.java))
        val controlIds = mgr.getAppWidgetIds(ComponentName(appContext, LatchControlWidgetProvider::class.java))
        if (compactIds.isEmpty() && controlIds.isEmpty()) return

        CoroutineScope(Dispatchers.Default).launch {
            val settings = WhitelistStore(appContext).snapshot()
            val busState = BusModeStateHolder.busState.value
            val shizukuReady = ShizukuBridge.refreshStatus().isReady
            val autoKick = settings.preferShizuku && shizukuReady

            val target = resolveTarget(
                context = appContext,
                mac = settings.primaryTargetMac,
                fallbackName = busState.targetName,
                fallbackBattery = busState.targetBatteryPct,
                fallbackCodec = busState.targetCodec
            )

            if (compactIds.isNotEmpty()) {
                val views = buildCompactViews(
                    context = appContext,
                    settings = settings,
                    isArmed = busState.isArmed,
                    remainingSec = busState.remainingSec,
                    targetConnected = busState.targetConnected,
                    target = target
                )
                compactIds.forEach { id -> mgr.updateAppWidget(id, views) }
            }

            if (controlIds.isNotEmpty()) {
                val views = buildControlViews(
                    context = appContext,
                    settings = settings,
                    isArmed = busState.isArmed,
                    remainingSec = busState.remainingSec,
                    totalSec = busState.totalSec,
                    targetConnected = busState.targetConnected,
                    autoKick = autoKick,
                    target = target
                )
                controlIds.forEach { id -> mgr.updateAppWidget(id, views) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveTarget(
        context: Context,
        mac: String?,
        fallbackName: String?,
        fallbackBattery: Int?,
        fallbackCodec: String?
    ): ResolvedWidgetTarget {
        var dev: BluetoothDevice? = null
        var resolvedName = fallbackName

        if (!mac.isNullOrBlank() && PermissionHelper.hasBluetoothConnect(context)) {
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            dev = runCatching {
                adapter?.bondedDevices?.firstOrNull { it.address.equals(mac, ignoreCase = true) }
            }.getOrNull()
            val devName = runCatching { dev?.name }.getOrNull()
            if (!devName.isNullOrBlank()) resolvedName = devName
        }

        val finalName = resolvedName?.takeIf { it.isNotBlank() } ?: mac ?: "No Target Starred"
        val category = DeviceVisualMapper.classify(dev, finalName)
        val std = BtControllerFactory.getStandard(context)
        val liveBattery = dev?.let { std.getBatteryLevel(it) } ?: fallbackBattery
        val liveCodec = dev?.let { std.getActiveCodecLabel(it) } ?: fallbackCodec

        return ResolvedWidgetTarget(
            name = finalName,
            category = category,
            batteryPct = liveBattery,
            codec = liveCodec
        )
    }

    private fun openAppPending(context: Context, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun toggleBusPending(context: Context, reqCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TOGGLE_BUS_MODE
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun toggleGuardPending(context: Context, reqCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TOGGLE_GUARD
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildCompactViews(
        context: Context,
        settings: LatchSettingsState,
        isArmed: Boolean,
        remainingSec: Int,
        targetConnected: Boolean,
        target: ResolvedWidgetTarget
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_latch_compact)

        views.setInt(
            R.id.widget_compact_root,
            "setBackgroundResource",
            if (isArmed) R.drawable.widget_nothing_surface_armed else R.drawable.widget_nothing_surface
        )

        views.setImageViewResource(R.id.widget_compact_hw_icon, target.category.drawableRes)

        views.setImageViewResource(
            R.id.widget_compact_led,
            when {
                isArmed -> R.drawable.widget_led_red
                settings.guardEnabled -> R.drawable.widget_led_white
                else -> R.drawable.widget_led_muted
            }
        )

        val headline = when {
            isArmed -> "${remainingSec}S"
            targetConnected && target.batteryPct != null -> "${target.batteryPct}%"
            targetConnected -> "LOCKED"
            else -> "LATCH."
        }
        val lowBattery = target.batteryPct != null && target.batteryPct <= 20
        views.setImageViewBitmap(
            R.id.widget_compact_wordmark,
            WidgetDotRenderer.renderDotText(
                context = context,
                text = headline,
                textSizeSp = 19f,
                colorInt = if (isArmed || lowBattery) 0xFFD71921.toInt() else Color.WHITE
            )
        )

        val subtitle = when {
            isArmed -> "HUNTING · ${target.name}"
            targetConnected && !target.codec.isNullOrBlank() -> "${target.codec} · ${target.name}"
            targetConnected -> "CLAIMED · ${target.name}"
            else -> target.name.uppercase()
        }
        views.setTextViewText(R.id.widget_compact_target, subtitle)

        views.setInt(
            R.id.widget_compact_action_btn,
            "setBackgroundResource",
            if (isArmed) R.drawable.widget_nothing_pill_red else R.drawable.widget_nothing_pill_solid
        )
        views.setTextViewText(
            R.id.widget_compact_action_label,
            if (isArmed) "STOP" else "ARM ${settings.busModeTimeoutSec}S"
        )
        views.setTextColor(
            R.id.widget_compact_action_label,
            if (isArmed) Color.WHITE else 0xFF050506.toInt()
        )

        views.setOnClickPendingIntent(R.id.widget_compact_open_area, openAppPending(context, 401))
        views.setOnClickPendingIntent(R.id.widget_compact_action_btn, toggleBusPending(context, 402))
        return views
    }

    private fun buildControlViews(
        context: Context,
        settings: LatchSettingsState,
        isArmed: Boolean,
        remainingSec: Int,
        totalSec: Int,
        targetConnected: Boolean,
        autoKick: Boolean,
        target: ResolvedWidgetTarget
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_latch_control)

        views.setInt(
            R.id.widget_control_root,
            "setBackgroundResource",
            if (isArmed) R.drawable.widget_nothing_surface_armed else R.drawable.widget_nothing_surface
        )

        views.setImageViewResource(
            R.id.widget_control_led,
            when {
                isArmed -> R.drawable.widget_led_red
                settings.guardEnabled -> R.drawable.widget_led_white
                else -> R.drawable.widget_led_muted
            }
        )

        views.setImageViewBitmap(
            R.id.widget_control_wordmark,
            WidgetDotRenderer.renderDotText(context, "LATCH.", 17f, Color.WHITE)
        )

        val modeText = when {
            !settings.guardEnabled -> "PAUSED"
            autoKick -> "AUTO-KICK"
            else -> "ALERT-ONLY"
        }
        views.setTextViewText(R.id.widget_control_mode_badge, modeText)

        // Transparent Nano Banana Hardware Render inside the recessed deck
        views.setImageViewResource(R.id.widget_control_hw_icon, target.category.drawableRes)

        val readout = when {
            isArmed -> "${remainingSec}S"
            targetConnected && target.batteryPct != null -> "${target.batteryPct}%"
            targetConnected -> "LOCKED"
            else -> "${settings.busModeTimeoutSec}S"
        }
        val lowBattery = target.batteryPct != null && target.batteryPct <= 20
        views.setImageViewBitmap(
            R.id.widget_control_digits,
            WidgetDotRenderer.renderDotText(
                context = context,
                text = readout,
                textSizeSp = 26f,
                colorInt = if (isArmed || lowBattery) 0xFFD71921.toInt() else Color.WHITE
            )
        )

        views.setTextViewText(R.id.widget_control_target, target.name.uppercase())

        val gaugeFraction = when {
            isArmed -> remainingSec.toFloat() / totalSec.coerceAtLeast(1).toFloat()
            targetConnected && target.batteryPct != null -> target.batteryPct / 100f
            targetConnected -> 1f
            else -> 0f
        }
        views.setImageViewBitmap(
            R.id.widget_control_battery_bar,
            WidgetDotRenderer.renderGaugeBar(
                context = context,
                fraction = gaugeFraction,
                isAlert = isArmed || lowBattery
            )
        )

        val statusLabel = when {
            isArmed -> "HUNTING · 800MS"
            targetConnected && !target.codec.isNullOrBlank() -> "${target.codec} · SECURE"
            targetConnected -> "CLAIMED · SECURE"
            else -> "READY FOR BUS"
        }
        views.setTextViewText(R.id.widget_control_status, statusLabel)
        views.setTextColor(
            R.id.widget_control_status,
            if (isArmed) 0xFFD71921.toInt() else Color.WHITE
        )
        views.setTextViewText(
            R.id.widget_control_stats,
            "CLM ${settings.claimedCount} · BLK ${settings.blockedCount}"
        )

        views.setInt(
            R.id.widget_control_arm_btn,
            "setBackgroundResource",
            if (isArmed) R.drawable.widget_nothing_pill_red else R.drawable.widget_nothing_pill_solid
        )
        views.setTextViewText(
            R.id.widget_control_arm_label,
            if (isArmed) "CANCEL BUS" else "ARM BUS (${settings.busModeTimeoutSec}S)"
        )
        views.setTextColor(
            R.id.widget_control_arm_label,
            if (isArmed) Color.WHITE else 0xFF050506.toInt()
        )

        views.setTextViewText(
            R.id.widget_control_guard_label,
            if (settings.guardEnabled) "GUARD ON" else "PAUSED"
        )
        views.setTextColor(
            R.id.widget_control_guard_label,
            if (settings.guardEnabled) Color.WHITE else 0xFF8E8E96.toInt()
        )

        val openPending = openAppPending(context, 410)
        views.setOnClickPendingIntent(R.id.widget_control_header, openPending)
        views.setOnClickPendingIntent(R.id.widget_control_meter, openPending)
        views.setOnClickPendingIntent(R.id.widget_control_arm_btn, toggleBusPending(context, 411))
        views.setOnClickPendingIntent(R.id.widget_control_guard_btn, toggleGuardPending(context, 412))

        return views
    }
}
