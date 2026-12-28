package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// Who sat on one side of a replayed game. ai = avatar key for an AI; me = the signed-in player.
class ReplayPlayer(val name: String, val ai: String? = null, val photo: String = "", val me: Boolean = false)

@Composable
fun ReplayPlayerHead(p: ReplayPlayer, white: Boolean, accuracy: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val mirror = !white // Black sits on the right with the avatar on the outside
    val avatar: @Composable () -> Unit = {
        val ai = p.ai
        if (ai != null) AiAvatar(ai, 30.dp) else if (p.me) HumanAvatar(p.name, 30.dp) else PhotoAvatar(p.name, p.photo, 30.dp)
    }
    Row(
        modifier,
        horizontalArrangement = if (mirror) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!mirror) {
            avatar()
            Spacer(Modifier.size(8.dp))
        }
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (mirror) Alignment.End else Alignment.Start) {
            Text(p.name, color = pal.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (white) "White \u2022 $accuracy" else "$accuracy \u2022 Black",
                    color = pal.fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (mirror) {
            Spacer(Modifier.size(8.dp))
            avatar()
        }
    }
}

// One side of the board: who plays it, the pieces they have taken and how far ahead they are.
@Composable
fun PlayerStrip(p: ReplayPlayer, white: Boolean, fen: String) {
    val pal = LocalPal.current
    val measurer = rememberTextMeasurer()
    val placed = fen.substringBefore(' ')
    // the opponent's pieces that are gone from the board (promotions never push a count below zero)
    val taken = buildList {
        for ((kind, start) in listOf('q' to 1, 'r' to 2, 'b' to 2, 'n' to 2, 'p' to 8)) {
            val c = if (white) kind else kind.uppercaseChar()
            repeat((start - placed.count { it == c }).coerceAtLeast(0)) { add(c) }
        }
    }
    val worth = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)
    val lead = placed.sumOf { c ->
        val v = worth[c.lowercaseChar()] ?: 0
        if (c.isUpperCase() == white) v else -v
    }
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        val ai = p.ai
        if (ai != null) AiAvatar(ai, 28.dp) else if (p.me) HumanAvatar(p.name, 28.dp) else PhotoAvatar(p.name, p.photo, 28.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            p.name,
            color = pal.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (taken.isNotEmpty()) {
            // a light tray, so black pieces stay readable on the dark screen
            val step = 11
            Canvas(
                Modifier.clip(RoundedCornerShape(8.dp)).background(Store.boardTheme.light)
                    .padding(horizontal = 4.dp)
                    .width((step * (taken.size - 1) + 18).dp).height(22.dp),
            ) {
                val s = 18.dp.toPx()
                taken.forEachIndexed { i, c ->
                    drawPiece(measurer, c, s / 2f + i * step.dp.toPx(), size.height / 2f, s, Color.Black, 1f, 1f, 0f)
                }
            }
        }
        if (lead > 0) {
            Spacer(Modifier.width(6.dp))
            Text("+$lead", color = pal.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// The game's moves in one scrolling line. Tap one to jump to it.
@Composable
fun MoveStrip(sans: List<String>, ratings: List<Rating>?, idx: Int, onPick: (Int) -> Unit) {
    val pal = LocalPal.current
    val state = rememberLazyListState()
    LaunchedEffect(idx) { state.animateScrollToItem((idx - 3).coerceAtLeast(0)) }
    LazyRow(
        Modifier.fillMaxWidth().height(34.dp),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(sans.size) { i ->
            val current = i == idx - 1
            val rating = ratings?.getOrNull(i)?.takeIf { it in DOTTED }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (i % 2 == 0) {
                    Text("${i / 2 + 1}.", color = pal.dim, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp, end = 4.dp))
                }
                Text(
                    sans[i],
                    color = if (current) Color.Black else rating?.color ?: pal.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (current) Lavender else pal.soft)
                        .clickable { onPick(i + 1) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}

private val DOTTED = setOf(Rating.BRILLIANT, Rating.GREAT, Rating.MISTAKE, Rating.MISS, Rating.BLUNDER)

// White's winning chance over the whole game. Tap or drag to move to a position.
@Composable
fun EvalGraph(reviews: List<MoveReview>, idx: Int, onScrub: (Int) -> Unit, onDone: () -> Unit) {
    val scrub by rememberUpdatedState(onScrub)
    val done by rememberUpdatedState(onDone)
    val n = reviews.size.coerceAtLeast(1)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF151B1F))
            .semantics { contentDescription = "Winning chance graph" }
            .pointerInput(n) {
                awaitEachGesture {
                    val pad = 8.dp.toPx()
                    fun at(x: Float) = ((x - pad) / (size.width - 2 * pad) * n).roundToInt().coerceIn(0, n)
                    val down = awaitFirstDown()
                    down.consume()
                    scrub(at(down.position.x))
                    drag(down.id) {
                        scrub(at(it.position.x))
                        it.consume()
                    }
                    done()
                }
            },
    ) {
        val pad = 8.dp.toPx()
        fun px(i: Int) = pad + (size.width - 2 * pad) * i / n
        // position 0 is the start of the game, position i is after move i
        fun py(i: Int) = pad + (size.height - 2 * pad) * (1f - (if (i == 0) 0.5f else reviews[i - 1].whiteWin))
        val mid = size.height / 2f
        // smooth line that never overshoots the real values
        val line = Path()
        line.moveTo(px(0), py(0))
        for (i in 1..reviews.size) {
            val half = (px(i) - px(i - 1)) / 2f
            line.cubicTo(px(i - 1) + half, py(i - 1), px(i) - half, py(i), px(i), py(i))
        }
        val area = Path()
        area.addPath(line)
        area.lineTo(px(reviews.size), mid)
        area.lineTo(px(0), mid)
        area.close()
        // above the middle White is better (light), below it Black is better (purple)
        clipRect(bottom = mid) { drawPath(area, Color.White.copy(alpha = 0.55f)) }
        clipRect(top = mid) { drawPath(area, Lavender.copy(alpha = 0.55f)) }
        drawLine(Color.White.copy(alpha = 0.18f), Offset(px(0), mid), Offset(size.width - pad, mid), 1.dp.toPx())
        drawPath(line, Color.White, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val at = idx.coerceIn(0, reviews.size)
        drawLine(Color.White.copy(alpha = 0.45f), Offset(px(at), 0f), Offset(px(at), size.height), 1.5.dp.toPx())
        reviews.forEachIndexed { i, r ->
            if (r.rating in DOTTED) {
                val c = Offset(px(i + 1), py(i + 1))
                drawCircle(Color(0xFF151B1F), 5.dp.toPx(), c)
                drawCircle(r.rating.color, 3.5.dp.toPx(), c)
            }
        }
        drawCircle(Color.White, 6.dp.toPx(), Offset(px(at), py(at)))
        drawCircle(Lavender, 4.dp.toPx(), Offset(px(at), py(at)))
    }
}

// Pill button with a drawn icon: "prev", "play", "pause", "next" or "close".
@Composable
fun IconPill(
    kind: String,
    label: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val pal = LocalPal.current
    val ink = (if (filled) Color.White else pal.fg).copy(alpha = if (enabled) 1f else 0.4f)
    Box(
        modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(if (filled) Lavender else pal.soft)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val s = size.width
            fun triangle(back: Float, tip: Float) {
                val path = Path()
                path.moveTo(s * back, s * 0.12f)
                path.lineTo(s * tip, s * 0.5f)
                path.lineTo(s * back, s * 0.88f)
                path.close()
                drawPath(path, ink)
            }
            fun bar(x: Float, w: Float) = drawRect(ink, Offset(s * x, s * 0.12f), Size(s * w, s * 0.76f))
            when (kind) {
                "prev" -> {
                    bar(0.12f, 0.14f)
                    triangle(0.88f, 0.32f)
                }
                "next" -> {
                    triangle(0.12f, 0.68f)
                    bar(0.74f, 0.14f)
                }
                "play" -> triangle(0.2f, 0.9f)
                "pause" -> {
                    bar(0.18f, 0.22f)
                    bar(0.6f, 0.22f)
                }
                else -> {
                    drawLine(ink, Offset(s * 0.18f, s * 0.18f), Offset(s * 0.82f, s * 0.82f), s * 0.13f, StrokeCap.Round)
                    drawLine(ink, Offset(s * 0.82f, s * 0.18f), Offset(s * 0.18f, s * 0.82f), s * 0.13f, StrokeCap.Round)
                }
            }
        }
    }
}
