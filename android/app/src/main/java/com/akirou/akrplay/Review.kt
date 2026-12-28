package com.akirou.akrplay

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// ---------- Game review: chess.com style move ratings, computed on the phone with Stockfish ----------

// mark: the text inside the badge. Empty means the symbol is drawn instead.
enum class Rating(val mark: String, val label: String, val color: Color) {
    BRILLIANT("!!", "Brilliant", Color(0xFF1BACA6)),
    GREAT("!", "Great", Color(0xFF5C8BB0)),
    BEST("", "Best", Color(0xFF81B64C)),
    EXCELLENT("", "Excellent", Color(0xFF96BC4B)),
    GOOD("", "Good", Color(0xFF77A06B)),
    BOOK("", "Book", Color(0xFFA88865)),
    INACCURACY("?!", "Inaccuracy", Color(0xFFE6B22F)),
    MISTAKE("?", "Mistake", Color(0xFFE6872F)),
    MISS("", "Miss", Color(0xFFFF7769)),
    BLUNDER("??", "Blunder", Color(0xFFFA412D)),
}

// A puffy clay ball: soft shadow below, light from the top left, shaded lower edge.
private fun Modifier.clay(base: Color): Modifier = drawBehind {
    val d = size.minDimension
    val rad = d / 2f
    val c = center
    val soft = lerp(base, Color.White, 0.18f)
    val dark = lerp(base, Color.Black, 0.22f)
    val below = Offset(c.x, c.y + d * 0.09f)
    drawCircle(
        Brush.radialGradient(0.7f to Color.Black.copy(alpha = 0.32f), 1f to Color.Transparent, center = below, radius = rad * 1.18f),
        rad * 1.18f,
        below,
    )
    drawCircle(
        Brush.radialGradient(
            0f to lerp(soft, Color.White, 0.28f),
            0.55f to soft,
            1f to dark,
            center = Offset(c.x - rad * 0.3f, c.y - rad * 0.38f),
            radius = rad * 1.65f,
        ),
        rad,
        c,
    )
    drawOval(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), startY = d * 0.07f, endY = d * 0.37f),
        Offset(d * 0.22f, d * 0.07f),
        Size(d * 0.56f, d * 0.3f),
    )
}

// The drawn symbols, in any colour (used once for the shadow and once for the face).
private fun DrawScope.glyph(r: Rating, ink: Color) {
    val w = size.width
    val sw = w * 0.2f
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(ink, Offset(w * x1, w * y1), Offset(w * x2, w * y2), strokeWidth = sw, cap = StrokeCap.Round)
    fun shape(vararg p: Float) {
        val path = Path()
        path.moveTo(w * p[0], w * p[1])
        for (i in 2 until p.size step 2) path.lineTo(w * p[i], w * p[i + 1])
        path.close()
        drawPath(path, ink)
    }
    when (r) {
        Rating.BEST -> {
            val path = Path()
            for (i in 0 until 10) {
                val a = -Math.PI / 2 + i * Math.PI / 5
                val rad = w * if (i % 2 == 0) 0.54f else 0.25f
                val x = w * 0.5f + rad * cos(a).toFloat()
                val y = w * 0.53f + rad * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, ink)
        }
        Rating.EXCELLENT -> {
            // thumbs up
            drawRoundRect(ink, Offset(w * 0.04f, w * 0.44f), Size(w * 0.2f, w * 0.5f), CornerRadius(w * 0.09f))
            shape(0.32f, 0.46f, 0.5f, 0.06f, 0.64f, 0.12f, 0.58f, 0.4f, 0.96f, 0.42f, 0.84f, 0.94f, 0.32f, 0.94f)
        }
        Rating.GOOD -> {
            line(0.12f, 0.54f, 0.38f, 0.78f)
            line(0.38f, 0.78f, 0.88f, 0.24f)
        }
        Rating.BOOK -> {
            shape(0.04f, 0.18f, 0.46f, 0.28f, 0.46f, 0.88f, 0.04f, 0.76f)
            shape(0.96f, 0.18f, 0.54f, 0.28f, 0.54f, 0.88f, 0.96f, 0.76f)
        }
        else -> {
            line(0.18f, 0.18f, 0.82f, 0.82f)
            line(0.82f, 0.18f, 0.18f, 0.82f)
        }
    }
}

// Round clay badge with a white symbol.
@Composable
fun RatingIcon(r: Rating, side: Dp = 20.dp) {
    val shade = lerp(r.color, Color.Black, 0.35f).copy(alpha = 0.75f)
    Box(Modifier.size(side).clay(r.color), contentAlignment = Alignment.Center) {
        if (r.mark.isNotEmpty()) {
            val fs = (side.value * 0.55f).sp
            Text(
                r.mark,
                color = Color.White,
                fontSize = fs,
                lineHeight = fs,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shadow(shade, Offset(0f, 2f), 3f)),
            )
        } else {
            Canvas(Modifier.size(side * 0.6f)) {
                translate(top = size.width * 0.09f) { glyph(r, shade) }
                glyph(r, Color.White)
            }
        }
    }
}

// whiteWin: White's winning chance after the move (0..1). eval: the score text, White's view.
// accuracy: 0..100 for the mover. bestUci: the engine's move in the position before this one.
class MoveReview(val rating: Rating, val best: String?, val bestUci: String?, val whiteWin: Float, val eval: String, val accuracy: Double)

// cp and mate come from the engine for the side to move; whiteMoved says White just played.
private fun evalText(cp: Int, mate: Int?, whiteMoved: Boolean): String {
    val sign = if (whiteMoved) -1 else 1
    return when {
        mate == 0 -> if (whiteMoved) "1-0" else "0-1"
        mate != null -> (if (sign * mate < 0) "-M" else "M") + abs(mate)
        abs(cp) < 5 -> "0.0"
        else -> String.format(Locale.US, "%+.1f", sign * cp / 100.0)
    }
}

// Short main lines; a move counts as "Book" while the whole game so far follows one of them.
private val BOOK = listOf(
    "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6",
    "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6",
    "e2e4 e7e5 f1c4 g8f6",
    "e2e4 e7e5 b1c3 g8f6",
    "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3",
    "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4",
    "e2e4 c7c5 b1c3 b8c6",
    "e2e4 e7e6 d2d4 d7d5",
    "e2e4 c7c6 d2d4 d7d5",
    "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6",
    "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6",
    "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7",
    "d2d4 g8f6 c2c4 e7e6 g1f3",
    "c2c4 e7e5",
    "g1f3 d7d5",
).map { it.split(' ') }

private fun reviewSq(i: Int): String = "${'a' + (i and 7)}${(i shr 3) + 1}"

private fun uciOf(s: ReplayStep): String {
    val promo = if (s.san[0] in 'a'..'h') Regex("([QRBN])[+#!?]*$").find(s.san)?.groupValues?.get(1)?.lowercase() else null
    return reviewSq(s.from) + reviewSq(s.to) + (promo ?: "")
}

// "b1c3" -> "Knight to c3", using the board before the move.
private fun moveWords(b: CharArray, uci: String): String {
    val from = uciSq(uci, 0)
    val to = uciSq(uci, 2)
    val p = b[from].uppercaseChar()
    if (p == 'K' && kotlin.math.abs((to and 7) - (from and 7)) == 2) {
        return if ((to and 7) == 6) "Castle kingside" else "Castle queenside"
    }
    val name = when (p) {
        'N' -> "Knight"
        'B' -> "Bishop"
        'R' -> "Rook"
        'Q' -> "Queen"
        'K' -> "King"
        else -> "Pawn"
    }
    val takes = b[to] != ' ' || (p == 'P' && (from and 7) != (to and 7))
    val promo = when (uci.getOrNull(4)) {
        'q' -> ", make a Queen"
        'r' -> ", make a Rook"
        'b' -> ", make a Bishop"
        'n' -> ", make a Knight"
        else -> ""
    }
    return name + (if (takes) " takes " else " to ") + uci.substring(2, 4) + promo
}

// Winning chance (0..1) for the side to move.
private fun winChance(cp: Int, mate: Int?): Double =
    if (mate != null) (if (mate > 0) 1.0 else 0.0) else 1.0 / (1.0 + exp(-0.00368208 * cp))

// A finished review is kept on the phone, so the same game is not analysed again.
// Bump the prefix when the rating rules change.
private const val REVIEW_KEY = "v2:"

private fun packReview(list: List<MoveReview>): String =
    list.joinToString("\n") { listOf(it.rating.name, it.best.orEmpty(), it.whiteWin, it.eval, it.accuracy, it.bestUci.orEmpty()).joinToString("\t") }

private fun unpackReview(text: String, size: Int): List<MoveReview>? = runCatching {
    text.split('\n').map {
        val f = it.split('\t')
        MoveReview(Rating.valueOf(f[0]), f[1].ifEmpty { null }, f[5].ifEmpty { null }, f[2].toFloat(), f[3], f[4].toDouble())
    }.takeIf { it.size == size }
}.getOrNull()

// Rates every move. Returns null if the engine isn't available.
suspend fun reviewGame(ctx: Context, steps: List<ReplayStep>, onProgress: (Int) -> Unit): List<MoveReview>? {
    val uci = steps.map { uciOf(it) }
    val prefs = ctx.getSharedPreferences("reviews", Context.MODE_PRIVATE)
    val key = REVIEW_KEY + uci.joinToString(" ")
    prefs.getString(key, null)?.let { unpackReview(it, steps.size) }?.let { return it }
    val evals = ArrayList<Engine.Eval>()
    for (i in 0..steps.size) {
        evals.add(Engine.analyse(ctx, uci.subList(0, i), 350) ?: return null)
        onProgress(i)
    }
    val out = ArrayList<MoveReview>()
    var inBook = true
    var prevLoss = 0.0
    var prevCaptureSq = -1
    for (i in steps.indices) {
        val s = steps[i]
        val b0 = parseFen(if (i == 0) START_FEN else steps[i - 1].fen)
        val b1 = parseFen(s.fen)
        val e = evals[i]
        val next = evals[i + 1]
        val before = winChance(e.cp, e.mate)
        val after = 1.0 - winChance(next.cp, next.mate)
        val isBest = e.best == uci[i]
        val loss = if (isBest) 0.0 else (before - after).coerceAtLeast(0.0)
        val played = uci.subList(0, i + 1)
        inBook = inBook && BOOK.any { it.size >= played.size && it.subList(0, played.size) == played }
        val recapture = s.to == prevCaptureSq
        val rating = when {
            inBook -> Rating.BOOK
            loss <= 0.02 && after >= 0.45 && before < 0.95 && isSacrifice(b0, b1, s.from, s.to) -> Rating.BRILLIANT
            isBest && !recapture && e.second != null && before - winChance(e.second.first, e.second.second) >= 0.2 -> Rating.GREAT
            isBest -> Rating.BEST
            loss <= 0.02 -> Rating.EXCELLENT
            loss <= 0.05 -> Rating.GOOD
            prevLoss >= 0.10 && loss >= 0.10 && after >= 0.35 -> Rating.MISS
            loss <= 0.10 -> Rating.INACCURACY
            loss <= 0.20 -> Rating.MISTAKE
            else -> Rating.BLUNDER
        }
        val whiteWin = (if (i % 2 == 0) after else 1.0 - after).toFloat()
        // same accuracy curve Lichess uses, from the winning chance lost
        val accuracy = if (rating == Rating.BOOK) 100.0 else (103.1668 * exp(-0.04354 * loss * 100) - 3.1669).coerceIn(0.0, 100.0)
        val eval = evalText(next.cp, next.mate, i % 2 == 0)
        out.add(MoveReview(rating, e.best?.let { moveWords(b0, it) }, e.best, whiteWin, eval, accuracy))
        prevLoss = loss
        prevCaptureSq = if (b0[s.to] != ' ') s.to else -1
    }
    prefs.edit().putString(key, packReview(out)).apply()
    return out
}
