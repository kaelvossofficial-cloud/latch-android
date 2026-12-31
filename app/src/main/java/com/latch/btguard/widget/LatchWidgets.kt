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
import com.latch.btguard.receiver.NotificationActionReceiver
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.util.DeviceCategory
import com.latch.btguard.util.DeviceVisualMapper
import com.latch.btguard.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LatchPodWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LatchWidgetUpdater.updateAll(context)
    }
}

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
        val podIds = mgr.getAppWidgetIds(ComponentName(appContext, LatchPodWidgetProvider::class.java))
        val compactIds = mgr.getAppWidgetIds(ComponentName(appContext, LatchCompactWidgetProvider::class.java))
        val controlIds = mgr.getAppWidgetIds(ComponentName(appContext, LatchControlWidgetProvider::class.java))
        if (podIds.isEmpty() && compactIds.isEmpty() && controlIds.isEmpty()) return

        CoroutineScope(Dispatchers.Default).launch {
            val settings = WhitelistStore(appContext).snapshot()
            val busState = BusModeStateHolder.busState.value
            val isLight = settings.widgetLightMode

            val target = resolveTarget(
                context = appContext,
                settings = settings,
                mac = settings.primaryTargetMac,
                fallbackName = busState.targetName,
                fallbackBattery = busState.targetBatteryPct,
                fallbackCodec = busState.targetCodec
            )

            if (podIds.isNotEmpty()) {
                val views = buildPodViews(
                    context = appContext,
                    settings = settings,
                    isLight = isLight,
                    isArmed = busState.isArmed,
                    remainingSec = busState.remainingSec,
                    targetConnected = busState.targetConnected,
                    target = target
                )
                podIds.forEach { id -> mgr.updateAppWidget(id, views) }
            }

            if (compactIds.isNotEmpty()) {
                val views = buildCompactViews(
                    context = appContext,
                    settings = settings,
                    isLight = isLight,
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
                    isLight = isLight,
                    isArmed = busState.isArmed,
                    remainingSec = busState.remainingSec,
                    totalSec = busState.totalSec,
                    targetConnected = busState.targetConnected,
                    target = target
                )
                controlIds.forEach { id -> mgr.updateAppWidget(id, views) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveTarget(
        context: Context,
        settings: LatchSettingsState,
        mac: String?,
        fallbackName: String?,
        fallbackBattery: Int?,
        fallbackCodec: String?
    ): ResolvedWidgetTarget {
        var dev: BluetoothDevice? = null
        var sysName: String? = null

        if (!mac.isNullOrBlank() && PermissionHelper.hasBluetoothConnect(context)) {
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            dev = runCatching {
                adapter?.bondedDevices?.firstOrNull { it.address.equals(mac, ignoreCase = true) }
            }.getOrNull()
            sysName = runCatching { dev?.name }.getOrNull()
        }

        val finalName = if (!mac.isNullOrBlank()) {
            settings.resolveDisplayName(mac, sysName ?: fallbackName)
        } else {
            fallbackName?.takeIf { it.isNotBlank() } ?: "LATCH."
        }

        val profileCat = mac?.let { settings.deviceProfiles[it]?.iconCategoryName }
            ?.let { runCatching { DeviceCategory.valueOf(it) }.getOrNull() }
        val category = profileCat ?: DeviceVisualMapper.classify(dev, finalName)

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
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun broadcastPending(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildPodViews(
        context: Context,
        settings: LatchSettingsState,
        isLight: Boolean,
        isArmed: Boolean,
        remainingSec: Int,
        targetConnected: Boolean,
        target: ResolvedWidgetTarget
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_latch_pod)
        val inkPrimary = if (isLight) 0xFF09090B.toInt() else Color.WHITE
        val inkSecondary = if (isLight) 0xFF52525B.toInt() else 0xFFA2A2AA.toInt()

        views.setInt(
            R.id.widget_pod_root,
            "setBackgroundResource",
            when {
                isLight && isArmed -> R.drawable.widget_dot_white_card_armed
                isLight -> R.drawable.widget_dot_white_card
                isArmed -> R.drawable.widget_dot_dark_card_armed
                else -> R.drawable.widget_dot_dark_card
            }
        )

        val lowBattery = target.batteryPct != null && target.batteryPct <= 20
        val headline = when {
            isArmed -> "${remainingSec}S"
            targetConnected && target.batteryPct != null -> "${target.batteryPct}%"
            targetConnected -> "ON"
            else -> "${settings.busModeTimeoutSec}S"
        }
        views.setImageViewBitmap(
            R.id.widget_pod_digits,
            WidgetDotRenderer.renderDotText(
                context = context,
                text = headline,
                textSizeSp = 22f,
                colorInt = if (isArmed || lowBattery) 0xFFD71921.toInt() else inkPrimary
            )
        )

        views.setImageViewResource(
            R.id.widget_pod_led,
            when {
                isArmed || lowBattery -> R.drawable.widget_led_red
                targetConnected -> R.drawable.widget_led_white
                else -> R.drawable.widget_led_muted
            }
        )

        views.setImageViewBitmap(
            R.id.widget_pod_radar,
            WidgetDotRenderer.renderRadarRing(context, isLight = isLight, isArmed = isArmed)
        )
        views.setImageViewResource(R.id.widget_pod_hw_icon, target.category.drawableRes)

        views.setInt(
            R.id.widget_pod_name_pill,
            "setBackgroundResource",
            when {
                isArmed -> R.drawable.widget_dot_pill_red
                isLight -> R.drawable.widget_dot_white_pill_outline
                else -> R.drawable.widget_dot_dark_pill_outline
            }
        )
        views.setTextViewText(
            R.id.widget_pod_name_label,
            if (isArmed) "CANCEL ${remainingSec}S" else target.name.uppercase()
        )
        views.setTextColor(
            R.id.widget_pod_name_label,
            if (isArmed) Color.WHITE else inkSecondary
        )

        views.setOnClickPendingIntent(R.id.widget_pod_root, openAppPending(context, 430))
        views.setOnClickPendingIntent(
            R.id.widget_pod_name_pill,
            broadcastPending(context, NotificationActionReceiver.ACTION_TOGGLE_BUS_MODE, 431)
        )
        return views
    }

    private fun buildCompactViews(
        context: Context,
        settings: LatchSettingsState,
        isLight: Boolean,
        isArmed: Boolean,
        remainingSec: Int,
        targetConnected: Boolean,
        target: ResolvedWidgetTarget
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_latch_compact)
        val inkPrimary = if (isLight) 0xFF09090B.toInt() else Color.WHITE
        val inkSecondary = if (isLight) 0xFF52525B.toInt() else 0xFFA2A2AA.toInt()

        views.setInt(
            R.id.widget_compact_root,
            "setBackgroundResource",
            when {
                isLight && isArmed -> R.drawable.widget_dot_white_card_armed
                isLight -> R.drawable.widget_dot_white_card
                isArmed -> R.drawable.widget_dot_dark_card_armed
                else -> R.drawable.widget_dot_dark_card
            }
        )

        views.setImageViewResource(R.id.widget_compact_hw_icon, target.category.drawableRes)

        val lowBattery = target.batteryPct != null && target.batteryPct <= 20
        val headline = when {
            isArmed -> "${remainingSec}S"
            targetConnected && target.batteryPct != null -> "${target.batteryPct}%"
            targetConnected -> "LOCKED"
            else -> "LATCH."
        }
        views.setImageViewBitmap(
            R.id.widget_compact_wordmark,
            WidgetDotRenderer.renderDotText(
                context = context,
                text = headline,
                textSizeSp = 21f,
                colorInt = if (isArmed || lowBattery) 0xFFD71921.toInt() else inkPrimary
            )
        )

        views.setTextViewText(R.id.widget_compact_target, target.name.uppercase())
        views.setTextColor(R.id.widget_compact_target, inkSecondary)

        views.setInt(
            R.id.widget_compact_action_btn,
            "setBackgroundResource",
            when {
                isArmed -> R.drawable.widget_dot_circle_red
                isLight -> R.drawable.widget_dot_circle_white
                else -> R.drawable.widget_dot_circle_dark
            }
        )
        views.setTextViewText(R.id.widget_compact_action_label, if (isArmed) "■" else "●")
        views.setTextColor(
            R.id.widget_compact_action_label,
            when {
                isArmed -> Color.WHITE
                isLight -> Color.WHITE
                else -> 0xFF09090B.toInt()
            }
        )

        views.setOnClickPendingIntent(R.id.widget_compact_open_area, openAppPending(context, 401))
        views.setOnClickPendingIntent(
            R.id.widget_compact_action_btn,
            broadcastPending(context, NotificationActionReceiver.ACTION_TOGGLE_BUS_MODE, 402)
        )
        return views
    }

    private fun buildControlViews(
        context: Context,
        settings: LatchSettingsState,
        isLight: Boolean,
        isArmed: Boolean,
        remainingSec: Int,
        totalSec: Int,
        targetConnected: Boolean,
        target: ResolvedWidgetTarget
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_latch_control)
        val inkPrimary = if (isLight) 0xFF09090B.toInt() else Color.WHITE
        val inkSecondary = if (isLight) 0xFF52525B.toInt() else 0xFFA2A2AA.toInt()

        views.setInt(
            R.id.widget_control_root,
            "setBackgroundResource",
            when {
                isLight && isArmed -> R.drawable.widget_dot_white_card_armed
                isLight -> R.drawable.widget_dot_white_card
                isArmed -> R.drawable.widget_dot_dark_card_armed
                else -> R.drawable.widget_dot_dark_card
            }
        )

        views.setImageViewResource(R.id.widget_control_hw_icon, target.category.drawableRes)

        val lowBattery = target.batteryPct != null && target.batteryPct <= 20
        val readout = when {
            isArmed -> "${remainingSec}S"
            targetConnected && target.batteryPct != null -> "${target.batteryPct}%"
            targetConnected -> "ON"
            else -> "${settings.busModeTimeoutSec}S"
        }
        views.setImageViewBitmap(
            R.id.widget_control_digits,
            WidgetDotRenderer.renderDotText(
                context = context,
                text = readout,
                textSizeSp = 24f,
                colorInt = if (isArmed || lowBattery) 0xFFD71921.toInt() else inkPrimary
            )
        )

        val gaugeFraction = when {
            isArmed -> remainingSec.toFloat() / totalSec.coerceAtLeast(1).toFloat()
            targetConnected && target.batteryPct != null -> target.batteryPct / 100f
            targetConnected -> 1f
            else -> 0.1f
        }
        views.setImageViewBitmap(
            R.id.widget_control_dot_ring,
            WidgetDotRenderer.renderDotRingGauge(
                context = context,
                fraction = gaugeFraction,
                isLight = isLight,
                isAlert = isArmed || lowBattery
            )
        )

        views.setInt(
            R.id.widget_control_divider,
            "setBackgroundColor",
            if (isLight) 0x2209090B else 0x22FFFFFF
        )

        // Top Pill: BUS MODE
        views.setInt(
            R.id.widget_control_arm_btn,
            "setBackgroundResource",
            when {
                isArmed -> R.drawable.widget_dot_pill_red
                isLight -> R.drawable.widget_dot_white_pill_solid
                else -> R.drawable.widget_dot_dark_pill_solid
            }
        )
        views.setTextViewText(
            R.id.widget_control_arm_label,
            if (isArmed) "CANCEL ${remainingSec}S" else "BUS MODE"
        )
        views.setTextColor(
            R.id.widget_control_arm_label,
            when {
                isArmed -> Color.WHITE
                isLight -> Color.WHITE
                else -> 0xFF09090B.toInt()
            }
        )

        // Bottom Pill: 1-BUD MONO
        val monoOn = settings.singleBudModeEnabled
        views.setInt(
            R.id.widget_control_mono_btn,
            "setBackgroundResource",
            when {
                monoOn && isLight -> R.drawable.widget_dot_white_pill_solid
                monoOn -> R.drawable.widget_dot_dark_pill_solid
                isLight -> R.drawable.widget_dot_white_pill_outline
                else -> R.drawable.widget_dot_dark_pill_outline
            }
        )
        views.setTextViewText(
            R.id.widget_control_mono_label,
            if (monoOn) "1-BUD ON" else "1-BUD MONO"
        )
        views.setTextColor(
            R.id.widget_control_mono_label,
            when {
                monoOn && isLight -> Color.WHITE
                monoOn -> 0xFF09090B.toInt()
                else -> inkPrimary
            }
        )

        views.setOnClickPendingIntent(R.id.widget_control_left, openAppPending(context, 410))
        views.setOnClickPendingIntent(
            R.id.widget_control_arm_btn,
            broadcastPending(context, NotificationActionReceiver.ACTION_TOGGLE_BUS_MODE, 411)
        )
        views.setOnClickPendingIntent(
            R.id.widget_control_mono_btn,
            broadcastPending(context, NotificationActionReceiver.ACTION_TOGGLE_SINGLE_BUD, 412)
        )

        return views
    }
}
