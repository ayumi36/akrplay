package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Checkers (American 8x8). The server (akrm worker) owns the rules. The board string is 32 chars,
// one per dark square 1..32 read row by row from the top: x/X = White man/king (first player, "w",
// moves up), o/O = Color man/king ("b", moves down; the board theme's accent colour), '.' = empty;
// Moves are "11-15" (step), "22x15" (jump) or "22x13x6" (multi-jump). Captures are mandatory.
// ---------------------------------------------------------------------------------------------

private fun ckRow(k: Int) = k shr 2
private fun ckCol(k: Int) = 2 * (k and 3) + (if ((k shr 2) % 2 == 0) 1 else 0)
private fun ckSq(r: Int, c: Int): Int = if (r !in 0..7 || c !in 0..7 || (r + c) % 2 != 1) -1 else r * 4 + (c shr 1)
private fun ckNums(s: String): List<Int> = Regex("\\d+").findAll(s).map { it.value.toInt() }.toList()

// The 8x8 board. legal holds the full move strings the server allows for you right now; tapping a piece
// and then its landing square sends the whole move (a multi-jump is sent as one move).
@Composable
fun CheckersBoard(
    fen: String,
    legal: List<String>,
    humanWhite: Boolean,
    lastMove: String?,
    onMove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val th = Store.boardTheme
    val board = fen.substringBefore(' ').padEnd(32, '.')
    val flip = !humanWhite
    var sel by remember(fen) { mutableStateOf<Int?>(null) }
    val moves = remember(legal) { legal.map { it to ckNums(it) }.filter { it.second.size >= 2 } }
    val last = remember(lastMove) { lastMove?.let { ckNums(it) } ?: emptyList() }
    val dark = androidx.compose.ui.graphics.lerp(th.dark, Color.Black, 0.1f)
    val light = androidx.compose.ui.graphics.lerp(th.light, Color.White, 0.1f)

    Canvas(
        modifier
            .aspectRatio(1f)
            .pointerInput(fen, legal, flip) {
                detectTapGestures { p ->
                    val s = size.width / 8f
                    var c = (p.x / s).toInt().coerceIn(0, 7)
                    var r = (p.y / s).toInt().coerceIn(0, 7)
                    if (flip) {
                        r = 7 - r
                        c = 7 - c
                    }
                    val k = ckSq(r, c)
                    if (k < 0) {
                        sel = null
                        return@detectTapGestures
                    }
                    val sq = k + 1
                    val cur = sel
                    if (cur != null) {
                        val m = moves.firstOrNull { it.second.first() == cur && it.second.last() == sq }
                        if (m != null) {
                            onMove(m.first)
                            sel = null
                            return@detectTapGestures
                        }
                    }
                    sel = if (moves.any { it.second.first() == sq } && cur != sq) sq else null
                }
            },
    ) {
        val s = size.width / 8f
        fun topLeft(k: Int): Offset {
            var r = ckRow(k)
            var c = ckCol(k)
            if (flip) {
                r = 7 - r
                c = 7 - c
            }
            return Offset(c * s, r * s)
        }
        for (r in 0..7) for (c in 0..7) {
            drawRect(if ((r + c) % 2 == 1) dark else light, Offset(c * s, r * s), Size(s, s))
        }
        for (n in last) if (n in 1..32) drawRect(th.hl.copy(alpha = 0.35f), topLeft(n - 1), Size(s, s))
        val cur = sel
        if (cur != null) drawRect(th.hl.copy(alpha = 0.6f), topLeft(cur - 1), Size(s, s))
        for (k in 0..31) {
            val ch = board[k]
            if (ch == '.') continue
            val ctr = topLeft(k) + Offset(s / 2f, s / 2f)
            val rad = s * 0.38f
            val first = ch == 'x' || ch == 'X'
            val second = if (th.pieceB != Color.Unspecified) th.pieceB else th.accent
            val base = if (first) th.whiteFill else second
            val rim = if (first) th.whiteEdge else androidx.compose.ui.graphics.lerp(second, Color.White, 0.4f)
            drawCircle(Color.Black.copy(alpha = 0.35f), rad, ctr + Offset(0f, s * 0.035f))
            drawCircle(base, rad, ctr)
            drawCircle(rim, rad, ctr, style = Stroke(s * 0.045f))
            drawCircle(rim.copy(alpha = 0.7f), rad * 0.62f, ctr, style = Stroke(s * 0.03f))
            if (ch == 'X' || ch == 'O') {
                drawCircle(Color(0xFFFFD166), rad * 0.3f, ctr)
                drawCircle(Color(0xFFB8860B), rad * 0.3f, ctr, style = Stroke(s * 0.025f))
            }
        }
        if (cur != null) {
            for (m in moves) if (m.second.first() == cur) {
                val e = m.second.last()
                drawCircle(th.hint.copy(alpha = 0.6f), s * 0.13f, topLeft(e - 1) + Offset(s / 2f, s / 2f))
            }
        }
    }
}

// A single piece in the board theme's colours: first = the white side, otherwise the coloured side.
// Used instead of the "White"/"Color" text next to the player names.
@Composable
fun CheckerSidePiece(first: Boolean, size: Dp = 16.dp) {
    val th = Store.boardTheme
    val second = if (th.pieceB != Color.Unspecified) th.pieceB else th.accent
    val base = if (first) th.whiteFill else second
    val rim = if (first) th.whiteEdge else androidx.compose.ui.graphics.lerp(second, Color.White, 0.4f)
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(base, r * 0.92f, center)
        drawCircle(rim, r * 0.92f, center, style = Stroke(this.size.minDimension * 0.09f))
        drawCircle(rim.copy(alpha = 0.7f), r * 0.55f, center, style = Stroke(this.size.minDimension * 0.06f))
    }
}

// Centre piece between the two player cards on the Checkers game screen.
@Composable
fun CheckersEmblem(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(modifier.padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White))
            Text("\u00B7", color = pal.fg.copy(alpha = 0.9f), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Box(Modifier.size(20.dp).clip(CircleShape).background(Store.boardTheme.let { if (it.pieceB != Color.Unspecified) it.pieceB else it.accent }))
        }
    }
}

// Creates a you-vs-AI Checkers game and mints the AI's token. side: "w" (White, moves first), "b" (Color) or "r".
suspend fun createCheckersGame(ai: String, side: String, name: String): String {
    val label = Ai.label(ai)
    val s = if (side == "r") listOf("w", "b").random() else side
    val v = Api.create(s, name.ifBlank { "Checkers vs $label" }, ai = label, kind = "checkers")
    Store.setAi(v.id, ai)
    val t = Api.token(v.id, "", label)
    Store.setGameToken(t.game.id, t.side, t.token)
    return v.id
}

@Composable
fun NewCheckersDialog(onDismiss: () -> Unit, onCreate: (ai: String, side: String, name: String) -> Unit) {
    val pal = LocalPal.current
    var ai by remember { mutableStateOf("claude") }
    var side by remember { mutableStateOf("w") }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("New Checkers", color = pal.fg, fontWeight = FontWeight.Bold) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(true, false).forEach { first ->
                        val on = side == (if (first) "w" else "b")
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (on) pal.fg.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { side = if (first) "w" else "b" },
                            contentAlignment = Alignment.Center,
                        ) { CheckerSidePiece(first, 32.dp) }
                    }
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
fun CheckersGamesScreen(games: List<GameSummary>?, feedError: String?, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val pal = LocalPal.current
    var createError by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val error = createError ?: feedError
    val list = games?.filter { it.kind == "checkers" }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "\u2039",
                    color = pal.fg,
                    fontSize = 34.sp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp),
                )
                Text("Checkers", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (list != null && list.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        CheckersEmblem()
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
        NewCheckersDialog(
            onDismiss = { showNew = false },
            onCreate = { ai, side, name ->
                showNew = false
                scope.launch {
                    busy = true
                    try {
                        onOpen(createCheckersGame(ai, side, name))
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

// Games tab card for Checkers, same size as the Chess card. If res/drawable-nodpi/checkers_card.webp
// exists it is used as the card image; otherwise the card art below is drawn in code.
@Composable
fun CheckersHeroCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val ctx = LocalContext.current
    val res = remember { ctx.resources.getIdentifier("checkers_card", "drawable", ctx.packageName) }
    if (res != 0) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .softShadow(18.dp, shape)
                .clip(shape)
                .clickable(onClick = onClick),
        ) {
            Image(painterResource(res), contentDescription = "Checkers", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        return
    }
    val ink = Color(0xFF4A1D12)
    val mid = Color(0xFFB85C38)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .softShadow(18.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFFFF1E6), Color(0xFFFAD4B8), Color(0xFFF0AE86))))
            .clickable(onClick = onClick),
    ) {
        val w = maxWidth
        val h = maxHeight
        Column(Modifier.align(Alignment.CenterStart).padding(start = w * 0.055f).fillMaxWidth(0.52f)) {
            Text("Checkers", fontSize = (h * 0.15f).fitSp(), fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 1, softWrap = false)
            Text("Classic 8\u00D78 duel", fontSize = (h * 0.062f).fitSp(), color = Color(0xFF8A3F22), fontWeight = FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.height(h * 0.06f))
            Row(horizontalArrangement = Arrangement.spacedBy(w * 0.012f)) {
                listOf("Classic", "vs AI").forEach { t ->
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
                    .background(Brush.horizontalGradient(listOf(Color(0xFFC2512B), Color(0xFFE5784F))))
                    .padding(horizontal = w * 0.05f, vertical = h * 0.035f),
            ) {
                Text("\u25BA  Play Now", fontSize = (h * 0.07f).fitSp(), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        val side = minOf(h * 0.78f, w * 0.38f)
        // 4x4 corner of a board: 'r' red piece, 'k' black piece, ' ' empty.
        val rows = listOf(" r r", "r r ", " k k", "k k ")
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
            val cell = (side - 6.dp) / 4
            Column {
                rows.forEachIndexed { r, row ->
                    Row {
                        row.forEachIndexed { c, ch ->
                            Box(
                                Modifier.size(cell).background(if ((r + c) % 2 == 1) Color(0xFF8A3F22) else Color(0xFFFCE7D6)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ch != ' ') {
                                    Box(
                                        Modifier
                                            .size(cell * 0.7f)
                                            .clip(CircleShape)
                                            .background(if (ch == 'r') Color.White else Color(0xFFFFC857)),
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
