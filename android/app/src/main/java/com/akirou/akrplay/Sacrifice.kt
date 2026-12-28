package com.akirou.akrplay

// Pure board logic for the "!!" rating (no Android types, so it can be unit tested).

private fun pieceValue(p: Char): Int = when (p.uppercaseChar()) {
    'P' -> 1
    'N', 'B' -> 3
    'R' -> 5
    'Q' -> 9
    else -> 0
}

// Static exchange on `sq`: the material the `white` side can win by capturing there, using only
// legal captures (so pinned pieces, and captures that don't answer a check, don't count).
private fun exchange(b: CharArray, sq: Int, white: Boolean): Int {
    var next: CharArray? = null
    var cheapest = Int.MAX_VALUE
    for (i in 0 until 64) {
        val p = b[i]
        if (p == ' ' || p.isUpperCase() != white || !reaches(b, i, sq)) continue
        val worth = if (p.uppercaseChar() == 'K') 100 else pieceValue(p)
        if (worth >= cheapest) continue
        val t = b.copyOf()
        t[sq] = p
        t[i] = ' '
        if (inCheck(t, white)) continue
        cheapest = worth
        next = t
    }
    val t = next ?: return 0
    return maxOf(0, pieceValue(b[sq]) - exchange(t, sq, !white))
}

// The move really gives up at least 2 points of material to the best capture on one square.
// It may be the piece that moved, or another one left behind (so pawn and king moves count too).
internal fun isSacrifice(before: CharArray, after: CharArray, from: Int, to: Int): Boolean {
    val moved = before[from]
    val taken = pieceValue(before[to])
    val white = moved.isUpperCase()
    fun lost(b: CharArray, sq: Int): Int =
        if (b[sq] != ' ' && b[sq].isUpperCase() == white && pieceValue(b[sq]) >= 3) exchange(b, sq, !white) else 0

    if (pieceValue(after[to]) == pieceValue(moved) && lost(after, to) - taken >= 2) return true

    // Getting out of check or a fork often loses a piece by force: that is not a sacrifice.
    if (inCheck(before, white) || (0 until 64).count { lost(before, it) > 0 } > 1) return false

    return (0 until 64).any { it != to && lost(after, it) - taken >= 2 }
}
