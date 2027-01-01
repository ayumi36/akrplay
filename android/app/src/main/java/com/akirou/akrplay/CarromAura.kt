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

// Blue segmented ring with white plates.
private fun DrawScope.coreAura(at: Offset, R: Float, spin: Float) {
    drawCircle(Color(0x3322B8FF), R, at, style = Stroke(R * 0.34f))
    drawCircle(Color(0x6622C8FF), R, at, style = Stroke(R * 0.22f))
    rotate(spin, at) {
        for (i in 0 until 6) {
            val a = i * 60f
            arc(Color(0xFF0A8CF0), at, R, a + 4f, 52f, R * 0.14f)
            arc(Color.White, at, R * 1.02f, a + 10f, 34f, R * 0.09f)
        }
    }
    // Inner ticks turn the other way.
    rotate(-spin, at) {
        for (i in 0 until 4) arc(Color(0xFF5FE0FF), at, R * 0.84f, i * 90f + 20f, 40f, R * 0.05f)
    }
}

// Orange comet ring with a bright head and a burning tail.
private fun DrawScope.flareAura(at: Offset, R: Float, spin: Float) {
    rotate(spin, at) {
        // Built from short arcs so the ring grows thicker and brighter towards the head.
        val n = 30
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val a = i * 10f
            val c = if (f < 0.5f) Color(0xFFFF4A00) else if (f < 0.8f) Color(0xFFFF8A00) else Color(0xFFFFC21A)
            arc(c.copy(alpha = 0.15f + 0.2f * f), at, R, a, 11f, R * (0.16f + 0.2f * f))
            arc(c.copy(alpha = 0.35f + 0.65f * f), at, R, a, 11f, R * (0.05f + 0.1f * f))
            if (f > 0.55f) arc(Color(0xFFFFF3B0).copy(alpha = f), at, R, a, 11f, R * 0.05f * f)
        }
        val head = Math.toRadians(300.0)
        drawCircle(Color(0xFFFFF3B0), R * 0.08f, at + Offset(cos(head).toFloat() * R, sin(head).toFloat() * R))
        // Flame tongues on the tail.
        for ((start, lift) in listOf(5f to 1.3f, 30f to 1.22f, 58f to 1.16f)) {
            fun p(deg: Float, d: Float): Offset {
                val t = Math.toRadians(deg.toDouble())
                return at + Offset(cos(t).toFloat() * R * d, sin(t).toFloat() * R * d)
            }
            val tongue = Path().apply {
                val a = p(start + 28f, 0.98f)
                val tip = p(start - 8f, lift)
                val b = p(start + 10f, 0.93f)
                moveTo(a.x, a.y)
                p(start + 12f, 1.16f).let { quadraticBezierTo(it.x, it.y, tip.x, tip.y) }
                p(start, 1.02f).let { quadraticBezierTo(it.x, it.y, b.x, b.y) }
                close()
            }
            drawPath(tongue, Brush.radialGradient(listOf(Color(0xFFFFB000), Color(0xCCFF3D00)), at, R * 1.3f))
        }
    }
}
