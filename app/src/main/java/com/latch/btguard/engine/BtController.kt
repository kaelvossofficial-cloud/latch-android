package com.latch.btguard.engine

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.latch.btguard.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

interface BtController {
    suspend fun isAudioConnected(device: BluetoothDevice): Boolean
    suspend fun tryConnectAudio(device: BluetoothDevice): Boolean
    suspend fun disconnectDevice(device: BluetoothDevice): Boolean
    suspend fun disableBluetooth(): Boolean
    fun setDeviceAlias(device: BluetoothDevice, alias: String?): Boolean
    fun isAuracastSupported(): Boolean
}

/**
 * 100% Native Android Bluetooth controller (zero-root, zero-Shizuku).
 * Uses standard BluetoothA2dp / BluetoothHeadset proxies, battery & codec telemetry,
 * RFCOMM fast-claim nudge, and Android 11+ BluetoothDevice.setAlias().
 */
class StandardBtController(private val context: Context) : BtController {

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

    @SuppressLint("MissingPermission")
    fun getBatteryLevel(device: BluetoothDevice): Int? {
        if (!PermissionHelper.hasBluetoothConnect(context)) return null
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val level = (method.invoke(device) as? Int) ?: -1
            if (level in 0..100) level else null
        }.getOrNull()
    }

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
                socket.use { s -> s.connect() }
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

    @SuppressLint("MissingPermission")
    override fun setDeviceAlias(device: BluetoothDevice, alias: String?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        if (!PermissionHelper.hasBluetoothConnect(context)) return false
        return runCatching {
            device.setAlias(alias) == BluetoothStatusCodes.SUCCESS
        }.getOrDefault(false)
    }

    override fun isAuracastSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val adapter = bluetoothAdapter ?: return false
        return runCatching {
            adapter.isLeAudioBroadcastSourceSupported == BluetoothStatusCodes.FEATURE_SUPPORTED
        }.getOrDefault(false)
    }

    companion object {
        private val A2DP_SINK_UUID: UUID = UUID.fromString("0000110B-0000-1000-8000-00805F9B34FB")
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

    fun resolve(context: Context): BtController {
        val standard = getStandard(context)
        standard.warmUpProfiles()
        return standard
    }
}
