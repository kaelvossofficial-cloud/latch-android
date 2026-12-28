package com.latch.btguard.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import androidx.annotation.Keep
import com.latch.btguard.ILatchBtPrivilegedService
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's shell-UID (2000) process so hidden Bluetooth A2DP/HFP
 * connect/disconnect methods execute with BLUETOOTH_PRIVILEGED and zero root.
 */
@Keep
class LatchShizukuUserService : ILatchBtPrivilegedService.Stub {

    private var appContext: Context? = null
    @Volatile
    private var a2dpProxy: BluetoothA2dp? = null
    @Volatile
    private var headsetProxy: BluetoothHeadset? = null
    private var initialized = false

    @Keep
    constructor() {
        initHiddenApis()
        appContext = resolveContextReflectively()
        bindProfiles()
    }

    @Keep
    constructor(context: Context) {
        initHiddenApis()
        appContext = context.applicationContext ?: context
        bindProfiles()
    }

    private fun initHiddenApis() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        }
    }

    @SuppressLint("PrivateApi")
    private fun resolveContextReflectively(): Context? {
        return runCatching {
            val activityThread = Class.forName("android.app.ActivityThread")
            val currentApp = activityThread.getMethod("currentApplication").invoke(null) as? Context
            if (currentApp != null) return currentApp
            val systemMain = activityThread.getMethod("systemMain").invoke(null)
            activityThread.getMethod("getSystemContext").invoke(systemMain) as? Context
        }.getOrNull()
    }

    private fun getAdapter(): BluetoothAdapter? {
        val ctx = appContext ?: resolveContextReflectively().also { appContext = it }
        val mgr = ctx?.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        @Suppress("DEPRECATION")
        return mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    private fun bindProfiles() {
        if (initialized) return
        val ctx = appContext ?: return
        val adapter = getAdapter() ?: return
        initialized = true

        val thread = HandlerThread("latch-shizuku-bt").apply { start() }
        val handler = Handler(thread.looper)
        val latch = CountDownLatch(2)

        handler.post {
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    when (profile) {
                        BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                        BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
                    }
                    latch.countDown()
                }

                override fun onServiceDisconnected(profile: Int) {
                    when (profile) {
                        BluetoothProfile.A2DP -> a2dpProxy = null
                        BluetoothProfile.HEADSET -> headsetProxy = null
                    }
                }
            }
            runCatching { adapter.getProfileProxy(ctx, listener, BluetoothProfile.A2DP) }
            runCatching { adapter.getProfileProxy(ctx, listener, BluetoothProfile.HEADSET) }
        }
        runCatching { latch.await(1200, TimeUnit.MILLISECONDS) }
    }

    @SuppressLint("MissingPermission")
    override fun connectAudio(macAddress: String?): Boolean {
        if (macAddress.isNullOrBlank()) return false
        bindProfiles()
        val adapter = getAdapter() ?: return false
        val device = runCatching { adapter.getRemoteDevice(macAddress) }.getOrNull() ?: return false

        var anyRequested = false
        a2dpProxy?.let { proxy ->
            if (invokeDeviceMethod(proxy, "connect", device)) anyRequested = true
        }
        headsetProxy?.let { proxy ->
            if (invokeDeviceMethod(proxy, "connect", device)) anyRequested = true
        }
        if (!anyRequested) {
            anyRequested = invokeNoArgMethod(device, "connect")
        }
        return anyRequested
    }

    @SuppressLint("MissingPermission")
    override fun disconnectDevice(macAddress: String?): Boolean {
        if (macAddress.isNullOrBlank()) return false
        bindProfiles()
        val adapter = getAdapter() ?: return false
        val device = runCatching { adapter.getRemoteDevice(macAddress) }.getOrNull() ?: return false

        var anyKicked = false
        a2dpProxy?.let { proxy ->
            if (invokeDeviceMethod(proxy, "disconnect", device)) anyKicked = true
        }
        headsetProxy?.let { proxy ->
            if (invokeDeviceMethod(proxy, "disconnect", device)) anyKicked = true
        }
        // Also cancel in-progress pairing if this was triggered by PAIRING_REQUEST
        runCatching {
            val cancelBond = BluetoothDevice::class.java.getMethod("cancelBondProcess")
            if (cancelBond.invoke(device) == true) anyKicked = true
        }
        // Direct device-level disconnect if available on OEM/AOSP stack
        if (invokeNoArgMethod(device, "disconnect")) {
            anyKicked = true
        }
        return anyKicked
    }

    @SuppressLint("MissingPermission")
    override fun isAudioConnected(macAddress: String?): Boolean {
        if (macAddress.isNullOrBlank()) return false
        bindProfiles()
        val adapter = getAdapter() ?: return false
        val device = runCatching { adapter.getRemoteDevice(macAddress) }.getOrNull() ?: return false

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
    override fun disableBluetooth(): Boolean {
        val cliOk = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("cmd", "bluetooth_manager", "disable"))
            p.waitFor(2, TimeUnit.SECONDS) && p.exitValue() == 0
        }.getOrDefault(false)
        if (cliOk) return true

        val adapter = getAdapter() ?: return false
        @Suppress("DEPRECATION")
        return runCatching { adapter.disable() }.getOrDefault(false)
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun invokeDeviceMethod(target: Any, methodName: String, device: BluetoothDevice): Boolean {
        return runCatching {
            val method = target.javaClass.getMethod(methodName, BluetoothDevice::class.java)
            method.isAccessible = true
            val res = method.invoke(target, device)
            (res as? Boolean) ?: true
        }.getOrDefault(false)
    }

    private fun invokeNoArgMethod(target: Any, methodName: String): Boolean {
        return runCatching {
            val method = target.javaClass.getMethod(methodName)
            method.isAccessible = true
            val res = method.invoke(target)
            (res as? Boolean) ?: true
        }.getOrDefault(false)
    }
}
