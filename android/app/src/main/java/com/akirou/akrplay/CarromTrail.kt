package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.hypot
import kotlin.random.Random

private const val TAIL = 0.4f // seconds the V streak lasts
private const val SPARK = 0.8f // seconds a fleck lasts
private const val HALF = 34f // half width at the striker, its radius

private class Point(val x: Float, val y: Float) { var age = 0f }
private class Fleck(var x: Float, var y: Float, val dx: Float, val dy: Float, val size: Float, val tone: Int) { var age = 0f }

private val PINK = Color(0xFFFF4FB8)
private val PURPLE = Color(0xFF9B5CFF)
private val TONES = listOf(PINK, PURPLE, Color(0xFFE0479A))

// The striker's V-shaped trail, in board units.
class CarromTrail {
    private val points = ArrayList<Point>() // oldest first
    private val flecks = ArrayList<Fleck>()
    private var last: Offset? = null
    private var travelled = 0f

    val active get() = points.isNotEmpty() || flecks.isNotEmpty()

    // Call every frame with where the striker is drawn, or null when it is off the board.
    fun feed(at: Offset?) {
        val from = last
        last = at
        if (at == null || from == null) return
        val d = hypot(at.x - from.x, at.y - from.y)
        if (d > 320f) { points.clear(); return } // a jump, not a slide
        if (d < 1.5f) return
        if (points.isEmpty()) points += Point(from.x, from.y)
        points += Point(at.x, at.y)
        travelled += d
        while (travelled > 16f) {
            travelled -= 16f
            fun r(s: Float) = (Random.nextFloat() - 0.5f) * s
            flecks += Fleck(at.x + r(76f), at.y + r(76f), r(60f), r(60f), 3f + Random.nextFloat() * 6f, Random.nextInt(TONES.size))
        }
    }

    // True while something still has to be drawn (or wiped).
    fun update(dt: Float): Boolean {
        val had = active
        points.forEach { it.age += dt }
        flecks.forEach { it.age += dt; it.x += it.dx * dt; it.y += it.dy * dt }
        points.removeAll { it.age >= TAIL }
        flecks.removeAll { it.age >= SPARK }
        return had
    }

    // A ribbon that is [width] wide at the striker and narrows to a point at the tail.
    private fun DrawScope.ribbon(k: Float, width: Float, color: Color) {
        val n = points.size
        val left = ArrayList<Offset>(n)
        val right = ArrayList<Offset>(n)
        for (i in 0 until n) {
            val a = points[(i - 1).coerceAtLeast(0)]
            val b = points[(i + 1).coerceAtMost(n - 1)]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(0.001f)
            // The oldest point is always the sharp tip.
            val w = if (i == 0) 0f else width * (1f - points[i].age / TAIL).coerceIn(0f, 1f)
            val side = Offset(-dy / len * w, dx / len * w)
            val o = Offset(points[i].x, points[i].y)
            left += (o + side) * k
            right += (o - side) * k
        }
        val path = Path().apply {
            moveTo(left[0].x, left[0].y)
            for (p in left) lineTo(p.x, p.y)
            for (i in n - 1 downTo 0) lineTo(right[i].x, right[i].y)
            close()
        }
        val head = Offset(points[n - 1].x, points[n - 1].y) * k
        val tail = Offset(points[0].x, points[0].y) * k
        drawPath(path, Brush.linearGradient(listOf(color, color.copy(alpha = 0f)), head, tail))
    }

    fun DrawScope.draw(k: Float) {
        if (points.size > 1) {
            // Fades out as a whole once the striker stops.
            val fresh = (1f - points.last().age / TAIL).coerceIn(0f, 1f)
            ribbon(k, HALF * 1.2f, PURPLE.copy(alpha = 0.28f * fresh))
            ribbon(k, HALF * 0.9f, PINK.copy(alpha = 0.6f * fresh))
            ribbon(k, HALF * 0.35f, Color.White.copy(alpha = 0.75f * fresh))
        }
        for (f in flecks) {
            val left = (1f - f.age / SPARK).coerceIn(0f, 1f)
            drawCircle(TONES[f.tone].copy(alpha = 0.75f * left), f.size * (0.4f + 0.6f * left) * k, Offset(f.x, f.y) * k)
        }
    }
}
