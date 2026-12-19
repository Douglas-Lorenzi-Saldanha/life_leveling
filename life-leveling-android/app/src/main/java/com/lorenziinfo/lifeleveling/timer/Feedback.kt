package com.lorenziinfo.lifeleveling.timer

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Som e vibração curtos para eventos do Sistema. */
object Feedback {

    fun phaseEnd(context: Context) {
        beep(ToneGenerator.TONE_PROP_BEEP2, 500)
        vibrate(context, longArrayOf(0, 300, 150, 300))
    }

    fun levelUp(context: Context) {
        beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700)
        vibrate(context, longArrayOf(0, 120, 80, 120, 80, 400))
    }

    private fun beep(tone: Int, ms: Int) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tg.startTone(tone, ms)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, ms + 200L)
        }
    }

    private fun vibrate(context: Context, pattern: LongArray) {
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }
}
