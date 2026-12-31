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

// Short clicks and thuds, synthesized once into cache and played through a SoundPool.
object CarromSfx {
    private const val RATE = 22050
    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val last = HashMap<String, Long>()

    fun init(c: Context) {
        if (pool != null) return
        try {
            val p = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            ).build()
            fun add(name: String, ms: Int, hz: Float, decay: Float, noise: Float) {
                val n = RATE * ms / 1000
                val rnd = Random(5)
                val data = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
                data.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16)
                data.putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
                data.put("data".toByteArray()).putInt(n * 2)
                for (i in 0 until n) {
                    val t = i / RATE.toFloat()
                    val body = sin(2 * PI * hz * t).toFloat() + 0.5f * sin(2 * PI * hz * 2.3f * t).toFloat()
                    val click = (rnd.nextFloat() * 2f - 1f) * exp(-500f * t)
                    val v = (body * 0.6f * exp(-decay * t) + click * noise).coerceIn(-1f, 1f)
                    data.putShort((v * 28000).toInt().toShort())
                }
                val f = File(c.cacheDir, "carrom_$name.wav")
                f.writeBytes(data.array())
                ids[name] = p.load(f.path, 1)
            }
            add("strike", 110, 620f, 55f, 0.9f)
            add("hit", 70, 1850f, 90f, 0.6f)
            add("rail", 110, 260f, 50f, 0.35f)
            add("pocket", 260, 150f, 16f, 0.25f)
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
}
