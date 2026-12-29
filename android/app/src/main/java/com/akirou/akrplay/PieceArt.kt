package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// The two piece sets: the font glyphs and the vector pieces with a gem. Keys are what gets saved.
object PieceSets {
    const val CLASSIC = "classic"
    const val GEM = "gem"
}

// Draws one piece in the chosen set. An unspecified edge means the theme gives black pieces no outline.
internal fun DrawScope.drawSetPiece(
    p: Char,
    cx: Float,
    cy: Float,
    s: Float,
    fill: Color,
    edge: Color,
    alpha: Float = 1f,
    shine: Float = -1f,
    set: String = Store.pieceSet,
) {
    if (set == PieceSets.GEM) {
        val rim = if (edge != Color.Unspecified) edge else lerp(fill, Color.Black, 0.6f)
        drawChessPiece(p, cx, cy, s, fill, rim, alpha, shine)
    } else {
        drawClassicPiece(p, cx, cy, s, fill, edge, alpha)
    }
}

private val GlyphPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = android.graphics.Paint.Align.CENTER
}

private fun DrawScope.drawClassicPiece(p: Char, cx: Float, cy: Float, s: Float, fill: Color, edge: Color, alpha: Float) {
    val glyph = when (p.uppercaseChar()) {
        'K' -> "\u265A"
        'Q' -> "\u265B"
        'R' -> "\u265C"
        'B' -> "\u265D"
        'N' -> "\u265E"
        else -> "\u265F"
    } + "\uFE0E"
    GlyphPaint.textSize = s * 0.78f
    val base = cy - (GlyphPaint.ascent() + GlyphPaint.descent()) / 2f
    fun put(color: Color, dx: Float, dy: Float) {
        GlyphPaint.color = color.toArgb()
        drawContext.canvas.nativeCanvas.drawText(glyph, cx + dx, base + dy, GlyphPaint)
    }
    // soft drop shadow
    put(Color.Black.copy(alpha = 0.22f * alpha), 0f, s * 0.035f)
    if (edge != Color.Unspecified) {
        // solid outline: the glyph shifted in 8 directions, then the fill on top
        val o = s * if (p.isUpperCase()) 0.032f else 0.026f
        for (k in 0 until 8) {
            val ang = k * (PI / 4).toFloat()
            put(edge.copy(alpha = alpha), cos(ang) * o, sin(ang) * o)
        }
    }
    put(fill.copy(alpha = alpha), 0f, 0f)
}

// Vector pieces of the gem set. Units: x is measured from the centre of a 720-unit square, y from its top.
private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

// shared base
private val Waist = path("M-130 460 Q-108 522 -141 576 L-168 605 L-168 622 L168 622 L168 605 L141 576 Q108 522 130 460 Z")
private val LineTop = path("M-121 523 Q0 502 121 523")
private val LineLow = path("M-141 576 Q0 552 141 576")
private val Collar = path("M-146 431 Q0 409 146 431 Q157 438 157 450 Q156 462 148 469 Q0 449 -148 469 Q-156 462 -157 450 Q-157 438 -146 431 Z")
private val Foot = path("M-168 621 Q0 643 168 621 Q190 626 189 645 Q189 660 180 664 Q150 677 0 677 Q-150 677 -180 664 Q-189 660 -189 645 Q-190 626 -168 621 Z")
private val TrimCollar = path("M-140 449 Q0 427 140 449")
private val TrimBase = path("M-134 601 Q0 620 134 601")
private val TrimFoot = path("M-160 642 Q0 662 160 642")

// tops
private val Crown = path("M-142 434 L-196 280 L-100 355 L-112 226 L-40 347 L0 200 L40 347 L108 224 L101 355 L196 278 L142 434 Q0 410 -142 434 Z")
private val Cross = path("M-26 92 H26 V130 H73 V178 H26 V250 H-26 V178 H-73 V130 H-26 Z")
private val Neck = path("M0 208 L54 270 L0 350 L-54 270 Z")
private val Head = path("M0 380 C0 312 45 243 123 243 C180 243 210 285 210 332 C210 373 185 402 150 434 Q0 408 -150 434 C-185 402 -210 373 -210 332 C-210 285 -180 243 -123 243 C-45 243 0 312 0 380 Z")
private val Tower = path("M-165 150 H-102 V200 H-42 V150 H42 V200 H102 V150 H165 V285 Q162 318 118 330 C92 450 96 545 158 612 L166 634 H-166 L-158 612 C-96 545 -92 450 -118 330 Q-162 318 -165 285 Z")
// the single line between the rook's head and its body
private val TowerLine = path("M-118 330 H118")
// two curved stripes across the body, level with the other pieces' stripes
private val TowerStripeTop = path("M-101 523 Q0 505 101 523")
private val TowerStripeLow = path("M-122 576 Q0 556 122 576")
// slim mitre with a notch cut into its right side
private val Mitre = path("M0 182 C25 200 45 218 60 236 L2 318 L26 336 L88 270 C101 295 108 318 108 340 C108 372 93 390 80 400 H-80 C-93 390 -108 372 -108 340 C-108 285 -62 225 0 182 Z")
// flared waist with a slim collar, like a tall pawn
private val BishopBody = path("M-64 410 C-62 500 -90 565 -158 612 L-166 634 H166 L158 612 C90 565 62 500 64 410 Z")
private val BishopCollar = path("M-108 388 Q0 372 108 388 Q122 405 108 422 Q0 406 -108 422 Q-122 405 -108 388 Z")

// the classic knight glyph, centred as a whole, with its own eye hole filled in so only the coloured eye shows
private class KnightShape(val path: Path, val neckX: Float, val neckHalf: Float, val eye: Offset)

private val Knight: KnightShape by lazy {
    val glyph = android.graphics.Path()
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 1000f }
        .getTextPath("\u265E", 0, 1, 0f, 0f, glyph)
    val box = android.graphics.RectF()
    glyph.computeBounds(box, true)
    // the neck's own middle, which is not the middle of the whole head
    val band = android.graphics.Path().apply {
        addRect(box.left, box.bottom - box.height() * 0.04f, box.right, box.bottom, android.graphics.Path.Direction.CW)
    }
    band.op(glyph, android.graphics.Path.Op.INTERSECT)
    val neck = android.graphics.RectF()
    band.computeBounds(neck, true)
    val w = box.width()
    val h = box.height()
    // the glyph's eye is a hole around (0.306, 0.327) of its box: fill it, then draw ours in that spot
    val hole = android.graphics.Path().apply {
        addOval(
            box.left + w * 0.206f, box.top + h * 0.277f, box.left + w * 0.406f, box.top + h * 0.377f,
            android.graphics.Path.Direction.CW,
        )
    }
    glyph.op(hole, android.graphics.Path.Op.UNION)
    val k = (636f - 185f) / h
    glyph.transform(android.graphics.Matrix().apply {
        setTranslate(-box.centerX(), -box.top)
        postScale(k, k)
        postTranslate(0f, 185f)
    })
    KnightShape(
        glyph.asComposePath(),
        neckX = (neck.centerX() - box.centerX()) * k,
        neckHalf = neck.width() / 2f * k,
        eye = Offset((0.306f - 0.5f) * w * k, 185f + 0.327f * h * k),
    )
}

// the knight's eye around its own centre: a sharp front and a long pointed tail that fades out
private val KnightEye = path("M-34 6 C-22 -17 10 -23 52 -14 C28 -8 14 17 -12 17 C-23 17 -30 13 -34 6 Z")

// the eye's reflections: a curved glint under the upper lid and a small bounce light opposite it
private val KnightGlint = path("M-24 0 C-20 -11 -7 -15 8 -13 C-3 -9 -10 -4 -14 3 C-18 8 -25 6 -24 0 Z")

// pawn
private val PawnBody = path("M-75 385 Q-66 515 -141 590 L-168 610 L-168 622 L168 622 L168 610 L141 590 Q66 515 75 385 Z")
private val PawnCollar = path("M-112 355 Q0 337 112 355 Q128 373 112 393 Q0 375 -112 393 Q-128 373 -112 355 Z")
private val PawnShine = path("M-48 255 Q-35 220 0 215")

private val Pearls = listOf(Offset(-204f, 254f), Offset(-112f, 200f), Offset(0f, 176f), Offset(108f, 198f), Offset(204f, 250f))

private val Gem = path("M0 472 L48 530 L0 588 L-48 530 Z")
private val FacetTopLeft = path("M0 472 L-48 530 L0 530 Z")
private val FacetTopRight = path("M0 472 L48 530 L0 530 Z")
private val FacetLowLeft = path("M0 588 L-48 530 L0 530 Z")
private val FacetLowRight = path("M0 588 L48 530 L0 530 Z")

private fun line(w: Float) = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.shape(p: Path, fill: Color, edge: Color) {
    drawPath(p, fill)
    drawPath(p, edge, style = line(9f))
}

private fun DrawScope.ball(c: Offset, r: Float, fill: Color, edge: Color) {
    drawCircle(fill, r, c)
    drawCircle(edge, r, c, style = Stroke(9f))
}

// p is a FEN letter (uppercase = white). shine: 0..1 while the light sweeps across the gem, negative when it is resting.
internal fun DrawScope.drawChessPiece(
    p: Char,
    cx: Float,
    cy: Float,
    s: Float,
    fill: Color,
    edge: Color,
    alpha: Float = 1f,
    shine: Float = -1f,
) {
    val white = p.isUpperCase()
    val kind = p.uppercaseChar()
    val k = s / 720f * 0.94f
    // inner lines and highlights: the outline colour on white, lighter shades of the body on black
    val mark = if (white) edge else lerp(fill, Color.White, 0.65f)
    // the knight's base sits under its neck and is only as wide as the neck
    val baseX = if (kind == 'N') Knight.neckX else 0f
    val baseScale = if (kind == 'N') (Knight.neckHalf + 4f) / 189f else 1f
    val underNeck: androidx.compose.ui.graphics.drawscope.DrawTransform.() -> Unit = {
        translate(baseX, 0f)
        scale(baseScale, 1f, Offset.Zero)
    }
    withTransform({
        translate(cx, cy)
        scale(k, k, Offset.Zero)
        // one baseline per row: the back-rank pieces share a centre, the pawns have their own
        translate(0f, if (kind == 'P') -432.5f else -413.5f)
    }) {
        // fade the whole piece as one image, so its parts never show through each other
        val layered = alpha < 1f
        if (layered) {
            drawContext.canvas.saveLayer(Rect(-260f, 60f, 260f, 720f), Paint().apply { this.alpha = alpha })
        }

        // soft drop shadow
        withTransform({ translate(0f, 18f) }) {
            val sh = Color.Black.copy(alpha = 0.18f)
            val parts = when (kind) {
                'K' -> listOf(Cross, Head, Waist, Collar, Foot)
                'Q' -> listOf(Crown, Waist, Collar, Foot)
                'R' -> listOf(Tower, Foot)
                'B' -> listOf(Mitre, BishopBody, BishopCollar, Foot)
                'N' -> listOf(Knight.path)
                else -> listOf(PawnBody, PawnCollar, Foot)
            }
            for (part in parts) drawPath(part, sh)
            if (kind == 'N') withTransform(underNeck) { drawPath(Foot, sh) }
            if (kind == 'Q') for (c in Pearls) drawCircle(sh, 30f, c)
            if (kind == 'P') drawCircle(sh, 82f, Offset(0f, 270f))
        }

        when (kind) {
            'K' -> {
                shape(Cross, fill, edge)
                shape(Neck, fill, edge)
                shape(Head, fill, edge)
            }
            'Q' -> {
                shape(Crown, fill, edge)
                for (c in Pearls) {
                    ball(c, 26f, fill, edge)
                    if (!white) {
                        drawArc(
                            mark, 180f, 90f, false,
                            topLeft = c - Offset(14f, 14f), size = Size(28f, 28f), style = line(8f),
                        )
                    }
                }
            }
            'R' -> {
                shape(Tower, fill, edge)
                drawPath(TowerLine, if (white) edge else lerp(fill, Color.White, 0.75f), style = line(9f))
            }
            'B' -> {
                ball(Offset(0f, 160f), 26f, fill, edge)
                shape(Mitre, fill, edge)
                shape(BishopBody, fill, edge)
                shape(BishopCollar, fill, edge)
            }
            'N' -> {
                shape(Knight.path, fill, edge)
                // the eye: blue for white, purple for black
                val eye = Knight.eye
                rotate(-12f, eye) {
                    withTransform({ translate(eye.x - 8f, eye.y) }) {
                        val iris = if (white) Color(0xFF2F95E8) else Color(0xFF8B45F0)
                        drawPath(
                            KnightEye,
                            Brush.horizontalGradient(
                                0f to iris, 0.6f to iris, 1f to iris.copy(alpha = 0.1f),
                                startX = -34f, endX = 52f,
                            ),
                        )
                        drawPath(KnightGlint, Color.White)
                        drawCircle(Color.White.copy(alpha = 0.75f), 4.5f, Offset(6f, 7f))
                    }
                }
            }
            else -> {
                ball(Offset(0f, 270f), 82f, fill, edge)
                shape(PawnBody, fill, edge)
                shape(PawnCollar, fill, edge)
                if (!white) drawPath(PawnShine, mark, style = line(9f))
            }
        }

        // only the king and queen have the collared base
        if (kind == 'K' || kind == 'Q') {
            shape(Waist, fill, edge)
            drawPath(LineTop, if (white) edge else lerp(fill, Color.White, 0.75f), style = line(8f))
            drawPath(LineLow, mark, style = line(8f))
            shape(Collar, fill, edge)
        }
        if (kind == 'R') {
            drawPath(TowerStripeTop, if (white) edge else lerp(fill, Color.White, 0.75f), style = line(8f))
            drawPath(TowerStripeLow, mark, style = line(8f))
        }
        withTransform(underNeck) { shape(Foot, fill, edge) }
        if (!white) {
            if (kind == 'K' || kind == 'Q') {
                drawPath(TrimCollar, mark, style = line(9f))
                drawPath(TrimBase, mark, style = line(9f))
            }
            withTransform(underNeck) { drawPath(TrimFoot, mark, style = line(9f)) }
        }

        if (kind == 'P') {
            // the pawn carries a smaller stone
            withTransform({
                translate(0f, 8f)
                scale(0.8f, 0.8f, Offset(0f, 530f))
            }) { drawGem(white, edge, shine) }
        } else if (kind != 'N') {
            drawGem(white, edge, shine)
        }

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
