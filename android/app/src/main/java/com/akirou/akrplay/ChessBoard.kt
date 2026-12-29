package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Square index: a1 = 0, h1 = 7, a8 = 56, h8 = 63 (same as the worker).
fun parseFen(fen: String): CharArray {
    val b = CharArray(64) { ' ' }
    val rows = fen.substringBefore(' ').split('/')
    for (r in 0 until 8) {
        var c = 0
        for (ch in rows[r]) {
            if (ch.isDigit()) c += ch - '0' else {
                b[(7 - r) * 8 + c] = ch
                c++
            }
        }
    }
    return b
}

fun sqName(i: Int): String = "${'a' + (i and 7)}${1 + (i shr 3)}"

fun uciSq(s: String, at: Int): Int = (s[at] - 'a') + (s[at + 1] - '1') * 8

private fun toSq(col: Int, row: Int, white: Boolean): Int =
    if (white) (7 - row) * 8 + col else row * 8 + (7 - col)

private fun toCol(sq: Int, white: Boolean): Int = if (white) sq and 7 else 7 - (sq and 7)

private fun toRow(sq: Int, white: Boolean): Int = if (white) 7 - (sq shr 3) else sq shr 3

fun glyph(p: Char): String = when (p.uppercaseChar()) {
    'K' -> "\u265A"
    'Q' -> "\u265B"
    'R' -> "\u265C"
    'B' -> "\u265D"
    'N' -> "\u265E"
    else -> "\u265F"
} + "\uFE0E"

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

// What moved between two positions: the piece, an optional captured piece, an optional castling rook.
private class MoveAnim(
    val from: Int,
    val to: Int,
    val piece: Char,
    val capSq: Int,
    val capPiece: Char,
    val rookFrom: Int,
    val rookTo: Int,
    val rook: Char,
)

private class Tracker {
    var prev: CharArray? = null
}

private fun diffMove(old: CharArray?, nw: CharArray, from: Int?, to: Int?): MoveAnim? {
    if (old == null || from == null || to == null) return null
    val p = nw[to]
    val q = old[from]
    if (p == ' ' || q == ' ' || nw[from] != ' ' || p.isUpperCase() != q.isUpperCase()) return null
    if (old.contentEquals(nw)) return null
    var capSq = -1
    var capP = ' '
    if (old[to] != ' ' && old[to].isUpperCase() != q.isUpperCase()) {
        capSq = to
        capP = old[to]
    } else if (q.uppercaseChar() == 'P' && (from and 7) != (to and 7) && old[to] == ' ') {
        val ep = (from and 56) or (to and 7)
        if (old[ep] != ' ') {
            capSq = ep
            capP = old[ep]
        }
    }
    var rf = -1
    var rt = -1
    var r = ' '
    if (q.uppercaseChar() == 'K' && abs((to and 7) - (from and 7)) == 2) {
        val rank = from and 56
        if ((to and 7) == 6) {
            rf = rank + 7
            rt = rank + 5
        } else {
            rf = rank
            rt = rank + 3
        }
        r = old[rf]
        if (r == ' ') {
            rf = -1
            rt = -1
        }
    }
    return MoveAnim(from, to, q, capSq, capP, rf, rt, r)
}

// A four-point sparkle star.
private fun DrawScope.drawStar(c: Offset, r: Float, color: Color) {
    val path = Path()
    val inner = r * 0.38f
    for (i in 0 until 8) {
        val a = (i * PI / 4 - PI / 2).toFloat()
        val rad = if (i % 2 == 0) r else inner
        val x = c.x + cos(a) * rad
        val y = c.y + sin(a) * rad
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

// Undo of the move from -> to: the moved piece slides back, and a captured piece simply reappears under it.
private fun diffUndo(old: CharArray?, nw: CharArray, from: Int?, to: Int?): MoveAnim? {
    if (old == null || from == null || to == null) return null
    val p = nw[from]
    val q = old[to]
    if (p == ' ' || q == ' ' || p.isUpperCase() != q.isUpperCase()) return null
    if (old.contentEquals(nw)) return null
    var rf = -1
    var rt = -1
    var r = ' '
    if (p.uppercaseChar() == 'K' && abs((to and 7) - (from and 7)) == 2) {
        val rank = from and 56
        val rookHome = if ((to and 7) == 6) rank + 7 else rank
        val rookDest = if ((to and 7) == 6) rank + 5 else rank + 3
        r = old[rookDest]
        if (r != ' ') {
            rf = rookDest
            rt = rookHome
        }
    }
    return MoveAnim(to, from, q, -1, ' ', rf, rt, r)
}

@OptIn(ExperimentalTextApi::class)
internal fun DrawScope.drawPiece(
    m: TextMeasurer,
    p: Char,
    cx: Float,
    cy: Float,
    s: Float,
    ink: Color,
    alpha: Float,
    sc: Float,
    rot: Float,
    shine: Float = -1f,
) {
    if (alpha <= 0f) return
    val th = Store.boardTheme
    if (isRoyal(p)) {
        val white = p.isUpperCase()
        val fill = if (white) th.whiteFill else th.blackInk
        val edge = if (white) th.whiteEdge
        else if (th.blackEdge != Color.Unspecified) th.blackEdge
        else lerp(th.blackInk, Color.Black, 0.6f)
        val c = Offset(cx, cy)
        withTransform({
            scale(sc, sc, c)
            rotate(rot, c)
        }) {
            drawRoyal(p, cx, cy, s, fill, edge, alpha, shine)
        }
        return
    }
    val t = m.measure(AnnotatedString(glyph(p)), TextStyle(fontSize = (s * 0.78f).toSp()))
    val tl = Offset(cx - t.size.width / 2f, cy - t.size.height / 2f)
    val c = Offset(cx, cy)
    withTransform({
        scale(sc, sc, c)
        rotate(rot, c)
    }) {
        // soft drop shadow under every piece
        drawText(t, color = Color.Black.copy(alpha = 0.22f * alpha), topLeft = tl + Offset(0f, s * 0.035f))
        if (p.isUpperCase()) {
            // solid outline: draw the glyph shifted in 8 directions, then the fill on top
            val o = s * 0.032f
            for (k in 0 until 8) {
                val ang = k * (PI / 4).toFloat()
                drawText(t, color = th.whiteEdge.copy(alpha = alpha), topLeft = tl + Offset(cos(ang) * o, sin(ang) * o))
            }
            drawText(t, color = th.whiteFill.copy(alpha = alpha), topLeft = tl)
        } else {
            if (th.blackEdge != Color.Unspecified) {
                val o = s * 0.026f
                for (k in 0 until 8) {
                    val ang = k * (PI / 4).toFloat()
                    drawText(t, color = th.blackEdge.copy(alpha = alpha), topLeft = tl + Offset(cos(ang) * o, sin(ang) * o))
                }
            }
            drawText(t, color = th.blackInk.copy(alpha = alpha), topLeft = tl)
        }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun ChessBoard(
    fen: String,
    humanWhite: Boolean,
    targets: Set<Int>,
    selected: Int?,
    lastFrom: Int?,
    lastTo: Int?,
    checkSq: Int?,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    loserKing: Int? = null,
    winnerKing: Int? = null,
    dim: Boolean = false,
    undoFrom: Int? = null,
    undoTo: Int? = null,
    loserStyle: String = "stamp",
    arrow: Pair<Int, Int>? = null, // suggested move, drawn as from -> to
) {
    // coordinates and piece glyphs are measured again on every shine frame, so keep them all cached
    val measurer = rememberTextMeasurer(cacheSize = 32)
    // the gems catch the light now and then; the board only redraws while the sweep runs
    val shine = remember { Animatable(-1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200)
            shine.snapTo(0f)
            shine.animateTo(1f, tween(900, easing = LinearEasing))
            shine.snapTo(-1f)
        }
    }
    val board = remember(fen) { parseFen(fen) }
    val tap by rememberUpdatedState(onTap)

    // Work out the last move while composing, so the very first frame already shows the piece at its start square.
    val tracker = remember { Tracker() }
    val anim = remember(fen) {
        val a = if (undoFrom != null && undoTo != null) {
            diffUndo(tracker.prev, board, undoFrom, undoTo)
        } else {
            diffMove(tracker.prev, board, lastFrom, lastTo)
        }
        tracker.prev = board
        a
    }
    val prog = remember(anim) { Animatable(if (anim != null) 0f else 1f) }
    val burst = remember(anim) { Animatable(0f) }
    val shake = remember(anim) { Animatable(0f) }
    val seeds = remember(anim) {
        val r = Random(System.nanoTime())
        List(16) { floatArrayOf(r.nextFloat() * 2f * PI.toFloat(), 0.5f + r.nextFloat() * 0.9f, 0.05f + r.nextFloat() * 0.06f) }
    }
    val endOn = loserKing != null || winnerKing != null
    val end = remember { Animatable(if (endOn) 1f else 0f) }
    val glow = remember { Animatable(0f) }
    val bloom = remember { Animatable(0f) }
    // the suggested-move arrow grows out once the taken-back piece has settled
    val grow = remember(arrow) { Animatable(0f) }
    LaunchedEffect(arrow) {
        if (arrow == null) return@LaunchedEffect
        delay(280)
        grow.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
    }
    // the winner's king blooms stars, a resigned king waves a flag; both need a steady 0 -> 1 clock
    val flagOn = loserKing != null && loserStyle == "flag"
    LaunchedEffect(winnerKing != null, flagOn) {
        if (winnerKing == null && !flagOn) return@LaunchedEffect
        delay(900)
        while (true) {
            bloom.snapTo(0f)
            bloom.animateTo(1f, tween(2000, easing = LinearEasing))
        }
    }

    LaunchedEffect(anim) {
        val a = anim ?: return@LaunchedEffect
        launch { prog.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
        delay(268)
        val cap = a.capSq >= 0
        val promo = a.piece.uppercaseChar() == 'P' && board[a.to].uppercaseChar() != 'P'
        val mine = a.piece.isUpperCase() == humanWhite
        val hasCheck = checkSq != null && Sfx.has("check")
        Sfx.play(
            if (hasCheck) "check" else if (promo) "promote" else if (cap) "capture"
            else if (a.rookFrom >= 0) "castle" else if (mine) "move" else "move_opp",
        )
        if (cap) {
            launch { shake.animateTo(1f, tween(340, easing = LinearEasing)) }
            launch { burst.animateTo(1f, tween(560, easing = LinearOutSlowInEasing)) }
        }
        if (checkSq != null && !hasCheck) {
            delay(130)
            Sfx.play("check")
        }
    }

    LaunchedEffect(endOn) {
        if (endOn) {
            delay(450)
            end.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
            if (winnerKing != null) {
                while (true) {
                    glow.animateTo(1f, tween(1100))
                    glow.animateTo(0f, tween(1100))
                }
            }
        } else {
            end.snapTo(0f)
            glow.snapTo(0f)
        }
    }

    Canvas(
        modifier
            .aspectRatio(1f)
            .graphicsLayer {
                translationX = sin(shake.value * 6f * PI.toFloat()) * (1f - shake.value) * (size.width / 8f) * 0.08f
            }
            .pointerInput(humanWhite) {
                detectTapGestures(onTap = { o ->
                    val s = size.width / 8f
                    val col = (o.x / s).toInt().coerceIn(0, 7)
                    val row = (o.y / s).toInt().coerceIn(0, 7)
                    tap(toSq(col, row, humanWhite))
                })
            },
    ) {
        val s = size.width / 8f
        val ink = Color.Black
        val th = Store.boardTheme
        fun cxOf(sq: Int): Float = toCol(sq, humanWhite) * s + s / 2f
        fun cyOf(sq: Int): Float = toRow(sq, humanWhite) * s + s / 2f

        for (sq in 0 until 64) {
            val x = toCol(sq, humanWhite) * s
            val y = toRow(sq, humanWhite) * s
            val light = ((sq and 7) + (sq shr 3)) % 2 == 1
            drawRect(if (light) th.light else th.dark, Offset(x, y), Size(s + 0.5f, s + 0.5f))
            if (sq == lastFrom || sq == lastTo) drawRect(th.hl.copy(alpha = 0.42f), Offset(x, y), Size(s + 0.5f, s + 0.5f))
            if (sq == selected) drawRect(th.hl.copy(alpha = 0.65f), Offset(x, y), Size(s + 0.5f, s + 0.5f))
            // board coordinates: ranks on the left edge, files on the bottom edge
            val cc = if (light) th.dark else th.light
            val cs = TextStyle(fontSize = (s * 0.17f).toSp(), color = cc, fontWeight = FontWeight.Bold)
            if (th.coords && toCol(sq, humanWhite) == 0) {
                drawText(measurer, (1 + (sq shr 3)).toString(), Offset(x + s * 0.06f, y + s * 0.03f), cs)
            }
            if (th.coords && toRow(sq, humanWhite) == 7) {
                drawText(measurer, ('a' + (sq and 7)).toString(), Offset(x + s * 0.80f, y + s * 0.76f), cs)
            }
        }
        // soft sheen over the whole board
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.08f)),
                start = Offset.Zero, end = Offset(size.width, size.height),
            ),
            size = size,
        )
        if (checkSq != null && checkSq != loserKing) {
            // check: the square is tinted, with a soft glow and four corner brackets (no circle)
            val c = Offset(cxOf(checkSq), cyOf(checkSq))
            val ck = th.check
            drawRect(ck.copy(alpha = 0.30f), Offset(c.x - s / 2f, c.y - s / 2f), Size(s + 0.5f, s + 0.5f))
            drawCircle(
                Brush.radialGradient(listOf(ck.copy(alpha = 0.55f), ck.copy(alpha = 0f)), center = c, radius = s * 0.7f),
                radius = s * 0.7f, center = c,
            )
            val bl = s * 0.26f
            val bw = s * 0.07f
            val inset = s * 0.07f
            for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
                val px = c.x + sx * (s / 2f - inset)
                val py = c.y + sy * (s / 2f - inset)
                drawLine(ck, Offset(px, py), Offset(px - sx * bl, py), bw, StrokeCap.Round)
                drawLine(ck, Offset(px, py), Offset(px, py - sy * bl), bw, StrokeCap.Round)
            }
        }

        val ev = end.value
        val gv = glow.value
        // winner's king glows
        if (winnerKing != null && ev > 0f) {
            val c = Offset(cxOf(winnerKing), cyOf(winnerKing))
            val ac = th.accent
            val gr = s * (0.8f + 0.1f * gv)
            drawCircle(
                Brush.radialGradient(listOf(ac.copy(alpha = (0.55f + 0.2f * gv) * ev), ac.copy(alpha = 0f)), center = c, radius = gr),
                radius = gr, center = c,
            )
            if (th.winStyle == "brackets") {
                // four corner brackets hug the winning king's square and breathe
                val bl = s * 0.28f
                val bw = s * 0.07f
                val half = s / 2f - s * 0.05f + s * 0.04f * gv
                for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
                    val px = c.x + sx * half
                    val py = c.y + sy * half
                    drawLine(ac.copy(alpha = ev), Offset(px, py), Offset(px - sx * bl, py), bw, StrokeCap.Round)
                    drawLine(ac.copy(alpha = ev), Offset(px, py), Offset(px, py - sy * bl), bw, StrokeCap.Round)
                }
            } else {
                // stars bloom out of the winning king: each ray keeps sending stars outward, growing then fading
                val bv = bloom.value
                for (k in 0 until 10) {
                    val t = (bv + k / 10f) % 1f
                    val ang = k * 2.399f
                    val rr = s * (0.3f + 1.0f * t)
                    val fade = if (t < 0.15f) t / 0.15f else (1f - t) / 0.85f
                    val sz = s * (0.07f + 0.05f * (k % 3)) * (1.1f - 0.5f * t)
                    drawStar(
                        Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr),
                        sz,
                        ac.copy(alpha = (0.95f * ev * fade).coerceIn(0f, 1f)),
                    )
                }
            }
            drawCircle(ac.copy(alpha = 0.7f * (1f - ev)), radius = s * (0.46f + 0.9f * ev), center = c, style = Stroke(width = s * 0.05f))
        }

        val p = prog.value
        val an = if (anim != null && p < 1f) anim else null
        val e = FastOutSlowInEasing.transform(p)

        // resting pieces
        for (sq in 0 until 64) {
            val pc = board[sq]
            if (pc == ' ') continue
            if (an != null && (sq == an.to || sq == an.rookTo)) continue
            var cy = cyOf(sq)
            var rot = 0f
            var al = 1f
            var sc = 1f
            if (sq == loserKing) {
                // the king stays where it is, but dims (a little less when it resigned next to its flag)
                al = if (loserStyle == "flag") 1f - 0.35f * ev else 1f - 0.5f * ev
            }
            drawPiece(measurer, pc, cxOf(sq), cy, s, ink, al, sc, rot, shine.value)
        }

        if (an != null) {
            // captured piece shrinks and fades as the attacker lands
            if (an.capSq >= 0) {
                val cp = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                drawPiece(measurer, an.capPiece, cxOf(an.capSq), cyOf(an.capSq), s, ink, 1f - cp, 1f - 0.45f * cp, 40f * cp)
            }
            if (an.rookFrom >= 0) {
                drawPiece(
                    measurer, an.rook,
                    mix(cxOf(an.rookFrom), cxOf(an.rookTo), e), mix(cyOf(an.rookFrom), cyOf(an.rookTo), e),
                    s, ink, 1f, 1f, 0f,
                )
            }
            val lift = 1f + 0.16f * sin(PI.toFloat() * e)
            drawPiece(
                measurer, an.piece,
                mix(cxOf(an.from), cxOf(an.to), e), mix(cyOf(an.from), cyOf(an.to), e),
                s, ink, 1f, lift, 0f, shine.value,
            )
        }

        // resigned: a white flag waves next to the king
        if (loserKing != null && ev > 0f && loserStyle == "flag") {
            val c = Offset(cxOf(loserKing), cyOf(loserKing))
            val bv = bloom.value
            val baseY = c.y + s * 0.38f
            val px = c.x - s * 0.30f
            val topY = baseY - s * 0.78f * ev
            drawLine(Color(0xFFD9DEE3).copy(alpha = ev), Offset(px, baseY), Offset(px, topY), s * 0.04f, StrokeCap.Round)
            val fw = s * 0.42f
            val fh = s * 0.22f
            val n = 8
            val flag = Path()
            for (i in 0..n) {
                val u = i / n.toFloat()
                val y = topY + sin((u - bv * 2f) * 2f * PI.toFloat()) * s * 0.03f * u
                if (i == 0) flag.moveTo(px + u * fw, y) else flag.lineTo(px + u * fw, y)
            }
            for (i in n downTo 0) {
                val u = i / n.toFloat()
                val y = topY + fh + sin((u - bv * 2f) * 2f * PI.toFloat()) * s * 0.03f * u
                flag.lineTo(px + u * fw, y)
            }
            flag.close()
            drawPath(flag, Color.White.copy(alpha = 0.95f * ev))
            drawPath(flag, Color(0xFF9AA3AB).copy(alpha = ev), style = Stroke(width = s * 0.015f))
        }

        // any other loss: a red "CHECKMATE" stamp slammed across the king's square
        if (loserKing != null && ev > 0f && loserStyle != "flag") {
            val red = th.check
            // measure once at a reference size, then rescale so the stamp fits inside one square
            val ref = measurer.measure(
                AnnotatedString("CHECKMATE"),
                TextStyle(fontSize = (s * 0.2f).toSp(), fontWeight = FontWeight.Black, letterSpacing = (s * 0.006f).toSp()),
            )
            val fit = (s * 0.68f) / ref.size.width
            val t = measurer.measure(
                AnnotatedString("CHECKMATE"),
                TextStyle(fontSize = (s * 0.2f * fit).toSp(), fontWeight = FontWeight.Black, letterSpacing = (s * 0.006f * fit).toSp()),
            )
            val padX = s * 0.05f
            val padY = s * 0.025f
            val halfW = t.size.width / 2f + padX
            val halfH = t.size.height / 2f + padY
            // keep the whole stamp on the board even for a king on the edge
            val cx = cxOf(loserKing).coerceIn(halfW * 0.95f, (size.width - halfW * 0.95f).coerceAtLeast(halfW * 0.95f))
            val cy = cyOf(loserKing).coerceIn(halfH * 1.4f, (size.height - halfH * 1.4f).coerceAtLeast(halfH * 1.4f))
            val c = Offset(cx, cy)
            val slam = 1f + 1.1f * (1f - ev)
            withTransform({
                scale(slam, slam, c)
                rotate(-16f, c)
            }) {
                val tl = Offset(c.x - halfW, c.y - halfH)
                val sz = Size(halfW * 2f, halfH * 2f)
                val r = CornerRadius(s * 0.04f, s * 0.04f)
                drawRoundRect(Color.Black.copy(alpha = 0.50f * ev), tl, sz, r)
                // single outline only
                drawRoundRect(red.copy(alpha = ev), tl, sz, r, style = Stroke(width = s * 0.02f))
                drawText(t, color = red.copy(alpha = ev), topLeft = Offset(c.x - t.size.width / 2f, c.y - t.size.height / 2f))
            }
        }

        // capture particle burst
        val b = burst.value
        if (anim != null && anim.capSq >= 0 && b > 0f && b < 1f) {
            val c = Offset(cxOf(anim.capSq), cyOf(anim.capSq))
            seeds.forEachIndexed { i, pt ->
                val d = s * pt[1] * 0.75f * b
                val col = if (i % 2 == 0) th.accent else ink
                drawCircle(
                    col.copy(alpha = 1f - b),
                    radius = s * pt[2] * (1f - b),
                    center = Offset(c.x + cos(pt[0]) * d, c.y + sin(pt[0]) * d),
                )
            }
        }

        // suggested move arrow (cxOf/cyOf already handle a flipped board)
        val g = grow.value
        if (arrow != null && g > 0f) {
            val a = Offset(cxOf(arrow.first), cyOf(arrow.first))
            val b = Offset(cxOf(arrow.second), cyOf(arrow.second))
            val cols = kotlin.math.abs((arrow.first and 7) - (arrow.second and 7))
            val rows = kotlin.math.abs((arrow.first shr 3) - (arrow.second shr 3))
            val knight = cols * rows == 2
            val short = maxOf(cols, rows) == 1
            // knights bend: the long leg first, then the short one
            val corner = if (!knight) null
            else if (kotlin.math.abs(b.x - a.x) > kotlin.math.abs(b.y - a.y)) Offset(b.x, a.y) else Offset(a.x, b.y)
            // start near the edge of the square, so the piece stays visible
            val first = corner ?: b
            val start = a + (first - a) * (s * 0.36f / (first - a).getDistance())
            val leg1 = (first - start).getDistance()
            val total = leg1 + if (corner != null) (b - corner).getDistance() else 0f
            val head = s * if (short) 0.30f else 0.40f
            val half = s * if (short) 0.20f else 0.25f
            val width = s * if (short) 0.13f else 0.16f

            val reach = maxOf(head, total * g) // distance of the tip from the start
            fun at(d: Float): Offset =
                if (corner == null || d <= leg1) start + (first - start) * (d / leg1)
                else corner + (b - corner) * ((d - leg1) / (total - leg1))
            val end = at(reach)
            val base = at(reach - head)
            val dir = (end - base) / (end - base).getDistance()
            val side = Offset(-dir.y, dir.x) * half
            val tip = Path().apply {
                moveTo(end.x, end.y)
                lineTo(base.x + side.x, base.y + side.y)
                lineTo(base.x - side.x, base.y - side.y)
                close()
            }
            val shaft = Path().apply {
                moveTo(start.x, start.y)
                if (corner != null && reach - head > leg1) lineTo(corner.x, corner.y)
                lineTo(base.x, base.y)
            }
            val green = Color(0xFF5E9A32)

            // soft ring and tint on the target square
            val inset = s * 0.05f
            val tl = Offset(b.x - s / 2f + inset, b.y - s / 2f + inset)
            val box = Size(s - inset * 2f, s - inset * 2f)
            val round = CornerRadius(s * 0.14f, s * 0.14f)
            drawRoundRect(green.copy(alpha = 0.16f * g), tl, box, round)
            drawRoundRect(green.copy(alpha = 0.70f * g), tl, box, round, style = Stroke(width = s * 0.05f))

            // one layer, so shaft and head stay evenly see-through where they overlap
            drawContext.canvas.saveLayer(
                androidx.compose.ui.geometry.Rect(Offset.Zero, size),
                androidx.compose.ui.graphics.Paint().apply { alpha = 0.68f },
            )
            drawPath(
                shaft, green,
                style = Stroke(width = width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
            )
            drawPath(tip, green)
            drawContext.canvas.restore()
        }

        // legal move hints
        for (sq in targets) {
            val cx = cxOf(sq)
            val cy = cyOf(sq)
            if (board[sq] != ' ') {
                drawCircle(th.hint.copy(alpha = 0.45f), radius = s * 0.45f, center = Offset(cx, cy), style = Stroke(width = s * 0.07f))
            } else {
                drawCircle(th.hint.copy(alpha = 0.32f), radius = s * 0.16f, center = Offset(cx, cy))
            }
        }

        // the board dims a little when you lose
        if (dim && ev > 0f) drawRect(Color.Black.copy(alpha = 0.32f * ev), Offset.Zero, size)
    }
}
