package com.latch.btguard.receiver

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.service.BusModeTileService
import com.latch.btguard.service.GuardStandbyService
import com.latch.btguard.service.IntruderBannerState
import com.latch.btguard.util.HapticsHelper
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.widget.LatchWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Listens to ACL_CONNECTED, A2DP/HFP connection state changes, BATTERY_LEVEL_CHANGED,
 * and PAIRING_REQUEST to enforce the trusted Bluetooth MAC whitelist and stream live telemetry.
 */
class BtGuardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.Default).launch {
            try {
                handleEvent(appContext, action, intent)
                LatchWidgetUpdater.updateAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun handleEvent(context: Context, action: String, intent: Intent) {
        val store = WhitelistStore(context)
        val settings = store.snapshot()

        when (action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                if (settings.statusBarControlsEnabled) {
                    GuardStandbyService.sync(context, true)
                }
                return
            }

            ACTION_BATTERY_LEVEL_CHANGED -> {
                val device = extractDevice(intent) ?: return
                val mac = device.address?.uppercase(Locale.US) ?: return
                val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                if (mac.equals(settings.primaryTargetMac, ignoreCase = true) && level in 0..100) {
                    BusModeStateHolder.updateBusState {
                        it.copy(targetBatteryPct = level)
                    }
                }
                return
            }

            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state == BluetoothAdapter.STATE_OFF) {
                    BusModeStateHolder.updateBusState {
                        it.copy(targetConnected = false, targetBatteryPct = null, targetCodec = null)
                    }
                    BusModeTileService.requestSync(context)
                }
                return
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = extractDevice(intent) ?: return
                val mac = device.address?.uppercase(Locale.US) ?: return
                if (mac.equals(settings.primaryTargetMac, ignoreCase = true)) {
                    BusModeStateHolder.updateBusState {
                        it.copy(
                            targetConnected = false,
                            targetBatteryPct = null,
                            targetCodec = null,
                            statusText = if (it.isArmed) it.statusText else "READY FOR BUS"
                        )
                    }
                    BusModeTileService.requestSync(context)
                }
                if (settings.idleOffMin > 0) {
                    GuardStandbyService.scheduleIdleOff(context, settings.idleOffMin)
                }
                return
            }

            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                val device = extractDevice(intent) ?: return
                if (state == BluetoothProfile.STATE_CONNECTED || state == BluetoothProfile.STATE_CONNECTING) {
                    GuardStandbyService.cancelIdleOff(context)
                    evaluateIncomingDevice(context, store, device, isPairingRequest = false)
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    val mac = device.address?.uppercase(Locale.US) ?: return
                    if (mac.equals(settings.primaryTargetMac, ignoreCase = true)) {
                        BusModeStateHolder.updateBusState {
                            it.copy(
                                targetConnected = false,
                                targetBatteryPct = null,
                                targetCodec = null,
                                statusText = if (it.isArmed) it.statusText else "READY FOR BUS"
                            )
                        }
                        BusModeTileService.requestSync(context)
                    }
                }
                return
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = extractDevice(intent) ?: return
                GuardStandbyService.cancelIdleOff(context)
                evaluateIncomingDevice(context, store, device, isPairingRequest = false)
            }

            BluetoothDevice.ACTION_PAIRING_REQUEST -> {
                val device = extractDevice(intent) ?: return
                evaluateIncomingDevice(context, store, device, isPairingRequest = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun evaluateIncomingDevice(
        context: Context,
        store: WhitelistStore,
        device: BluetoothDevice,
        isPairingRequest: Boolean
    ) {
        val mac = device.address?.uppercase(Locale.US) ?: return
        val deviceName = if (PermissionHelper.hasBluetoothConnect(context)) {
            runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Unknown BT ($mac)"
        } else {
            "Unknown BT ($mac)"
        }

        val settings = store.snapshot()

        // Track primary target connection status, battery, and active codec live
        if (mac.equals(settings.primaryTargetMac, ignoreCase = true) && !isPairingRequest) {
            val std = BtControllerFactory.getStandard(context)
            val battery = std.getBatteryLevel(device)
            val codec = std.getActiveCodecLabel(device)
            BusModeStateHolder.updateBusState {
                it.copy(
                    targetConnected = true,
                    targetName = deviceName,
                    targetMac = mac,
                    targetBatteryPct = battery ?: it.targetBatteryPct,
                    targetCodec = codec ?: it.targetCodec
                )
            }
            BusModeTileService.requestSync(context)
        }

        if (!settings.guardEnabled) return

        // Whitelisted or temporarily approved ("Approve Once") -> allow silently
        if (settings.isTrustedOrTempApproved(mac)) {
            if (!isDuplicateEvent("allow_$mac", 10_000L)) {
                store.appendLog(
                    type = "allowed",
                    deviceName = deviceName,
                    macAddress = mac,
                    detail = "Trusted device allowed"
                )
            }
            return
        }

        // Prevent duplicate notifications when ACL + A2DP + HFP fire together within 3s
        if (isDuplicateEvent("block_$mac", 3_000L)) return

        val haptics = HapticsHelper(context)
        val controller = BtControllerFactory.resolve(context, settings.preferShizuku)

        val startMs = System.currentTimeMillis()
        val kicked = if (controller.isPrivileged) {
            controller.disconnectDevice(device)
        } else {
            false
        }
        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(18L)

        val detail = when {
            kicked -> "Kicked in ${elapsedMs}ms via Shizuku"
            isPairingRequest -> "Pairing blocked / Alerted"
            else -> "Alerted (Tap BT Settings to kick)"
        }

        store.appendLog(
            type = "blocked",
            deviceName = deviceName,
            macAddress = mac,
            detail = detail,
            incrementBlocked = true
        )

        haptics.alertIntruder(settings.hapticsEnabled)

        BusModeStateHolder.showBanner(
            IntruderBannerState(
                title = if (kicked) "Kicked $deviceName" else "Unknown Device: $deviceName",
                description = "$mac · $detail",
                deviceName = deviceName,
                macAddress = mac,
                showActions = true
            )
        )

        NotificationHelper.showIntruderHeadsUp(
            context = context,
            deviceName = deviceName,
            macAddress = mac,
            wasAutoKicked = kicked,
            elapsedMs = if (kicked) elapsedMs else null
        )
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"

        private val recentEvents = ConcurrentHashMap<String, Long>()

        private fun isDuplicateEvent(key: String, windowMs: Long): Boolean {
            val now = System.currentTimeMillis()
            val prev = recentEvents[key]
            if (prev != null && (now - prev) < windowMs) {
                return true
            }
            recentEvents[key] = now
            return false
        }
    }
}
