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
            Text(p.name, color = pal.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SideDot(white)
                Spacer(Modifier.size(4.dp))
                Text(accuracy, color = pal.dim, fontSize = 12.sp)
            }
        }
        if (mirror) {
            Spacer(Modifier.size(8.dp))
            avatar()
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
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF262421))
            .semantics { contentDescription = "Winning chance graph" }
            .pointerInput(n) {
                awaitEachGesture {
                    val pad = 6.dp.toPx()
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
        val pad = 6.dp.toPx()
        fun px(i: Int) = pad + (size.width - 2 * pad) * i / n
        // position 0 is the start of the game, position i is after move i
        fun py(i: Int) = pad + (size.height - 2 * pad) * (1f - (if (i == 0) 0.5f else reviews[i - 1].whiteWin))
        val area = Path()
        area.moveTo(0f, size.height)
        area.lineTo(0f, py(0))
        for (i in 0..reviews.size) area.lineTo(px(i), py(i))
        area.lineTo(size.width, py(reviews.size))
        area.lineTo(size.width, size.height)
        area.close()
        drawPath(area, Color.White.copy(alpha = 0.92f))
        drawLine(Color(0x80808080), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())
        reviews.forEachIndexed { i, r ->
            if (r.rating in DOTTED) {
                val c = Offset(px(i + 1), py(i + 1))
                drawCircle(r.rating.color, 4.dp.toPx(), c)
            }
        }
        val at = idx.coerceIn(0, reviews.size)
        drawLine(Lavender, Offset(px(at), 0f), Offset(px(at), size.height), 2.dp.toPx())
        drawCircle(Lavender, 5.dp.toPx(), Offset(px(at), py(at)))
        drawCircle(Color.White, 5.dp.toPx(), Offset(px(at), py(at)), style = Stroke(1.5.dp.toPx()))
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
