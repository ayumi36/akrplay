package com.akirou.akrplay

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

// Colours of each board. [woodLight] and [wood] are the two ends of the playing surface.
internal fun carromPalette(b: BoardTheme): CarromTheme {
    val hue = when (b.key) {
        "glass" -> b.accent
        "wood" -> b.frameTop
        else -> b.dark
    }
    fun theme(light: Long, deep: Long, line: Long, rim: Long, rimDark: Long, corner: Long) = CarromTheme(
        b.key, b.label, Color(deep), Color(light), Color(line), Color(line), Color(rim), Color(rimDark), Color(corner),
        bg = lerp(hue, Color.Black, 0.72f), bgGlow = lerp(hue, Color.Black, 0.3f), edgeShade = true,
    )
    return when (b.key) {
        "wood" -> theme(0xFFF0D4AE, 0xFFE6C59A, 0xFF8A5C3E, 0xFFA47656, 0xFF704C36, 0xFFEEC87E)
        "lagoon" -> theme(0xFFD8F4F0, 0xFFA6D8E4, 0xFF34728C, 0xFF70AEC4, 0xFF427A9C, 0xFFA0E8DC)
        "slate" -> theme(0xFFE7ECF4, 0xFFCCD7E5, 0xFF566C8C, 0xFF869CBA, 0xFF586A88, 0xFFBCD6F6)
        "graphite" -> theme(0xFF50526A, 0xFF34364C, 0xFFE8CC92, 0xFF484860, 0xFF262638, 0xFFE8CC92)
        "emerald" -> theme(0xFFF8F8F1, 0xFFE5EEE6, 0xFF54866C, 0xFF68987E, 0xFF3E6450, 0xFFE0C47C)
        "blossom" -> theme(0xFFFFF1F5, 0xFFFADBE7, 0xFFB65C82, 0xFFD080A2, 0xFFA05478, 0xFFFFD6A0)
        // The Default board follows the accent.
        else -> CarromTheme(
            b.key, b.label,
            wood = lerp(hue, Color.White, 0.7f), woodLight = lerp(hue, Color.White, 0.92f),
            line = lerp(hue, Color.Black, 0.18f), spot = lerp(hue, Color.Black, 0.18f),
            rim = lerp(hue, Color.White, 0.1f), rimDark = lerp(hue, Color.Black, 0.2f), corner = lerp(hue, Color.White, 0.93f),
            bg = lerp(hue, Color.Black, 0.72f), bgGlow = lerp(hue, Color.Black, 0.3f), edgeShade = true,
        )
    }
}

private const val TEX = 512

private fun hash(x: Int, y: Int): Float {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

// Smooth value noise, 0..1, one cell per [cell] board units.
private fun noise(x: Float, y: Float, cell: Float): Float {
    val fx = x / cell
    val fy = y / cell
    val ix = floor(fx).toInt()
    val iy = floor(fy).toInt()
    var u = fx - ix
    var v = fy - iy
    u = u * u * (3 - 2 * u)
    v = v * v * (3 - 2 * v)
    val top = hash(ix, iy) + (hash(ix + 1, iy) - hash(ix, iy)) * u
    val bottom = hash(ix, iy + 1) + (hash(ix + 1, iy + 1) - hash(ix, iy + 1)) * u
    return top + (bottom - top) * v
}

private fun tint(rgb: Int, a: Float) = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or rgb

private fun texel(key: String, x: Float, y: Float): Int = when (key) {
    "wood" -> {
        // Long grain lines that wander a little, with fine streaks between them.
        val warp = noise(x, y, 230f) * 20f + noise(x, y, 75f) * 3f
        val ring = sin(x / 11f + warp) * 0.5f + 0.5f
        val streak = noise(x, y / 16f, 4f) - 0.5f
        tint(0x96602F, ring * ring * ring * 0.26f + streak * 0.14f)
    }
    "lagoon" -> {
        val u = x + (noise(x, y, 160f) - 0.5f) * 150f
        val v = y + (noise(x + 700f, y + 300f, 160f) - 0.5f) * 150f
        val c = abs(sin(u / 55f) + sin(v / 62f) + sin((u + v) / 80f))
        tint(0xFFFFFF, exp(-c * 6f) * 0.4f)
    }
    "slate", "graphite" -> {
        val m = noise(x, y, 170f) - 0.5f + (hash((x / 2f).toInt(), (y / 2f).toInt()) - 0.5f) * 0.4f
        tint(if (m > 0f) 0xFFFFFF else 0x1E2638, abs(m) * 0.3f)
    }
    "emerald" -> {
        val warp = noise(x, y, 200f) * 6f + noise(x, y, 70f) * 1.4f
        val green = exp(-abs(sin((x * 0.8f + y * 0.5f) / 170f + warp)) * 26f) * 0.5f
        val gold = exp(-abs(sin((x * 0.8f + y * 0.5f) / 110f + warp * 1.3f + 2f)) * 34f) * 0.4f
        if (green > gold) tint(0x78A58C, green) else tint(0xC8AF73, gold)
    }
    "blossom" -> {
        val m = hash((x / 2f).toInt(), (y / 2f).toInt()) - 0.5f
        tint(if (m > 0f) 0xFFFFFF else 0xC8648C, abs(m) * 0.15f)
    }
    else -> 0
}

private val textures = HashMap<String, ImageBitmap>()

private fun texture(key: String) = textures.getOrPut(key) {
    val px = IntArray(TEX * TEX) { i -> texel(key, (i % TEX) * 1000f / TEX, (i / TEX) * 1000f / TEX) }
    Bitmap.createBitmap(px, TEX, TEX, Bitmap.Config.ARGB_8888).asImageBitmap()
}

internal fun carromTexture(key: String): ImageBitmap? =
    if (key in listOf("wood", "lagoon", "slate", "graphite", "emerald", "blossom")) texture(key) else null

// A pointed petal around [c], from [from] to [tip] units above it, [w] wide.
private fun petal(c: Offset, from: Float, tip: Float, w: Float) = Path().apply {
    val m = tip - from
    moveTo(c.x, c.y - from)
    cubicTo(c.x + w, c.y - from - m * 0.3f, c.x + w * 0.8f, c.y - from - m * 0.8f, c.x, c.y - tip)
    cubicTo(c.x - w * 0.8f, c.y - from - m * 0.8f, c.x - w, c.y - from - m * 0.3f, c.x, c.y - from)
}

private fun DrawScope.blossomFlower(c: Offset, r: Float, n: Int, fill: Color, ink: Color) {
    for (i in 0 until n) rotate(i * 360f / n, c) {
        val p = petal(c, r * 0.12f, r, r * 0.55f)
        drawPath(p, fill)
        drawPath(p, ink, style = Stroke(2.5f))
    }
    drawCircle(Color(0xFFBE466E), r * 0.17f, c)
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val s = r * 0.22f
    drawPath(
        Path().apply {
            moveTo(c.x, c.y - r)
            quadraticBezierTo(c.x + s, c.y - s, c.x + r, c.y)
            quadraticBezierTo(c.x + s, c.y + s, c.x, c.y + r)
            quadraticBezierTo(c.x - s, c.y + s, c.x - r, c.y)
            quadraticBezierTo(c.x - s, c.y - s, c.x, c.y - r)
        },
        color,
    )
}

// One small scene per board, in two opposite quarters. Classic Wood, Slate and Emerald stay plain.
internal fun DrawScope.carromAccent(k: Float, t: CarromTheme) = scale(k, k, pivot = Offset.Zero) {
    when (t.key) {
        "glass" -> for ((x, y, r) in listOf(
            Triple(285f, 300f, 34f), Triple(330f, 262f, 15f), Triple(262f, 352f, 9f),
            Triple(715f, 700f, 34f), Triple(670f, 738f, 15f), Triple(738f, 648f, 9f),
        )) {
            drawCircle(Color(0x70FFFFFF), r, Offset(x, y))
            drawCircle(Color.White, r, Offset(x, y), style = Stroke(3f))
            drawCircle(Color.White, r * 0.16f, Offset(x - r * 0.38f, y - r * 0.38f))
        }
        "lagoon" -> {
            for ((c, a) in listOf(Offset(290f, 705f) to 50f, Offset(710f, 295f) to 230f)) rotate(a, c) {
                drawPath(petal(c, -45f, 48f, 25f), Color(0xEBF89473))
                rotate(180f, c) { drawPath(petal(c, 36f, 80f, 24f), Color(0xD2F89473)) }
                drawCircle(Color(0xFFFFF4EC), 11f, Offset(c.x, c.y - 14f))
            }
            for ((c, r) in listOf(Offset(290f, 295f) to 40f, Offset(322f, 335f) to 23f, Offset(710f, 708f) to 40f, Offset(672f, 742f) to 23f)) {
                drawArc(Color(0xE67ABC98), 30f, 310f, true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
            }
            blossomFlower(Offset(290f, 295f), 25f, 8, Color(0xFFFFD2E1), Color(0xFFBE6991))
        }
        "graphite" -> {
            for (c in listOf(Offset(290f, 300f), Offset(710f, 700f))) {
                val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, 34f)) }
                val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(16f, -12f), 31f)) }
                drawPath(Path.combine(PathOperation.Difference, full, bite), t.line)
            }
            for ((x, y, r) in listOf(
                Triple(345f, 262f, 11f), Triple(262f, 365f, 7f), Triple(700f, 300f, 13f), Triple(738f, 345f, 7f),
                Triple(292f, 700f, 13f), Triple(255f, 660f, 7f), Triple(662f, 742f, 11f), Triple(745f, 645f, 7f),
            )) sparkle(Offset(x, y), r, t.line)
        }
        "blossom" -> for (turn in listOf(0f, 180f)) rotate(turn, Offset(500f, 500f)) {
            drawPath(
                Path().apply { moveTo(718f, 232f); cubicTo(700f, 300f, 760f, 300f, 765f, 372f) },
                Color(0xC8966469), style = Stroke(5f, cap = StrokeCap.Round),
            )
            for ((x, y, r) in listOf(Triple(718f, 240f, 34f), Triple(728f, 300f, 19f), Triple(763f, 368f, 26f), Triple(672f, 262f, 17f))) {
                blossomFlower(Offset(x, y), r, 5, Color(0xFFFFBAD2), Color(0xFFC8648C))
            }
        }
    }
}
