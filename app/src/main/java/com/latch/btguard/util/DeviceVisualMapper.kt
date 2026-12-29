package com.latch.btguard.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.annotation.DrawableRes
import com.latch.btguard.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class DeviceCategory(@DrawableRes val drawableRes: Int, val shortLabel: String) {
    EARBUDS(R.drawable.ic_hw_earbuds, "BUDS"),
    HEADPHONES(R.drawable.ic_hw_headphones, "HEADPHONES"),
    SPEAKER(R.drawable.ic_hw_speaker, "SPEAKER"),
    PC(R.drawable.ic_hw_pc, "COMPUTER")
}

object DeviceVisualMapper {

    @SuppressLint("MissingPermission")
    fun classify(device: BluetoothDevice?, fallbackName: String? = null): DeviceCategory {
        val rawName = (runCatching { device?.name }.getOrNull() ?: fallbackName ?: "").lowercase(Locale.US)
        val byName = classifyByName(rawName)
        if (byName != null) return byName

        val btClass = runCatching { device?.bluetoothClass }.getOrNull()
        val major = btClass?.majorDeviceClass
        val specific = btClass?.deviceClass

        return when (major) {
            BluetoothClass.Device.Major.COMPUTER -> DeviceCategory.PC
            BluetoothClass.Device.Major.AUDIO_VIDEO -> when (specific) {
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES -> DeviceCategory.HEADPHONES
                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
                BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO -> DeviceCategory.SPEAKER
                else -> DeviceCategory.EARBUDS
            }
            else -> DeviceCategory.EARBUDS
        }
    }

    fun classifyNameOnly(name: String?): DeviceCategory {
        return classifyByName((name ?: "").lowercase(Locale.US)) ?: DeviceCategory.EARBUDS
    }

    private fun classifyByName(n: String): DeviceCategory? {
        if (n.isBlank()) return null
        return when {
            listOf("bud", "pod", "ear", "tws", "dot", "enc", "air", "freebuds", "soundcore", "realme", "nothing ear", "redmi", "mi true", "oneplus", "galaxy buds").any { n.contains(it) } ->
                DeviceCategory.EARBUDS
            listOf("headphone", "headset", "wh-", "qc35", "qc45", "xm4", "xm5", "studio", "major", "momentum", "over-ear", "anc").any { n.contains(it) } ->
                DeviceCategory.HEADPHONES
            listOf("speaker", "jbl", "flip", "charge", "boom", "soundbar", "tv", "ecostar", "alexa", "echo", "car", "bt-", "radio", "marshall").any { n.contains(it) } ->
                DeviceCategory.SPEAKER
            listOf("pc", "desktop", "laptop", "think", "win", "macbook", "imac", "ubuntu", "linux", "dell", "hp", "lenovo", "asus").any { n.contains(it) } ->
                DeviceCategory.PC
            else -> null
        }
    }
}

/**
 * Plays a crisp 3-pulse locator chime over the active Bluetooth media audio route
 * so users can find misplaced connected earbuds.
 */
object FindMyBudsHelper {
    fun playPing() {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 92)
                try {
                    repeat(3) {
                        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
                        delay(340L)
                    }
                } finally {
                    toneGen.release()
                }
            }
        }
    }
}
