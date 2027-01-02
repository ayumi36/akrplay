package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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

private const val SWEEP = 290f

// A thick arc from a thin tail at 0 degrees to a round head at SWEEP degrees.
private fun cometPath(at: Offset, R: Float, width: Float): Path = Path().apply {
    val steps = 72
    fun half(f: Float) = width / 2f * (0.08f + 0.92f * kotlin.math.sqrt(f))
    for (i in 0..steps) {
        val f = i / steps.toFloat()
        val p = polar(at, R + half(f), f * SWEEP)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    val head = polar(at, R, SWEEP)
    for (i in 1 until 16) {
        val p = polar(head, width / 2f, SWEEP + i * 180f / 16f)
        lineTo(p.x, p.y)
    }
    for (i in steps downTo 0) {
        val f = i / steps.toFloat()
        val p = polar(at, R - half(f), f * SWEEP)
        lineTo(p.x, p.y)
    }
    close()
}

// Glow, body and bright core of one comet, turned by `turn` degrees.
private fun DrawScope.comet(at: Offset, R: Float, turn: Float, tail: Color, mid: Color, head: Color, core: Color) {
    fun fade(a: Color, b: Color, c: Color) = Brush.sweepGradient(
        0f to a.copy(alpha = 0f), 0.16f to a, 0.50f to b, 0.80f to c, 0.92f to c, 1f to a.copy(alpha = 0f),
        center = at,
    )
    rotate(turn, at) {
        val body = fade(tail, mid, head)
        drawPath(cometPath(at, R, R * 0.50f), body, alpha = 0.22f)
        drawPath(cometPath(at, R, R * 0.40f), body, alpha = 0.50f)
        drawPath(cometPath(at, R, R * 0.31f), body)
        drawPath(cometPath(at, R, R * 0.13f), fade(head, core, core))
    }
}

// A thick pink comet that sheds blossom petals from its tail.
private fun DrawScope.sakuraAura(at: Offset, R: Float, spin: Float) {
    comet(at, R, spin, Color(0xFFD62E74), Color(0xFFFF2D87), Color(0xFFFF6FAE), Color(0xFFFFF0F6))
    for (i in 0 until 4) {
        val flutter = wave(spin * 4f + i * 90f)
        val a = spin + 62f - i * 22f
        petalAt(polar(at, R * (1f + (0.05f + 0.025f * i) * flutter), a), R * (0.17f - 0.02f * i), a + 180f + 30f * flutter)
    }
    for (i in 0 until 4) {
        val shine = wave(spin * 5f + i * 97f).coerceAtLeast(0f)
        twinkle(polar(at, R * 1.2f, spin + i * 85f), R * 0.11f * shine, Color(0xFFFFC93C))
    }
}

// A thick comet of cool northern light.
private fun DrawScope.auroraAura(at: Offset, R: Float, spin: Float) {
    comet(at, R, spin, Color(0xFF8B4DFF), Color(0xFF2E8BFF), Color(0xFF00E5C0), Color(0xFFEFFFFC))
    for (i in 0 until 5) {
        val a = spin + 15f + i * 24f
        val shine = wave(spin * 6f + i * 72f).coerceAtLeast(0f)
        twinkle(polar(at, R * (1f + 0.17f * wave(i * 130f)), a), R * 0.13f * shine, Color.White)
    }
}
