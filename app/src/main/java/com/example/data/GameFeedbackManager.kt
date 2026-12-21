package com.example.data

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Lightweight, zero-asset sound & haptic feedback controller respecting separate toggles.
 */
class GameFeedbackManager(private val context: Context) {
    private var toneGenerator: ToneGenerator? = null

    private fun getTone(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            }.getOrNull()
        }
        return toneGenerator
    }

    private fun vibrator(): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun onCardPlay(settings: PlayerSettings) {
        if (settings.soundEnabled) {
            runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_BEEP, 45) }
        }
        if (settings.vibrationEnabled) {
            vibrateMs(18L, 80)
        }
    }

    fun onThulla(settings: PlayerSettings) {
        if (settings.soundEnabled) {
            runCatching { getTone()?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 220) }
        }
        if (settings.vibrationEnabled) {
            val v = vibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 70, 40, 120),
                        intArrayOf(0, 220, 0, 255),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(180)
            }
        }
    }

    fun onTrickDiscard(settings: PlayerSettings) {
        if (settings.soundEnabled) {
            runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_ACK, 85) }
        }
    }

    fun onSafe(settings: PlayerSettings) {
        if (settings.soundEnabled) {
            runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_BEEP2, 160) }
        }
        if (settings.vibrationEnabled) {
            vibrateMs(45L, 140)
        }
    }

    fun onRoundOver(wasSafe: Boolean, settings: PlayerSettings) {
        if (settings.soundEnabled) {
            val tone = if (wasSafe) ToneGenerator.TONE_SUP_CONFIRM else ToneGenerator.TONE_SUP_ERROR
            runCatching { getTone()?.startTone(tone, 280) }
        }
        if (settings.vibrationEnabled) {
            vibrateMs(if (wasSafe) 60L else 200L, 180)
        }
    }

    private fun vibrateMs(ms: Long, amplitude: Int) {
        val v = vibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(ms, amplitude))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(ms)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
