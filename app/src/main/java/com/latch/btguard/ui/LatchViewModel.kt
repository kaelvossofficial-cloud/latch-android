package com.latch.btguard.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.latch.btguard.data.CustomDeviceProfile
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.data.LatchThemeMode
import com.latch.btguard.data.WhitelistStore
import com.latch.btguard.engine.BtControllerFactory
import com.latch.btguard.service.BusModeRuntimeState
import com.latch.btguard.service.BusModeService
import com.latch.btguard.service.BusModeStateHolder
import com.latch.btguard.service.GuardStandbyService
import com.latch.btguard.service.IntruderBannerState
import com.latch.btguard.util.DeviceCategory
import com.latch.btguard.util.DeviceUtilities
import com.latch.btguard.util.DeviceVisualMapper
import com.latch.btguard.util.FindMyBudsHelper
import com.latch.btguard.util.HapticsHelper
import com.latch.btguard.util.NotificationHelper
import com.latch.btguard.util.OemShortcuts
import com.latch.btguard.util.PermissionHelper
import com.latch.btguard.util.SingleBudController
import com.latch.btguard.util.TileSyncManager
import com.latch.btguard.util.TopBarAndWidgetShortcuts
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
    val systemName: String,
    val macAddress: String,
    val isBonded: Boolean,
    val isConnected: Boolean,
    val isTrusted: Boolean,
    val isPrimary: Boolean,
    val priorityRank: Int? = null, // 1, 2, or 3 for Multi-Bud Fleet
    val batteryLevel: Int? = null,
    val codecLabel: String? = null,
    val uptimeLabel: String? = null,
    val category: DeviceCategory = DeviceCategory.EARBUDS
)

data class SystemHealthState(
    val hasBluetoothPermissions: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isBatteryExempt: Boolean = false,
    val isSystemMonoAudioOn: Boolean = false,
    val isAuracastSupported: Boolean = false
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

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _devices = MutableStateFlow<List<BtDeviceItem>>(emptyList())
    val devices: StateFlow<List<BtDeviceItem>> = _devices.asStateFlow()

    private val _health = MutableStateFlow(SystemHealthState())
    val health: StateFlow<SystemHealthState> = _health.asStateFlow()

    private val _busyMac = MutableStateFlow<String?>(null)
    val busyMac: StateFlow<String?> = _busyMac.asStateFlow()

    init {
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
                TileSyncManager.syncAll(appContext)
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            refreshSystemHealthAndDevices(settings.value)
            TileSyncManager.syncAll(appContext)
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
        val standard = BtControllerFactory.getStandard(appContext)

        _health.value = SystemHealthState(
            hasBluetoothPermissions = hasBt,
            hasNotificationPermission = hasNotif,
            isBluetoothEnabled = btEnabled,
            isBatteryExempt = batteryExempt,
            isSystemMonoAudioOn = SingleBudController.isSystemMonoAudioEnabled(appContext),
            isAuracastSupported = standard.isAuracastSupported()
        )

        val priorities = st.allPriorityMacs
        val result = linkedMapOf<String, BtDeviceItem>()
        if (hasBt && adapter != null) {
            standard.warmUpProfiles()
            val bonded: Set<BluetoothDevice> = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            for (dev in bonded) {
                val mac = dev.address?.uppercase(Locale.US) ?: continue
                val sysName = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: mac
                val displayName = st.resolveDisplayName(mac, sysName)
                val connected = standard.isAudioConnected(dev)
                if (connected) DeviceUtilities.markConnected(mac)
                val battery = if (connected) standard.getBatteryLevel(dev) else null
                val codec = if (connected) standard.getActiveCodecLabel(dev) else null
                val profile = st.deviceProfiles[mac]
                val category = profile?.iconCategoryName
                    ?.let { runCatching { DeviceCategory.valueOf(it) }.getOrNull() }
                    ?: DeviceVisualMapper.classify(dev, displayName)
                val rankIdx = priorities.indexOfFirst { it.equals(mac, ignoreCase = true) }
                val isPrimary = rankIdx == 0 || mac.equals(st.primaryTargetMac, ignoreCase = true)
                val isTrusted = st.trustedMacs.any { it.equals(mac, ignoreCase = true) }

                result[mac] = BtDeviceItem(
                    name = displayName,
                    systemName = sysName,
                    macAddress = mac,
                    isBonded = true,
                    isConnected = connected,
                    isTrusted = isTrusted,
                    isPrimary = isPrimary,
                    priorityRank = if (rankIdx >= 0) rankIdx + 1 else null,
                    batteryLevel = battery,
                    codecLabel = codec,
                    uptimeLabel = if (connected) DeviceUtilities.formatUptime(mac) else null,
                    category = category
                )

                if (isPrimary && !busState.value.isArmed) {
                    BusModeStateHolder.updateBusState {
                        it.copy(
                            targetName = displayName,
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
                val displayName = st.resolveDisplayName(mac, manual.name)
                val profile = st.deviceProfiles[mac]
                val category = profile?.iconCategoryName
                    ?.let { runCatching { DeviceCategory.valueOf(it) }.getOrNull() }
                    ?: DeviceVisualMapper.classifyNameOnly(displayName)
                val rankIdx = priorities.indexOfFirst { it.equals(mac, ignoreCase = true) }
                val isPrimary = rankIdx == 0 || mac.equals(st.primaryTargetMac, ignoreCase = true)
                val isTrusted = st.trustedMacs.any { it.equals(mac, ignoreCase = true) }
                result[mac] = BtDeviceItem(
                    name = displayName,
                    systemName = manual.name,
                    macAddress = mac,
                    isBonded = false,
                    isConnected = false,
                    isTrusted = isTrusted,
                    isPrimary = isPrimary,
                    priorityRank = if (rankIdx >= 0) rankIdx + 1 else null,
                    category = category
                )
            }
        }

        val sorted = result.values.sortedWith(
            compareByDescending<BtDeviceItem> { it.isPrimary }
                .thenBy { it.priorityRank ?: 99 }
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
                val controller = BtControllerFactory.resolve(appContext)
                controller.tryConnectAudio(dev)
                delay(1200L)
                refreshSystemHealthAndDevices(settings.value)
                TileSyncManager.syncAll(appContext)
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
                val controller = BtControllerFactory.resolve(appContext)
                controller.disconnectDevice(dev)
                delay(900L)
                refreshSystemHealthAndDevices(settings.value)
                TileSyncManager.syncAll(appContext)
            } finally {
                _busyMac.value = null
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun switchFleetAudioTarget(mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        connectDevice(mac)
        DeviceUtilities.openMediaOutputSwitcher(appContext)
    }

    fun openMediaOutputSwitcher() {
        haptics.tickClick(settings.value.hapticsEnabled)
        DeviceUtilities.openMediaOutputSwitcher(appContext)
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
            TileSyncManager.syncAll(appContext)
        }
    }

    fun setSingleBudMode(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            val st = settings.value
            store.setSingleBudModeEnabled(enabled)
            SingleBudController.applySingleBudState(appContext, enabled, st.singleBudSafeVolumePct)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun openMonoAudioAccessibility() {
        haptics.tickClick(settings.value.hapticsEnabled)
        SingleBudController.openAccessibilityAudioSettings(appContext)
    }

    @SuppressLint("MissingPermission")
    fun saveDeviceProfile(profile: CustomDeviceProfile) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch(Dispatchers.IO) {
            store.saveDeviceProfile(profile)
            // Also sync Android 11+ BluetoothDevice.setAlias() when bonded
            if (PermissionHelper.hasBluetoothConnect(appContext)) {
                val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                val dev = runCatching { adapter?.getRemoteDevice(profile.macAddress) }.getOrNull()
                if (dev != null) {
                    BtControllerFactory.resolve(appContext).setDeviceAlias(dev, profile.customName)
                }
            }
            refreshSystemHealthAndDevices(store.snapshot())
            TileSyncManager.syncAll(appContext)
        }
    }

    fun togglePriorityStar(mac: String) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.togglePriorityTarget(mac)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun setStatusBarControlsEnabled(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setStatusBarControlsEnabled(enabled)
            GuardStandbyService.sync(appContext, enabled)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun addBusTileToTopBar() {
        haptics.tickClick(settings.value.hapticsEnabled)
        TopBarAndWidgetShortcuts.requestAddBusModeTile(appContext) { msg ->
            showInfoBanner("Top Bar · LATCH Bus", msg)
        }
    }

    fun addGuardTileToTopBar() {
        haptics.tickClick(settings.value.hapticsEnabled)
        TopBarAndWidgetShortcuts.requestAddGuardTile(appContext) { msg ->
            showInfoBanner("Top Bar · LATCH Guard", msg)
        }
    }

    fun addMonoTileToTopBar() {
        haptics.tickClick(settings.value.hapticsEnabled)
        TopBarAndWidgetShortcuts.requestAddMonoTile(appContext) { msg ->
            showInfoBanner("Top Bar · LATCH Mono", msg)
        }
    }

    fun pinPodWidget() {
        haptics.tickClick(settings.value.hapticsEnabled)
        if (!TopBarAndWidgetShortcuts.requestPinPodWidget(appContext)) {
            showInfoBanner("Add LATCH · Pod (2×2)", "Long-press your home screen → Widgets → select LATCH · Pod (2×2).")
        }
    }

    fun pinCompactWidget() {
        haptics.tickClick(settings.value.hapticsEnabled)
        if (!TopBarAndWidgetShortcuts.requestPinCompactWidget(appContext)) {
            showInfoBanner("Add LATCH · Capsule (3×1)", "Long-press your home screen → Widgets → select LATCH · Capsule (3×1).")
        }
    }

    fun pinControlWidget() {
        haptics.tickClick(settings.value.hapticsEnabled)
        if (!TopBarAndWidgetShortcuts.requestPinControlWidget(appContext)) {
            showInfoBanner("Add LATCH · Fleet Deck (4×2)", "Long-press your home screen → Widgets → select LATCH · Fleet Deck (4×2).")
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        if (enabled) haptics.tickClick(true)
        viewModelScope.launch { store.setHapticsEnabled(enabled) }
    }

    fun setBusModeTimeout(seconds: Int) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setBusModeTimeout(seconds)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun setIdleOffMin(minutes: Int) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setIdleOffMin(minutes) }
    }

    fun setThemeMode(mode: LatchThemeMode) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setThemeMode(mode)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun setWidgetLightMode(light: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch {
            store.setWidgetLightMode(light)
            TileSyncManager.syncAll(appContext)
        }
    }

    fun setLowBatteryAlertPct(pct: Int) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setLowBatteryAlertPct(pct) }
    }

    fun setVolumeMemoryEnabled(enabled: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setVolumeMemoryEnabled(enabled) }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setOnboardingCompleted(completed) }
    }

    fun setDeviceTrusted(mac: String, trusted: Boolean) {
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.setTrusted(mac, trusted) }
    }

    fun addManualDevice(name: String, macInput: String) {
        val cleanName = name.trim()
        val cleanMac = macInput.trim().uppercase(Locale.US)
        if (cleanName.isBlank() || !MAC_REGEX.matches(cleanMac)) return
        haptics.tickClick(settings.value.hapticsEnabled)
        viewModelScope.launch { store.addManualDevice(cleanName, cleanMac) }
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

    suspend fun exportBackupJson(): String = store.exportBackupJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val ok = store.importBackupJson(rawJson)
            if (ok) {
                showInfoBanner("Backup Restored", "Your trusted fleet, custom names, and settings have been restored.")
                TileSyncManager.syncAll(appContext)
            } else {
                showInfoBanner("Restore Failed", "Selected file is not a valid LATCH v1.4 JSON backup.")
            }
        }
    }

    fun triggerTestIntruderAlert() {
        val st = settings.value
        val testName = "Redmi Buds 4 (Test)"
        val testMac = "7C:9A:1D:44:B2:01"
        haptics.alertIntruder(st.hapticsEnabled)
        viewModelScope.launch(Dispatchers.Default) {
            store.appendLog(
                type = "blocked",
                deviceName = testName,
                macAddress = testMac,
                detail = "Test alert · Native Whitelist Guard",
                incrementBlocked = true
            )
            BusModeStateHolder.showBanner(
                IntruderBannerState(
                    title = "Unknown Device: $testName",
                    description = "$testMac · Tap BT Settings to disconnect or Trust Forever.",
                    deviceName = testName,
                    macAddress = testMac,
                    showActions = true
                )
            )
            NotificationHelper.showIntruderHeadsUp(
                context = appContext,
                deviceName = testName,
                macAddress = testMac
            )
        }
    }

    private fun showInfoBanner(title: String, desc: String) {
        BusModeStateHolder.showBanner(
            IntruderBannerState(
                title = title,
                description = desc,
                deviceName = "LATCH",
                macAddress = "",
                showActions = false
            )
        )
    }

    companion object {
        val MAC_REGEX = Regex("^([0-9A-F]{2}:){5}[0-9A-F]{2}$")
    }
}
