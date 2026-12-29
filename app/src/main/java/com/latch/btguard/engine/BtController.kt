package com.latch.btguard.engine

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.latch.btguard.BuildConfig
import com.latch.btguard.ILatchBtPrivilegedService
import com.latch.btguard.service.LatchShizukuUserService
import com.latch.btguard.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.util.UUID

interface BtController {
    val isPrivileged: Boolean
    suspend fun isAudioConnected(device: BluetoothDevice): Boolean
    suspend fun tryConnectAudio(device: BluetoothDevice): Boolean
    suspend fun disconnectDevice(device: BluetoothDevice): Boolean
    suspend fun disableBluetooth(): Boolean
}

data class ShizukuStatus(
    val isRunning: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val isServiceBound: Boolean = false
) {
    val isReady: Boolean get() = isRunning && isPermissionGranted
}

/**
 * Manages Shizuku binder availability, permission callbacks, and UserService lifecycle.
 */
object ShizukuBridge {

    private const val SHIZUKU_PERMISSION_REQ_CODE = 4207

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    var privilegedService: ILatchBtPrivilegedService? = null
        private set

    private var listenersRegistered = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, LatchShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("latch_bt_priv")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            privilegedService = ILatchBtPrivilegedService.Stub.asInterface(service)
            refreshStatus()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (_status.value.isReady && privilegedService == null) {
            bindService()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        privilegedService = null
        _status.value = ShizukuStatus(isRunning = false, isPermissionGranted = false, isServiceBound = false)
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { reqCode, grantResult ->
        if (reqCode == SHIZUKU_PERMISSION_REQ_CODE) {
            refreshStatus()
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                bindService()
            }
        }
    }

    fun init() {
        if (listenersRegistered) {
            refreshStatus()
            return
        }
        listenersRegistered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun refreshStatus(): ShizukuStatus {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = if (running) {
            runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            false
        }
        val state = ShizukuStatus(
            isRunning = running,
            isPermissionGranted = granted,
            isServiceBound = privilegedService != null && running && granted
        )
        _status.value = state
        if (state.isReady && privilegedService == null) {
            bindService()
        }
        return state
    }

    fun requestPermission(): Boolean {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) {
            refreshStatus()
            return false
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (granted) {
            bindService()
            refreshStatus()
            return true
        }
        runCatching { Shizuku.requestPermission(SHIZUKU_PERMISSION_REQ_CODE) }
        return false
    }

    fun bindService() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) return
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return
        runCatching { Shizuku.bindUserService(userServiceArgs, serviceConnection) }
    }
}

/**
 * Standard Android Bluetooth controller using public BluetoothProfile proxies,
 * battery telemetry reflection, A2DP codec inspection, and RFCOMM wake-up nudge.
 */
class StandardBtController(private val context: Context) : BtController {

    override val isPrivileged: Boolean = false

    private val bluetoothAdapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    @Volatile
    private var a2dpProxy: BluetoothA2dp? = null

    @Volatile
    private var headsetProxy: BluetoothHeadset? = null

    private var proxiesRequested = false

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
        }
    }

    fun warmUpProfiles() {
        if (proxiesRequested || !PermissionHelper.hasBluetoothConnect(context)) return
        val adapter = bluetoothAdapter ?: return
        proxiesRequested = true
        runCatching { adapter.getProfileProxy(context.applicationContext, serviceListener, BluetoothProfile.A2DP) }
        runCatching { adapter.getProfileProxy(context.applicationContext, serviceListener, BluetoothProfile.HEADSET) }
    }

    /**
     * Reads the Bluetooth device's reported battery level (0..100) via Android's hidden
     * BluetoothDevice.getBatteryLevel() API, returning null when unavailable (-1).
     */
    @SuppressLint("MissingPermission")
    fun getBatteryLevel(device: BluetoothDevice): Int? {
        if (!PermissionHelper.hasBluetoothConnect(context)) return null
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val level = (method.invoke(device) as? Int) ?: -1
            if (level in 0..100) level else null
        }.getOrNull()
    }

    /**
     * Reads the active A2DP audio codec (LDAC, aptX HD, aptX, AAC, SBC) for a connected device.
     */
    @SuppressLint("MissingPermission")
    fun getActiveCodecLabel(device: BluetoothDevice): String? {
        if (!PermissionHelper.hasBluetoothConnect(context)) return null
        val proxy = a2dpProxy ?: return null
        return runCatching {
            val getStatus = proxy.javaClass.getMethod("getCodecStatus", BluetoothDevice::class.java)
            val status = getStatus.invoke(proxy, device) ?: return@runCatching null
            val getConfig = status.javaClass.getMethod("getCodecConfig")
            val config = getConfig.invoke(status) ?: return@runCatching null
            val getType = config.javaClass.getMethod("getCodecType")
            val codecType = (getType.invoke(config) as? Int) ?: return@runCatching null
            when (codecType) {
                0 -> "SBC"
                1 -> "AAC"
                2 -> "aptX"
                3 -> "aptX HD"
                4 -> "LDAC"
                5 -> "LC3"
                else -> "HD"
            }
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    override suspend fun isAudioConnected(device: BluetoothDevice): Boolean {
        if (!PermissionHelper.hasBluetoothConnect(context)) return false
        warmUpProfiles()

        val a2dpConnected = runCatching {
            a2dpProxy?.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED
        }.getOrDefault(false)
        if (a2dpConnected) return true

        val hfpConnected = runCatching {
            headsetProxy?.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED
        }.getOrDefault(false)
        if (hfpConnected) return true

        return runCatching {
            val m = BluetoothDevice::class.java.getMethod("isConnected")
            (m.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override suspend fun tryConnectAudio(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasBluetoothConnect(context)) return@withContext false
        warmUpProfiles()

        var requested = false
        a2dpProxy?.let { proxy ->
            runCatching {
                val m = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                if ((m.invoke(proxy, device) as? Boolean) == true) requested = true
            }
        }
        headsetProxy?.let { proxy ->
            runCatching {
                val m = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                if ((m.invoke(proxy, device) as? Boolean) == true) requested = true
            }
        }
        if (requested) return@withContext true

        withTimeoutOrNull(600L) {
            runCatching {
                val socket = device.createInsecureRfcommSocketToServiceRecord(A2DP_SINK_UUID)
                socket.use { s ->
                    s.connect()
                }
                true
            }.getOrDefault(false)
        } ?: false
    }

    @SuppressLint("MissingPermission")
    override suspend fun disconnectDevice(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasBluetoothConnect(context)) return@withContext false
        warmUpProfiles()

        var kicked = false
        a2dpProxy?.let { proxy ->
            runCatching {
                val m = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                if ((m.invoke(proxy, device) as? Boolean) == true) kicked = true
            }
        }
        headsetProxy?.let { proxy ->
            runCatching {
                val m = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                if ((m.invoke(proxy, device) as? Boolean) == true) kicked = true
            }
        }
        kicked
    }

    @SuppressLint("MissingPermission")
    override suspend fun disableBluetooth(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        @Suppress("DEPRECATION")
        return runCatching { adapter.disable() }.getOrDefault(false)
    }

    companion object {
        private val A2DP_SINK_UUID: UUID = UUID.fromString("0000110B-0000-1000-8000-00805F9B34FB")
    }
}

/**
 * Privileged Bluetooth controller executing A2DP/HFP connect & disconnect through Shizuku shell UID.
 * Falls back gracefully to StandardBtController if Shizuku binder disconnects mid-flight.
 */
class ShizukuBtController(
    private val fallback: StandardBtController
) : BtController {

    override val isPrivileged: Boolean
        get() = ShizukuBridge.status.value.isReady

    override suspend fun isAudioConnected(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        val svc = ShizukuBridge.privilegedService
        if (svc != null) {
            val res = runCatching { svc.isAudioConnected(device.address) }.getOrNull()
            if (res == true) return@withContext true
        }
        fallback.isAudioConnected(device)
    }

    override suspend fun tryConnectAudio(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        if (ShizukuBridge.privilegedService == null && ShizukuBridge.status.value.isReady) {
            ShizukuBridge.bindService()
        }
        val svc = ShizukuBridge.privilegedService
        if (svc != null) {
            val ok = runCatching { svc.connectAudio(device.address) }.getOrDefault(false)
            if (ok) return@withContext true
        }
        fallback.tryConnectAudio(device)
    }

    override suspend fun disconnectDevice(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        if (ShizukuBridge.privilegedService == null && ShizukuBridge.status.value.isReady) {
            ShizukuBridge.bindService()
        }
        val svc = ShizukuBridge.privilegedService
        if (svc != null) {
            val ok = runCatching { svc.disconnectDevice(device.address) }.getOrDefault(false)
            if (ok) return@withContext true
        }
        fallback.disconnectDevice(device)
    }

    override suspend fun disableBluetooth(): Boolean = withContext(Dispatchers.IO) {
        val svc = ShizukuBridge.privilegedService
        if (svc != null) {
            val ok = runCatching { svc.disableBluetooth() }.getOrDefault(false)
            if (ok) return@withContext true
        }
        fallback.disableBluetooth()
    }
}

object BtControllerFactory {
    @Volatile
    private var standardInstance: StandardBtController? = null

    fun getStandard(context: Context): StandardBtController {
        return standardInstance ?: synchronized(this) {
            standardInstance ?: StandardBtController(context.applicationContext).also {
                standardInstance = it
            }
        }
    }

    fun resolve(context: Context, preferShizuku: Boolean): BtController {
        val standard = getStandard(context)
        standard.warmUpProfiles()
        val shizukuReady = ShizukuBridge.refreshStatus().isReady
        return if (preferShizuku && shizukuReady) {
            ShizukuBtController(standard)
        } else {
            standard
        }
    }
}
