package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAIL = 0.4f // seconds the V streak lasts
private const val SPARK = 1.4f // seconds a fleck lasts
private const val HALF = 34f // half width at the striker, its radius
private const val PUFF = 0.8f // seconds a cloud puff lasts

// How a fleck moves: stars glint, petals tumble, hearts sway, bubbles just float.
enum class CarromBit { STAR, PETAL, HEART, BUBBLE }

// art and bitArt are drawable names rendered by art/carrom_render.py. Each style has four tones.
class CarromTrailStyle(val key: String, val name: String, val art: String, val bitArt: String, val bit: CarromBit, val tones: List<Color>)

object CarromTrails {
    private fun style(key: String, name: String, art: String, bitArt: String, bit: CarromBit, vararg tones: Long) =
        CarromTrailStyle(key, name, art, bitArt, bit, tones.map { Color(it) })

    val all = listOf(
        style("galaxy", "Galaxy", "carrom_trail", "carrom_spark", CarromBit.STAR, 0xFF9B4DFF, 0xFF3D5CFF, 0xFF19C8FF, 0xFFE879FF),
        style("sakura", "Sakura", "carrom_trail_sakura", "carrom_bit_petal", CarromBit.PETAL, 0xFFFF6FB0, 0xFFFF9CCB, 0xFFFFD3E8, 0xFFF0468F),
        style("phoenix", "Phoenix", "carrom_trail_phoenix", "carrom_spark", CarromBit.STAR, 0xFFFFB200, 0xFFFF7A00, 0xFFF0300C, 0xFFFFE066),
        style("love", "Love", "carrom_trail_love", "carrom_bit_heart", CarromBit.HEART, 0xFFE0115F, 0xFFF52D7A, 0xFFFF7AB0, 0xFFC4004F),
        style("ocean", "Ocean", "carrom_trail_ocean", "carrom_bit_bubble", CarromBit.BUBBLE, 0xFF0A86D8, 0xFF12C8C8, 0xFFE8FFFF, 0xFF1F4FD8),
    )

    fun get(key: String) = all.firstOrNull { it.key == key } ?: all[0]
}

@Composable
internal fun carromImage(name: String): ImageBitmap? {
    val ctx = LocalContext.current
    val id = remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
    return if (id != 0) ImageBitmap.imageResource(id) else null
}

// One fleck: [flash] runs 0..1 with its blink, [left] is how much of its life remains.
private fun DrawScope.carromBit(style: CarromTrailStyle, image: ImageBitmap, at: Offset, size: Float, tone: Int, flash: Float, left: Float, turn: Float) {
    val color = style.tones[tone]
    val star = style.bit == CarromBit.STAR
    val side = (size * if (star) 2.5f + 8f * flash else 4.5f + 2f * flash).toInt()
    if (side < 1) return
    // A soft coloured glow that swells with each flash.
    val halo = size * (1.8f + 2.6f * flash)
    val strength = if (star) 1f else 0.5f
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = left * strength * (0.3f + 0.6f * flash)), color.copy(alpha = 0f)), at, halo), halo, at)
    val corner = IntOffset((at.x - side / 2f).toInt(), (at.y - side / 2f).toInt())
    val alpha = left * if (star) 0.25f + 0.75f * flash else 0.65f + 0.35f * flash
    rotate(turn, at) {
        drawImage(image, dstOffset = corner, dstSize = IntSize(side, side), alpha = alpha, colorFilter = ColorFilter.tint(color))
    }
    if (!star) return
    // A smaller white star inside the tinted one makes it glint, white-hot at the peak.
    val inner = side * 11 / 20
    if (inner > 0) drawImage(image, dstOffset = IntOffset((at.x - inner / 2f).toInt(), (at.y - inner / 2f).toInt()), dstSize = IntSize(inner, inner), alpha = left * (0.2f + 0.8f * flash))
    drawCircle(Color.White.copy(alpha = left * flash), size * 0.4f, at)
}

private class Point(val x: Float, val y: Float) { var age = 0f }
private class Fleck(var x: Float, var y: Float, val dx: Float, val dy: Float, val size: Float, val tone: Int) { var age = 0f; val phase = Random.nextFloat() * 6.28f }

private class Puff(val x: Float, val y: Float, val size: Float, val tone: Int) { var age = 0f }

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
        // Turning straight back would fold the ribbon over itself: it pokes out ahead of the
        // striker with a hard vertical edge. Start a fresh tail from the turning point instead.
        if (points.size > 1) {
            val a = points[points.size - 2]
            val b = points[points.size - 1]
            val px = b.x - a.x
            val py = b.y - a.y
            if (px * (at.x - from.x) + py * (at.y - from.y) < -0.8f * hypot(px, py) * d) points.clear()
        }
        if (points.isEmpty()) points += Point(from.x, from.y)
        points += Point(at.x, at.y)
        travelled += d
        gap += d
        while (gap > 30f) {
            gap -= 30f
            // Spaced back along this step, so a fast shot doesn't stack them in one spot.
            val back = (gap / d).coerceAtMost(1f)
            fun j() = (Random.nextFloat() - 0.5f) * 36f
            puffs += Puff(at.x + (from.x - at.x) * back + j(), at.y + (from.y - at.y) * back + j(), 24f + Random.nextFloat() * 24f, Random.nextInt(4))
        }
        while (travelled > 9f) {
            travelled -= 9f
            fun r(s: Float) = (Random.nextFloat() - 0.5f) * s
            // Mostly small flecks, now and then a big one.
            val big = Random.nextFloat()
            flecks += Fleck(at.x + r(76f), at.y + r(76f), r(60f), r(60f), 3f + big * big * big * 9f, Random.nextInt(4))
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

    fun DrawScope.draw(k: Float, style: CarromTrailStyle, art: ImageBitmap?, bit: ImageBitmap?) {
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
            val c = style.tones[p.tone]
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f * show), c.copy(alpha = 0.3f * show), c.copy(alpha = 0f)), at, radius), radius, at)
        }
        if (points.size > 1) {
            // Fades out as a whole once the striker stops.
            val fresh = (1f - points.last().age / TAIL).coerceIn(0f, 1f)
            if (art != null) {
                textured(k, art, fresh)
            } else {
                ribbon(k, HALF * 0.9f, style.tones[0].copy(alpha = 0.6f * fresh))
                ribbon(k, HALF * 0.35f, Color.White.copy(alpha = 0.75f * fresh))
            }
        }
        for (f in flecks) {
            val left = (1f - f.age / SPARK).coerceIn(0f, 1f) * clear(f.x, f.y)
            if (left <= 0f) continue
            val at = Offset(f.x, f.y) * k
            // Fine glitter drifting outwards around each fleck.
            for (n in 0..2) {
                val a = f.phase + n * 2.1f + f.age * (1.5f + n)
                val reach = f.size * (1.6f + n * 0.9f + f.age * 3f) * k
                val dot = at + Offset(cos(a), sin(a)) * reach
                val twinkle = 0.5f + 0.5f * sin(f.age * 20f + f.phase * 3f + n * 2f)
                drawCircle(style.tones[(f.tone + n) % 4].copy(alpha = left * (0.35f + 0.65f * twinkle)), (1.2f + 1.4f * twinkle) * k, dot)
                drawCircle(Color.White.copy(alpha = left * twinkle), 0.9f * k, dot)
            }
            // Every fleck has its own speed, so they never blink together.
            val wave = 0.5f + 0.5f * sin(f.age * (14f + f.phase * 2.5f) + f.phase)
            val flash = wave * wave * wave * wave
            if (bit == null) {
                drawCircle(style.tones[f.tone].copy(alpha = left * flash), f.size * k, at)
                continue
            }
            val turn = when (style.bit) {
                CarromBit.PETAL -> f.phase * 57f + f.age * 220f
                CarromBit.HEART -> sin(f.age * 6f + f.phase) * 22f
                else -> 0f
            }
            carromBit(style, bit, at, f.size * (0.4f + 0.6f * left) * k, f.tone, flash, left, turn)
        }
    }
}

// A still picture of one trail behind the chosen striker, used by the dialog and the appearance page.
@Composable
internal fun CarromTrailSwatch(style: CarromTrailStyle, modifier: Modifier, radius: Float = 0.28f) {
    val board = CarromThemes.get(Store.carromBoard)
    val striker = carromImage(CarromStrikers.art(Store.carromStrikerKey))
    val art = carromImage(style.art)
    val bit = carromImage(style.bitArt)
    Canvas(modifier.background(board.woodLight)) {
        val r = size.height * radius
        val head = Offset(size.width - r * 1.6f, size.height / 2)
        if (art != null) drawImage(art, dstOffset = IntOffset(0, (head.y - r * 1.9f).toInt()), dstSize = IntSize(head.x.toInt(), (r * 3.8f).toInt()))
        if (bit != null) for (i in 0..6) {
            val at = Offset(head.x * (0.25f + i * 0.1f), head.y + r * if (i % 2 == 0) -0.9f else 0.9f)
            carromBit(style, bit, at, r * 0.28f, i % 4, 0.4f, 1f, if (style.bit == CarromBit.PETAL) i * 50f else 0f)
        }
        carromStriker(head, r, striker, 0f)
    }
}

@Composable
fun CarromTrailPicker(onDismiss: () -> Unit) {
    val pal = LocalPal.current
    AppDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("Trails", color = pal.fg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CarromTrails.all.forEach { style ->
                    val on = Store.carromTrail == style.key
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(2.dp, if (on) pal.fg else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { Store.changeCarromTrail(style.key) }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(style.name, Modifier.width(68.dp), color = pal.fg, fontSize = 13.sp, maxLines = 1)
                        CarromTrailSwatch(style, Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(8.dp)))
                    }
                }
            }
        },
        confirmButton = { AppButton("Done", onClick = onDismiss) },
        dismissButton = {},
    )
}
