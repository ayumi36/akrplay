package com.akirou.akrplay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SacrificeTest {
    private fun board(placement: String): CharArray {
        val b = CharArray(64) { ' ' }
        placement.split('/').forEachIndexed { row, line ->
            var file = 0
            for (ch in line) {
                if (ch.isDigit()) file += ch - '0' else b[(7 - row) * 8 + file++] = ch
            }
        }
        return b
    }

    private fun sq(name: String) = (name[0] - 'a') + (name[1] - '1') * 8

    private fun sacrifice(placement: String, move: String): Boolean {
        val before = board(placement)
        val from = sq(move.substring(0, 2))
        val to = sq(move.substring(2, 4))
        val after = before.copyOf()
        after[to] = after[from]
        after[from] = ' '
        return isSacrifice(before, after, from, to)
    }

    @Test fun greekGiftIsASacrifice() = assertTrue(sacrifice("5rk1/5ppp/8/8/8/3B4/8/6K1", "d3h7"))

    @Test fun queenGivenOnG8IsASacrifice() = assertTrue(sacrifice("5r1k/6pp/7N/8/2Q5/8/8/6K1", "c4g8"))

    // The bishop "attacks" the knight, but taking it would not answer the check.
    @Test fun otherPieceUncapturableDuringCheck() = assertFalse(sacrifice("7k/6b1/8/8/3N4/8/8/R5K1", "a1a8"))

    // The only piece attacking the checking rook is pinned.
    @Test fun checkerAttackedOnlyByPinnedPiece() = assertFalse(sacrifice("7k/6n1/8/8/8/8/1B6/4R1K1", "e1e8"))

    @Test fun defendedEvenTradeIsNotASacrifice() = assertFalse(sacrifice("4k3/8/8/4b3/8/8/3P4/1N2K3", "b1c3"))
}
