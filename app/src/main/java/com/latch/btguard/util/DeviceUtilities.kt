package com.latch.btguard.util

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Everyday consumer Bluetooth utilities:
 * - Per-device volume memory restore on connect
 * - One-time low-battery alert tracking per connection session
 * - Live connection uptime formatting
 * - 1-tap Android Media Output Switcher (with Bluetooth settings fallback)
 */
object DeviceUtilities {

    private val connectedSinceMap = ConcurrentHashMap<String, Long>()
    private val lowBatteryAlertedMacs = ConcurrentHashMap.newKeySet<String>()

    fun markConnected(mac: String) {
        val norm = mac.uppercase(Locale.US)
        connectedSinceMap.putIfAbsent(norm, System.currentTimeMillis())
    }

    fun markDisconnected(mac: String) {
        val norm = mac.uppercase(Locale.US)
        connectedSinceMap.remove(norm)
        lowBatteryAlertedMacs.remove(norm)
    }

    fun clearAllSessionState() {
        connectedSinceMap.clear()
        lowBatteryAlertedMacs.clear()
    }

    fun formatUptime(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val start = connectedSinceMap[mac.uppercase(Locale.US)] ?: return null
        val elapsedMin = ((System.currentTimeMillis() - start) / 60_000L).coerceAtLeast(0L)
        return when {
            elapsedMin < 1L -> "<1m"
            elapsedMin < 60L -> "${elapsedMin}m"
            else -> "${elapsedMin / 60}h ${elapsedMin % 60}m"
        }
    }

    fun applySavedVolume(context: Context, volumePct: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((volumePct.coerceIn(0, 100) / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    fun shouldTriggerLowBatteryAlert(mac: String, batteryPct: Int, thresholdPct: Int): Boolean {
        if (thresholdPct <= 0 || batteryPct > thresholdPct) return false
        val norm = mac.uppercase(Locale.US)
        return lowBatteryAlertedMacs.add(norm)
    }

    fun openMediaOutputSwitcher(context: Context) {
        val switcherIntent = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
            setPackage("com.android.systemui")
            putExtra("package_name", context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val launched = runCatching {
            context.sendBroadcast(switcherIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(btIntent) }
        }
    }
}
