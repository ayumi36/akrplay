package com.akirou.akrplay

import androidx.activity.compose.BackHandler
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------- Rebuilds every position of a finished game from its SAN move list ----------

const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

class ReplayStep(val fen: String, val from: Int, val to: Int, val san: String, val checkSq: Int)

private class Mv(val from: Int, val to: Int, val promo: Char?, val castle: Boolean)

private fun placement(b: CharArray): String {
    val sb = StringBuilder()
    for (r in 7 downTo 0) {
        var e = 0
        for (c in 0 until 8) {
            val p = b[r * 8 + c]
            if (p == ' ') {
                e++
            } else {
                if (e > 0) {
                    sb.append(e)
                    e = 0
                }
                sb.append(p)
            }
        }
        if (e > 0) sb.append(e)
        if (r > 0) sb.append('/')
    }
    return sb.toString()
}

private fun clearPath(b: CharArray, from: Int, to: Int): Boolean {
    val sc = Integer.signum((to and 7) - (from and 7))
    val sr = Integer.signum((to shr 3) - (from shr 3))
    var c = (from and 7) + sc
    var r = (from shr 3) + sr
    while (c != (to and 7) || r != (to shr 3)) {
        if (b[r * 8 + c] != ' ') return false
        c += sc
        r += sr
    }
    return true
}

// Can the piece on `from` attack the square `to` (pawns: diagonal only)?
internal fun reaches(b: CharArray, from: Int, to: Int): Boolean {
    val p = b[from]
    if (p == ' ' || from == to) return false
    val dc = (to and 7) - (from and 7)
    val dr = (to shr 3) - (from shr 3)
    return when (p.uppercaseChar()) {
        'N' -> (abs(dc) == 1 && abs(dr) == 2) || (abs(dc) == 2 && abs(dr) == 1)
        'K' -> abs(dc) <= 1 && abs(dr) <= 1
        'P' -> abs(dc) == 1 && dr == (if (p.isUpperCase()) 1 else -1)
        'B' -> abs(dc) == abs(dr) && clearPath(b, from, to)
        'R' -> (dc == 0 || dr == 0) && clearPath(b, from, to)
        'Q' -> (abs(dc) == abs(dr) || dc == 0 || dr == 0) && clearPath(b, from, to)
        else -> false
    }
}

internal fun inCheck(b: CharArray, white: Boolean): Boolean {
    val k = b.indexOf(if (white) 'K' else 'k')
    if (k < 0) return false
    for (i in 0 until 64) {
        val p = b[i]
        if (p != ' ' && p.isUpperCase() != white && reaches(b, i, k)) return true
    }
    return false
}

private fun resolve(b: CharArray, white: Boolean, raw: String): Mv? {
    val s = raw.trim().trimEnd('+', '#', '!', '?')
    if (s.isEmpty()) return null
    val rank = if (white) 0 else 56
    if (s.startsWith("O-O-O") || s.startsWith("0-0-0")) return Mv(rank + 4, rank + 2, null, true)
    if (s.startsWith("O-O") || s.startsWith("0-0")) return Mv(rank + 4, rank + 6, null, true)

    val piece = if (s[0] in "KQRBN") s[0] else 'P'
    var body = if (piece != 'P') s.substring(1) else s
    var promo: Char? = null
    val eq = body.indexOf('=')
    if (eq >= 0) {
        promo = body.getOrNull(eq + 1)
        body = body.substring(0, eq)
    } else if (piece == 'P' && body.length >= 3 && body.last() in "QRBN") {
        promo = body.last()
        body = body.dropLast(1)
    }
    body = body.replace("x", "").replace("-", "").replace(":", "")
    if (body.length < 2) return null
    if (body[body.length - 2] !in 'a'..'h' || body.last() !in '1'..'8') return null
    val to = uciSq(body, body.length - 2)
    val dis = body.dropLast(2)

    if (piece == 'P') {
        val me = if (white) 'P' else 'p'
        val dir = if (white) 8 else -8
        if (dis.isNotEmpty()) {
            if (dis[0] !in 'a'..'h') return null
            val fr = (to shr 3) - (if (white) 1 else -1)
            if (fr !in 0..7) return null
            val from = fr * 8 + (dis[0] - 'a')
            return if (b[from] == me) Mv(from, to, promo, false) else null
        }
        val f1 = to - dir
        if (f1 in 0..63 && b[f1] == me) return Mv(f1, to, promo, false)
        val f2 = to - 2 * dir
        if (f2 in 0..63 && b[f2] == me) return Mv(f2, to, promo, false)
        return null
    }

    val me = if (white) piece else piece.lowercaseChar()
    val tp = b[to]
    if (tp != ' ' && tp.isUpperCase() == white) return null
    for (i in 0 until 64) {
        if (b[i] != me) continue
        val okFile = dis.none { it in 'a'..'h' && (i and 7) != it - 'a' }
        val okRank = dis.none { it in '1'..'8' && (i shr 3) != it - '1' }
        if (!okFile || !okRank) continue
        if (!reaches(b, i, to)) continue
        val t = b.copyOf()
        t[to] = me
        t[i] = ' '
        if (inCheck(t, white)) continue
        return Mv(i, to, null, false)
    }
    return null
}

private fun applyMv(b: CharArray, white: Boolean, m: Mv) {
    if (m.castle) {
        val rank = m.from and 56
        val king = b[m.from]
        b[m.from] = ' '
        b[m.to] = king
        if ((m.to and 7) == 6) {
            b[rank + 5] = b[rank + 7]
            b[rank + 7] = ' '
        } else {
            b[rank + 3] = b[rank]
            b[rank] = ' '
        }
        return
    }
    val p = b[m.from]
    val emptyTarget = b[m.to] == ' '
    if (p.uppercaseChar() == 'P' && emptyTarget && (m.from and 7) != (m.to and 7)) {
        b[(m.from and 56) or (m.to and 7)] = ' ' // en passant
    }
    b[m.from] = ' '
    val pr = m.promo
    b[m.to] = if (pr != null) (if (white) pr.uppercaseChar() else pr.lowercaseChar()) else p
}

// One step per half-move. Stops early (returns what it has) if a move can't be understood.
fun buildReplay(moves: List<String>): List<ReplayStep> {
    val out = ArrayList<ReplayStep>()
    val b = parseFen(START_FEN)
    var white = true
    for (san in moves) {
        val m = resolve(b, white, san) ?: break
        applyMv(b, white, m)
        white = !white
        val chk = if (san.endsWith("+") || san.endsWith("#")) b.indexOf(if (white) 'K' else 'k') else -1
        out.add(ReplayStep(placement(b) + (if (white) " w" else " b"), m.from, m.to, san, chk))
    }
    return out
}

// ---------- Full-screen fast replay ----------

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReplayScreen(
    moves: List<String>,
    humanWhite: Boolean,
    whitePlayer: ReplayPlayer,
    blackPlayer: ReplayPlayer,
    onClose: () -> Unit,
) {
    val pal = LocalPal.current
    val steps = remember(moves) { buildReplay(moves) }
    var idx by remember { mutableStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var fast by remember { mutableStateOf(false) }
    var resume by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var reviewOn by remember { mutableStateOf(false) }
    var reviews by remember(moves) { mutableStateOf<List<MoveReview>?>(null) }
    var reviewStatus by remember(moves) { mutableStateOf("") }

    LaunchedEffect(reviewOn, moves) {
        if (!reviewOn || reviews != null) return@LaunchedEffect
        reviewStatus = "Analysing\u2026"
        reviews = reviewGame(ctx, steps) { reviewStatus = "Analysing\u2026 $it / ${steps.size}" }
        reviewStatus = if (reviews == null) "Stockfish is not available" else ""
    }

    LaunchedEffect(playing, fast) {
        if (!playing) return@LaunchedEffect
        while (idx < steps.size) {
            // the board plays its move sound 268ms into each move, so never step faster than that
            delay(if (fast) 330L else 520L)
            idx++
        }
        playing = false
    }
    BackHandler(enabled = true) { onClose() }

    // Stepping back by exactly one move slides that move back (with its sound); bigger jumps just snap.
    val prevIdx = remember { intArrayOf(0) }
    val undoStep = if (prevIdx[0] == idx + 1) steps.getOrNull(idx) else null
    SideEffect { prevIdx[0] = idx }

    // Paused on a bad move: show it, then slide it back and draw the engine's move on the position before it.
    val review = if (reviewOn) reviews?.getOrNull(idx - 1) else null
    val badMove = review?.bestUci != null &&
        review.rating in listOf(Rating.INACCURACY, Rating.MISTAKE, Rating.MISS, Rating.BLUNDER)
    var bestAt by remember { mutableStateOf(0) }
    LaunchedEffect(idx, playing, reviewOn, reviews) {
        bestAt = 0
        if (!playing && badMove) {
            delay(900L)
            bestAt = idx
        }
    }
    val showingBest = badMove && !playing && bestAt == idx

    // shared by the slider and the graph: playback pauses while dragging and resumes on release
    fun scrub(to: Int) {
        if (playing) {
            resume = true
            playing = false
        }
        idx = to.coerceIn(0, steps.size)
    }
    fun scrubDone() {
        if (resume) {
            resume = false
            if (idx < steps.size) playing = true
        }
    }

    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(pal.bg)
            .clickable(interactionSource = src, indication = null, onClick = {}),
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Match replay",
                    color = pal.fg,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Chip("Review", reviewOn) {
                    reviewOn = !reviewOn
                    if (reviewOn) {
                        playing = false
                        idx = 0
                    }
                }
                Spacer(Modifier.size(8.dp))
                Chip(if (fast) "2x" else "1x", fast) { fast = !fast }
            }

            val step = if (idx == 0) null else steps.getOrNull(idx - 1)
            val before = if (showingBest) steps.getOrNull(idx - 2) else null
            // the board takes the full width, and shrinks only when the screen is too short for what's below it
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val full = maxWidth + 14.dp
            // the summary card needs room below the board; on moves the board can be full width
            val summary = reviewOn && step == null && reviews != null
            val reserve = if (reviewOn) 150.dp else 124.dp // the summary card scrolls instead of shrinking the board
            val shownFen = if (showingBest) before?.fen ?: START_FEN else step?.fen ?: START_FEN
            val side = minOf(full, maxOf(maxHeight - reserve, 200.dp))
            // glide between sizes; at full size the board reaches nearly to the screen edges
            val boardWidth by androidx.compose.animation.core.animateDpAsState(
                if (side >= full) maxWidth + 28.dp else side,
                androidx.compose.animation.core.tween(320),
                label = "board",
            )
            // scrolling up glides the board out of the way to show the rest of the card
            val scroll = rememberScrollState()
            LaunchedEffect(summary) { if (!summary) scroll.animateScrollTo(0) }
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            // the far side's player sits above the board (the summary card already names both)
            androidx.compose.animation.AnimatedVisibility(
                visible = !summary,
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(320)) +
                    androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(320)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)) +
                    androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(320)),
            ) { PlayerStrip(if (humanWhite) blackPlayer else whitePlayer, !humanWhite, shownFen) }
            BoardFrame(
                Modifier.layout { measurable, c ->
                    val w = boardWidth.roundToPx()
                    val placed = measurable.measure(c.copy(minWidth = w, maxWidth = w))
                    layout(c.maxWidth, placed.height) { placed.place((c.maxWidth - w) / 2, 0) }
                },
            ) {
                Box(Modifier.fillMaxWidth()) {
                    ChessBoard(
                        fen = if (showingBest) before?.fen ?: START_FEN else step?.fen ?: START_FEN,
                        humanWhite = humanWhite,
                        targets = emptySet(),
                        selected = null,
                        lastFrom = step?.from,
                        lastTo = step?.to,
                        checkSq = (if (showingBest) before else step)?.checkSq?.takeIf { it >= 0 },
                        onTap = {},
                        modifier = Modifier.fillMaxWidth(),
                        undoFrom = if (showingBest) step?.from else undoStep?.from,
                        undoTo = if (showingBest) step?.to else undoStep?.to,
                        arrow = review?.bestUci?.takeIf { showingBest }?.let { uciSq(it, 0) to uciSq(it, 2) },
                    )
                    // rating badge on the corner of the piece that just moved
                    val mark = if (reviewOn) reviews?.getOrNull(idx - 1) else null
                    if (mark != null && step != null) {
                        BoxWithConstraints(Modifier.matchParentSize()) {
                            val cell = maxWidth / 8
                            val at = if (showingBest) step.from else step.to // where the piece stands right now
                            val col = if (humanWhite) at and 7 else 7 - (at and 7)
                            val row = if (humanWhite) 7 - (at shr 3) else at shr 3
                            val badge = cell * 0.46f
                            val x = (cell * (col + 1) - badge * 0.7f).coerceAtMost(maxWidth - badge)
                            // if the best-move arrow leaves this square upwards, drop the badge to the bottom corner
                            val best = review?.bestUci?.takeIf { showingBest }
                            val arrowUp = best != null && uciSq(best, 0) == at && uciSq(best, 2).let { to ->
                                val toRow = if (humanWhite) 7 - (to shr 3) else to shr 3
                                val toCol = if (humanWhite) to and 7 else 7 - (to and 7)
                                toRow < row && row - toRow >= kotlin.math.abs(toCol - col)
                            }
                            val y = if (arrowUp) (cell * (row + 1) - badge * 0.7f).coerceAtMost(maxHeight - badge)
                            else (cell * row - badge * 0.3f).coerceAtLeast(0.dp)
                            Box(Modifier.offset(x, y)) { RatingIcon(mark.rating, badge) }
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = !summary,
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(320)) +
                    androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(320)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)) +
                    androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(320)),
            ) { PlayerStrip(if (humanWhite) whitePlayer else blackPlayer, humanWhite, shownFen) }

            Spacer(Modifier.height(10.dp))
            Box(
                // on a bad move, tapping this line switches between the move played and the best move
                Modifier.fillMaxWidth().clickable(enabled = badMove) {
                    playing = false
                    bestAt = if (showingBest) 0 else idx
                },
                contentAlignment = Alignment.Center,
            ) {
                // engine score for this position, from White's view
                val score = if (reviewOn) reviews?.getOrNull(idx - 1)?.eval else null
                Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (steps.isEmpty()) "No moves to replay"
                    else if (step == null) (if (reviewOn && reviews != null) "Game review" else "Start")
                    else if (showingBest) "Best move instead of ${step.san} \u00B7 tap to see it played"
                    else if (badMove) "Move $idx / ${steps.size} \u00B7 ${step.san} \u00B7 tap for best"
                    else "Move $idx / ${steps.size} \u00B7 ${step.san}",
                    color = pal.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (score != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        score,
                        color = pal.fg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(pal.soft)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                }
            }
            if (reviewOn) {
                Spacer(Modifier.height(6.dp))
                val done = reviews
                val current = done?.getOrNull(idx - 1)
                // next move (after this one, wrapping round) where `side` got the rating `r`
                fun jump(side: Int, r: Rating) {
                    val list = done ?: return
                    val hits = list.indices.filter { it % 2 == side && list[it].rating == r }
                    val next = hits.firstOrNull { it + 1 > idx } ?: hits.firstOrNull() ?: return
                    playing = false
                    idx = next + 1
                }
                val showBest = current != null && current.best != null &&
                    current.rating in listOf(Rating.INACCURACY, Rating.MISTAKE, Rating.MISS, Rating.BLUNDER)
                if (done != null && current == null) {
                    // totals, read top down: who played and how well, then one row per rating
                    // (White's count on the left, Black's on the right). Tap a count to see that move.
                    // the card fades and rises in while the board makes room for it
                    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.tween(320)) }
                    Column(
                        Modifier
                            .graphicsLayer {
                                alpha = shown.value
                                translationY = (1f - shown.value) * 24.dp.toPx()
                            }
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.soft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(whitePlayer, blackPlayer).forEachIndexed { s, p ->
                                val mine = done.indices.filter { it % 2 == s }.map { done[it].accuracy }
                                val acc = if (mine.isEmpty()) "" else "${mine.average().roundToInt()}%"
                                ReplayPlayerHead(p, s == 0, acc, Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        ReviewRadar(done)
                        Spacer(Modifier.height(4.dp))
                        // one row per rating: White's count and icon, the name, Black's icon and count
                        Rating.values().filter { r -> done.any { it.rating == r } }.forEach { r ->
                            Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                                @Composable
                                fun count(side: Int) {
                                    val n = done.indices.count { it % 2 == side && done[it].rating == r }
                                    Box(
                                        Modifier.width(40.dp).height(32.dp).clickable(enabled = n > 0) { jump(side, r) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("$n", color = if (n > 0) r.color else pal.dim, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                count(0)
                                Spacer(Modifier.width(8.dp))
                                RatingIcon(r, 20.dp)
                                Text(
                                    r.label,
                                    color = pal.fg,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                                RatingIcon(r, 20.dp)
                                Spacer(Modifier.width(8.dp))
                                count(1)
                            }
                        }
                    }
                } else {
                    Row(
                        // tap to go to this player's next move with the same rating
                        Modifier.fillMaxWidth().clickable(enabled = current != null) {
                            if (current != null) jump((idx - 1) % 2, current.rating)
                        },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (current != null) {
                            RatingIcon(current.rating, 22.dp)
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            if (current == null) reviewStatus
                            else current.rating.label + if (showBest) "  \u00B7  best was ${current.best}" else "",
                            color = current?.rating?.color ?: pal.dim,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            // Some move could not be read: say so instead of silently stopping short
            if (steps.size < moves.size) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Couldn't read move ${steps.size + 1} (${moves[steps.size]}), replay ends at move ${steps.size}",
                    color = pal.dim,
                    fontSize = 12.sp,
                )
            }
            }
            }
            Spacer(Modifier.height(6.dp))
            if (steps.isNotEmpty()) {
                MoveStrip(steps.map { it.san }, if (reviewOn) reviews?.map { it.rating } else null, idx) {
                    scrub(it)
                    scrubDone()
                }
                Spacer(Modifier.height(6.dp))
            }
            val graph = if (reviewOn) reviews else null
            if (graph != null) {
                EvalGraph(graph, idx, ::scrub, ::scrubDone)
            } else {
            val trackColors = SliderDefaults.colors(
                thumbColor = Lavender,
                activeTrackColor = Lavender,
                inactiveTrackColor = pal.line,
            )
            // Drag to scrub forward and backward like a video; playback pauses while dragging and resumes on release.
            Slider(
                value = idx.toFloat(),
                onValueChange = { scrub(it.roundToInt()) },
                onValueChangeFinished = { scrubDone() },
                valueRange = 0f..steps.size.toFloat().coerceAtLeast(1f),
                colors = trackColors,
                track = { st ->
                    // no gap around the thumb (that was the dark box)
                    SliderDefaults.Track(sliderState = st, colors = trackColors, thumbTrackGapSize = 0.dp)
                },
                thumb = {
                    // purple filled circle with a bold white outline
                    Box(
                        Modifier
                            .size(26.dp)
                            .background(Lavender, CircleShape)
                            .border(3.dp, Color.White, CircleShape),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = steps.isNotEmpty(),
            )
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconPill("prev", "Previous move", Modifier.weight(1f), enabled = idx > 0) {
                    playing = false
                    if (idx > 0) idx--
                }
                IconPill(if (playing) "pause" else "play", if (playing) "Pause" else "Play", Modifier.weight(1.4f), filled = true) {
                    if (!playing && idx >= steps.size) idx = 0
                    playing = !playing
                }
                IconPill("next", "Next move", Modifier.weight(1f), enabled = idx < steps.size) {
                    playing = false
                    if (idx < steps.size) idx++
                }
                IconPill("close", "Close", Modifier.weight(0.8f), onClick = onClose)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
