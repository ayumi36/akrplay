package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

// Spinning rings around the striker ("powers"). R is the ring radius.
internal val CARROM_AURAS = listOf("core" to "Core", "flare" to "Flare", "none" to "Off")

internal fun DrawScope.carromAura(key: String, at: Offset, R: Float, spin: Float) {
    if (key == "core") coreAura(at, R, spin)
    if (key == "flare") flareAura(at, R, spin)
}

private fun DrawScope.arc(color: Color, at: Offset, R: Float, from: Float, sweep: Float, width: Float) {
    drawArc(color, from, sweep, false, at - Offset(R, R), Size(2 * R, 2 * R), style = Stroke(width, cap = StrokeCap.Butt))
}

private fun polar(at: Offset, r: Float, deg: Float): Offset {
    val t = Math.toRadians(deg.toDouble())
    return at + Offset(cos(t).toFloat() * r, sin(t).toFloat() * r)
}

// Soft halo: rings that get wider and fainter.
private fun DrawScope.halo(color: Color, at: Offset, R: Float) {
    for ((w, a) in listOf(0.52f to 0.08f, 0.40f to 0.12f, 0.29f to 0.18f)) {
        drawCircle(color.copy(alpha = a), R, at, style = Stroke(R * w))
    }
}

// Thick white plates edged in blue, with a second ring turning the other way.
private fun DrawScope.coreAura(at: Offset, R: Float, spin: Float) {
    halo(Color(0xFF12C4FF), at, R * 0.97f)
    rotate(spin, at) {
        for (i in 0 until 5) {
            val a = i * 72f
            arc(Color(0xFF0666D6), at, R, a, 60f, R * 0.20f)
            arc(Color(0xFF35D6FF), at, R * 1.005f, a + 1.5f, 57f, R * 0.15f)
            arc(Color.White, at, R * 1.015f, a + 5f, 50f, R * 0.085f)
            // Notch hanging inwards at the end of each plate.
            arc(Color(0xFF0666D6), at, R * 0.89f, a + 44f, 16f, R * 0.07f)
        }
    }
    rotate(-spin, at) {
        for (i in 0 until 4) {
            val a = i * 90f
            arc(Color(0xFF0A4FC4), at, R * 0.80f, a + 8f, 72f, R * 0.10f)
            arc(Color(0xFF1FA2FF), at, R * 0.80f, a + 11f, 66f, R * 0.055f)
            arc(Color(0xFFC9F6FF), at, R * 0.80f, a + 20f, 30f, R * 0.025f)
        }
    }
}

// A band along the ring from 0 to [sweep] degrees, thin at the tail and [width] thick at the head.
private fun crescent(at: Offset, R: Float, sweep: Float, width: Float): Path {
    val n = 60
    fun edge(i: Int, side: Float): Offset {
        val f = i / n.toFloat()
        return polar(at, R + side * width * (0.15f + 0.85f * f) / 2f, sweep * f)
    }
    return Path().apply {
        edge(0, 1f).let { moveTo(it.x, it.y) }
        for (i in 1..n) edge(i, 1f).let { lineTo(it.x, it.y) }
        for (i in n downTo 0) edge(i, -1f).let { lineTo(it.x, it.y) }
        close()
    }
}

// Orange comet ring with a round bright head and a burning tail.
private fun DrawScope.flareAura(at: Offset, R: Float, spin: Float) {
    // Twice the speed of Core, so the comet feels alive.
    rotate(spin * 2f, at) {
        val sweep = 300f
        fun fire(vararg stops: Pair<Float, Color>) = Brush.sweepGradient(*stops, center = at)
        val body = fire(
            0f to Color(0x00FF2A00), 0.18f to Color(0xFFFF3A00), 0.48f to Color(0xFFFF8000),
            0.80f to Color(0xFFFFC61A), 0.87f to Color(0xFFFFE45C), 1f to Color(0x00FF2A00),
        )
        drawPath(crescent(at, R, sweep, R * 0.52f), body, alpha = 0.16f)
        drawPath(crescent(at, R, sweep, R * 0.32f), body, alpha = 0.35f)
        drawPath(crescent(at, R, sweep, R * 0.19f), body)
        val hot = fire(
            0f to Color(0x00FFD000), 0.35f to Color(0x00FFD000), 0.65f to Color(0xFFFFE27A),
            0.83f to Color(0xFFFFFDE8), 1f to Color(0x00FFD000),
        )
        drawPath(crescent(at, R, sweep, R * 0.08f), hot)

        val head = polar(at, R, sweep)
        drawCircle(Color(0x55FFB000), R * 0.19f, head)
        drawCircle(Color(0xFFFFD83D), R * 0.095f, head)
        drawCircle(Color(0xFFFFFDE8), R * 0.055f, head)

        // Flame licks and sparks peeling off the tail.
        val flame = Brush.radialGradient(0.7f to Color(0xFFFFB000), 0.95f to Color(0xCCFF3D00), center = at, radius = R * 1.35f)
        for ((start, lift) in listOf(12f to 1.30f, 36f to 1.24f, 62f to 1.18f, 90f to 1.13f)) {
            val tongue = Path().apply {
                val a = polar(at, R * 0.99f, start + 30f)
                val tip = polar(at, R * lift, start - 12f)
                val b = polar(at, R * 0.94f, start + 8f)
                moveTo(a.x, a.y)
                polar(at, R * 1.17f, start + 12f).let { quadraticBezierTo(it.x, it.y, tip.x, tip.y) }
                polar(at, R * 1.02f, start).let { quadraticBezierTo(it.x, it.y, b.x, b.y) }
                close()
            }
            drawPath(tongue, flame)
        }
        for ((deg, d, s) in listOf(Triple(-14f, 1.16f, 0.030f), Triple(2f, 0.84f, 0.022f), Triple(20f, 1.33f, 0.018f))) {
            drawCircle(Color(0xFFFF7A00), R * s, polar(at, R * d, deg))
        }
    }
}
