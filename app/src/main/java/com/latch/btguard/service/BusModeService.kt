package com.latch.btguard.service

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.util.DeviceUtilities
import com.latch.btguard.util.HapticsHelper
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.util.TileSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Short-lived ForegroundService (connectedDevice type) that polls your starred priority
 * earbuds (up to 3 targets in Multi-Bud Fleet) every 800ms until audio is claimed or timeout hits.
 * 100% Native Android — zero Shizuku dependency.
 */
class BusModeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var claimJob: Job? = null
    private var countdownJob: Job? = null

    private lateinit var store: WhitelistStore
    private lateinit var haptics: HapticsHelper

    override fun onCreate() {
        super.onCreate()
        store = WhitelistStore(applicationContext)
        haptics = HapticsHelper(applicationContext)
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            cancelAndStop(timedOut = false)
            return START_NOT_STICKY
        }

        if (!PermissionHelper.hasBluetoothConnect(this)) {
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Bluetooth Permission Needed",
                    description = "Grant Nearby Devices permission so LATCH can claim your earbuds.",
                    deviceName = "LATCH",
                    macAddress = "",
                    showActions = false
                )
            )
            TileSyncManager.syncAll(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            val settings = store.snapshot()
            val explicitMac = intent?.getStringExtra(EXTRA_TARGET_MAC)
            val targetMacs = buildList {
                if (!explicitMac.isNullOrBlank()) add(explicitMac)
                settings.allPriorityMacs.forEach { if (it !in this) add(it) }
            }
            val timeoutSec = intent?.getIntExtra(EXTRA_TIMEOUT_SEC, settings.busModeTimeoutSec)
                ?: settings.busModeTimeoutSec

            if (targetMacs.isEmpty()) {
                BusModeStateHolder.showBanner(
                    IntruderBannerState(
                        title = "No Priority Target Starred",
                        description = "Open Devices and tap the star next to your earbuds first.",
                        deviceName = "LATCH",
                        macAddress = "",
                        showActions = false
                    )
                )
                TileSyncManager.syncAll(applicationContext)
                stopSelf()
                return@launch
            }

            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            if (adapter == null || !adapter.isEnabled) {
                BusModeStateHolder.showBanner(
                    IntruderBannerState(
                        title = "Bluetooth Is Off",
                        description = "Turn on Bluetooth before arming Bus Mode.",
                        deviceName = "LATCH",
                        macAddress = targetMacs.first(),
                        showActions = false
                    )
                )
                TileSyncManager.syncAll(applicationContext)
                stopSelf()
                return@launch
            }

            val primaryMac = targetMacs.first()
            val primaryName = resolveDeviceName(adapter, primaryMac, settings)

            val startedFg = startForegroundSafe(primaryName, timeoutSec)
            if (!startedFg) {
                TileSyncManager.syncAll(applicationContext)
                stopSelf()
                return@launch
            }

            haptics.tickClick(settings.hapticsEnabled)
            startClaimLoop(
                adapter = adapter,
                targetMacs = targetMacs,
                primaryName = primaryName,
                timeoutSec = timeoutSec,
                hapticsEnabled = settings.hapticsEnabled
            )
        }

        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun resolveDeviceName(
        adapter: BluetoothAdapter,
        mac: String,
        settings: com.latch.btguard.data.LatchSettingsState
    ): String {
        val bonded = runCatching {
            adapter.bondedDevices?.firstOrNull { it.address.equals(mac, ignoreCase = true) }?.name
        }.getOrNull()
        return settings.resolveDisplayName(mac, bonded)
    }

    private fun startForegroundSafe(targetName: String, remainingSec: Int): Boolean {
        val notification = NotificationHelper.buildBusModeNotification(this, targetName, remainingSec)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.NOTIF_ID_BUS_MODE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_BUS_MODE, notification)
            }
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private fun startClaimLoop(
        adapter: BluetoothAdapter,
        targetMacs: List<String>,
        primaryName: String,
        timeoutSec: Int,
        hapticsEnabled: Boolean
    ) {
        claimJob?.cancel()
        countdownJob?.cancel()

        val startTime = System.currentTimeMillis()
        val deadline = startTime + timeoutSec * 1000L
        val btController = BtControllerFactory.resolve(applicationContext)
        val std = BtControllerFactory.getStandard(applicationContext)

        BusModeStateHolder.updateBusState {
            it.copy(
                isArmed = true,
                remainingSec = timeoutSec,
                totalSec = timeoutSec,
                targetName = primaryName,
                targetMac = targetMacs.first(),
                targetConnected = false,
                statusText = if (targetMacs.size > 1) "HUNTING ${targetMacs.size} TARGETS · 800MS" else "HUNTING TARGET · 800MS POLL"
            )
        }
        TileSyncManager.syncAll(applicationContext)

        countdownJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val leftSec = ((deadline - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
                BusModeStateHolder.updateBusState { state ->
                    if (!state.isArmed) state else state.copy(remainingSec = leftSec)
                }
                nm.notify(
                    NotificationHelper.NOTIF_ID_BUS_MODE,
                    NotificationHelper.buildBusModeNotification(applicationContext, primaryName, leftSec)
                )
                BusModeTileService.requestSync(applicationContext)
                if (leftSec % 3 == 0 || leftSec <= 5) {
                    TileSyncManager.syncAll(applicationContext)
                }
                if (leftSec <= 0) break
                delay(1000L)
            }
        }

        claimJob = serviceScope.launch {
            val targetDevices = targetMacs.mapNotNull { mac ->
                runCatching { adapter.getRemoteDevice(mac) }.getOrNull()?.let { mac to it }
            }
            if (targetDevices.isEmpty()) {
                cancelAndStop(timedOut = false)
                return@launch
            }

            var attemptStartedAt = System.currentTimeMillis()
            while (isActive && System.currentTimeMillis() < deadline) {
                val settingsSnap = store.snapshot()
                for ((mac, dev) in targetDevices) {
                    if (btController.isAudioConnected(dev)) {
                        val latchMs = (System.currentTimeMillis() - attemptStartedAt).coerceIn(120L, 9999L)
                        val claimedName = resolveDeviceName(adapter, mac, settingsSnap)
                        val battery = std.getBatteryLevel(dev)
                        val codec = std.getActiveCodecLabel(dev)
                        DeviceUtilities.markConnected(mac)
                        haptics.tickSuccess(hapticsEnabled)
                        store.appendLog(
                            type = "claimed",
                            deviceName = claimedName,
                            macAddress = mac,
                            detail = "Latched in ${latchMs}ms",
                            incrementClaimed = true
                        )
                        BusModeStateHolder.updateBusState {
                            it.copy(
                                isArmed = false,
                                remainingSec = timeoutSec,
                                targetName = claimedName,
                                targetMac = mac,
                                targetConnected = true,
                                targetBatteryPct = battery ?: it.targetBatteryPct,
                                targetCodec = codec ?: it.targetCodec,
                                lastLatchMs = latchMs,
                                statusText = "CLAIMED · AUDIO SECURE"
                            )
                        }
                        BusModeStateHolder.showBanner(
                            IntruderBannerState(
                                title = "Latched $claimedName",
                                description = "Claimed in ${latchMs}ms. Earbuds locked to your phone.",
                                deviceName = claimedName,
                                macAddress = mac,
                                showActions = false
                            )
                        )
                        NotificationHelper.showLatchResultAlert(
                            applicationContext,
                            "Latched $claimedName",
                            "Claimed in ${latchMs}ms. Foreground service stopped."
                        )
                        TileSyncManager.syncAll(applicationContext)
                        stopSelf()
                        return@launch
                    }
                }

                attemptStartedAt = System.currentTimeMillis()
                for ((_, dev) in targetDevices) {
                    btController.tryConnectAudio(dev)
                }
                delay(POLL_INTERVAL_MS)
            }

            cancelAndStop(timedOut = true)
        }
    }

    private fun cancelAndStop(timedOut: Boolean) {
        claimJob?.cancel()
        countdownJob?.cancel()
        val total = BusModeStateHolder.busState.value.totalSec
        BusModeStateHolder.updateBusState {
            it.copy(
                isArmed = false,
                remainingSec = total,
                statusText = if (it.targetConnected) "CLAIMED · AUDIO SECURE" else "READY FOR BUS"
            )
        }
        if (timedOut) {
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Bus Mode Timed Out",
                    description = "No target buds detected. Foreground service stopped to save battery.",
                    deviceName = BusModeStateHolder.busState.value.targetName ?: "Target",
                    macAddress = BusModeStateHolder.busState.value.targetMac ?: "",
                    showActions = false
                )
            )
            NotificationHelper.showLatchResultAlert(
                applicationContext,
                "Bus Mode Timed Out",
                "No target buds detected. Foreground service stopped to save battery."
            )
        }
        TileSyncManager.syncAll(applicationContext)
        stopSelf()
    }

    override fun onDestroy() {
        claimJob?.cancel()
        countdownJob?.cancel()
        serviceScope.cancel()
        if (BusModeStateHolder.busState.value.isArmed) {
            val total = BusModeStateHolder.busState.value.totalSec
            BusModeStateHolder.updateBusState {
                it.copy(isArmed = false, remainingSec = total, statusText = "READY FOR BUS")
            }
            TileSyncManager.syncAll(applicationContext)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.latch.btguard.action.START_BUS_MODE"
        const val ACTION_STOP = "com.latch.btguard.action.STOP_BUS_MODE"
        const val EXTRA_TARGET_MAC = "extra_target_mac"
        const val EXTRA_TIMEOUT_SEC = "extra_timeout_sec"
        private const val POLL_INTERVAL_MS = 800L

        fun start(context: Context, targetMac: String? = null, timeoutSec: Int? = null) {
            val intent = Intent(context, BusModeService::class.java).apply {
                action = ACTION_START
                if (!targetMac.isNullOrBlank()) putExtra(EXTRA_TARGET_MAC, targetMac)
                if (timeoutSec != null) putExtra(EXTRA_TIMEOUT_SEC, timeoutSec)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BusModeService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
