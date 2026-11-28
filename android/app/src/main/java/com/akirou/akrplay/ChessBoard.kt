package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
) {
    val measurer = rememberTextMeasurer()
    val board = remember(fen) { parseFen(fen) }
    val tap by rememberUpdatedState(onTap)
    Canvas(
        modifier
            .aspectRatio(1f)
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
        for (sq in 0 until 64) {
            val x = toCol(sq, humanWhite) * s
            val y = toRow(sq, humanWhite) * s
            val light = ((sq and 7) + (sq shr 3)) % 2 == 1
            drawRect(if (light) Color.White else Lavender, Offset(x, y), Size(s, s))
            if (sq == lastFrom || sq == lastTo) drawRect(ink.copy(alpha = 0.14f), Offset(x, y), Size(s, s))
            if (sq == selected) drawRect(ink.copy(alpha = 0.24f), Offset(x, y), Size(s, s))
        }
        // coordinates
        val small = TextStyle(fontSize = (s * 0.2f).toSp(), fontWeight = FontWeight.SemiBold)
        for (sq in 0 until 64) {
            val col = toCol(sq, humanWhite)
            val row = toRow(sq, humanWhite)
            val x = col * s
            val y = row * s
            val light = ((sq and 7) + (sq shr 3)) % 2 == 1
            val c = if (light) Lavender else Color.White
            if (col == 0) {
                val t = measurer.measure(AnnotatedString("${1 + (sq shr 3)}"), small)
                drawText(t, color = c, topLeft = Offset(x + s * 0.06f, y + s * 0.03f))
            }
            if (row == 7) {
                val t = measurer.measure(AnnotatedString("${'a' + (sq and 7)}"), small)
                drawText(t, color = c, topLeft = Offset(x + s - t.size.width - s * 0.06f, y + s - t.size.height - s * 0.03f))
            }
        }
        if (checkSq != null) {
            val cx = toCol(checkSq, humanWhite) * s + s / 2f
            val cy = toRow(checkSq, humanWhite) * s + s / 2f
            drawCircle(ink, radius = s * 0.46f, center = Offset(cx, cy), style = Stroke(width = s * 0.07f))
        }
        // pieces
        val big = TextStyle(fontSize = (s * 0.78f).toSp())
        for (sq in 0 until 64) {
            val p = board[sq]
            if (p == ' ') continue
            val t = measurer.measure(AnnotatedString(glyph(p)), big)
            val x = toCol(sq, humanWhite) * s
            val y = toRow(sq, humanWhite) * s
            val tl = Offset(x + (s - t.size.width) / 2f, y + (s - t.size.height) / 2f)
            if (p.isUpperCase()) {
                // solid dark outline: draw the glyph shifted in 8 directions, then the white fill on top
                val o = s * 0.032f
                for (k in 0 until 8) {
                    val ang = k * (PI / 4).toFloat()
                    drawText(t, color = ink, topLeft = tl + Offset(cos(ang) * o, sin(ang) * o))
                }
                drawText(t, color = Color.White, topLeft = tl)
            } else {
                drawText(t, color = ink, topLeft = tl)
            }
        }
        // legal move hints
        for (sq in targets) {
            val cx = toCol(sq, humanWhite) * s + s / 2f
            val cy = toRow(sq, humanWhite) * s + s / 2f
            if (board[sq] != ' ') {
                drawCircle(ink.copy(alpha = 0.4f), radius = s * 0.45f, center = Offset(cx, cy), style = Stroke(width = s * 0.07f))
            } else {
                drawCircle(ink.copy(alpha = 0.3f), radius = s * 0.16f, center = Offset(cx, cy))
            }
        }
    }
}
