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
    val edgeShade: Boolean = false,
)

object CarromThemes {
    // not cached: the Default board follows the accent
    val all get() = BoardThemes.all().map { carromPalette(it) }

    fun get(key: String) = carromPalette(BoardThemes.get(key))
}

// Photo wood grain from res/drawable-nodpi/carrom_wood.jpg, used when the file exists.
private var woodImage: ImageBitmap? = null

internal fun loadCarromWood(c: android.content.Context) {
    val id = c.resources.getIdentifier("carrom_wood", "drawable", c.packageName)
    if (id != 0) woodImage = android.graphics.BitmapFactory.decodeResource(c.resources, id)?.asImageBitmap()
}

// Turns the picture into grey grain (plain wood = white), so multiplying keeps each board's colour.
private val WOOD_GREY: ColorFilter by lazy {
    // The picture's grain is very faint (brightness around 225, spread 4), so it is stretched a lot.
    val gain = 3f
    val shift = 255f - gain * 230f
    val row = floatArrayOf(0.299f * gain, 0.587f * gain, 0.114f * gain, 0f, shift)
    ColorFilter.colorMatrix(ColorMatrix(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

private fun DrawScope.carromWood(k: Float) {
    val img = woodImage ?: return
    val side = (1000 * k).roundToInt()
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, 1000 * k, 1000 * k, CornerRadius(48 * k))) }
    clipPath(shape) {
        drawImage(img, dstSize = IntSize(side, side), colorFilter = WOOD_GREY, blendMode = BlendMode.Multiply, filterQuality = FilterQuality.Medium)
    }
}

// Soft shadow falling inwards from all four sides of the playing surface.
private fun DrawScope.carromShade(k: Float, t: CarromTheme) {
    val side = 1000 * k
    val d = 85 * k
    val dark = Color(0x403C283C)
    val clear = Color(0x003C283C)
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, side, side, CornerRadius(48 * k))) }
    clipPath(shape) {
        drawRect(Brush.verticalGradient(listOf(dark, clear), 0f, d), size = Size(side, d))
        drawRect(Brush.verticalGradient(listOf(clear, dark), side - d, side), Offset(0f, side - d), Size(side, d))
        drawRect(Brush.horizontalGradient(listOf(dark, clear), 0f, d), size = Size(d, side))
        drawRect(Brush.horizontalGradient(listOf(clear, dark), side - d, side), Offset(side - d, 0f), Size(d, side))
        // A deeper pool of the board's own colour in every corner.
        val reach = 270 * k
        for (c in listOf(Offset(0f, 0f), Offset(side, 0f), Offset(0f, side), Offset(side, side))) {
            drawCircle(Brush.radialGradient(listOf(t.rimDark.copy(alpha = 0.55f), t.rimDark.copy(alpha = 0f)), c, reach), reach, c)
        }
    }
}

internal val CARROM_POCKETS = listOf(Offset(48f, 48f), Offset(952f, 48f), Offset(48f, 952f), Offset(952f, 952f))

internal fun DrawScope.carromBoard(k: Float, t: CarromTheme) {
    drawRoundRect(Brush.linearGradient(listOf(t.woodLight, t.wood), Offset.Zero, Offset(1000 * k, 1000 * k)), cornerRadius = CornerRadius(48 * k))
    // Only Classic Wood keeps the wood grain; the others have their own surface.
    if (t.key == "wood") carromWood(k)
    carromTexture(t.key)?.let { img ->
        val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, 1000 * k, 1000 * k, CornerRadius(48 * k))) }
        clipPath(shape) { drawImage(img, dstSize = IntSize((1000 * k).roundToInt(), (1000 * k).roundToInt()), filterQuality = FilterQuality.Medium) }
    }
    carromShade(k, t)
    // Drawn a little inside the true corner, leaving a small gap to the rim.
    CARROM_POCKETS.forEach {
        val o = Offset(it.x + if (it.x < 500f) 5f else -5f, it.y + if (it.y < 500f) 5f else -5f) * k
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3A3A3A), Color(0xFF050505)), o, 49 * k), 49 * k, o)
    }
    for (side in 0 until 4) rotate(side * 90f, center) {
        val top = Offset(190.5f * k, 807.5f * k)
        val lane = Size(619 * k, 71 * k)
        drawRoundRect(Color(0x33FFFFFF), top, lane, CornerRadius(35.5f * k))
        drawRoundRect(t.line, top, lane, CornerRadius(35.5f * k), style = Stroke(3 * k))
        // Corner guide line with its small open ring.
        drawLine(t.line, Offset(145 * k, 145 * k), Offset(305 * k, 305 * k), 3 * k)
        drawArc(t.line, -40f, 310f, false, Offset(296 * k, 296 * k), Size(56 * k, 56 * k), style = Stroke(3 * k))
        // The outer line is as bold as the end rings, the inner one stays thin.
        drawLine(t.line, Offset(226 * k, 876 * k), Offset(774 * k, 876 * k), 7 * k)
        for (x in listOf(226f, 774f)) {
            // Lane ends: a thick ring with a disc inside.
            drawCircle(t.spot, 25 * k, Offset(x * k, 843 * k))
            drawCircle(t.line, 32 * k, Offset(x * k, 843 * k), style = Stroke(7 * k))
        }
    }
    carromAccent(k, t)
    drawCircle(t.line, 172 * k, center, style = Stroke(6 * k))
    carromEmblem(k, t)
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
    fun line(p: Path, w: Float = 4f) = drawPath(p, t.line, style = Stroke(w * 0.65f * k, join = StrokeJoin.Round))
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
internal fun DrawScope.carromCoin(o: Offset, r: Float, kind: Int, angle: Float = 0f, alpha: Float = 1f) {
    // Small soft contact shadow, dropped a little below the coin. The height map does the rest of the depth.
    val c = o + Offset(r * 0.04f, r * 0.12f)
    val sr = r * 1.22f
    val shade = Color(0xFF3A1A08)
    drawCircle(
        Brush.radialGradient(
            0f to shade.copy(alpha = 0.45f * alpha),
            0.72f to shade.copy(alpha = 0.40f * alpha),
            0.86f to shade.copy(alpha = 0.18f * alpha),
            1f to Color.Transparent,
            center = c, radius = sr,
        ),
        sr, c,
    )
    drawImage(COIN_ART[kind], dstOffset = IntOffset((o.x - r).roundToInt(), (o.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), alpha = alpha, filterQuality = FilterQuality.High)
}

// Height-map light over the striker's face.
private fun DrawScope.strikerGloss(o: Offset, r: Float) {
    drawImage(STRIKER_SHADE, dstOffset = IntOffset((o.x - r).roundToInt(), (o.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), filterQuality = FilterQuality.High)
}

// White glossy striker with a purple butterfly. Uses res/drawable-nodpi/carrom_striker.webp when it exists.
internal fun DrawScope.carromStriker(at: Offset, r: Float, art: ImageBitmap?, angle: Float = 0f) {
    val o = at
    if (art != null) {
        rotate(angle, o) {
            drawImage(art, dstOffset = IntOffset((o.x - r).roundToInt(), (o.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), filterQuality = FilterQuality.High)
        }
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
    // Matching bars in the middle of the two side rails.
    val bar = size.height * 0.24f
    for (x in listOf(0f, size.width - b)) drawRect(t.corner, Offset(x, (size.height - bar) / 2f), Size(b, bar))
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
                            val on = CarromThemes.get(Store.carromBoard).key == t.key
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
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = { AppButton("Done", onClick = onDismiss) },
        dismissButton = {},
    )
}
