package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val TAIL = 0.42f // seconds the glowing streak lasts
private const val SPARK = 0.9f // seconds a sparkle lasts

private class Glow(val x: Float, val y: Float) { var age = 0f }
private class Spark(var x: Float, var y: Float, val dx: Float, val dy: Float, val size: Float, val phase: Float, val tone: Int) { var age = 0f }

private val TONES = listOf(Color(0xFFFF5FD2), Color(0xFF9B5CFF), Color(0xFF3FB8FF))

// The striker's comet trail, in board units.
class CarromTrail {
    private val glows = ArrayList<Glow>()
    private val sparks = ArrayList<Spark>()
    private var last: Offset? = null

    // Call every frame: [at] is the moving striker, or null when there is none.
    fun feed(at: Offset?, speed: Float) {
        if (at == null || speed < 120f) { last = null; return }
        val from = last ?: at
        last = at
        // Fill the gap since the last frame so a fast shot leaves no holes.
        val n = (hypot(at.x - from.x, at.y - from.y) / 9f).toInt().coerceIn(1, 14)
        for (i in 1..n) {
            val f = i / n.toFloat()
            glows += Glow(from.x + (at.x - from.x) * f, from.y + (at.y - from.y) * f)
        }
        repeat(if (speed > 900f) 4 else 2) {
            fun r(s: Float) = (Random.nextFloat() - 0.5f) * s
            sparks += Spark(at.x + r(62f), at.y + r(62f), r(70f), r(70f), 5f + Random.nextFloat() * 10f, r(12f), Random.nextInt(TONES.size))
        }
    }

    // True while something still has to be drawn (or wiped).
    fun update(dt: Float): Boolean {
        val had = glows.isNotEmpty() || sparks.isNotEmpty()
        glows.forEach { it.age += dt }
        sparks.forEach { it.age += dt; it.x += it.dx * dt; it.y += it.dy * dt }
        glows.removeAll { it.age >= TAIL }
        sparks.removeAll { it.age >= SPARK }
        return had
    }

    fun DrawScope.draw(k: Float) {
        for (g in glows) {
            val left = (1f - g.age / TAIL).coerceIn(0f, 1f)
            val color = if (left > 0.5f) lerp(TONES[1], TONES[0], (left - 0.5f) * 2f) else lerp(TONES[2], TONES[1], left * 2f)
            val o = Offset(g.x, g.y) * k
            val r = (10f + 26f * left) * k
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.28f * left), Color.Transparent), o, r), r, o)
        }
        for (s in sparks) {
            val left = (1f - s.age / SPARK).coerceIn(0f, 1f)
            val twinkle = 0.35f + 0.65f * abs(sin(s.age * 14f + s.phase))
            val a = left * twinkle
            val o = Offset(s.x, s.y) * k
            val r = s.size * twinkle * k
            val color = TONES[s.tone]
            drawCircle(color.copy(alpha = a * 0.45f), r * 0.9f, o)
            // Four-point glint with a white core.
            for (arm in listOf(Offset(r * 1.6f, 0f), Offset(0f, r * 1.6f))) {
                drawLine(color.copy(alpha = a), o - arm, o + arm, 3f * k, StrokeCap.Round)
            }
            drawCircle(Color.White.copy(alpha = a), r * 0.35f, o)
        }
    }
}
