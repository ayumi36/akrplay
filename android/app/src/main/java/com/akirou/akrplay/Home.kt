package com.akirou.akrplay

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun ago(ms: Long): String {
    if (ms <= 0L) return ""
    val d = (System.currentTimeMillis() - ms) / 1000
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60}m ago"
        d < 86400 -> "${d / 3600}h ago"
        else -> "${d / 86400}d ago"
    }
}

@Composable
fun Pill(text: String, filled: Boolean, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(
        modifier
            .clip(CircleShape)
            .background(if (filled) Lavender else pal.line)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text,
            color = if (filled) Color.Black else pal.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Outcome color for a finished game: win = mint, loss = rose, draw = amber. Null while it is still live.
@Composable
private fun outcomeTone(g: GameSummary): Color? {
    if (!g.over) return null
    val dark = isDarkTheme()
    val decisive = g.result == "1-0" || g.result == "0-1"
    val won = (g.result == "1-0" && g.human == "w") || (g.result == "0-1" && g.human == "b")
    return when {
        !decisive -> if (dark) Color(0xFFFFC86B) else Color(0xFFC98A12)
        won -> if (dark) Color(0xFF5BE3AE) else Color(0xFF16A06B)
        else -> if (dark) Color(0xFFFF8CA3) else Color(0xFFE0446A)
    }
}

@Composable
fun VsBadge() {
    val pal = LocalPal.current
    Box(
        Modifier
            .padding(horizontal = 8.dp)
            .size(30.dp)
            .clip(CircleShape)
            .background(Lavender.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text("vs", color = pal.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatusChip(text: String, tone: Color?, live: Boolean, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val c = tone ?: Lavender
    Row(
        modifier
            .clip(CircleShape)
            .background(if (live) Lavender else c.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!live) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(c))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text,
            color = if (live) Color.Black else if (tone != null) c else pal.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// One match card: accent bar + title + time, the two players on a tinted panel, then result chip and move count.
@Composable
fun MatchCardFrame(
    title: String,
    time: String,
    moves: String,
    status: String,
    tone: Color?,
    live: Boolean,
    onClick: () -> Unit,
    players: @Composable RowScope.() -> Unit,
) {
    val pal = LocalPal.current
    val dark = isDarkTheme()
    val shape = RoundedCornerShape(24.dp)
    val accent = tone ?: Lavender
    Column(
        Modifier
            .fillMaxWidth()
            .glass(shape)
            .then(if (live) Modifier.border(1.5.dp, Lavender.copy(alpha = 0.8f), shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(18.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(title, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (time.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(time, color = pal.dim, fontSize = 12.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Lavender.copy(alpha = if (dark) 0.12f else 0.09f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = players,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(status, tone, live, Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(10.dp))
            Text(moves, color = pal.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun GameCard(g: GameSummary, onClick: () -> Unit) {
    if (g.mode == "ava") {
        AvaCard(g, onClick)
        return
    }
    val pal = LocalPal.current
    val pvp = g.mode == "pvp"
    val ai = if (g.ai.isNotBlank()) aiKeyOf(g.ai) else Store.aiFor(g.id)
    val oppP = if (g.human == "w") g.plB else g.plW
    val aiName = if (pvp) (if (g.waiting) "Waiting\u2026" else oppP.name.ifBlank { "Opponent" }) else Ai.label(ai)
    val me = Store.playerName.ifBlank { "You" }
    val mine = !g.over && !g.waiting && g.turn == g.human
    val humanWhite = g.human == "w"
    val status = when {
        pvp && g.waiting -> "Waiting for opponent"
        g.over -> resultLabel(g.result, g.human, g.reason, aiName)
        mine -> "Your move"
        else -> "$aiName's move"
    }
    MatchCardFrame(
        title = g.name,
        time = ago(g.u),
        moves = "${g.n} moves",
        status = status,
        tone = outcomeTone(g),
        live = mine,
        onClick = onClick,
    ) {
        PlayerRow(false, ai, me, humanWhite, Modifier.weight(1f), avatar = 44.dp, label = if (g.kind == "ttt") (if (humanWhite) "X" else "O") else null, pieceFirst = if (g.kind == "checkers") humanWhite else null)
        VsBadge()
        PlayerRow(!pvp, ai, aiName, !humanWhite, Modifier.weight(1f), avatar = 44.dp, other = pvp, photo = oppP.photo, label = if (g.kind == "ttt") (if (humanWhite) "O" else "X") else null, pieceFirst = if (g.kind == "checkers") !humanWhite else null)
    }
}

@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Ai.all.forEach { AiAvatar(it, 52.dp) }
        }
        Spacer(Modifier.height(18.dp))
        Text("No games yet", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("Tap + to start a match.", color = pal.dim, fontSize = 15.sp)
    }
}

@Composable
fun OpponentChip(ai: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Lavender else pal.soft)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AiAvatar(ai, 22.dp)
        Spacer(Modifier.width(6.dp))
        Text(Ai.label(ai), color = if (on) Color.Black else pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun NewGameDialog(onDismiss: () -> Unit, onCreate: (String, String, String, Boolean, String, String) -> Unit) {
    val pal = LocalPal.current
    var side by remember { mutableStateOf("w") }
    var ai by remember { mutableStateOf("claude") }
    var name by remember { mutableStateOf("") }
    var ava by remember { mutableStateOf(false) }
    var wAi by remember { mutableStateOf("claude") }
    var bAi by remember { mutableStateOf("gpt") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("New chess game", color = pal.fg, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("You vs AI", !ava) { ava = false }
                    Chip("AI vs AI", ava) { ava = true }
                }
                Spacer(Modifier.height(16.dp))
                Text(if (ava) "White" else "Opponent", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ai.all.forEach { k ->
                        OpponentChip(k, (if (ava) wAi else ai) == k, Modifier.weight(1f)) { if (ava) wAi = k else ai = k }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (ava) {
                    Text("Black", color = pal.dim, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ai.all.forEach { k ->
                            OpponentChip(k, bAi == k, Modifier.weight(1f)) { bAi = k }
                        }
                    }
                } else {
                Text("You play", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("White", side == "w") { side = "w" }
                    Chip("Black", side == "b") { side = "b" }
                    Chip("Random", side == "r") { side = "r" }
                }
                }
                Spacer(Modifier.height(16.dp))
                Field(name, { name = it }, "Name (optional)", Modifier.fillMaxWidth())
            }
        },
        confirmButton = { AppButton("Start", onClick = { onCreate(side, name.trim(), ai, ava, wAi, bAi) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = pal.dim) } },
    )
}

@Composable
fun ChessGamesScreen(games: List<GameSummary>?, feedError: String?, onBack: () -> Unit, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    val pal = LocalPal.current
    var createError by remember { mutableStateOf<String?>(null) }
    val error = createError ?: feedError
    var showJoin by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "\u2039",
                    color = pal.fg,
                    fontSize = 34.sp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp),
                )
                Text("Chess", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            val list = games
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (list != null && list.isEmpty()) EmptyState(Modifier.align(Alignment.Center))
                if (list != null) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 104.dp),
                    ) {
                        items(list, key = { it.id }) { g -> GameCard(g) { onOpen(g.id) } }
                    }
                }
                if (list == null && error != null) Text(error ?: "", color = pal.dim, modifier = Modifier.align(Alignment.Center))
                if (list == null && error == null) Text("Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.Center))
            }
            if (list != null && error != null) Text(error ?: "", color = pal.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }

        SpeedDial(
            onCreate = onCreate,
            onJoin = {
                createError = null
                showJoin = true
            },
        )
    }

    if (showJoin) {
        JoinDialog(
            onDismiss = { showJoin = false },
            onJoin = { code ->
                showJoin = false
                scope.launch {
                    try {
                        val g = Api.join(code)
                        onOpen(g.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        createError = e.message ?: "Could not join the room"
                    }
                }
            },
        )
    }
}

