package com.akirou.akrplay

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

// Wood and plastic sounds, synthesized once into cache and played through a SoundPool.
object CarromSfx {
    private const val RATE = 22050
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val last = HashMap<String, Long>()
    private var sliding = 0

    fun init(c: Context) {
        if (pool != null) return
        try {
            val p = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            ).build()
            val rnd = Random(5)
            fun noise() = rnd.nextFloat() * 2f - 1f
            fun tone(hz: Float, t: Float, decay: Float) = sin(2 * PI * hz * t).toFloat() * exp(-decay * t)
            fun add(name: String, ms: Int, wave: (Float) -> Float) {
                val n = RATE * ms / 1000
                val data = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
                data.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16)
                data.putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
                data.put("data".toByteArray()).putInt(n * 2)
                for (i in 0 until n) data.putShort((wave(i / RATE.toFloat()).coerceIn(-1f, 1f) * 28000).toInt().toShort())
                val f = File(c.cacheDir, "carrom_$name.wav")
                f.writeBytes(data.array())
                ids[name] = p.load(f.path, 1)
            }
            // Striker flicked: a sharp snap with a woody body.
            add("strike", 120) { t -> noise() * exp(-350f * t) + tone(780f, t, 60f) * 0.5f + tone(190f, t, 35f) * 0.4f }
            // Disc on disc: a hard, bright clack.
            add("hit", 60) { t -> noise() * 0.7f * exp(-600f * t) + tone(2300f, t, 140f) * 0.55f + tone(3700f, t, 220f) * 0.3f }
            add("rail", 110) { t -> noise() * 0.35f * exp(-400f * t) + tone(240f, t, 45f) * 0.7f + tone(560f, t, 70f) * 0.3f }
            add("pocket", 260) { t -> noise() * 0.25f * exp(-90f * t) + tone(140f, t, 16f) * 0.7f + tone(330f, t, 30f) * 0.25f }
            // Rubbing on wood: soft filtered noise with a fine grain, looped while the striker slides.
            var low = 0f
            add("slide", 500) { t ->
                low += 0.22f * (noise() - low)
                low * (0.85f + 0.15f * sin(2 * PI * 34f * t).toFloat())
            }
            pool = p
        } catch (e: Exception) {
            // sound is optional
        }
    }

    fun play(name: String, strength: Float = 1f) {
        if (!Store.sound) return
        val id = ids[name] ?: return
        val now = SystemClock.uptimeMillis()
        if (now - (last[name] ?: 0L) < 25) return
        last[name] = now
        val v = strength.coerceIn(0.08f, 1f)
        pool?.play(id, v, v, 1, 0, 0.96f + Random.nextFloat() * 0.08f)
    }

    // Call every frame with the striker's speed (0..1); 0 stops the sound.
    fun slide(speed: Float) {
        val p = pool ?: return
        if (speed < 0.03f || !Store.sound) {
            if (sliding != 0) p.stop(sliding)
            sliding = 0
            return
        }
        val v = speed.coerceAtMost(1f) * 0.6f
        // A limited loop, so it can't run on forever if the app is left mid-shot.
        if (sliding == 0) sliding = p.play(ids["slide"] ?: return, v, v, 0, 7, 1f)
        p.setVolume(sliding, v, v)
        p.setRate(sliding, 0.7f + speed.coerceAtMost(1f) * 0.6f)
    }
}
