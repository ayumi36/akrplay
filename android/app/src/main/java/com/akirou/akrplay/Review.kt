package com.akirou.akrplay

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlin.math.exp

// ---------- Game review: chess.com style move ratings, computed on the phone with Stockfish ----------

enum class Rating(val icon: String, val label: String, val color: Color) {
    BRILLIANT("\uD83D\uDC8E", "Brilliant", Color(0xFF1BACA6)),
    GREAT("\u2757", "Great", Color(0xFF5C8BB0)),
    BEST("\u2B50", "Best", Color(0xFF81B64C)),
    EXCELLENT("\uD83D\uDC4D", "Excellent", Color(0xFF96BC4B)),
    GOOD("\u2705", "Good", Color(0xFF77A06B)),
    BOOK("\uD83D\uDCD6", "Book", Color(0xFFA88865)),
    INACCURACY("\u2049\uFE0F", "Inaccuracy", Color(0xFFE6B22F)),
    MISTAKE("\u2753", "Mistake", Color(0xFFE6872F)),
    MISS("\u274C", "Miss", Color(0xFFFF7769)),
    BLUNDER("\uD83D\uDC80", "Blunder", Color(0xFFFA412D)),
}

class MoveReview(val rating: Rating, val best: String?)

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

private fun sqName(i: Int): String = "${'a' + (i and 7)}${(i shr 3) + 1}"

private fun uciOf(s: ReplayStep): String {
    val promo = if (s.san[0] in 'a'..'h') Regex("([QRBN])[+#!?]*$").find(s.san)?.groupValues?.get(1)?.lowercase() else null
    return sqName(s.from) + sqName(s.to) + (promo ?: "")
}

// Winning chance (0..1) for the side to move.
private fun winChance(cp: Int, mate: Int?): Double =
    if (mate != null) (if (mate > 0) 1.0 else 0.0) else 1.0 / (1.0 + exp(-0.00368208 * cp))

private fun value(p: Char): Int = when (p.uppercaseChar()) {
    'P' -> 1
    'N', 'B' -> 3
    'R' -> 5
    'Q' -> 9
    else -> 0
}

// A piece (not a pawn or king) is left where it can be won, giving up at least 2 points.
private fun isSacrifice(before: CharArray, after: CharArray, s: ReplayStep): Boolean {
    val moved = before[s.from]
    val v = value(moved)
    if (v < 3 || v - value(before[s.to]) < 2) return false
    var cheapest = Int.MAX_VALUE
    var defended = false
    for (i in 0 until 64) {
        val p = after[i]
        if (p == ' ' || i == s.to || !reaches(after, i, s.to)) continue
        if (p.isUpperCase() == moved.isUpperCase()) {
            defended = true
        } else {
            cheapest = minOf(cheapest, if (p.uppercaseChar() == 'K') 100 else value(p))
        }
    }
    if (cheapest == Int.MAX_VALUE) return false
    // a king can't capture a defended piece
    if (cheapest == 100) return !defended
    return !defended || cheapest < v
}

// Rates every move. Returns null if the engine isn't available.
suspend fun reviewGame(ctx: Context, steps: List<ReplayStep>, onProgress: (Int) -> Unit): List<MoveReview>? {
    val uci = steps.map { uciOf(it) }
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
            loss <= 0.02 && after >= 0.45 && before < 0.95 && isSacrifice(b0, b1, s) -> Rating.BRILLIANT
            isBest && !recapture && e.second != null && before - winChance(e.second.first, e.second.second) >= 0.2 -> Rating.GREAT
            isBest -> Rating.BEST
            loss <= 0.02 -> Rating.EXCELLENT
            loss <= 0.05 -> Rating.GOOD
            prevLoss >= 0.10 && loss >= 0.10 && after >= 0.35 -> Rating.MISS
            loss <= 0.10 -> Rating.INACCURACY
            loss <= 0.20 -> Rating.MISTAKE
            else -> Rating.BLUNDER
        }
        out.add(MoveReview(rating, e.best))
        prevLoss = loss
        prevCaptureSq = if (b0[s.to] != ' ') s.to else -1
    }
    return out
}
