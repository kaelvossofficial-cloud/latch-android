package com.latch.btguard.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.engine.ShizukuBridge
import com.latch.btguard.engine.ShizukuStatus
import com.latch.btguard.service.BusModeRuntimeState
import com.latch.btguard.service.BusModeService
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.service.GuardFirewallTileService
import com.latch.btguard.service.GuardStandbyService
import com.latch.btguard.service.IntruderBannerState
import com.latch.btguard.util.DeviceCategory
import com.latch.btguard.util.DeviceVisualMapper
import com.latch.btguard.util.FindMyBudsHelper
import com.latch.btguard.util.HapticsHelper
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.OemShortcuts
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.util.TopBarAndWidgetShortcuts
import com.latch.btguard.widget.LatchWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class BtDeviceItem(
    val name: String,
    val macAddress: String,
    val isBonded: Boolean,
    val isConnected: Boolean,
    val isTrusted: Boolean,
    val isPrimary: Boolean,
    val batteryLevel: Int? = null,
    val codecLabel: String? = null,
    val category: DeviceCategory = DeviceCategory.EARBUDS
)

data class SystemHealthState(
    val hasBluetoothPermissions: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isBatteryExempt: Boolean = false
)

class LatchViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = WhitelistStore(appContext)
    private val haptics = HapticsHelper(appContext)

    val settings: StateFlow<LatchSettingsState> = store.stateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LatchSettingsState()
    )

    val busState: StateFlow<BusModeRuntimeState> = BusModeStateHolder.busState
    val intruderBanner: StateFlow<IntruderBannerState?> = BusModeStateHolder.intruderBanner
    val shizukuStatus: StateFlow<ShizukuStatus> = ShizukuBridge.status

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _devices = MutableStateFlow<List<BtDeviceItem>>(emptyList())
    val devices: StateFlow<List<BtDeviceItem>> = _devices.asStateFlow()

    private val _health = MutableStateFlow(SystemHealthState())
    val health: StateFlow<SystemHealthState> = _health.asStateFlow()

    private val _busyMac = MutableStateFlow<String?>(null)
    val busyMac: StateFlow<String?> = _busyMac.asStateFlow()

    init {
        ShizukuBridge.init()
        viewModelScope.launch {
            store.stateFlow.collect { st ->
                _settingsLoaded.value = true
                refreshSystemHealthAndDevices(st)
                if (!busState.value.isArmed) {
                    BusModeStateHolder.updateBusState {
                        it.copy(
                            remainingSec = st.busModeTimeoutSec,
                            totalSec = st.busModeTimeoutSec
                        )
                    }
                }
                GuardStandbyService.sync(appContext, st.statusBarControlsEnabled)
                GuardFirewallTileService.requestSync(appContext)
                LatchWidgetUpdater.updateAll(appContext)
            }
        }
    }

    fun refreshAll() {
        ShizukuBridge.refreshStatus()
        viewModelScope.launch {
            refreshSystemHealthAndDevices(settings.value)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun refreshSystemHealthAndDevices(st: LatchSettingsState) {
        val hasBt = PermissionHelper.hasAllCorePermissions(appContext)
        val hasNotif = PermissionHelper.hasNotifications(appContext)
        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        val btEnabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
        val batteryExempt = OemShortcuts.isIgnoringBatteryOptimizations(appContext)

        _health.value = SystemHealthState(
            hasBluetoothPermissions = hasBt,
            hasNotificationPermission = hasNotif,
            isBluetoothEnabled = btEnabled,
            isBatteryExempt = batteryExempt
        )

        val result = linkedMapOf<String, BtDeviceItem>()
        if (hasBt && adapter != null) {
            val standard = BtControllerFactory.getStandard(appContext)
            standard.warmUpProfiles()
            val bonded: Set<BluetoothDevice> = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            for (dev in bonded) {
                val mac = dev.address?.uppercase(Locale.US) ?: continue
                val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: mac
                val connected = standard.isAudioConnected(dev)
                val battery = if (connected) standard.getBatteryLevel(dev) else null
                val codec = if (connected) standard.getActiveCodecLabel(dev) else null
                val category = DeviceVisualMapper.classify(dev, name)
                val isPrimary = mac.equals(st.primaryTargetMac, ignoreCase = true)
                val isTrusted = st.trustedMacs.any { it.equals(mac, ignoreCase = true) }
                result[mac] = BtDeviceItem(
                    name = name,
                    macAddress = mac,
                    isBonded = true,
                    isConnected = connected,
                    isTrusted = isTrusted,
                    isPrimary = isPrimary,
                    batteryLevel = battery,
                    codecLabel = codec,
                    category = category
                )
                if (isPrimary && !busState.value.isArmed) {
                    BusModeStateHolder.updateBusState {
                        it.copy(
                            targetName = name,
                            targetMac = mac,
                            targetConnected = connected,
                            targetBatteryPct = battery,
                            targetCodec = codec,
                            statusText = if (connected) "CLAIMED · AUDIO SECURE" else "READY FOR BUS"
                        )
                    }
                }
            }
        }

        for (manual in st.manualDevices) {
            val mac = manual.macAddress.uppercase(Locale.US)
            if (!result.containsKey(mac)) {
                val isPrimary = mac.equals(st.primaryTargetMac, ignoreCase = true)
                val isTrusted = st.trustedMacs.any { it.equals(mac, ignoreCase = true) }
                result[mac] = BtDeviceItem(
                    name = manual.name,
                    macAddress = mac,
                    isBonded = false,
                    isConnected = false,
                    isTrusted = isTrusted,
                    isPrimary = isPrimary,
                    batteryLevel = null,
                    codecLabel = null,
                    category = DeviceVisualMapper.classifyNameOnly(manual.name)
                )
            }
        }

        val sorted = result.values.sortedWith(
            compareByDescending<BtDeviceItem> { it.isPrimary }
                .thenByDescending { it.isConnected }
                .thenByDescending { it.isTrusted }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        _devices.value = sorted
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(mac: String) {
        val cleanMac = mac.uppercase(Locale.US)
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch(Dispatchers.IO) {
            _busyMac.value = cleanMac
            try {
                val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                val dev = runCatching { adapter?.getRemoteDevice(cleanMac) }.getOrNull() ?: return@launch
                val controller = BtControllerFactory.resolve(appContext, settings.value.preferShizuku)
                controller.tryConnectAudio(dev)
                delay(1200L)
                refreshSystemHealthAndDevices(settings.value)
                LatchWidgetUpdater.updateAll(appContext)
            } finally {
                _busyMac.value = null
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectDevice(mac: String) {
        val cleanMac = mac.uppercase(Locale.US)
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch(Dispatchers.IO) {
            _busyMac.value = cleanMac
            try {
                val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                val dev = runCatching { adapter?.getRemoteDevice(cleanMac) }.getOrNull() ?: return@launch
                val controller = BtControllerFactory.resolve(appContext, settings.value.preferShizuku)
                controller.disconnectDevice(dev)
                delay(900L)
                refreshSystemHealthAndDevices(settings.value)
                LatchWidgetUpdater.updateAll(appContext)
            } finally {
                _busyMac.value = null
            }
        }
    }

    fun pingPrimaryBuds() {
        haptics.tickClick(settings.value.hapticsEnabled)
        FindMyBudsHelper.playPing()
        val name = busState.value.targetName ?: _devices.value.firstOrNull { it.isPrimary }?.name ?: "Earbuds"
        BusModeStateHolder.showBanner(
            IntruderBannerState(
                title = "Pinging $name",
                description = "Playing 3-pulse locator chime over active Bluetooth audio.",
                deviceName = name,
                macAddress = "",
                showActions = false
            )
        )
    }

    fun toggleBusMode() {
        haptics.tickClick(settings.value.hapticsEnabled)
        if (busState.value.isArmed) {
            BusModeService.stop(appContext)
        } else {
            val st = settings.value
            val targetMac = st.primaryTargetMac ?: _devices.value.firstOrNull()?.macAddress
            if (targetMac != null && st.primaryTargetMac == null) {
                viewModelScope.launch { store.setPrimaryTarget(targetMac) }
            }
            BusModeService.start(appContext, targetMac, st.busModeTimeoutSec)
        }
    }

    fun setGuardEnabled(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setGuardEnabled(enabled)
            GuardStandbyService.sync(appContext, settings.value.statusBarControlsEnabled)
            GuardFirewallTileService.requestSync(appContext)
            LatchWidgetUpdater.updateAll(appContext)
        }
    }

    fun setStatusBarControlsEnabled(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setStatusBarControlsEnabled(enabled)
            GuardStandbyService.sync(appContext, enabled)
        }
    }

    fun addBusTileToTopBar() {
        haptics.tickClick(settings.value.hapticsEnabled)
        TopBarAndWidgetShortcuts.requestAddBusModeTile(appContext) { msg ->
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Top Bar · Bus Mode Tile",
                    description = msg,
                    deviceName = "LATCH",
                    macAddress = "",
                    showActions = false
                )
            )
        }
    }

    fun addGuardTileToTopBar() {
        haptics.tickClick(settings.value.hapticsEnabled)
        TopBarAndWidgetShortcuts.requestAddGuardTile(appContext) { msg ->
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Top Bar · Guard Tile",
                    description = msg,
                    deviceName = "LATCH",
                    macAddress = "",
                    showActions = false
                )
            )
        }
    }

    fun pinCompactWidget() {
        haptics.tickClick(settings.value.hapticsEnabled)
        val ok = TopBarAndWidgetShortcuts.requestPinCompactWidget(appContext)
        if (!ok) {
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Add LATCH · Bus Pill Widget",
                    description = "Long-press your home screen → Widgets → select LATCH · Bus Pill (3×1).",
                    deviceName = "LATCH",
                    macAddress = "",
                    showActions = false
                )
            )
        }
    }

    fun pinControlWidget() {
        haptics.tickClick(settings.value.hapticsEnabled)
        val ok = TopBarAndWidgetShortcuts.requestPinControlWidget(appContext)
        if (!ok) {
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Add LATCH · Control Deck",
                    description = "Long-press your home screen → Widgets → select LATCH · Control Deck (4×2).",
                    deviceName = "LATCH",
                    macAddress = "",
                    showActions = false
                )
            )
        }
    }

    fun setPreferShizuku(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setPreferShizuku(enabled)
            if (enabled) {
                ShizukuBridge.requestPermission()
            }
        }
    }

    fun requestShizukuBinding(): Boolean {
        haptics.tickClick(settings.value.hapticsEnabled)
        return ShizukuBridge.requestPermission()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        if (enabled) haptics.tickClick(true)
        viewModelScope.launch { store.setHapticsEnabled(enabled) }
    }

    fun setBusModeTimeout(seconds: Int) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setBusModeTimeout(seconds) }
    }

    fun setIdleOffMin(minutes: Int) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setIdleOffMin(minutes) }
    }

    fun setDarkOledTheme(dark: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setDarkOledTheme(dark) }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setOnboardingCompleted(completed) }
    }

    fun setPrimaryTarget(mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setPrimaryTarget(mac)
        }
    }

    fun setDeviceTrusted(mac: String, trusted: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setTrusted(mac, trusted)
        }
    }

    fun addManualDevice(name: String, macInput: String) {
        val cleanName = name.trim()
        val cleanMac = macInput.trim().uppercase(Locale.US)
        if (cleanName.isBlank() || !MAC_REGEX.matches(cleanMac)) return
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.addManualDevice(cleanName, cleanMac)
        }
    }

    fun trustFromLog(name: String, mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.addManualDevice(name, mac)
            store.appendLog(
                type = "claimed",
                deviceName = name,
                macAddress = mac,
                detail = "Added to Trusted Whitelist"
            )
        }
    }

    fun approveOnceBanner(name: String, mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.approveOnce(mac, name)
            BusModeStateHolder.dismissBanner()
        }
    }

    fun trustForeverBanner(name: String, mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.addManualDevice(name, mac)
            store.appendLog(
                type = "claimed",
                deviceName = name,
                macAddress = mac,
                detail = "Trusted forever from alert"
            )
            BusModeStateHolder.dismissBanner()
        }
    }

    fun dismissBanner() {
        BusModeStateHolder.dismissBanner()
    }

    fun clearLogs() {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.clearLogs() }
    }

    fun triggerTestIntruderAlert() {
        val st = settings.value
        val autoKick = st.preferShizuku && shizukuStatus.value.isReady
        val testName = "Redmi Buds 4 (Test)"
        val testMac = "7C:9A:1D:44:B2:01"
        haptics.alertIntruder(st.hapticsEnabled)
        viewModelScope.launch(Dispatchers.Default) {
            store.appendLog(
                type = "blocked",
                deviceName = testName,
                macAddress = testMac,
                detail = if (autoKick) "Test kick · 140ms via Shizuku" else "Test alert (Alert-Only mode)",
                incrementBlocked = true
            )
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = if (autoKick) "Kicked $testName" else "Unknown Device: $testName",
                    description = "$testMac · " + if (autoKick) "Disconnected in 140ms via Shizuku." else "Tap BT Settings or Trust Forever.",
                    deviceName = testName,
                    macAddress = testMac,
                    showActions = true
                )
            )
            NotificationHelper.showIntruderHeadsUp(
                context = appContext,
                deviceName = testName,
                macAddress = testMac,
                wasAutoKicked = autoKick,
                elapsedMs = 140L
            )
        }
    }

    companion object {
        val MAC_REGEX = Regex("^([0-9A-F]{2}:){5}[0-9A-F]{2}$")
    }
}
