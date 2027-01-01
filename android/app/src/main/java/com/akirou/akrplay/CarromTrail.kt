package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.hypot
import kotlin.random.Random

private const val TAIL = 0.4f // seconds the V streak lasts
private const val SPARK = 1.4f // seconds a fleck lasts
private const val HALF = 34f // half width at the striker, its radius
private const val PUFF = 0.8f // seconds a cloud puff lasts

private class Point(val x: Float, val y: Float) { var age = 0f }
private class Fleck(var x: Float, var y: Float, val dx: Float, val dy: Float, val size: Float, val tone: Int) { var age = 0f; val phase = Random.nextFloat() * 6.28f }

private class Puff(val x: Float, val y: Float, val size: Float, val tone: Int) { var age = 0f }

private val VIOLET = Color(0xFF9B4DFF)
private val BLUE = Color(0xFF3D5CFF)
private val TONES = listOf(VIOLET, BLUE, Color(0xFF19C8FF), Color(0xFFE879FF))

// The striker's V-shaped trail, in board units.
class CarromTrail {
    private val points = ArrayList<Point>() // oldest first
    private val flecks = ArrayList<Fleck>()
    private val puffs = ArrayList<Puff>()
    private var gap = 0f
    private var last: Offset? = null
    private var travelled = 0f

    val active get() = points.isNotEmpty() || flecks.isNotEmpty() || puffs.isNotEmpty()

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
        gap += d
        while (gap > 30f) {
            gap -= 30f
            // Spaced back along this step, so a fast shot doesn't stack them in one spot.
            val back = (gap / d).coerceAtMost(1f)
            fun j() = (Random.nextFloat() - 0.5f) * 36f
            puffs += Puff(at.x + (from.x - at.x) * back + j(), at.y + (from.y - at.y) * back + j(), 24f + Random.nextFloat() * 24f, Random.nextInt(TONES.size))
        }
        while (travelled > 12f) {
            travelled -= 12f
            fun r(s: Float) = (Random.nextFloat() - 0.5f) * s
            flecks += Fleck(at.x + r(76f), at.y + r(76f), r(60f), r(60f), 3f + Random.nextFloat() * 6f, Random.nextInt(TONES.size))
        }
    }

    // True while something still has to be drawn (or wiped).
    fun update(dt: Float): Boolean {
        val had = active
        points.forEach { it.age += dt }
        flecks.forEach { it.age += dt; it.x += it.dx * dt; it.y += it.dy * dt }
        puffs.forEach { it.age += dt }
        puffs.removeAll { it.age >= PUFF }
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

    // Bends the rendered texture (tail left, striker end right) along the path, rail bounces included.
    private fun DrawScope.textured(k: Float, art: ImageBitmap, alpha: Float) {
        val dist = FloatArray(points.size)
        for (i in 1 until points.size) dist[i] = dist[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        val total = dist[points.size - 1]
        if (total <= 0f) return
        val cols = 32
        val verts = FloatArray((cols + 1) * 4)
        var i = 1
        for (c in 0..cols) {
            val s = total * c / cols
            while (i < points.size - 1 && dist[i] < s) i++
            val a = points[i - 1]
            val b = points[i]
            val len = (dist[i] - dist[i - 1]).coerceAtLeast(0.001f)
            val t = ((s - dist[i - 1]) / len).coerceAtLeast(0f)
            val x = a.x + (b.x - a.x) * t
            val y = a.y + (b.y - a.y) * t
            val sx = -(b.y - a.y) / len * HALF * 1.9f
            val sy = (b.x - a.x) / len * HALF * 1.9f
            val top = c * 2
            val bottom = (cols + 1 + c) * 2
            verts[top] = (x - sx) * k
            verts[top + 1] = (y - sy) * k
            verts[bottom] = (x + sx) * k
            verts[bottom + 1] = (y + sy) * k
        }
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        paint.alpha = (alpha * 255).toInt()
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(art.asAndroidBitmap(), cols, 1, verts, 0, null, 0, paint) }
    }

    fun DrawScope.draw(k: Float, art: ImageBitmap?, spark: ImageBitmap?) {
        // Nothing glows around the striker itself, clouds and stars only show back along the tail.
        val head = last
        fun clear(x: Float, y: Float) = if (head == null) 1f else ((hypot(x - head.x, y - head.y) - 50f) / 40f).coerceIn(0f, 1f)
        // Clouds sit under the streak, swelling as they fade.
        for (p in puffs) {
            val t = (p.age / PUFF).coerceIn(0f, 1f)
            val at = Offset(p.x, p.y) * k
            val radius = p.size * (0.7f + 0.8f * t) * k
            val show = (1f - t) * clear(p.x, p.y)
            if (radius <= 0f || show <= 0f) continue
            val c = TONES[p.tone]
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f * show), c.copy(alpha = 0.3f * show), c.copy(alpha = 0f)), at, radius), radius, at)
        }
        if (points.size > 1) {
            // Fades out as a whole once the striker stops.
            val fresh = (1f - points.last().age / TAIL).coerceIn(0f, 1f)
            if (art != null) {
                textured(k, art, fresh)
            } else {
                ribbon(k, HALF * 1.2f, BLUE.copy(alpha = 0.28f * fresh))
                ribbon(k, HALF * 0.9f, VIOLET.copy(alpha = 0.6f * fresh))
                ribbon(k, HALF * 0.35f, Color.White.copy(alpha = 0.75f * fresh))
            }
        }
        for (f in flecks) {
            val left = (1f - f.age / SPARK).coerceIn(0f, 1f) * clear(f.x, f.y)
            if (left <= 0f) continue
            val at = Offset(f.x, f.y) * k
            // Each sparkle flashes at its own moment.
            // Every star has its own speed, so they never blink together.
            val wave = 0.5f + 0.5f * sin(f.age * (14f + f.phase * 2.5f) + f.phase)
            val twinkle = wave * wave * wave * wave // sharp bright flashes
            if (spark == null) {
                drawCircle(TONES[f.tone].copy(alpha = left * twinkle), f.size * k, at)
                continue
            }
            val side = (f.size * (2.5f + 8f * twinkle) * (0.4f + 0.6f * left) * k).toInt()
            if (side < 1) continue
            // A soft coloured glow that swells with each flash.
            val halo = f.size * (1.8f + 2.6f * twinkle) * k
            val tone = TONES[f.tone]
            drawCircle(Brush.radialGradient(listOf(tone.copy(alpha = left * (0.3f + 0.6f * twinkle)), tone.copy(alpha = 0f)), at, halo), halo, at)
            val corner = IntOffset((at.x - side / 2f).toInt(), (at.y - side / 2f).toInt())
            drawImage(spark, dstOffset = corner, dstSize = IntSize(side, side), alpha = left * (0.25f + 0.75f * twinkle), colorFilter = ColorFilter.tint(TONES[f.tone]))
            // A smaller white star inside the tinted one makes it glint.
            val inner = side * 11 / 20
            if (inner > 0) drawImage(spark, dstOffset = IntOffset((at.x - inner / 2f).toInt(), (at.y - inner / 2f).toInt()), dstSize = IntSize(inner, inner), alpha = left * (0.2f + 0.8f * twinkle))
            // White-hot centre at the peak of the flash.
            drawCircle(Color.White.copy(alpha = left * twinkle), f.size * 0.4f * k, at)
        }
    }
}
