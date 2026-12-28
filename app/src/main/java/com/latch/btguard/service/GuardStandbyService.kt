package com.latch.btguard.service

import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.engine.ShizukuBridge
import com.latch.btguard.receiver.BtGuardReceiver
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Lightweight, event-driven ForegroundService holding a dynamic BtGuardReceiver so
 * Android 14/15 and aggressive OEM ROMs (Realme UI / ColorOS) never drop Bluetooth broadcasts.
 * Also handles optional Idle Auto-BT Off countdown when all devices disconnect.
 */
class GuardStandbyService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val receiver = BtGuardReceiver()
    private var receiverRegistered = false
    private var idleOffJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        ShizukuBridge.init()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SCHEDULE_IDLE_OFF -> {
                val minutes = intent.getIntExtra(EXTRA_IDLE_MINUTES, 0)
                scheduleIdleBtOff(minutes)
                return START_STICKY
            }
            ACTION_CANCEL_IDLE_OFF -> {
                idleOffJob?.cancel()
                idleOffJob = null
                return START_STICKY
            }
        }

        if (!PermissionHelper.hasBluetoothConnect(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = NotificationHelper.buildStandbyNotification(this, 0, ShizukuBridge.status.value.isReady)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.NOTIF_ID_STANDBY,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_STANDBY, notif)
            }
            true
        }.getOrDefault(false)

        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        registerDynamicReceiver()
        observeSettingsForNotification()

        return START_STICKY
    }

    private fun registerDynamicReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_PAIRING_REQUEST)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
    }

    private fun observeSettingsForNotification() {
        val store = WhitelistStore(applicationContext)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        scope.launch {
            store.stateFlow.collectLatest { settings ->
                if (!settings.statusBarControlsEnabled && !settings.guardEnabled) {
                    stopSelf()
                    return@collectLatest
                }
                if (!settings.statusBarControlsEnabled) {
                    stopSelf()
                    return@collectLatest
                }
                val autoKick = settings.preferShizuku && ShizukuBridge.status.value.isReady
                val busArmed = BusModeStateHolder.busState.value.isArmed
                nm.notify(
                    NotificationHelper.NOTIF_ID_STANDBY,
                    NotificationHelper.buildStandbyNotification(
                        context = applicationContext,
                        trustedCount = settings.trustedMacs.size,
                        autoKickActive = autoKick,
                        guardEnabled = settings.guardEnabled,
                        busTimeoutSec = settings.busModeTimeoutSec,
                        busArmed = busArmed
                    )
                )
            }
        }
    }

    private fun scheduleIdleBtOff(minutes: Int) {
        idleOffJob?.cancel()
        if (minutes <= 0) return
        idleOffJob = scope.launch {
            delay(minutes * 60_000L)
            val store = WhitelistStore(applicationContext)
            val settings = store.snapshot()
            if (settings.idleOffMin <= 0 || BusModeStateHolder.busState.value.isArmed) return@launch
            val controller = BtControllerFactory.resolve(applicationContext, settings.preferShizuku)
            val disabled = controller.disableBluetooth()
            if (disabled) {
                store.appendLog(
                    type = "claimed",
                    deviceName = "Bluetooth Radio",
                    macAddress = "LOCAL",
                    detail = "Idle auto-off after ${minutes}m"
                )
            }
        }
    }

    override fun onDestroy() {
        idleOffJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.latch.btguard.action.START_STANDBY"
        const val ACTION_STOP = "com.latch.btguard.action.STOP_STANDBY"
        const val ACTION_SCHEDULE_IDLE_OFF = "com.latch.btguard.action.SCHEDULE_IDLE_OFF"
        const val ACTION_CANCEL_IDLE_OFF = "com.latch.btguard.action.CANCEL_IDLE_OFF"
        const val EXTRA_IDLE_MINUTES = "extra_idle_minutes"

        fun sync(context: Context, guardEnabled: Boolean) {
            if (!guardEnabled || !PermissionHelper.hasBluetoothConnect(context)) {
                stop(context)
                return
            }
            val intent = Intent(context, GuardStandbyService::class.java).apply {
                action = ACTION_START
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GuardStandbyService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun scheduleIdleOff(context: Context, minutes: Int) {
            if (minutes <= 0 || !PermissionHelper.hasBluetoothConnect(context)) return
            val intent = Intent(context, GuardStandbyService::class.java).apply {
                action = ACTION_SCHEDULE_IDLE_OFF
                putExtra(EXTRA_IDLE_MINUTES, minutes)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun cancelIdleOff(context: Context) {
            val intent = Intent(context, GuardStandbyService::class.java).apply {
                action = ACTION_CANCEL_IDLE_OFF
            }
            runCatching { context.startService(intent) }
        }
    }
}
