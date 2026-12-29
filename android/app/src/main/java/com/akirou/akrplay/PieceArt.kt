package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.sin

// Vector king and queen. Units: x is measured from the centre of a 720-unit square, y from its top.
private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private val Crown = path("M-142 434 L-196 280 L-100 355 L-112 226 L-40 347 L0 200 L40 347 L108 224 L101 355 L196 278 L142 434 Q0 410 -142 434 Z")
private val Cross = path("M-26 92 H26 V130 H73 V178 H26 V250 H-26 V178 H-73 V130 H-26 Z")
private val Neck = path("M0 208 L54 270 L0 350 L-54 270 Z")
private val Head = path("M0 380 C0 312 45 243 123 243 C180 243 210 285 210 332 C210 373 185 402 150 434 Q0 408 -150 434 C-185 402 -210 373 -210 332 C-210 285 -180 243 -123 243 C-45 243 0 312 0 380 Z")
private val Waist = path("M-130 460 Q-108 522 -141 576 L-168 605 L-168 622 L168 622 L168 605 L141 576 Q108 522 130 460 Z")
private val Collar = path("M-146 431 Q0 409 146 431 Q157 438 157 450 Q156 462 148 469 Q0 449 -148 469 Q-156 462 -157 450 Q-157 438 -146 431 Z")
private val Foot = path("M-168 621 Q0 643 168 621 Q190 626 189 645 Q189 660 180 664 Q150 677 0 677 Q-150 677 -180 664 Q-189 660 -189 645 Q-190 626 -168 621 Z")
private val LineTop = path("M-121 523 Q0 502 121 523")
private val LineLow = path("M-141 576 Q0 552 141 576")
private val TrimCollar = path("M-140 449 Q0 427 140 449")
private val TrimBase = path("M-134 601 Q0 620 134 601")
private val TrimFoot = path("M-160 642 Q0 662 160 642")

private val Pearls = listOf(Offset(-204f, 254f), Offset(-112f, 200f), Offset(0f, 176f), Offset(108f, 198f), Offset(204f, 250f))

private val Gem = path("M0 472 L48 530 L0 588 L-48 530 Z")
private val FacetTopLeft = path("M0 472 L-48 530 L0 530 Z")
private val FacetTopRight = path("M0 472 L48 530 L0 530 Z")
private val FacetLowLeft = path("M0 588 L-48 530 L0 530 Z")
private val FacetLowRight = path("M0 588 L48 530 L0 530 Z")

fun isRoyal(p: Char): Boolean = p.uppercaseChar() == 'K' || p.uppercaseChar() == 'Q'

private fun line(w: Float) = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.shape(p: Path, fill: Color, edge: Color) {
    drawPath(p, fill)
    drawPath(p, edge, style = line(9f))
}

// shine: 0..1 while the light sweeps across the gem, negative when it is resting.
internal fun DrawScope.drawRoyal(
    p: Char,
    cx: Float,
    cy: Float,
    s: Float,
    fill: Color,
    edge: Color,
    alpha: Float,
    shine: Float = -1f,
) {
    val white = p.isUpperCase()
    val queen = p.uppercaseChar() == 'Q'
    val k = s / 720f * 0.94f
    withTransform({
        translate(cx, cy)
        scale(k, k, Offset.Zero)
        translate(0f, -384f)
    }) {
        // fade the whole piece as one image, so its parts never show through each other
        val layered = alpha < 1f
        if (layered) {
            drawContext.canvas.saveLayer(Rect(-260f, 60f, 260f, 720f), Paint().apply { this.alpha = alpha })
        }

        // soft drop shadow
        withTransform({ translate(0f, 18f) }) {
            val sh = Color.Black.copy(alpha = 0.18f)
            val parts = if (queen) listOf(Crown, Waist, Collar, Foot) else listOf(Cross, Head, Waist, Collar, Foot)
            for (part in parts) drawPath(part, sh)
            if (queen) for (c in Pearls) drawCircle(sh, 30f, c)
        }

        if (queen) {
            shape(Crown, fill, edge)
            for (c in Pearls) {
                drawCircle(fill, 26f, c)
                drawCircle(edge, 26f, c, style = Stroke(9f))
                if (!white) {
                    drawArc(
                        lerp(fill, Color.White, 0.5f), 180f, 90f, false,
                        topLeft = c - Offset(14f, 14f), size = Size(28f, 28f), style = line(8f),
                    )
                }
            }
        } else {
            shape(Cross, fill, edge)
            shape(Neck, fill, edge)
            shape(Head, fill, edge)
        }
        shape(Waist, fill, edge)
        drawPath(LineTop, if (white) edge else lerp(fill, Color.White, 0.75f), style = line(8f))
        drawPath(LineLow, if (white) edge else lerp(fill, Color.White, 0.45f), style = line(8f))
        shape(Collar, fill, edge)
        shape(Foot, fill, edge)
        if (!white) {
            val trim = lerp(fill, Color.White, 0.45f)
            drawPath(TrimCollar, trim, style = line(9f))
            drawPath(TrimBase, trim, style = line(9f))
            drawPath(TrimFoot, trim, style = line(9f))
        }
        drawGem(white, edge, shine)

        if (layered) drawContext.canvas.restore()
    }
}

private fun DrawScope.drawGem(white: Boolean, edge: Color, shine: Float) {
    val light = if (white) Color(0xFFA9E0FF) else Color(0xFFD9B8FF)
    val mid = if (white) Color(0xFF2F95E8) else Color(0xFF8B45F0)
    val deep = if (white) Color(0xFF1763B8) else Color(0xFF5A1BB8)
    drawPath(FacetTopLeft, light)
    drawPath(FacetTopRight, mid)
    drawPath(FacetLowLeft, mid)
    drawPath(FacetLowRight, deep)

    clipPath(Gem) {
        // fixed gloss on the upper left face
        drawOval(Color.White.copy(alpha = 0.55f), Offset(-27f, 500f), Size(20f, 13f))
        // the moving shine: a slanted band of light that crosses the gem
        if (shine >= 0f) {
            val x = -100f + 200f * shine
            rotate(25f, Offset(x, 530f)) {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.95f), Color.Transparent),
                        startX = x - 30f, endX = x + 30f,
                    ),
                    topLeft = Offset(x - 30f, 430f), size = Size(60f, 200f),
                )
            }
        }
    }
    drawPath(Gem, if (white) edge else Color(0xFFB9C0CC), style = line(9f))

    // a small twinkle as the shine leaves the gem
    if (shine > 0.5f) {
        val r = 38f * sin((shine - 0.5f) * 2f * PI.toFloat())
        if (r > 0f) {
            val c = Offset(20f, 496f)
            val star = Path().apply {
                moveTo(c.x, c.y - r)
                quadraticBezierTo(c.x, c.y, c.x + r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y + r)
                quadraticBezierTo(c.x, c.y, c.x - r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y - r)
                close()
            }
            drawPath(star, Color.White)
        }
    }
}
