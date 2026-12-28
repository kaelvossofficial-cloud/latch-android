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
import com.latch.btguard.util.HapticsHelper
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.widget.LatchWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Short-lived ForegroundService (connectedDevice type) that polls the starred earbud MAC
 * every 800ms until audio is claimed or the configured bus window (30s/45s/60s) times out.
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
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            val settings = store.snapshot()
            val targetMac = intent?.getStringExtra(EXTRA_TARGET_MAC) ?: settings.primaryTargetMac
            val timeoutSec = intent?.getIntExtra(EXTRA_TIMEOUT_SEC, settings.busModeTimeoutSec)
                ?: settings.busModeTimeoutSec

            if (targetMac.isNullOrBlank()) {
                BusModeStateHolder.showBanner(
                    IntruderBannerState(
                        title = "No Primary Target Starred",
                        description = "Open Devices and tap the star next to your earbuds first.",
                        deviceName = "LATCH",
                        macAddress = "",
                        showActions = false
                    )
                )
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
                        macAddress = targetMac,
                        showActions = false
                    )
                )
                stopSelf()
                return@launch
            }

            val targetName = resolveDeviceName(adapter, targetMac, settings.manualDevices.firstOrNull {
                it.macAddress.equals(targetMac, ignoreCase = true)
            }?.name)

            val startedFg = startForegroundSafe(targetName, timeoutSec)
            if (!startedFg) {
                stopSelf()
                return@launch
            }

            haptics.tickClick(settings.hapticsEnabled)
            startClaimLoop(
                adapter = adapter,
                targetMac = targetMac,
                targetName = targetName,
                timeoutSec = timeoutSec,
                preferShizuku = settings.preferShizuku,
                hapticsEnabled = settings.hapticsEnabled
            )
        }

        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun resolveDeviceName(
        adapter: BluetoothAdapter,
        mac: String,
        aliasFallback: String?
    ): String {
        val bonded = runCatching {
            adapter.bondedDevices?.firstOrNull { it.address.equals(mac, ignoreCase = true) }?.name
        }.getOrNull()
        return bonded?.takeIf { it.isNotBlank() }
            ?: aliasFallback?.takeIf { it.isNotBlank() }
            ?: mac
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
        targetMac: String,
        targetName: String,
        timeoutSec: Int,
        preferShizuku: Boolean,
        hapticsEnabled: Boolean
    ) {
        claimJob?.cancel()
        countdownJob?.cancel()

        val startTime = System.currentTimeMillis()
        val deadline = startTime + timeoutSec * 1000L
        val btController = BtControllerFactory.resolve(applicationContext, preferShizuku)

        BusModeStateHolder.updateBusState {
            it.copy(
                isArmed = true,
                remainingSec = timeoutSec,
                totalSec = timeoutSec,
                targetName = targetName,
                targetMac = targetMac,
                targetConnected = false,
                statusText = "HUNTING TARGET · 800MS POLL"
            )
        }
        BusModeTileService.requestSync(applicationContext)
        LatchWidgetUpdater.updateAll(applicationContext)

        // Smooth 1-second UI / notification / QS tile countdown ticker
        countdownJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val leftSec = ((deadline - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
                BusModeStateHolder.updateBusState { state ->
                    if (!state.isArmed) state else state.copy(remainingSec = leftSec)
                }
                nm.notify(
                    NotificationHelper.NOTIF_ID_BUS_MODE,
                    NotificationHelper.buildBusModeNotification(applicationContext, targetName, leftSec)
                )
                BusModeTileService.requestSync(applicationContext)
                if (leftSec % 3 == 0 || leftSec <= 5) {
                    LatchWidgetUpdater.updateAll(applicationContext)
                }
                if (leftSec <= 0) break
                delay(1000L)
            }
        }

        // Core Fast-Claim 800ms polling loop
        claimJob = serviceScope.launch {
            val targetDevice = runCatching { adapter.getRemoteDevice(targetMac) }.getOrNull()
            if (targetDevice == null) {
                cancelAndStop(timedOut = false)
                return@launch
            }

            var attemptStartedAt = System.currentTimeMillis()
            while (isActive && System.currentTimeMillis() < deadline) {
                if (btController.isAudioConnected(targetDevice)) {
                    val latchMs = (System.currentTimeMillis() - attemptStartedAt).coerceIn(120L, 9999L)
                    haptics.tickSuccess(hapticsEnabled)
                    store.appendLog(
                        type = "claimed",
                        deviceName = targetName,
                        macAddress = targetMac,
                        detail = if (btController.isPrivileged) {
                            "Latched in ${latchMs}ms (Shizuku Fast-Claim)"
                        } else {
                            "Latched in ${latchMs}ms"
                        },
                        incrementClaimed = true
                    )
                    BusModeStateHolder.updateBusState {
                        it.copy(
                            isArmed = false,
                            remainingSec = timeoutSec,
                            targetConnected = true,
                            lastLatchMs = latchMs,
                            statusText = "CLAIMED · AUDIO SECURE"
                        )
                    }
                    BusModeStateHolder.showBanner(
                        IntruderBannerState(
                            title = "Latched $targetName",
                            description = "Claimed in ${latchMs}ms. Earbuds locked to your phone—strangers blocked.",
                            deviceName = targetName,
                            macAddress = targetMac,
                            showActions = false
                        )
                    )
                    NotificationHelper.showLatchResultAlert(
                        applicationContext,
                        "Latched $targetName",
                        "Claimed in ${latchMs}ms. Foreground service stopped."
                    )
                    BusModeTileService.requestSync(applicationContext)
                    LatchWidgetUpdater.updateAll(applicationContext)
                    stopSelf()
                    return@launch
                }

                attemptStartedAt = System.currentTimeMillis()
                btController.tryConnectAudio(targetDevice)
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
        BusModeTileService.requestSync(applicationContext)
        LatchWidgetUpdater.updateAll(applicationContext)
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
            BusModeTileService.requestSync(applicationContext)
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
