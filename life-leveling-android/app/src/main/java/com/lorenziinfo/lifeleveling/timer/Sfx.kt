package com.lorenziinfo.lifeleveling.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.lorenziinfo.lifeleveling.R

/** Efeitos sonoros do Sistema. */
object Sfx {
    enum class Sound(val res: Int) {
        CLICK(R.raw.sfx_click),
        CHECK(R.raw.sfx_check),
        UNCHECK(R.raw.sfx_uncheck),
        COMPLETE(R.raw.sfx_complete),
        LEVELUP(R.raw.sfx_levelup),
        NOTICE(R.raw.sfx_notice),
        PENALTY(R.raw.sfx_penalty),
        TIMER(R.raw.sfx_timer),
        BOOT(R.raw.sfx_boot)
    }

    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Sound, Int>()
    var enabled = true
    /** Volume geral dos efeitos (0 a 1). */
    var volume = 0.8f

    fun init(context: Context) {
        if (pool != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val p = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
        Sound.entries.forEach { ids[it] = p.load(context.applicationContext, it.res, 1) }
        pool = p
    }

    fun play(sound: Sound, volume: Float = 0.9f) {
        if (!enabled) return
        val id = ids[sound] ?: return
        val v = (volume * this.volume).coerceIn(0f, 1f)
        if (v <= 0f) return
        pool?.play(id, v, v, 1, 0, 1f)
    }
}
