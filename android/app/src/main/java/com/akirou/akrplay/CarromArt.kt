package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class CarromTheme(
    val key: String, val name: String,
    val wood: Color, val woodLight: Color,
    val line: Color, val spot: Color,
    val rim: Color, val rimDark: Color, val corner: Color,
    val bg: Color, val bgGlow: Color,
)

private fun theme(key: String, name: String, vararg c: Long) = CarromTheme(
    key, name, Color(c[0]), Color(c[1]), Color(c[2]), Color(c[3]), Color(c[4]), Color(c[5]), Color(c[6]), Color(c[7]), Color(c[8]),
)

object CarromThemes {
    val all = listOf(
        theme("classic", "Wood", 0xFFD4A276, 0xFFE6BD95, 0xFF8C5E40, 0xFFE59A45, 0xFF5C3A2C, 0xFF3A2118, 0xFFF2A65A, 0xFF3D211D, 0xFF8A4A40),
        theme("sakura", "Sakura", 0xFFE0A996, 0xFFEFC4B0, 0xFFA8506F, 0xFFD0718F, 0xFF8E3F62, 0xFF5C2440, 0xFFFAD7E2, 0xFF3B2033, 0xFF80496A),
        theme("midnight", "Midnight", 0xFF39456B, 0xFF4A588A, 0xFFB4C2F5, 0xFF7F91DB, 0xFF2C3366, 0xFF161A3A, 0xFFAFC0FA, 0xFF161A30, 0xFF333F70),
        theme("emerald", "Emerald", 0xFFD6C497, 0xFFE7D9B3, 0xFF4F8F6C, 0xFF5DA47E, 0xFF1F5C42, 0xFF0F3626, 0xFFE5CB82, 0xFF152E24, 0xFF356B55),
        theme("royal", "Royal", 0xFFCFB2E0, 0xFFE0CBEE, 0xFF7D57B0, 0xFF9A74C9, 0xFF4E2A82, 0xFF2D1650, 0xFFF5CE7A, 0xFF231639, 0xFF5B3F86),
        theme("crimson", "Crimson", 0xFFE3BA8C, 0xFFF0D2A8, 0xFFA9505C, 0xFFC56C76, 0xFF7A1F2E, 0xFF4A0E19, 0xFFF3CE84, 0xFF35151A, 0xFF7E3D46),
        theme("ocean", "Ocean", 0xFFA9D2DC, 0xFFC3E2E9, 0xFF3B7F9F, 0xFF56A0BE, 0xFF175478, 0xFF0B3250, 0xFFA0E3E8, 0xFF102A3D, 0xFF2F6684),
        theme("walnut", "Walnut", 0xFFA5754F, 0xFFBC8F68, 0xFFF1DBB6, 0xFF7C5338, 0xFF4A2C18, 0xFF2A180C, 0xFFDDB172, 0xFF251912, 0xFF67452F),
        theme("slate", "Slate", 0xFFBCC3CB, 0xFFD2D8DF, 0xFF5B6778, 0xFF7B8799, 0xFF39434F, 0xFF20272F, 0xFFC3CEDB, 0xFF1B2027, 0xFF485362),
        theme("sunset", "Sunset", 0xFFEDB08A, 0xFFF7CBA6, 0xFFB35873, 0xFFD6778A, 0xFF8C3550, 0xFF571C36, 0xFFFADB96, 0xFF341B35, 0xFF97526F),
        theme("neon", "Neon", 0xFF1E2230, 0xFF2A3042, 0xFF6FE3CF, 0xFF46B3A3, 0xFF221A40, 0xFF100C22, 0xFFEE85D6, 0xFF10121C, 0xFF352861),
        theme("mint", "Mint", 0xFFB9DEC4, 0xFFD2ECD9, 0xFF47917A, 0xFF65B49A, 0xFF1F6A52, 0xFF0F4232, 0xFFF7E9AE, 0xFF12322C, 0xFF3A7565),
    )

    fun get(key: String) = all.firstOrNull { it.key == key } ?: all[0]
}

// Wood grain in board units, built once: long wavy streaks of darker and lighter fibre.
private class Grain(val path: Path, val color: Color, val width: Float)

private val GRAIN: List<Grain> by lazy {
    val rnd = kotlin.random.Random(42)
    List(170) { i ->
        var y = rnd.nextFloat() * 1000f
        var x = if (i % 3 == 0) rnd.nextFloat() * 600f else 0f
        val end = if (i % 3 == 0) x + 150f + rnd.nextFloat() * 350f else 1000f
        val p = Path().apply { moveTo(x, y) }
        while (x < end) {
            val step = 90f + rnd.nextFloat() * 120f
            val ny = y + rnd.nextFloat() * 10f - 5f
            p.quadraticBezierTo(x + step / 2, y + rnd.nextFloat() * 14f - 7f, x + step, ny)
            x += step
            y = ny
        }
        val color = when (i % 5) {
            0 -> Color(0x20FFF0D8)
            1 -> Color(0x26703A14)
            else -> Color(0x14703A14)
        }
        Grain(p, color, 1f + rnd.nextFloat() * if (i % 11 == 0) 9f else 3f)
    }
}

internal val CARROM_POCKETS = listOf(Offset(48f, 48f), Offset(952f, 48f), Offset(48f, 952f), Offset(952f, 952f))

internal fun DrawScope.carromBoard(k: Float, t: CarromTheme) {
    drawRoundRect(Brush.radialGradient(listOf(t.woodLight, t.wood), center, size.width * 0.75f), cornerRadius = CornerRadius(48 * k))
    val surface = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(48 * k))) }
    clipPath(surface) {
        scale(k, k, pivot = Offset.Zero) { GRAIN.forEach { drawPath(it.path, it.color, style = Stroke(it.width)) } }
        // Shade falling in from all four walls.
        val dark = listOf(Color(0x80401C08), Color.Transparent)
        val d = 60 * k
        drawRect(Brush.verticalGradient(dark, 0f, d), size = Size(size.width, d))
        drawRect(Brush.verticalGradient(dark.reversed(), size.height - d, size.height), Offset(0f, size.height - d), Size(size.width, d))
        drawRect(Brush.horizontalGradient(dark, 0f, d), size = Size(d, size.height))
        drawRect(Brush.horizontalGradient(dark.reversed(), size.width - d, size.width), Offset(size.width - d, 0f), Size(d, size.height))
    }
    // Drawn a little inside the true corner, leaving a small gap to the rim.
    CARROM_POCKETS.forEach {
        val o = Offset(it.x + if (it.x < 500f) 6f else -6f, it.y + if (it.y < 500f) 6f else -6f) * k
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3A3A3A), Color(0xFF050505)), o, 45 * k), 45 * k, o)
    }
    for (side in 0 until 4) rotate(side * 90f, center) {
        val top = Offset(218 * k, 798 * k)
        val lane = Size(564 * k, 64 * k)
        drawRoundRect(Color(0x2EFFFFFF), top, lane, CornerRadius(32 * k))
        drawRoundRect(t.line, top, lane, CornerRadius(32 * k), style = Stroke(5 * k))
        drawLine(t.line.copy(alpha = 0.5f), Offset(310 * k, 830 * k), Offset(690 * k, 830 * k), 2 * k)
        for (x in listOf(250f, 750f)) {
            // Lane ends are filled circles on every board.
            drawCircle(t.spot, 23 * k, Offset(x * k, 830 * k))
            drawCircle(t.line, 32 * k, Offset(x * k, 830 * k), style = Stroke(5 * k))
        }
        drawLine(t.line, Offset(115 * k, 885 * k), Offset(305 * k, 695 * k), 4 * k)
        drawCircle(t.line, 8 * k, Offset(115 * k, 885 * k))
        drawCircle(t.line, 8 * k, Offset(305 * k, 695 * k))
    }
    drawCircle(t.line, 172 * k, center, style = Stroke(3 * k))
    carromCenter(k, t)
}

private fun DrawScope.starPath(n: Int, outer: Float, inner: Float, turn: Float = 0f) = Path().apply {
    for (i in 0 until n * 2) {
        val a = Math.toRadians(i * 180.0 / n - 90 + turn)
        val d = if (i % 2 == 0) outer else inner
        val x = center.x + d * cos(a).toFloat()
        val y = center.y + d * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// Each board has its own centre ornament inside the ring.
private fun DrawScope.carromCenter(k: Float, t: CarromTheme) {
    val fill = t.spot.copy(alpha = 0.35f)
    fun line(p: Path, w: Float = 4f) = drawPath(p, t.line, style = Stroke(w * k, join = StrokeJoin.Round))
    fun around(n: Int, turn: Float = 0f, block: DrawScope.() -> Unit) {
        for (i in 0 until n) rotate(turn + i * 360f / n, center) { block() }
    }
    fun up(d: Float) = Offset(center.x, center.y - d * k)
    // A closed petal from [from] to [tip], [w] wide.
    fun petal(from: Float, tip: Float, w: Float) = Path().apply {
        moveTo(center.x, center.y - from * k)
        quadraticBezierTo(center.x + w * k, center.y - (from + tip) / 2 * k, center.x, center.y - tip * k)
        quadraticBezierTo(center.x - w * k, center.y - (from + tip) / 2 * k, center.x, center.y - from * k)
    }
    when (t.key) {
        "sakura" -> {
            around(5) {
                val p = Path().apply {
                    moveTo(center.x, center.y)
                    cubicTo(center.x - 75 * k, center.y - 60 * k, center.x - 60 * k, center.y - 145 * k, center.x - 14 * k, center.y - 140 * k)
                    lineTo(center.x, center.y - 118 * k)
                    lineTo(center.x + 14 * k, center.y - 140 * k)
                    cubicTo(center.x + 60 * k, center.y - 145 * k, center.x + 75 * k, center.y - 60 * k, center.x, center.y)
                }
                drawPath(p, fill)
                line(p)
                drawLine(t.line, center, up(70f), 3 * k)
                drawCircle(t.line, 7 * k, up(76f))
            }
            drawCircle(t.spot, 20 * k)
        }
        "midnight" -> {
            line(starPath(8, 130 * k, 48 * k))
            line(starPath(8, 70 * k, 30 * k, 22.5f), 3f)
            around(8, 22.5f) { drawCircle(t.line, 7 * k, up(135f)) }
            drawCircle(t.spot, 18 * k)
        }
        "emerald" -> around(6) {
            drawPath(petal(28f, 145f, 75f), fill)
            line(petal(28f, 145f, 75f))
            drawLine(t.line, up(28f), up(110f), 3 * k)
        }
        "royal" -> {
            line(starPath(4, 140 * k, 99 * k))
            line(starPath(4, 140 * k, 99 * k, 45f))
            drawPath(starPath(8, 80 * k, 38 * k), fill)
            line(starPath(8, 80 * k, 38 * k), 3f)
        }
        "crimson" -> {
            around(8) { drawCircle(t.line, 45 * k, up(75f), style = Stroke(4 * k)) }
            drawCircle(t.spot, 30 * k)
        }
        "ocean" -> for (ring in listOf(55f, 95f, 135f)) {
            val wave = Path()
            for (a in 0..360 step 3) {
                val rad = Math.toRadians(a.toDouble())
                val d = (ring + 9f * sin(rad * 12).toFloat()) * k
                val x = center.x + d * cos(rad).toFloat()
                val y = center.y + d * sin(rad).toFloat()
                if (a == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            line(wave)
        }
        "walnut" -> {
            drawPath(starPath(4, 155 * k, 28 * k), fill)
            line(starPath(4, 155 * k, 28 * k))
            line(starPath(4, 100 * k, 24 * k, 45f), 3f)
            drawCircle(t.line, 40 * k, style = Stroke(4 * k))
        }
        "slate" -> {
            line(starPath(3, 140 * k, 121 * k))
            line(starPath(3, 100 * k, 87 * k, 30f))
            line(starPath(3, 60 * k, 52 * k))
            around(6) { drawLine(t.line, up(60f), up(140f), 3 * k) }
        }
        "sunset" -> {
            drawCircle(t.spot, 55 * k)
            drawCircle(t.line, 55 * k, style = Stroke(4 * k))
            around(8) { line(petal(68f, 150f, 30f)) }
            around(8, 22.5f) { drawLine(t.line, up(70f), up(120f), 6 * k, StrokeCap.Round) }
        }
        "neon" -> {
            line(starPath(3, 145 * k, 73 * k), 5f)
            line(starPath(3, 145 * k, 73 * k, 60f), 5f)
            line(starPath(6, 60 * k, 35 * k), 3f)
        }
        "mint" -> {
            around(4) {
                val heart = Path().apply {
                    moveTo(center.x, center.y - 20 * k)
                    cubicTo(center.x - 100 * k, center.y - 80 * k, center.x - 55 * k, center.y - 175 * k, center.x, center.y - 115 * k)
                    cubicTo(center.x + 55 * k, center.y - 175 * k, center.x + 100 * k, center.y - 80 * k, center.x, center.y - 20 * k)
                }
                drawPath(heart, fill)
                line(heart)
            }
            drawCircle(t.line, 20 * k, style = Stroke(5 * k))
        }
        else -> {
            drawCircle(t.line, 36 * k, style = Stroke(5 * k))
            around(8) {
                line(petal(36f, 137f, 56f), 5f)
                line(petal(52f, 108f, 24f), 3f)
            }
        }
    }
}

// kind: 0 white, 1 black, 2 queen
internal fun DrawScope.carromCoin(o: Offset, r: Float, kind: Int, angle: Float = 0f) {
    // face top, face bottom, edge, groove, lip under the groove, gloss
    val c = when (kind) {
        0 -> longArrayOf(0xFFFFFCF7, 0xFFE9D6C3, 0xFFB4937A, 0xFFC7A992, 0xFFFFFFFF, 0xF2FFFFFF)
        1 -> longArrayOf(0xFF45454A, 0xFF141416, 0xFF030304, 0xFF050506, 0xFF66666D, 0x66FFFFFF)
        else -> longArrayOf(0xFFFF4A50, 0xFFCC0A18, 0xFF80040E, 0xFF97050F, 0xFFFF7C80, 0x80FFFFFF)
    }.map { Color(it) }
    fun arc(color: Color, f: Float, start: Float, w: Float) = drawArc(color, start, 120f, false, o - Offset(r * f, r * f), Size(2 * r * f, 2 * r * f), style = Stroke(r * w, cap = StrokeCap.Round))
    fun face(f: Float, top: Color, bottom: Color) = drawCircle(Brush.verticalGradient(listOf(top, bottom), o.y - r * f, o.y + r * f), r * f, o)
    drawCircle(Color(0x44000000), r * 1.02f, o + Offset(0f, r * 0.11f))
    drawCircle(c[2], r, o)
    face(0.93f, c[0], c[1])
    arc(c[5], 0.8f, 210f, 0.09f) // light on the rim
    drawCircle(c[3], r * 0.63f, o, style = Stroke(r * 0.1f))
    face(0.57f, lerp(c[1], c[0], 0.35f), lerp(c[1], c[0], 0.75f))
    arc(c[4], 0.56f, 30f, 0.07f)
    drawCircle(c[3].copy(alpha = 0.6f), r * 0.36f, o, style = Stroke(r * 0.06f))
    // Two small marks so the spin can be seen.
    val mark = if (kind == 0) c[2] else c[4]
    rotate(angle, o) {
        for (s in listOf(-1f, 1f)) drawCircle(mark, r * 0.07f, o + Offset(0f, s * r * 0.78f))
    }
}

// Lit edge and sheen that make the striker's flat face look rounded.
private fun DrawScope.strikerGloss(o: Offset, r: Float) {
    drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0x22FFFFFF), Color(0x88302060)), o.y - r, o.y + r), r * 0.94f, o, style = Stroke(r * 0.12f))
    val sheen = o - Offset(0f, r * 0.55f)
    drawCircle(Brush.radialGradient(listOf(Color(0x77FFFFFF), Color.Transparent), sheen, r * 0.5f), r * 0.5f, sheen)
}

// White glossy striker with a purple butterfly. Uses res/drawable-nodpi/carrom_striker.webp when it exists.
internal fun DrawScope.carromStriker(at: Offset, r: Float, art: ImageBitmap?, angle: Float = 0f) {
    drawCircle(Color(0x33000000), r * 1.03f, at + Offset(0f, r * 0.08f))
    val o = at
    if (art != null) {
        rotate(angle, o) {
            drawImage(art, dstOffset = IntOffset((o.x - r).roundToInt(), (o.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), filterQuality = FilterQuality.High)
        }
        strikerGloss(o, r)
        return
    }
    val purple = Color(0xFF7A0BD0)
    val glow = Color(0x55B455FF)
    drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFEDEAFB), Color(0xFFCFC9E8)), o - Offset(r * 0.25f, r * 0.3f), r * 1.5f), r, o)
    drawCircle(glow, r * 0.88f, o, style = Stroke(r * 0.11f))
    drawCircle(purple, r * 0.88f, o, style = Stroke(r * 0.04f))
    fun x(v: Float) = o.x + (v - 615f) / 553f * r
    fun y(v: Float) = o.y + (v - 645f) / 553f * r
    fun path(mirror: Boolean): Path {
        fun mx(v: Float) = x(if (mirror) 1250f - v else v)
        val p = Path()
        fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = p.cubicTo(mx(a), y(b), mx(c), y(d), mx(e), y(f))
        p.moveTo(mx(612f), y(625f))
        curve(540f, 520f, 400f, 405f, 262f, 422f)
        curve(340f, 480f, 360f, 520f, 352f, 575f)
        curve(350f, 640f, 420f, 668f, 540f, 655f)
        curve(440f, 670f, 385f, 705f, 392f, 750f)
        curve(430f, 810f, 430f, 850f, 374f, 905f)
        curve(470f, 875f, 550f, 790f, 612f, 700f)
        p.moveTo(mx(620f), y(600f))
        curve(605f, 500f, 580f, 430f, 538f, 413f)
        return p
    }
    rotate(angle, o) {
    for (m in listOf(false, true)) {
        val p = path(m)
        drawPath(p, glow, style = Stroke(r * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p, purple, style = Stroke(r * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(purple, r * 0.028f, Offset(x(if (m) 715f else 535f), y(413f)))
    }
    drawOval(purple, Offset(x(611f), y(597f)), Size(28f / 553f * r, 175f / 553f * r))
    }
    strikerGloss(o, r)
}

// Thin rim with accent corners.
internal fun Modifier.carromRim(t: CarromTheme): Modifier = drawBehind {
    val b = 6.dp.toPx()
    val r = 48f * (size.width - 2 * b) / 1000f + b
    // Soft shadow on all four sides, a little heavier underneath.
    for (i in 1..8) {
        val s = (i * 2).dp.toPx()
        drawRoundRect(Color(0x10000000), Offset(-s, -s + 3.dp.toPx()), Size(size.width + 2 * s, size.height + 2 * s), CornerRadius(r + s))
    }
    drawRoundRect(Brush.verticalGradient(listOf(t.rim, t.rimDark)), cornerRadius = CornerRadius(r))
    val arm = r * 2f
    for (x in listOf(0f, size.width - arm)) for (y in listOf(0f, size.height - arm)) {
        clipRect(x, y, x + arm, y + arm) { drawRoundRect(t.corner, cornerRadius = CornerRadius(r)) }
    }
}

@Composable
fun CarromBoardPicker(onDismiss: () -> Unit) {
    val pal = LocalPal.current
    AppDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("Boards", color = pal.fg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CarromThemes.all.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t ->
                            val on = Store.carromBoard == t.key
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(2.dp, if (on) pal.fg else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable { Store.changeCarromBoard(t.key) }.padding(5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).carromRim(t).padding(5.dp)) {
                                    val k = size.width / 1000f
                                    carromBoard(k, t)
                                    carromCoin(Offset(430 * k, 500 * k), 60 * k, 0)
                                    carromCoin(Offset(570 * k, 500 * k), 60 * k, 1)
                                }
                                Text(t.name, color = pal.fg, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { AppButton("Done", onClick = onDismiss) },
        dismissButton = {},
    )
}
