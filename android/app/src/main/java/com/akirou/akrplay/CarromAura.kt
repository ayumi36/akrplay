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

// Moving rings around the striker. R is the ring radius, spin runs 0..360 and repeats.
internal val CARROM_AURAS = listOf("sakura" to "Sakura", "aurora" to "Aurora", "none" to "Off")

// Any other saved key (an older aura) shows Sakura.
internal fun DrawScope.carromAura(key: String, at: Offset, R: Float, spin: Float) {
    when (key) {
        "none" -> {}
        "aurora" -> auroraAura(at, R, spin)
        else -> sakuraAura(at, R, spin)
    }
}

private fun polar(at: Offset, r: Float, deg: Float): Offset {
    val t = Math.toRadians(deg.toDouble())
    return at + Offset(cos(t).toFloat() * r, sin(t).toFloat() * r)
}

private fun wave(deg: Float) = sin(Math.toRadians(deg.toDouble())).toFloat()

// A four-point sparkle.
private fun DrawScope.twinkle(c: Offset, s: Float, color: Color) {
    if (s <= 0f) return
    val p = Path().apply {
        moveTo(c.x, c.y - s)
        quadraticBezierTo(c.x, c.y, c.x + s, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y + s)
        quadraticBezierTo(c.x, c.y, c.x - s, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y - s)
        close()
    }
    drawCircle(color.copy(alpha = 0.30f), s * 0.75f, c)
    drawPath(p, color)
}

// A notched blossom petal, tip pointing up before it is turned.
private fun DrawScope.petalAt(c: Offset, s: Float, turn: Float) {
    val p = Path().apply {
        moveTo(c.x, c.y + s)
        cubicTo(c.x - s, c.y + s * 0.4f, c.x - s * 0.85f, c.y - s * 0.9f, c.x - s * 0.25f, c.y - s)
        lineTo(c.x, c.y - s * 0.65f)
        lineTo(c.x + s * 0.25f, c.y - s)
        cubicTo(c.x + s * 0.85f, c.y - s * 0.9f, c.x + s, c.y + s * 0.4f, c.x, c.y + s)
        close()
    }
    rotate(turn, c) {
        drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFE3EE), Color(0xFFFF6FA5), Color(0xFFD62E74)), c.y - s, c.y + s))
        drawPath(p, Color(0xFFB81E63), style = Stroke(s * 0.09f))
    }
}

// Blossom petals circling the striker, each leaving a fading pink breeze.
private fun DrawScope.sakuraAura(at: Offset, R: Float, spin: Float) {
    for ((w, a) in listOf(0.40f to 0.07f, 0.24f to 0.10f)) {
        drawCircle(Color(0xFFFF4F93).copy(alpha = a), R, at, style = Stroke(R * w))
    }
    for (i in 0 until 5) {
        val a = spin + i * 72f
        // Breeze behind the petal, thinner and fainter further back.
        for (j in 1..8) {
            val f = 1f - j / 9f
            drawArc(
                Color(0xFFE8488A).copy(alpha = 0.75f * f), a - j * 6f, 6.4f, false,
                at - Offset(R, R), Size(2 * R, 2 * R), style = Stroke(R * 0.09f * f, cap = StrokeCap.Round),
            )
        }
        // Each petal breathes in and out and flutters as it flies.
        val flutter = wave(spin * 4f + i * 72f)
        petalAt(polar(at, R * (1f + 0.04f * flutter), a), R * (0.18f + 0.015f * flutter), a + 180f + 22f * flutter)
    }
    for (i in 0 until 5) {
        val shine = wave(spin * 5f + i * 144f).coerceAtLeast(0f)
        twinkle(polar(at, R * 1.17f, i * 72f + 36f - spin), R * 0.11f * shine, Color(0xFFFFC93C))
    }
}

// Two ribbons of light weaving through each other.
private fun DrawScope.auroraAura(at: Offset, R: Float, spin: Float) {
    fun ribbon(phase: Float, turn: Float): Path = Path().apply {
        for (i in 0..120) {
            val d = i * 3f
            val p = polar(at, R * (1f + 0.085f * wave(d * 3f + phase)), d + turn)
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    val cool = Brush.sweepGradient(listOf(Color(0xFF00D9B0), Color(0xFF2E8BFF), Color(0xFF8B4DFF), Color(0xFF00D9B0)), center = at)
    val warm = Brush.sweepGradient(listOf(Color(0xFFB34DFF), Color(0xFFFF4FA3), Color(0xFF2EC5FF), Color(0xFFB34DFF)), center = at)
    for ((path, brush) in listOf(ribbon(spin * 3f, spin) to cool, ribbon(180f - spin * 3f, -spin) to warm)) {
        drawPath(path, brush, alpha = 0.14f, style = Stroke(R * 0.30f))
        drawPath(path, brush, alpha = 0.35f, style = Stroke(R * 0.16f))
        drawPath(path, brush, style = Stroke(R * 0.07f))
        drawPath(path, Color.White, alpha = 0.65f, style = Stroke(R * 0.018f))
    }
    for (i in 0 until 3) {
        val a = spin * 2f + i * 120f
        twinkle(polar(at, R, a), R * (0.17f + 0.04f * wave(spin * 6f + i * 120f)), Color.White)
    }
}
