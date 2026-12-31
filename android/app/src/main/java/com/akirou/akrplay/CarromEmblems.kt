package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin

// Centre emblems, drawn in board units around (0, 0). Each board has its own.
internal fun DrawScope.carromEmblem(k: Float, t: CarromTheme) {
    translate(center.x, center.y) {
        scale(k, k, pivot = Offset.Zero) {
            when (t.key) {
                "neon" -> petals(t, 4, 140f, 58f)
                "classic" -> petals(t, 6, 140f, 48f)
                "midnight" -> sparkle(t)
                "crimson" -> translate(0f, 15f) { drawPath(heart(1.15f, 105f), t.line, style = Stroke(19f, join = StrokeJoin.Round)) }
                "mint" -> lotus(t)
                "slate" -> compass(t, 155f)
                "emerald" -> around(4) { drawPath(heart(1f, 0f), t.line, style = Stroke(18f, join = StrokeJoin.Round)) }
                "ocean" -> swirl(t)
                "sunset" -> blossom(t, false)
                "walnut" -> {
                    for (r in listOf(128f, 108f)) drawCircle(t.line, r, Offset.Zero, style = Stroke(4f))
                    compass(t, 140f)
                    around(4) { drawPath(poly(0f, -163f, 12f, -148f, 0f, -133f, -12f, -148f), t.line) }
                }
                "royal" -> {
                    around(8) { drawPath(petal(30f, 155f, 58f), t.line, style = Stroke(9f)) }
                    rotate(22.5f, Offset.Zero) { around(8) { drawPath(petal(15f, 92f, 34f), t.line, style = Stroke(8f)) } }
                    around(5) { drawCircle(t.line, 13f, Offset(0f, -17f)) }
                    drawCircle(t.woodLight, 6f, Offset.Zero)
                }
                else -> blossom(t, true)
            }
        }
    }
}

private fun DrawScope.around(n: Int, block: DrawScope.() -> Unit) {
    for (i in 0 until n) rotate(i * 360f / n, Offset.Zero) { block() }
}

private fun poly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

// A petal pointed at both ends, pointing up.
private fun petal(from: Float, tip: Float, w: Float) = Path().apply {
    val len = tip - from
    moveTo(0f, -from)
    cubicTo(w, -(from + len * 0.3f), w * 0.8f, -(from + len * 0.7f), 0f, -tip)
    cubicTo(-w * 0.8f, -(from + len * 0.7f), -w, -(from + len * 0.3f), 0f, -from)
    close()
}

// A heart with its point at (0, y).
private fun heart(s: Float, y: Float) = Path().apply {
    moveTo(0f, y)
    cubicTo(-95f * s, y - 70f * s, -80f * s, y - 165f * s, 0f, y - 120f * s)
    cubicTo(80f * s, y - 165f * s, 95f * s, y - 70f * s, 0f, y)
    close()
}

// Thick tapered outline with a pale middle.
private fun DrawScope.leaf(t: CarromTheme, from: Float, tip: Float, w: Float) {
    drawPath(petal(from, tip, w), t.line)
    drawPath(petal(from + 14f, tip - 24f, w * 0.6f), lerp(t.woodLight, t.spot, 0.25f))
}

private fun DrawScope.petals(t: CarromTheme, n: Int, tip: Float, w: Float) = around(n) { leaf(t, 6f, tip, w) }

private fun DrawScope.lotus(t: CarromTheme) = translate(0f, 62f) {
    for ((deg, len) in listOf(-78f to 125f, 78f to 125f, -43f to 145f, 43f to 145f, 0f to 170f)) {
        rotate(deg, Offset.Zero) { leaf(t, 0f, len, if (deg == 0f) 75f else 55f) }
    }
}

private fun DrawScope.sparkle(t: CarromTheme) {
    val p = Path().apply {
        moveTo(0f, -135f)
        quadraticBezierTo(22f, -22f, 135f, 0f)
        quadraticBezierTo(22f, 22f, 0f, 135f)
        quadraticBezierTo(-22f, 22f, -135f, 0f)
        quadraticBezierTo(-22f, -22f, 0f, -135f)
        close()
    }
    drawPath(p, t.line, style = Stroke(15f))
}

private fun DrawScope.compass(t: CarromTheme, len: Float) {
    rotate(45f, Offset.Zero) { around(4) { drawPath(poly(0f, -len * 0.64f, 16f, -16f, 0f, 0f, -16f, -16f), t.line) } }
    around(4) {
        drawPath(poly(0f, -len, 17f, -17f, 0f, 0f, -17f, -17f), t.line)
        drawPath(poly(0f, -len, 17f, -17f, 0f, 0f), t.spot)
    }
}

private fun DrawScope.swirl(t: CarromTheme) = around(3) {
    val p = Path().apply {
        moveTo(-45f, -122f)
        cubicTo(60f, -165f, 150f, -55f, 105f, 40f)
        cubicTo(100f, -45f, 45f, -90f, -45f, -122f)
        close()
    }
    drawPath(p, t.line)
}

// Five petals fading from pale to pink: notched with stamens for sakura, round for plumeria.
private fun DrawScope.blossom(t: CarromTheme, sakura: Boolean) {
    val fill = Brush.radialGradient(listOf(Color(0xFFFFEDE4), Color(0xFFFFD9D6), t.spot), Offset.Zero, 145f)
    around(5) {
        val p = Path().apply {
            moveTo(0f, 0f)
            if (sakura) {
                cubicTo(-80f, -55f, -75f, -145f, -18f, -145f)
                lineTo(0f, -122f)
                lineTo(18f, -145f)
                cubicTo(75f, -145f, 80f, -55f, 0f, 0f)
            } else {
                cubicTo(-95f, -35f, -88f, -140f, -12f, -142f)
                cubicTo(55f, -140f, 68f, -62f, 0f, 0f)
            }
            close()
        }
        drawPath(p, fill)
        drawPath(p, t.line, style = Stroke(5f, join = StrokeJoin.Round))
    }
    if (sakura) {
        for (i in 0 until 14) {
            val a = i * Math.PI / 7
            val end = Offset(cos(a).toFloat(), sin(a).toFloat()) * (if (i % 2 == 0) 58f else 42f)
            drawLine(t.line, Offset.Zero, end, 3f)
            drawCircle(t.line, 5f, end)
        }
        drawCircle(t.line, 11f, Offset.Zero)
    }
}
