package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Tic-Tac-Toe. The server (akrm worker) owns the rules; the board string is "xo.x....o w" style:
// 9 cells row by row (x, o or .) then whose turn it is. Moves are cell numbers "1".."9".
// X is the first player ("w" in the shared game model), O is the second ("b").
// ---------------------------------------------------------------------------------------------

private val TTT_LINES = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
    listOf(0, 4, 8), listOf(2, 4, 6),
)

private fun tttWinLine(b: String): List<Int>? {
    for (l in TTT_LINES) {
        val c = b[l[0]]
        if (c != '.' && c == b[l[1]] && c == b[l[2]]) return l
    }
    return null
}

// p is the draw-on progress 0..1: the X is pen-stroked as two lines, the O sweeps around like a pen circle.
private fun DrawScope.drawX(c: Offset, r: Float, th: BoardTheme, p: Float = 1f) {
    val w = r * 0.5f
    val p1 = (p * 2f).coerceIn(0f, 1f)
    val p2 = (p * 2f - 1f).coerceIn(0f, 1f)
    for ((col, sw) in listOf(th.whiteEdge to w * 1.55f, th.whiteFill to w)) {
        if (p1 > 0f) {
            val a = Offset(c.x - r, c.y - r)
            val b = Offset(c.x + r, c.y + r)
            drawLine(col, a, Offset(a.x + (b.x - a.x) * p1, a.y + (b.y - a.y) * p1), sw, StrokeCap.Round)
        }
        if (p2 > 0f) {
            val a = Offset(c.x + r, c.y - r)
            val b = Offset(c.x - r, c.y + r)
            drawLine(col, a, Offset(a.x + (b.x - a.x) * p2, a.y + (b.y - a.y) * p2), sw, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawO(c: Offset, r: Float, th: BoardTheme, p: Float = 1f) {
    val w = r * 0.5f
    if (p >= 1f) {
        drawCircle(th.whiteEdge, r, c, style = Stroke(w * 1.55f))
        drawCircle(th.accent, r, c, style = Stroke(w))
        return
    }
    if (p <= 0f) return
    val tl = Offset(c.x - r, c.y - r)
    val sz = Size(r * 2f, r * 2f)
    drawArc(th.whiteEdge, -90f, 360f * p, false, tl, sz, style = Stroke(w * 1.55f, cap = StrokeCap.Round))
    drawArc(th.accent, -90f, 360f * p, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
}

// The 3x3 board, painted with the player's chosen board theme. onTap gets the cell index 0..8.
@Composable
fun TttBoard(fen: String, legal: List<String>, lastCell: Int?, onTap: (Int) -> Unit, modifier: Modifier = Modifier) {
    val th = Store.boardTheme
    val board = fen.substringBefore(' ').padEnd(9, '.')
    val win = tttWinLine(board)
    val hints = legal.mapNotNull { it.toIntOrNull()?.minus(1) }.toSet()
    val tap by rememberUpdatedState(onTap)
    // Draw-on animation: only marks that newly appear get animated (not ones already on the board).
    val prog = remember { List(9) { Animatable(1f) } }
    var prevBoard by remember { mutableStateOf(board) }
    LaunchedEffect(board) {
        val fresh = (0..8).filter { prevBoard[it] == '.' && board[it] != '.' }
        prevBoard = board
        if (fresh.size in 1..2) {
            for (i in fresh) {
                launch {
                    prog[i].snapTo(0f)
                    prog[i].animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                }
            }
        }
    }
    Canvas(
        modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val s = size.width / 3f
                    val c = (p.x / s).toInt().coerceIn(0, 2)
                    val r = (p.y / s).toInt().coerceIn(0, 2)
                    tap(r * 3 + c)
                }
            },
    ) {
        val s = size.width / 3f
        // One flat surface with a classic # grid instead of chess-style alternating squares.
        drawRect(androidx.compose.ui.graphics.lerp(th.light, th.dark, 0.45f), Offset.Zero, size)
        val lineCol = androidx.compose.ui.graphics.lerp(th.dark, Color.Black, 0.35f)
        val pad = s * 0.08f
        for (k in 1..2) {
            drawLine(lineCol, Offset(k * s, pad), Offset(k * s, size.height - pad), s * 0.05f, StrokeCap.Round)
            drawLine(lineCol, Offset(pad, k * s), Offset(size.width - pad, k * s), s * 0.05f, StrokeCap.Round)
        }
        if (lastCell != null && lastCell in 0..8) {
            drawRect(th.hl.copy(alpha = 0.35f), Offset((lastCell % 3) * s, (lastCell / 3) * s), Size(s, s))
        }
        for (i in 0..8) {
            val ctr = Offset((i % 3) * s + s / 2f, (i / 3) * s + s / 2f)
            when (board[i]) {
                'x' -> drawX(ctr, s * 0.24f, th, prog[i].value)
                'o' -> drawO(ctr, s * 0.24f, th, prog[i].value)
                else -> if (i in hints) drawCircle(th.hint.copy(alpha = 0.28f), s * 0.07f, ctr)
            }
        }
        if (win != null) {
            val a = Offset((win.first() % 3) * s + s / 2f, (win.first() / 3) * s + s / 2f)
            val b = Offset((win.last() % 3) * s + s / 2f, (win.last() / 3) * s + s / 2f)
            drawLine(th.hl.copy(alpha = 0.9f), a, b, s * 0.09f, StrokeCap.Round)
        }
    }
}

// Centre piece between the two player cards on the Tic-Tac-Toe game screen.
@Composable
fun TttEmblem(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(modifier.padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        Text("X \u00B7 O", color = pal.fg.copy(alpha = 0.9f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// Creates a you-vs-AI Tic-Tac-Toe game and mints the AI's token. side: "w" (X, moves first), "b" (O) or "r".
suspend fun createTttGame(ai: String, side: String, name: String): String {
    val label = Ai.label(ai)
    val s = if (side == "r") listOf("w", "b").random() else side
    val v = Api.create(s, name.ifBlank { "Tic-Tac-Toe vs $label" }, ai = label, kind = "ttt")
    Store.setAi(v.id, ai)
    val t = Api.token(v.id, "", label)
    Store.setGameToken(t.game.id, t.side, t.token)
    return v.id
}

@Composable
fun NewTttDialog(onDismiss: () -> Unit, onCreate: (ai: String, side: String, name: String) -> Unit) {
    val pal = LocalPal.current
    var ai by remember { mutableStateOf("claude") }
    var side by remember { mutableStateOf("w") }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("New Tic-Tac-Toe", color = pal.fg, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Opponent", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ai.all.forEach { k -> OpponentChip(k, ai == k, Modifier.weight(1f)) { ai = k } }
                }
                Spacer(Modifier.height(16.dp))
                Text("You play", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("X (first)", side == "w") { side = "w" }
                    Chip("O", side == "b") { side = "b" }
                    Chip("Random", side == "r") { side = "r" }
                }
                Spacer(Modifier.height(16.dp))
                Field(name, { name = it }, "Name (optional)", Modifier.fillMaxWidth())
            }
        },
        confirmButton = { AppButton("Start", onClick = { onCreate(ai, side, name.trim()) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = pal.dim) } },
    )
}

@Composable
fun TttGamesScreen(games: List<GameSummary>?, feedError: String?, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val pal = LocalPal.current
    var createError by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val error = createError ?: feedError
    val list = games?.filter { it.kind == "ttt" }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "\u2039",
                    color = pal.fg,
                    fontSize = 34.sp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp),
                )
                Text("Tic-Tac-Toe", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (list != null && list.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("X \u00B7 O", color = pal.fg, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(12.dp))
                        Text("No games yet", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Start a match against an AI.", color = pal.dim, fontSize = 15.sp)
                    }
                }
                if (list != null) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 124.dp),
                    ) {
                        items(list, key = { it.id }) { g -> GameCard(g) { onOpen(g.id) } }
                    }
                }
                if (list == null && error != null) Text(error, color = pal.dim, modifier = Modifier.align(Alignment.Center))
                if (list == null && error == null) Text("Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.Center))
            }
            if (list != null && error != null) Text(error, color = pal.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        AppButton(
            if (busy) "Creating\u2026" else "New game",
            onClick = {
                createError = null
                showNew = true
            },
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 28.dp, end = 28.dp, bottom = 36.dp).fillMaxWidth(),
            enabled = !busy,
        )
    }

    if (showNew) {
        NewTttDialog(
            onDismiss = { showNew = false },
            onCreate = { ai, side, name ->
                showNew = false
                scope.launch {
                    busy = true
                    try {
                        onOpen(createTttGame(ai, side, name))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        createError = e.message ?: "Could not create the game"
                    }
                    busy = false
                }
            },
        )
    }
}

@Composable
private fun Dp.fitSp(): TextUnit = with(LocalDensity.current) { this@fitSp.toSp() }

// Games tab card for Tic-Tac-Toe, same size as the Chess card. Tapping it opens the Tic-Tac-Toe list.
@Composable
fun TttHeroCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    // If res/drawable-nodpi/ttt_card.webp exists it is used as the card image (same as chess_card);
    // otherwise the card art below is drawn in code.
    val ctx = LocalContext.current
    val res = remember { ctx.resources.getIdentifier("ttt_card", "drawable", ctx.packageName) }
    if (res != 0) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .softShadow(18.dp, shape)
                .clip(shape)
                .clickable(onClick = onClick),
        ) {
            Image(painterResource(res), contentDescription = "Tic-Tac-Toe", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        return
    }
    val ink = Color(0xFF0F3D3A)
    val mid = Color(0xFF1FA39A)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .softShadow(18.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFEAFBF8), Color(0xFFC2F0E9), Color(0xFF92DDD3))))
            .clickable(onClick = onClick),
    ) {
        val w = maxWidth
        val h = maxHeight
        Column(Modifier.align(Alignment.CenterStart).padding(start = w * 0.055f).fillMaxWidth(0.52f)) {
            Text("Tic-Tac-Toe", fontSize = (h * 0.15f).fitSp(), fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 1, softWrap = false)
            Text("Quick 3\u00D73 duel", fontSize = (h * 0.062f).fitSp(), color = Color(0xFF1B6F69), fontWeight = FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.height(h * 0.06f))
            Row(horizontalArrangement = Arrangement.spacedBy(w * 0.012f)) {
                listOf("Quick", "vs AI").forEach { t ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.6f))
                            .padding(horizontal = w * 0.02f, vertical = h * 0.02f),
                    ) {
                        Text(t, fontSize = (h * 0.052f).fitSp(), color = ink, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(h * 0.07f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF138A82), Color(0xFF2BC4B8))))
                    .padding(horizontal = w * 0.05f, vertical = h * 0.035f),
            ) {
                Text("\u25BA  Play Now", fontSize = (h * 0.07f).fitSp(), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        val side = minOf(h * 0.78f, w * 0.38f)
        val rows = listOf("XO ", "OX ", "  X")
        val frame = RoundedCornerShape(12.dp)
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = w * 0.05f)
                .size(side)
                .softShadow(14.dp, frame)
                .clip(frame)
                .background(mid)
                .padding(3.dp),
        ) {
            val cell = (side - 6.dp) / 3
            Column {
                rows.forEachIndexed { r, row ->
                    Row {
                        row.forEachIndexed { c, ch ->
                            Box(
                                Modifier.size(cell).background(if ((r + c) % 2 == 0) Color(0xFFF1FCFA) else Color(0xFF7FD3C9)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ch != ' ') {
                                    Text(
                                        ch.toString(),
                                        fontSize = (cell * 0.62f).fitSp(),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (ch == 'X') ink else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
