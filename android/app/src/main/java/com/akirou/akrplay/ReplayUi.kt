package com.akirou.akrplay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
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
    val haptic = LocalHapticFeedback.current
    // the cursor glides between moves instead of jumping
    val cursor by animateFloatAsState(idx.toFloat(), tween(180), label = "cursor")
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF151B1F))
            .semantics { contentDescription = "Winning chance graph" }
            .pointerInput(reviews) {
                awaitEachGesture {
                    val pad = 10.dp.toPx()
                    var last = -1
                    fun pick(x: Float) {
                        val gap = (size.width - 2 * pad) / n
                        var to = ((x - pad) / gap).roundToInt().coerceIn(0, n)
                        // a rating dot close to the finger pulls the cursor onto it
                        val near = reviews.indices.filter { reviews[it].rating in DOTTED }
                            .minByOrNull { abs(pad + gap * (it + 1) - x) }
                        if (near != null && abs(pad + gap * (near + 1) - x) < 9.dp.toPx()) to = near + 1
                        if (to == last) return
                        last = to
                        val r = reviews.getOrNull(to - 1)?.rating
                        if (r != null && r in DOTTED) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scrub(to)
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position.x)
                    drag(down.id) {
                        pick(it.position.x)
                        it.consume()
                    }
                    done()
                }
            },
    ) {
        val pad = 10.dp.toPx()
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
        clipRect(bottom = mid) {
            drawPath(area, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.2f)), 0f, mid))
        }
        clipRect(top = mid) {
            drawPath(area, Brush.verticalGradient(listOf(Lavender.copy(alpha = 0.25f), Lavender.copy(alpha = 0.8f)), mid, size.height))
        }
        drawLine(Color.White.copy(alpha = 0.18f), Offset(px(0), mid), Offset(size.width - pad, mid), 1.dp.toPx())
        drawPath(line, Color.White, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val t = cursor.coerceIn(0f, reviews.size.toFloat())
        val lo = t.toInt()
        val hi = (lo + 1).coerceAtMost(reviews.size)
        val spot = Offset(
            px(lo) + (px(hi) - px(lo)) * (t - lo),
            py(lo) + (py(hi) - py(lo)) * (t - lo),
        )
        drawLine(Color.White.copy(alpha = 0.45f), Offset(spot.x, 0f), Offset(spot.x, size.height), 1.5.dp.toPx())
        reviews.forEachIndexed { i, r ->
            if (r.rating in DOTTED) {
                val c = Offset(px(i + 1), py(i + 1))
                val picked = i + 1 == idx
                if (picked) drawCircle(r.rating.color.copy(alpha = 0.35f), 11.dp.toPx(), c)
                drawCircle(Color(0xFF151B1F), (if (picked) 7.5f else 6f).dp.toPx(), c)
                drawCircle(r.rating.color, (if (picked) 6f else 4.5f).dp.toPx(), c)
            }
        }
        // on a rated move the big dot above already marks the spot
        if (reviews.getOrNull(idx - 1)?.rating?.let { it in DOTTED } != true) {
            drawCircle(Color.White, 6.dp.toPx(), spot)
            drawCircle(Lavender, 4.dp.toPx(), spot)
        }
    }
}

// Both players on one radar: accuracy by game phase, share of top moves and how rarely they slipped.
@Composable
fun ReviewRadar(reviews: List<MoveReview>) {
    val pal = LocalPal.current
    val measurer = rememberTextMeasurer()
    val axes = remember(reviews) {
        fun side(s: Int) = reviews.indices.filter { it % 2 == s }
        fun phase(s: Int, range: IntRange): Float? {
            val l = side(s).filter { it in range }
            return if (l.isEmpty()) null else l.map { reviews[it].accuracy }.average().toFloat() / 100f
        }
        fun share(s: Int, set: List<Rating>): Float {
            val l = side(s)
            return if (l.isEmpty()) 0f else l.count { reviews[it].rating in set }.toFloat() / l.size
        }
        buildList {
            for ((name, range) in listOf("Opening" to 0..19, "Middle" to 20..59, "Endgame" to 60..Int.MAX_VALUE)) {
                val w = phase(0, range)
                val b = phase(1, range)
                if (w != null && b != null) add(Triple(name, w, b))
            }
            val top = listOf(Rating.BRILLIANT, Rating.GREAT, Rating.BEST)
            add(Triple("Top moves", share(0, top), share(1, top)))
            val bad = listOf(Rating.MISTAKE, Rating.MISS, Rating.BLUNDER)
            add(Triple("Safety", 1f - share(0, bad), 1f - share(1, bad)))
        }
    }
    if (axes.size < 3) return
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = "Player comparison radar" }) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.height / 2f - 22.dp.toPx()
        fun point(i: Int, v: Float): Offset {
            val a = -Math.PI / 2 + 2 * Math.PI * i / axes.size
            return Offset(center.x + (cos(a) * radius * v).toFloat(), center.y + (sin(a) * radius * v).toFloat())
        }
        fun shape(value: (Int) -> Float) = Path().apply {
            axes.indices.forEach { i ->
                val p = point(i, value(i))
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        for (ring in 1..4) drawPath(shape { ring / 4f }, pal.line, style = Stroke(1.dp.toPx()))
        axes.indices.forEach { drawLine(pal.line, center, point(it, 1f), 1.dp.toPx()) }
        for ((values, color) in listOf(axes.map { it.second } to pal.fg, axes.map { it.third } to Lavender)) {
            val s = shape { values[it].coerceIn(0.04f, 1f) }
            drawPath(s, color.copy(alpha = 0.18f))
            drawPath(s, color, style = Stroke(2.dp.toPx()))
        }
        axes.forEachIndexed { i, axis ->
            val text = measurer.measure(axis.first, TextStyle(color = pal.dim, fontSize = 11.sp))
            val p = point(i, 1f + 13.dp.toPx() / radius)
            val dx = p.x - center.x
            val x = if (abs(dx) < 1f) p.x - text.size.width / 2f else if (dx > 0) p.x else p.x - text.size.width
            drawText(text, topLeft = Offset(x, p.y - text.size.height / 2f))
        }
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
