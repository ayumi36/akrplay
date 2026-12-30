package com.akirou.akrplay

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// Share of one side's moves (0 = White, 1 = Black) that fall in each group. Same numbers feed the radar and the table.
class SideStats(reviews: List<MoveReview>, side: Int) {
    private val mine = reviews.filterIndexed { i, _ -> i % 2 == side }
    val moves = mine.size
    val accuracy = if (mine.isEmpty()) 0f else mine.map { it.accuracy }.average().toFloat() / 100f
    val best = share(Rating.BRILLIANT, Rating.GREAT, Rating.BEST)
    val strong = share(Rating.BRILLIANT, Rating.GREAT, Rating.BEST, Rating.EXCELLENT)
    val errorFree = 1f - share(Rating.INACCURACY, Rating.MISTAKE, Rating.MISS, Rating.BLUNDER)
    val blunderFree = 1f - share(Rating.BLUNDER)
    val values = listOf(accuracy, best, strong, errorFree, blunderFree)

    private fun share(vararg set: Rating): Float =
        if (mine.isEmpty()) 0f else mine.count { it.rating in set }.toFloat() / mine.size
}

val STAT_NAMES = listOf("Accuracy", "Best moves", "Strong", "Error-free", "Blunder-free")

// The opponent's colour: amber against the player's purple, darker on a light theme.
@Composable
fun rivalColor(): Color =
    if (LocalPal.current.bg.luminance() > 0.5f) Color(0xFFA85F00) else Color(0xFFFFB454)

private fun shortName(p: ReplayPlayer): String =
    if (p.me) "YOU" else p.name.replace("Stockfish", "SF").uppercase()

@Composable
private fun ReviewCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LocalPal.current.soft)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

// The whole review on one scrolling page, shown where the board was. Tapping a count or a move opens it on the board.
@Composable
fun GameReview(
    reviews: List<MoveReview>,
    sans: List<String>,
    whitePlayer: ReplayPlayer,
    blackPlayer: ReplayPlayer,
    scroll: ScrollState,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    result: String = "",
    reason: String = "",
) {
    val pal = LocalPal.current
    val rival = rivalColor()
    // the signed-in player is always on the left and in purple
    val left = if (blackPlayer.me) 1 else 0
    val right = 1 - left
    val players = listOf(whitePlayer, blackPlayer)
    val stats = remember(reviews) { listOf(SideStats(reviews, 0), SideStats(reviews, 1)) }
    Column(
        modifier.fillMaxWidth().padding(top = 8.dp)
            // soft fade on whichever edge has more to scroll to
            .drawWithContent {
                drawContent()
                val max = 32.dp.toPx()
                val top = minOf(scroll.value.toFloat(), max)
                val bottom = minOf((scroll.maxValue - scroll.value).toFloat(), max)
                if (top > 0f) {
                    drawRect(
                        Brush.verticalGradient(listOf(pal.bg, pal.bg.copy(alpha = 0f)), 0f, top),
                        size = Size(size.width, top),
                    )
                }
                if (bottom > 0f) {
                    drawRect(
                        Brush.verticalGradient(listOf(pal.bg.copy(alpha = 0f), pal.bg), size.height - bottom, size.height),
                        topLeft = Offset(0f, size.height - bottom),
                        size = Size(size.width, bottom),
                    )
                }
            }
            .verticalScroll(scroll)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
            val winner = when (result) {
                "1-0" -> whitePlayer
                "0-1" -> blackPlayer
                else -> null
            }
            val outcome = when {
                winner != null -> if (winner.me) "You Won!" else "${winner.name} Won"
                result.isNotBlank() && result != "*" -> "Draw"
                else -> "Match Review"
            }
            val opening = remember(sans) { openingName(sans) }
            val light = pal.bg.luminance() > 0.5f
            // gold for a win, red for a loss, quiet grey for a draw or a game between others
            val tone = when {
                winner?.me == true -> if (light) Color(0xFF9A6B00) else Color(0xFFF2C75C)
                winner != null && (whitePlayer.me || blackPlayer.me) -> Color(0xFFF06A6A)
                else -> pal.dim
            }
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier.fillMaxWidth()
                    .clip(shape)
                    .background(pal.soft)
                    .background(Brush.verticalGradient(listOf(tone.copy(alpha = 0.22f), Color.Transparent)))
                    .border(1.dp, tone.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    outcome,
                    color = pal.fg,
                    fontSize = 28.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (reason.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(reason.uppercase(), color = tone, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(tone.copy(alpha = 0.25f)))
                Spacer(Modifier.height(14.dp))
                // the two players and their accuracy live inside the result card
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(left, right).forEach { s ->
                        val acc = if (stats[s].moves == 0) "" else "${(stats[s].accuracy * 100).roundToInt()}%"
                        ReplayPlayerHead(players[s], s == 0, acc, Modifier.weight(1f), mirror = s == right)
                    }
                }
                Spacer(Modifier.height(14.dp))
                // a move is one turn by each side
                val count = "${(sans.size + 1) / 2} moves"
                Text(
                    if (opening != null) "$opening \u00B7 $count" else count,
                    color = pal.dim,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(CircleShape).background(pal.soft).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            // the three moves that changed the winning chance the most, in game order
            val moments = remember(reviews) {
                fun before(i: Int) = if (i == 0) 0.5f else reviews[i - 1].whiteWin
                reviews.indices
                    .filter { it < sans.size && kotlin.math.abs(reviews[it].whiteWin - before(it)) >= 0.08f }
                    .sortedByDescending { kotlin.math.abs(reviews[it].whiteWin - before(it)) }
                    .take(3)
                    .sorted()
            }
            if (moments.isNotEmpty()) ReviewCard {
                Row(Modifier.fillMaxWidth()) {
                    Text("KEY MOMENTS", color = pal.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (players[left].me) "YOUR WIN CHANCE" else "${shortName(players[left])} WIN CHANCE", color = pal.dim, fontSize = 11.sp, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                moments.forEach { i ->
                    fun pct(white: Float) = ((if (left == 0) white else 1f - white) * 100).roundToInt()
                    val from = pct(if (i == 0) 0.5f else reviews[i - 1].whiteWin)
                    val to = pct(reviews[i].whiteWin)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp).height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.soft)
                            .rippleClick { onPick(i + 1) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RatingIcon(reviews[i].rating, 22.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${i / 2 + 1}${if (i % 2 == 0) "." else "\u2026"} ${sans[i]}",
                            color = pal.fg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text("$from% \u2192 $to%", color = pal.dim, fontSize = 13.sp)
                    }
                }
            }

            ReviewCard { ReviewRadar(stats[left], stats[right]) }

            ReviewCard {
                @Composable
                fun line(name: String, a: String, b: String, header: Boolean = false, lead: Int = -1) {
                    Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            name,
                            color = if (header) pal.fg else pal.dim,
                            fontSize = if (header) 12.sp else 14.sp,
                            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        listOf(a to Lavender, b to rival).forEachIndexed { side, (text, color) ->
                            Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterEnd) {
                                Text(
                                    text,
                                    color = color,
                                    fontSize = if (header) 12.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    // the better value of the row sits in a soft pill of its own colour
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(color.copy(alpha = if (side == lead) 0.2f else 0f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                line("PERFORMANCE", shortName(players[left]), shortName(players[right]), header = true)
                STAT_NAMES.forEachIndexed { i, name ->
                    val a = (stats[left].values[i] * 100).roundToInt()
                    val b = (stats[right].values[i] * 100).roundToInt()
                    // no pill on a tie
                    line(name, "$a%", "$b%", lead = if (a > b) 0 else if (b > a) 1 else -1)
                }
                line("Total moves", "${stats[left].moves}", "${stats[right].moves}")
            }

            ReviewCard {
                Rating.values().filter { r -> reviews.any { it.rating == r } }.forEach { r ->
                    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                        @Composable
                        fun count(side: Int) {
                            val first = reviews.indices.firstOrNull { it % 2 == side && reviews[it].rating == r }
                            val n = reviews.indices.count { it % 2 == side && reviews[it].rating == r }
                            Box(
                                Modifier.width(40.dp).height(34.dp)
                                    .clickable(enabled = first != null) { if (first != null) onPick(first + 1) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$n", color = if (n > 0) r.color else pal.dim, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        count(left)
                        Spacer(Modifier.width(8.dp))
                        RatingIcon(r, 22.dp)
                        Text(r.label, color = pal.fg, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        RatingIcon(r, 22.dp)
                        Spacer(Modifier.width(8.dp))
                        count(right)
                    }
                }
            }

            ReviewCard {
                Text("ALL MOVES", color = pal.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                for (first in 0 until minOf(sans.size, reviews.size) step 2) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${first / 2 + 1}.", color = pal.dim, fontSize = 13.sp, modifier = Modifier.width(34.dp))
                        for (i in first..first + 1) {
                            if (i > first) Spacer(Modifier.width(6.dp))
                            if (i < minOf(sans.size, reviews.size)) {
                                Row(
                                    Modifier.weight(1f).height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.14f))
                                        .clickable { onPick(i + 1) }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(sans[i], color = pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    RatingIcon(reviews[i].rating, 22.dp)
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
    }
}

