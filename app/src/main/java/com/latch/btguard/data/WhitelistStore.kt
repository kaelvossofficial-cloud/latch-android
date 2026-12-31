package com.latch.btguard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.latchDataStore: DataStore<Preferences> by preferencesDataStore(name = "latch_whitelist_prefs")

enum class LatchThemeMode {
    DARK_OLED,
    PURE_WHITE,
    SYSTEM_AUTO
}

@Serializable
data class ActivityLogEntry(
    val id: String,
    val type: String, // "claimed", "blocked", "allowed"
    val deviceName: String,
    val macAddress: String,
    val timestampLabel: String,
    val detail: String,
    val epochMs: Long = System.currentTimeMillis()
)

@Serializable
data class SavedDeviceAlias(
    val macAddress: String,
    val name: String
)

@Serializable
data class CustomDeviceProfile(
    val macAddress: String,
    val customName: String? = null,
    val iconCategoryName: String? = null,
    val savedVolumePct: Int? = null
)

@Serializable
data class LatchBackupPayload(
    val version: Int = 140,
    val trustedMacs: List<String> = emptyList(),
    val primaryTargetMac: String? = null,
    val priorityTargetMacs: List<String> = emptyList(),
    val busModeTimeoutSec: Int = 45,
    val guardEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val idleOffMin: Int = 0,
    val themeModeName: String = LatchThemeMode.DARK_OLED.name,
    val widgetLightMode: Boolean = false,
    val statusBarControlsEnabled: Boolean = true,
    val singleBudModeEnabled: Boolean = false,
    val singleBudSafeVolumePct: Int = 65,
    val lowBatteryAlertPct: Int = 20,
    val volumeMemoryEnabled: Boolean = true,
    val manualDevices: List<SavedDeviceAlias> = emptyList(),
    val deviceProfiles: List<CustomDeviceProfile> = emptyList()
)

data class LatchSettingsState(
    val trustedMacs: Set<String> = emptySet(),
    val primaryTargetMac: String? = null,
    val priorityTargetMacs: List<String> = emptyList(),
    val busModeTimeoutSec: Int = 45,
    val guardEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val idleOffMin: Int = 0,
    val themeMode: LatchThemeMode = LatchThemeMode.DARK_OLED,
    val widgetLightMode: Boolean = false,
    val statusBarControlsEnabled: Boolean = true,
    val singleBudModeEnabled: Boolean = false,
    val singleBudSafeVolumePct: Int = 65,
    val lowBatteryAlertPct: Int = 20,
    val volumeMemoryEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val claimedCount: Int = 0,
    val blockedCount: Int = 0,
    val logs: List<ActivityLogEntry> = emptyList(),
    val manualDevices: List<SavedDeviceAlias> = emptyList(),
    val deviceProfiles: Map<String, CustomDeviceProfile> = emptyMap(),
    val tempApprovedUntil: Map<String, Long> = emptyMap()
) {
    val allPriorityMacs: List<String>
        get() = buildList {
            primaryTargetMac?.let { add(it.uppercase(Locale.US)) }
            priorityTargetMacs.forEach { mac ->
                val norm = mac.uppercase(Locale.US)
                if (norm !in this) add(norm)
            }
        }.take(3)

    fun resolveDisplayName(mac: String, systemName: String?): String {
        val norm = mac.uppercase(Locale.US)
        val custom = deviceProfiles[norm]?.customName?.trim()?.takeIf { it.isNotBlank() }
        if (custom != null) return custom
        val manual = manualDevices.firstOrNull { it.macAddress.equals(norm, ignoreCase = true) }?.name?.takeIf { it.isNotBlank() }
        return systemName?.takeIf { it.isNotBlank() } ?: manual ?: norm
    }

    fun isTrustedOrTempApproved(mac: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val norm = mac.uppercase(Locale.US)
        if (trustedMacs.any { it.equals(norm, ignoreCase = true) }) return true
        val expiry = tempApprovedUntil[norm] ?: return false
        return expiry > nowMs
    }
}

class WhitelistStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        val TRUSTED_MACS = stringSetPreferencesKey("trusted_macs")
        val PRIMARY_TARGET_MAC = stringPreferencesKey("primary_target_mac")
        val PRIORITY_TARGET_MACS = stringPreferencesKey("priority_target_macs_json")
        val BUS_MODE_TIMEOUT_SEC = intPreferencesKey("bus_mode_timeout_sec")
        val GUARD_ENABLED = booleanPreferencesKey("guard_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val IDLE_OFF_MIN = intPreferencesKey("idle_off_min")
        val DARK_OLED_THEME = booleanPreferencesKey("dark_oled_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WIDGET_LIGHT_MODE = booleanPreferencesKey("widget_light_mode")
        val STATUS_BAR_CONTROLS = booleanPreferencesKey("status_bar_controls_enabled")
        val SINGLE_BUD_MODE = booleanPreferencesKey("single_bud_mode_enabled")
        val SINGLE_BUD_SAFE_VOL = intPreferencesKey("single_bud_safe_vol_pct")
        val LOW_BATTERY_ALERT_PCT = intPreferencesKey("low_battery_alert_pct")
        val VOLUME_MEMORY_ENABLED = booleanPreferencesKey("volume_memory_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CLAIMED_COUNT = intPreferencesKey("claimed_count")
        val BLOCKED_COUNT = intPreferencesKey("blocked_count")
        val LOGS_JSON = stringPreferencesKey("logs_json")
        val MANUAL_DEVICES_JSON = stringPreferencesKey("manual_devices_json")
        val DEVICE_PROFILES_JSON = stringPreferencesKey("device_profiles_json")
        val TEMP_APPROVED_JSON = stringPreferencesKey("temp_approved_json")
    }

    val stateFlow: Flow<LatchSettingsState> = context.latchDataStore.data.map { prefs ->
        val logs = prefs[Keys.LOGS_JSON]?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<List<ActivityLogEntry>>(it) }.getOrDefault(emptyList())
        } ?: emptyList()

        val manualDevices = prefs[Keys.MANUAL_DEVICES_JSON]?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<List<SavedDeviceAlias>>(it) }.getOrDefault(emptyList())
        } ?: emptyList()

        val tempApproved = prefs[Keys.TEMP_APPROVED_JSON]?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrDefault(emptyMap())
        } ?: emptyMap()

        val priorityList = prefs[Keys.PRIORITY_TARGET_MACS]?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList())
        }?.map { it.uppercase(Locale.US) } ?: emptyList()

        val profilesList = prefs[Keys.DEVICE_PROFILES_JSON]?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<List<CustomDeviceProfile>>(it) }.getOrDefault(emptyList())
        } ?: emptyList()
        val profilesMap = profilesList.associateBy { it.macAddress.uppercase(Locale.US) }

        val themeModeRaw = prefs[Keys.THEME_MODE]
        val themeMode = if (!themeModeRaw.isNullOrBlank()) {
            runCatching { LatchThemeMode.valueOf(themeModeRaw) }.getOrDefault(LatchThemeMode.DARK_OLED)
        } else {
            val legacyDark = prefs[Keys.DARK_OLED_THEME] ?: true
            if (legacyDark) LatchThemeMode.DARK_OLED else LatchThemeMode.PURE_WHITE
        }

        val primaryMac = prefs[Keys.PRIMARY_TARGET_MAC]?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        val mergedPriorities = buildList {
            if (primaryMac != null) add(primaryMac)
            priorityList.forEach { if (it !in this) add(it) }
        }.take(3)

        LatchSettingsState(
            trustedMacs = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toSet() ?: emptySet(),
            primaryTargetMac = primaryMac ?: mergedPriorities.firstOrNull(),
            priorityTargetMacs = mergedPriorities,
            busModeTimeoutSec = (prefs[Keys.BUS_MODE_TIMEOUT_SEC] ?: 45).coerceIn(15, 120),
            guardEnabled = prefs[Keys.GUARD_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            idleOffMin = prefs[Keys.IDLE_OFF_MIN] ?: 0,
            themeMode = themeMode,
            widgetLightMode = prefs[Keys.WIDGET_LIGHT_MODE] ?: (themeMode == LatchThemeMode.PURE_WHITE),
            statusBarControlsEnabled = prefs[Keys.STATUS_BAR_CONTROLS] ?: true,
            singleBudModeEnabled = prefs[Keys.SINGLE_BUD_MODE] ?: false,
            singleBudSafeVolumePct = (prefs[Keys.SINGLE_BUD_SAFE_VOL] ?: 65).coerceIn(25, 90),
            lowBatteryAlertPct = prefs[Keys.LOW_BATTERY_ALERT_PCT] ?: 20,
            volumeMemoryEnabled = prefs[Keys.VOLUME_MEMORY_ENABLED] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            claimedCount = prefs[Keys.CLAIMED_COUNT] ?: 0,
            blockedCount = prefs[Keys.BLOCKED_COUNT] ?: 0,
            logs = logs,
            manualDevices = manualDevices,
            deviceProfiles = profilesMap,
            tempApprovedUntil = tempApproved
        )
    }

    suspend fun snapshot(): LatchSettingsState = stateFlow.first()

    suspend fun setTrusted(mac: String, trusted: Boolean) {
        val norm = mac.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
            if (trusted) current.add(norm) else current.remove(norm)
            prefs[Keys.TRUSTED_MACS] = current
        }
    }

    suspend fun togglePriorityTarget(mac: String) {
        val norm = mac.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            val existing = prefs[Keys.PRIORITY_TARGET_MACS]
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList()) }
                ?.map { it.uppercase(Locale.US) }
                ?.toMutableList()
                ?: mutableListOf()
            val primary = prefs[Keys.PRIMARY_TARGET_MAC]?.uppercase(Locale.US)
            if (primary != null && primary !in existing) existing.add(0, primary)

            if (norm in existing) {
                if (existing.size == 1) {
                    existing.clear()
                    prefs.remove(Keys.PRIMARY_TARGET_MAC)
                } else if (existing.firstOrNull() == norm) {
                    existing.remove(norm)
                    prefs[Keys.PRIMARY_TARGET_MAC] = existing.first()
                } else {
                    // Promote to primary target
                    existing.remove(norm)
                    existing.add(0, norm)
                    prefs[Keys.PRIMARY_TARGET_MAC] = norm
                }
            } else {
                existing.add(0, norm)
                val trimmed = existing.take(3)
                existing.clear()
                existing.addAll(trimmed)
                prefs[Keys.PRIMARY_TARGET_MAC] = norm
                // Auto-trust priority devices
                val trusted = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
                trusted.add(norm)
                prefs[Keys.TRUSTED_MACS] = trusted
            }
            prefs[Keys.PRIORITY_TARGET_MACS] = json.encodeToString(existing.take(3))
        }
    }

    suspend fun setPrimaryTarget(mac: String?) {
        val norm = mac?.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            if (norm.isNullOrBlank()) {
                prefs.remove(Keys.PRIMARY_TARGET_MAC)
            } else {
                prefs[Keys.PRIMARY_TARGET_MAC] = norm
                val existing = prefs[Keys.PRIORITY_TARGET_MACS]
                    ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList()) }
                    ?.map { it.uppercase(Locale.US) }
                    ?.filterNot { it == norm }
                    ?.toMutableList()
                    ?: mutableListOf()
                existing.add(0, norm)
                prefs[Keys.PRIORITY_TARGET_MACS] = json.encodeToString(existing.take(3))

                val trusted = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
                trusted.add(norm)
                prefs[Keys.TRUSTED_MACS] = trusted
            }
        }
    }

    suspend fun saveDeviceProfile(profile: CustomDeviceProfile) {
        val norm = profile.macAddress.uppercase(Locale.US)
        val clean = profile.copy(
            macAddress = norm,
            customName = profile.customName?.trim()?.takeIf { it.isNotBlank() },
            savedVolumePct = profile.savedVolumePct?.coerceIn(0, 100)
        )
        context.latchDataStore.edit { prefs ->
            val list = prefs[Keys.DEVICE_PROFILES_JSON]
                ?.let { runCatching { json.decodeFromString<List<CustomDeviceProfile>>(it) }.getOrDefault(emptyList()) }
                ?.filterNot { it.macAddress.equals(norm, ignoreCase = true) }
                ?.toMutableList()
                ?: mutableListOf()
            if (clean.customName != null || clean.iconCategoryName != null || clean.savedVolumePct != null) {
                list.add(clean)
            }
            prefs[Keys.DEVICE_PROFILES_JSON] = json.encodeToString(list)
        }
    }

    suspend fun setBusModeTimeout(seconds: Int) {
        context.latchDataStore.edit { it[Keys.BUS_MODE_TIMEOUT_SEC] = seconds.coerceIn(15, 120) }
    }

    suspend fun setGuardEnabled(enabled: Boolean) {
        context.latchDataStore.edit { it[Keys.GUARD_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.latchDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setIdleOffMin(minutes: Int) {
        context.latchDataStore.edit { it[Keys.IDLE_OFF_MIN] = minutes.coerceAtLeast(0) }
    }

    suspend fun setThemeMode(mode: LatchThemeMode) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            prefs[Keys.DARK_OLED_THEME] = mode != LatchThemeMode.PURE_WHITE
            prefs[Keys.WIDGET_LIGHT_MODE] = mode == LatchThemeMode.PURE_WHITE
        }
    }

    suspend fun setWidgetLightMode(light: Boolean) {
        context.latchDataStore.edit { it[Keys.WIDGET_LIGHT_MODE] = light }
    }

    suspend fun setStatusBarControlsEnabled(enabled: Boolean) {
        context.latchDataStore.edit { it[Keys.STATUS_BAR_CONTROLS] = enabled }
    }

    suspend fun setSingleBudModeEnabled(enabled: Boolean) {
        context.latchDataStore.edit { it[Keys.SINGLE_BUD_MODE] = enabled }
    }

    suspend fun setSingleBudSafeVolumePct(pct: Int) {
        context.latchDataStore.edit { it[Keys.SINGLE_BUD_SAFE_VOL] = pct.coerceIn(25, 90) }
    }

    suspend fun setLowBatteryAlertPct(pct: Int) {
        context.latchDataStore.edit { it[Keys.LOW_BATTERY_ALERT_PCT] = pct }
    }

    suspend fun setVolumeMemoryEnabled(enabled: Boolean) {
        context.latchDataStore.edit { it[Keys.VOLUME_MEMORY_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.latchDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun approveOnce(mac: String, deviceName: String, durationMs: Long = 30 * 60 * 1000L) {
        val norm = mac.uppercase(Locale.US)
        val now = System.currentTimeMillis()
        context.latchDataStore.edit { prefs ->
            val currentMap = prefs[Keys.TEMP_APPROVED_JSON]
                ?.let { runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrDefault(emptyMap()) }
                ?.filterValues { it > now }
                ?.toMutableMap()
                ?: mutableMapOf()
            currentMap[norm] = now + durationMs
            prefs[Keys.TEMP_APPROVED_JSON] = json.encodeToString(currentMap)
        }
        appendLog(
            type = "claimed",
            deviceName = deviceName,
            macAddress = norm,
            detail = "Approved for 1 session (30m)"
        )
    }

    suspend fun addManualDevice(name: String, mac: String) {
        val norm = mac.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            val list = prefs[Keys.MANUAL_DEVICES_JSON]
                ?.let { runCatching { json.decodeFromString<List<SavedDeviceAlias>>(it) }.getOrDefault(emptyList()) }
                ?.filterNot { it.macAddress.equals(norm, ignoreCase = true) }
                ?.toMutableList()
                ?: mutableListOf()
            list.add(SavedDeviceAlias(macAddress = norm, name = name.trim()))
            prefs[Keys.MANUAL_DEVICES_JSON] = json.encodeToString(list)

            val trusted = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
            trusted.add(norm)
            prefs[Keys.TRUSTED_MACS] = trusted
        }
    }

    suspend fun appendLog(
        type: String,
        deviceName: String,
        macAddress: String,
        detail: String,
        incrementClaimed: Boolean = false,
        incrementBlocked: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val entry = ActivityLogEntry(
            id = "l_$now",
            type = type,
            deviceName = deviceName.ifBlank { macAddress },
            macAddress = macAddress.uppercase(Locale.US),
            timestampLabel = timeFmt,
            detail = detail,
            epochMs = now
        )
        context.latchDataStore.edit { prefs ->
            val existing = prefs[Keys.LOGS_JSON]
                ?.let { runCatching { json.decodeFromString<List<ActivityLogEntry>>(it) }.getOrDefault(emptyList()) }
                ?: emptyList()
            val updated = (listOf(entry) + existing).take(MAX_LOG_ENTRIES)
            prefs[Keys.LOGS_JSON] = json.encodeToString(updated)
            if (incrementClaimed) prefs[Keys.CLAIMED_COUNT] = (prefs[Keys.CLAIMED_COUNT] ?: 0) + 1
            if (incrementBlocked) prefs[Keys.BLOCKED_COUNT] = (prefs[Keys.BLOCKED_COUNT] ?: 0) + 1
        }
    }

    suspend fun clearLogs() {
        context.latchDataStore.edit { it[Keys.LOGS_JSON] = "[]" }
    }

    suspend fun exportBackupJson(): String {
        val st = snapshot()
        val payload = LatchBackupPayload(
            trustedMacs = st.trustedMacs.toList(),
            primaryTargetMac = st.primaryTargetMac,
            priorityTargetMacs = st.priorityTargetMacs,
            busModeTimeoutSec = st.busModeTimeoutSec,
            guardEnabled = st.guardEnabled,
            hapticsEnabled = st.hapticsEnabled,
            idleOffMin = st.idleOffMin,
            themeModeName = st.themeMode.name,
            widgetLightMode = st.widgetLightMode,
            statusBarControlsEnabled = st.statusBarControlsEnabled,
            singleBudModeEnabled = st.singleBudModeEnabled,
            singleBudSafeVolumePct = st.singleBudSafeVolumePct,
            lowBatteryAlertPct = st.lowBatteryAlertPct,
            volumeMemoryEnabled = st.volumeMemoryEnabled,
            manualDevices = st.manualDevices,
            deviceProfiles = st.deviceProfiles.values.toList()
        )
        return json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Boolean {
        val payload = runCatching { json.decodeFromString<LatchBackupPayload>(rawJson) }.getOrNull()
            ?: return false
        context.latchDataStore.edit { prefs ->
            prefs[Keys.TRUSTED_MACS] = payload.trustedMacs.map { it.uppercase(Locale.US) }.toSet()
            payload.primaryTargetMac?.let { prefs[Keys.PRIMARY_TARGET_MAC] = it.uppercase(Locale.US) }
            prefs[Keys.PRIORITY_TARGET_MACS] = json.encodeToString(payload.priorityTargetMacs.take(3))
            prefs[Keys.BUS_MODE_TIMEOUT_SEC] = payload.busModeTimeoutSec.coerceIn(15, 120)
            prefs[Keys.GUARD_ENABLED] = payload.guardEnabled
            prefs[Keys.HAPTICS_ENABLED] = payload.hapticsEnabled
            prefs[Keys.IDLE_OFF_MIN] = payload.idleOffMin.coerceAtLeast(0)
            prefs[Keys.THEME_MODE] = payload.themeModeName
            prefs[Keys.WIDGET_LIGHT_MODE] = payload.widgetLightMode
            prefs[Keys.STATUS_BAR_CONTROLS] = payload.statusBarControlsEnabled
            prefs[Keys.SINGLE_BUD_MODE] = payload.singleBudModeEnabled
            prefs[Keys.SINGLE_BUD_SAFE_VOL] = payload.singleBudSafeVolumePct.coerceIn(25, 90)
            prefs[Keys.LOW_BATTERY_ALERT_PCT] = payload.lowBatteryAlertPct
            prefs[Keys.VOLUME_MEMORY_ENABLED] = payload.volumeMemoryEnabled
            prefs[Keys.MANUAL_DEVICES_JSON] = json.encodeToString(payload.manualDevices)
            prefs[Keys.DEVICE_PROFILES_JSON] = json.encodeToString(payload.deviceProfiles)
        }
        return true
    }

    companion object {
        const val MAX_LOG_ENTRIES = 20
    }
}
