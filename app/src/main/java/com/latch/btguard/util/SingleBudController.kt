package com.latch.btguard.util

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import kotlin.math.roundToInt

/**
 * Manages Single-Bud Connection Mode:
 * - Applies a safe volume cap (e.g. 65%) to protect single-ear listening and restores previous volume on exit.
 * - Detects Android's system-wide Mono Audio downmix setting and provides a 1-tap shortcut to Accessibility Audio.
 */
object SingleBudController {

    private const val PREF_NAME = "latch_single_bud_runtime"
    private const val KEY_PREV_VOLUME = "prev_music_vol"

    fun applySingleBudState(context: Context, enabled: Boolean, safeVolumePct: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currentVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)

        if (enabled) {
            if (!prefs.contains(KEY_PREV_VOLUME)) {
                prefs.edit().putInt(KEY_PREV_VOLUME, currentVol).apply()
            }
            val capIndex = ((safeVolumePct.coerceIn(25, 90) / 100f) * maxVol).roundToInt().coerceIn(1, maxVol)
            if (currentVol > capIndex) {
                runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, capIndex, 0) }
            }
        } else {
            if (prefs.contains(KEY_PREV_VOLUME)) {
                val prev = prefs.getInt(KEY_PREV_VOLUME, currentVol).coerceIn(0, maxVol)
                prefs.edit().remove(KEY_PREV_VOLUME).apply()
                runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0) }
            }
        }
    }

    fun isSystemMonoAudioEnabled(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(context.contentResolver, "master_mono", 0) == 1
        }.getOrDefault(false)
    }

    fun openAccessibilityAudioSettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }
}
