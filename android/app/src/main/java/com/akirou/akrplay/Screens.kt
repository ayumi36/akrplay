package com.akirou.akrplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun resultLabel(result: String, human: String, reason: String, ai: String = "Claude"): String {
    val won = (result == "1-0" && human == "w") || (result == "0-1" && human == "b")
    val head = when {
        result == "1/2-1/2" -> "Draw"
        won -> "You won"
        else -> "$ai won"
    }
    return if (reason.isBlank()) head else "$head \u00B7 $reason"
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pal.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (value.isEmpty()) Text(hint, color = pal.dim, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = pal.fg, fontSize = 16.sp),
            cursorBrush = SolidColor(Lavender),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Lavender else pal.soft)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, color = if (on) Color.Black else pal.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ConnectScreen(notice: String, onSignOut: () -> Unit, onConnected: (String) -> Unit) {
    val pal = LocalPal.current
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(notice) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            buildAnnotatedString {
                append("Akr")
                withStyle(SpanStyle(color = Lavender)) { append("Play") }
            },
            color = pal.fg,
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text("Play chess against Claude, Gemini or GPT.", color = pal.dim, fontSize = 17.sp)
        Spacer(Modifier.height(40.dp))
        Field(text, { text = it }, "akr_game_\u2026", Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text("Create a Game token in AKRM (Tokens tab), then give the same one to your AI.", color = pal.dim, fontSize = 13.sp)
        if (error.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(18.dp))
        AppButton(
            if (busy) "Connecting\u2026" else "Connect",
            onClick = {
                scope.launch {
                    busy = true
                    error = ""
                    val t = text.trim()
                    Api.token = t
                    try {
                        Api.list()
                        onConnected(t)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ApiException) {
                        Api.token = ""
                        error = if (e.code == 401) "That token is invalid or expired." else (e.message ?: "Error")
                    } catch (e: Exception) {
                        Api.token = ""
                        error = "Can't reach the server."
                    }
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = text.isNotBlank() && !busy,
        )
        Spacer(Modifier.height(18.dp))
        Text("Sign out", color = pal.dim, fontSize = 15.sp, modifier = Modifier.clickable { onSignOut() })
    }
}

@Composable
fun GameScreen(id: String, onBack: () -> Unit) {
    val pal = LocalPal.current
    var g by remember { mutableStateOf<GameView?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sel by remember { mutableStateOf<Int?>(null) }
    var promo by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var unread by remember { mutableStateOf(false) }
    val chat = remember { mutableStateListOf<String>() }
    var confirm by remember { mutableStateOf<String?>(null) }
    var resumed by remember { mutableStateOf(true) }
    var showStats by remember { mutableStateOf(false) }
    var party by remember { mutableStateOf(false) }
    var wasOver by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val ob = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) resumed = true
            else if (e == Lifecycle.Event.ON_STOP) resumed = false
        }
        owner.lifecycle.addObserver(ob)
        onDispose { owner.lifecycle.removeObserver(ob) }
    }

    LaunchedEffect(id, resumed) {
        if (!resumed) return@LaunchedEffect
        var since = g?.ver ?: -1
        while (true) {
            try {
                val v = Api.state(id, since, if (since >= 0) 20 else 0)
                if (g?.ver != v.ver) {
                    g = v
                    sel = null
                }
                since = v.ver
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.code == 400 && (e.message ?: "").startsWith("No game")) {
                    onBack()
                    return@LaunchedEffect
                }
                error = e.message
                delay(3000)
            } catch (e: Exception) {
                error = "No connection"
                delay(3000)
            }
        }
    }

    fun send(uci: String) {
        scope.launch {
            busy = true
            try {
                g = Api.move(id, uci)
                sel = null
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Move failed"
            }
            busy = false
        }
    }

    fun onSquare(sq: Int) {
        val v = g ?: return
        if (v.over || v.turn != v.human || busy) return
        val name = sqName(sq)
        val s = sel
        if (s != null) {
            val base = sqName(s) + name
            val ms = v.legal.filter { it.startsWith(base) }
            if (ms.isNotEmpty()) {
                if (ms.any { it.length == 5 }) promo = base else send(base)
                return
            }
        }
        sel = if (v.legal.any { it.startsWith(name) } && sel != sq) sq else null
    }

    val v = g
    val ai = Store.aiFor(id)
    val aiName = Ai.label(ai)
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseValue",
    )

    // Keep a log of what the AI says, for the chat panel.
    LaunchedEffect(v?.ver) {
        val s = v?.say.orEmpty()
        if (s.isNotBlank() && chat.lastOrNull() != s) {
            chat.add(s)
            if (!chatOpen) unread = true
        }
    }
    BackHandler(enabled = chatOpen) { chatOpen = false }
    BackHandler(enabled = showStats && !chatOpen) { showStats = false }

    // How the game ended, for the win/lose effects and the stats card.
    val ava0 = v?.mode == "ava"
    val decisive = v != null && v.over && (v.result == "1-0" || v.result == "0-1")
    val humanWon = v != null && v.over && !ava0 &&
        ((v.result == "1-0" && v.human == "w") || (v.result == "0-1" && v.human == "b"))
    val humanLost = decisive && !ava0 && !humanWon
    val endBoard = if (decisive && v != null) parseFen(v.fen) else null
    val winnerKingSq = endBoard?.indexOf(if (v?.result == "1-0") 'K' else 'k')?.takeIf { it >= 0 }
    val loserKingSq = endBoard?.indexOf(if (v?.result == "1-0") 'k' else 'K')?.takeIf { it >= 0 }

    // Only celebrate a game that ends while you are watching, not one you open already finished.
    LaunchedEffect(v?.over) {
        val o = v?.over ?: return@LaunchedEffect
        val prev = wasOver
        wasOver = o
        if (prev == false && o) {
            delay(800)
            Sfx.play(if (humanWon || (ava0 && decisive)) "win" else if (humanLost) "lose" else "draw")
            if (humanWon) party = true
            delay(900)
            showStats = true
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (v == null) {
            Spacer(Modifier.weight(1f))
            Text(error ?: "Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.weight(1f))
        } else {
            val ava = v.mode == "ava"
            val humanWhite = v.human == "w" || ava
            val claudeTurn = !ava && !v.over && v.turn != v.human
            val myTurn = !ava && !v.over && v.turn == v.human

            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                PlayerCard(
                    isAi = ava,
                    ai = if (ava) aiKeyOf(v.nameW) else ai,
                    name = if (ava) v.nameW else Store.playerName.ifBlank { "You" },
                    white = humanWhite,
                    active = if (ava) !v.over && v.turn == "w" else myTurn,
                    thinking = ava && !v.over && v.turn == "w",
                    pulse = pulse,
                )
                ChessEmblem(
                    subtitle = if (v.over) "Game over" else "Move ${v.moves.size / 2 + 1}",
                    modifier = Modifier.weight(1f),
                )
                PlayerCard(
                    isAi = true,
                    ai = if (ava) aiKeyOf(v.nameB) else ai,
                    name = if (ava) v.nameB else aiName,
                    white = !humanWhite,
                    active = if (ava) !v.over && v.turn == "b" else claudeTurn,
                    thinking = if (ava) !v.over && v.turn == "b" else claudeTurn,
                    pulse = pulse,
                )
            }

            Spacer(Modifier.weight(1f))

            val last = v.lastUci
            val targets: Set<Int> = sel?.let { s ->
                val pre = sqName(s)
                v.legal.filter { it.startsWith(pre) }.map { uciSq(it, 2) }.toSet()
            } ?: emptySet()
            val kingSq = if (v.check) parseFen(v.fen).indexOf(if (v.turn == "w") 'K' else 'k') else -1
            BoardFrame(Modifier.fillMaxWidth()) {
            ChessBoard(
                fen = v.fen,
                humanWhite = humanWhite,
                targets = targets,
                selected = sel,
                lastFrom = last?.let { uciSq(it, 0) },
                lastTo = last?.let { uciSq(it, 2) },
                checkSq = if (kingSq >= 0) kingSq else null,
                onTap = { onSquare(it) },
                loserKing = loserKingSq,
                winnerKing = winnerKingSq,
                dim = humanLost,
                modifier = Modifier.fillMaxWidth(),
            )
            }

            val status = when {
                ava && v.over -> avaResult(v.result, v.reason, v.nameW, v.nameB)
                ava && v.check -> "Check \u00B7 ${if (v.turn == "w") v.nameW else v.nameB}'s move"
                ava -> "${if (v.turn == "w") v.nameW else v.nameB}'s move"
                v.over -> resultLabel(v.result, v.human, v.reason, aiName)
                v.check && v.turn == v.human -> "Check \u00B7 your move"
                v.turn == v.human -> "Your move"
                v.check -> "Check \u00B7 $aiName's move"
                else -> "$aiName's move"
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                StatusPill(status, active = myTurn)
            }
            if (claudeTurn) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tell $aiName to play game ${v.id} in your chat.",
                    color = pal.dim,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            if (ava && !v.over) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tell your AIs to play game ${v.id}: ${v.nameW} as White, ${v.nameB} as Black.",
                    color = pal.dim,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            if (error != null) {
                Spacer(Modifier.height(4.dp))
                Text(error ?: "", color = pal.dim, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Spacer(Modifier.weight(1f))

            if (v.moves.isNotEmpty()) {
                val sb = StringBuilder()
                v.moves.forEachIndexed { i, m ->
                    if (i % 2 == 0) sb.append(i / 2 + 1).append(". ")
                    sb.append(m).append(' ')
                }
                val scroll = rememberScrollState()
                LaunchedEffect(v.moves.size) {
                    delay(30)
                    scroll.scrollTo(scroll.maxValue)
                }
                Text(
                    sb.toString().trim(),
                    color = pal.dim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.fillMaxWidth().horizontalScroll(scroll),
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        GameBottomBar(
            canResign = v != null && !v.over,
            unread = unread,
            onBack = onBack,
            onChat = {
                chatOpen = true
                unread = false
            },
            onResign = { confirm = "resign" },
            onDelete = { confirm = "delete" },
        )
        Spacer(Modifier.height(12.dp))
    }
    if (chatOpen) {
        ChatPanel(ai = ai, aiName = aiName, gameId = id, messages = chat, onClose = { chatOpen = false })
    }
    if (showStats && v != null) {
        val me = Store.playerName.ifBlank { "You" }
        val head = when {
            v.result == "1/2-1/2" -> "Draw"
            humanWon -> "Victory"
            humanLost -> "Defeat"
            v.result == "1-0" -> v.nameW + " won"
            else -> v.nameB + " won"
        }
        StatsCard(
            title = head,
            sub = v.reason.replaceFirstChar { it.uppercase() },
            win = humanWon || (ava0 && decisive),
            left = if (ava0) v.nameW else me,
            right = if (ava0) v.nameB else aiName,
            st = gameStats(v.moves, v.human == "w" || ava0),
            onClose = { showStats = false },
            onBack = onBack,
        )
    }
    if (party) Confetti()
    }

    val pr = promo
    if (pr != null) {
        AlertDialog(
            onDismissRequest = { promo = null },
            containerColor = pal.bg,
            title = { Text("Promote to", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("q" to "Queen", "r" to "Rook", "b" to "Bishop", "n" to "Knight").forEach { (c, label) ->
                        Chip(label, false) {
                            promo = null
                            send(pr + c)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { promo = null }) { Text("Cancel", color = pal.dim) } },
        )
    }

    val cf = confirm
    if (cf != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = pal.bg,
            title = { Text(if (cf == "resign") "Resign this game?" else "Delete this game?", color = pal.fg, fontWeight = FontWeight.Bold) },
            confirmButton = {
                AppButton(if (cf == "resign") "Resign" else "Delete", onClick = {
                    confirm = null
                    scope.launch {
                        try {
                            if (cf == "resign") {
                                g = Api.resign(id)
                            } else {
                                Api.delete(id)
                                onBack()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Failed"
                        }
                    }
                })
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel", color = pal.dim) } },
        )
    }
}
