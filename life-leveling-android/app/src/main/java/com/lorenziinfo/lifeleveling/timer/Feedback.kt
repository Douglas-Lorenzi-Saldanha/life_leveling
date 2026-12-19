package com.lorenziinfo.lifeleveling.timer

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Som e vibração para eventos importantes do Sistema. */
object Feedback {

    fun phaseEnd(context: Context) {
        Sfx.play(Sfx.Sound.TIMER, 1f)
        vibrate(context, longArrayOf(0, 300, 150, 300))
    }

    fun levelUp(context: Context) {
        Sfx.play(Sfx.Sound.LEVELUP, 1f)
        vibrate(context, longArrayOf(0, 120, 80, 120, 80, 400))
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
