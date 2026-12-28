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

enum class LogEventType {
    CLAIMED,
    BLOCKED,
    ALLOWED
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

data class LatchSettingsState(
    val trustedMacs: Set<String> = emptySet(),
    val primaryTargetMac: String? = null,
    val busModeTimeoutSec: Int = 45,
    val guardEnabled: Boolean = true,
    val preferShizuku: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val idleOffMin: Int = 0,
    val darkOledTheme: Boolean = true,
    val statusBarControlsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val claimedCount: Int = 0,
    val blockedCount: Int = 0,
    val logs: List<ActivityLogEntry> = emptyList(),
    val manualDevices: List<SavedDeviceAlias> = emptyList(),
    val tempApprovedUntil: Map<String, Long> = emptyMap()
) {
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
    }

    private object Keys {
        val TRUSTED_MACS = stringSetPreferencesKey("trusted_macs")
        val PRIMARY_TARGET_MAC = stringPreferencesKey("primary_target_mac")
        val BUS_MODE_TIMEOUT_SEC = intPreferencesKey("bus_mode_timeout_sec")
        val GUARD_ENABLED = booleanPreferencesKey("guard_enabled")
        val PREFER_SHIZUKU = booleanPreferencesKey("prefer_shizuku")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val IDLE_OFF_MIN = intPreferencesKey("idle_off_min")
        val DARK_OLED_THEME = booleanPreferencesKey("dark_oled_theme")
        val STATUS_BAR_CONTROLS = booleanPreferencesKey("status_bar_controls_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CLAIMED_COUNT = intPreferencesKey("claimed_count")
        val BLOCKED_COUNT = intPreferencesKey("blocked_count")
        val LOGS_JSON = stringPreferencesKey("logs_json")
        val MANUAL_DEVICES_JSON = stringPreferencesKey("manual_devices_json")
        val TEMP_APPROVED_JSON = stringPreferencesKey("temp_approved_json")
    }

    val stateFlow: Flow<LatchSettingsState> = context.latchDataStore.data.map { prefs ->
        val logsRaw = prefs[Keys.LOGS_JSON]
        val logs = if (logsRaw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<ActivityLogEntry>>(logsRaw) }.getOrDefault(emptyList())
        }

        val manualRaw = prefs[Keys.MANUAL_DEVICES_JSON]
        val manualDevices = if (manualRaw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<SavedDeviceAlias>>(manualRaw) }.getOrDefault(emptyList())
        }

        val tempRaw = prefs[Keys.TEMP_APPROVED_JSON]
        val tempApproved = if (tempRaw.isNullOrBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, Long>>(tempRaw) }.getOrDefault(emptyMap())
        }

        LatchSettingsState(
            trustedMacs = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toSet() ?: emptySet(),
            primaryTargetMac = prefs[Keys.PRIMARY_TARGET_MAC]?.uppercase(Locale.US)?.takeIf { it.isNotBlank() },
            busModeTimeoutSec = (prefs[Keys.BUS_MODE_TIMEOUT_SEC] ?: 45).coerceIn(15, 120),
            guardEnabled = prefs[Keys.GUARD_ENABLED] ?: true,
            preferShizuku = prefs[Keys.PREFER_SHIZUKU] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            idleOffMin = prefs[Keys.IDLE_OFF_MIN] ?: 0,
            darkOledTheme = prefs[Keys.DARK_OLED_THEME] ?: true,
            statusBarControlsEnabled = prefs[Keys.STATUS_BAR_CONTROLS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            claimedCount = prefs[Keys.CLAIMED_COUNT] ?: 0,
            blockedCount = prefs[Keys.BLOCKED_COUNT] ?: 0,
            logs = logs,
            manualDevices = manualDevices,
            tempApprovedUntil = tempApproved
        )
    }

    suspend fun snapshot(): LatchSettingsState = stateFlow.first()

    suspend fun setTrusted(mac: String, trusted: Boolean) {
        val norm = mac.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            val current = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
            if (trusted) {
                current.add(norm)
            } else {
                current.remove(norm)
            }
            prefs[Keys.TRUSTED_MACS] = current
        }
    }

    suspend fun setPrimaryTarget(mac: String?) {
        val norm = mac?.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            if (norm.isNullOrBlank()) {
                prefs.remove(Keys.PRIMARY_TARGET_MAC)
            } else {
                prefs[Keys.PRIMARY_TARGET_MAC] = norm
                // Primary Bus Mode target is always trusted automatically
                val current = prefs[Keys.TRUSTED_MACS]?.map { it.uppercase(Locale.US) }?.toMutableSet() ?: mutableSetOf()
                current.add(norm)
                prefs[Keys.TRUSTED_MACS] = current
            }
        }
    }

    suspend fun setBusModeTimeout(seconds: Int) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.BUS_MODE_TIMEOUT_SEC] = seconds.coerceIn(15, 120)
        }
    }

    suspend fun setGuardEnabled(enabled: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.GUARD_ENABLED] = enabled
        }
    }

    suspend fun setPreferShizuku(enabled: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.PREFER_SHIZUKU] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setIdleOffMin(minutes: Int) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.IDLE_OFF_MIN] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setDarkOledTheme(dark: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.DARK_OLED_THEME] = dark
        }
    }

    suspend fun setStatusBarControlsEnabled(enabled: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.STATUS_BAR_CONTROLS] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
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
            detail = "Approved for 1 session (30m)",
            incrementClaimed = false,
            incrementBlocked = false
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

    suspend fun removeManualDevice(mac: String) {
        val norm = mac.uppercase(Locale.US)
        context.latchDataStore.edit { prefs ->
            val list = prefs[Keys.MANUAL_DEVICES_JSON]
                ?.let { runCatching { json.decodeFromString<List<SavedDeviceAlias>>(it) }.getOrDefault(emptyList()) }
                ?.filterNot { it.macAddress.equals(norm, ignoreCase = true) }
                ?: emptyList()
            prefs[Keys.MANUAL_DEVICES_JSON] = json.encodeToString(list)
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
            if (incrementClaimed) {
                prefs[Keys.CLAIMED_COUNT] = (prefs[Keys.CLAIMED_COUNT] ?: 0) + 1
            }
            if (incrementBlocked) {
                prefs[Keys.BLOCKED_COUNT] = (prefs[Keys.BLOCKED_COUNT] ?: 0) + 1
            }
        }
    }

    suspend fun clearLogs() {
        context.latchDataStore.edit { prefs ->
            prefs[Keys.LOGS_JSON] = "[]"
        }
    }

    companion object {
        const val MAX_LOG_ENTRIES = 20
    }
}
