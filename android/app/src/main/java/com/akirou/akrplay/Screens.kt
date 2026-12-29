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
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.runtime.CompositionLocalProvider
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
    // a reason that only repeats the headline ("Draw · draw") is left out
    return if (reason.isBlank() || reason.equals(head, ignoreCase = true)) head else "$head \u00B7 $reason"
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
    var replay by remember { mutableStateOf(false) }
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
                if (e.kind == "game_not_found") {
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
                sel = null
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
    val ttt = v?.kind == "ttt"

    // Stockfish plays your seat in a you-vs-AI chess game (Claude plays the other side as usual).
    val sfCtx = androidx.compose.ui.platform.LocalContext.current
    var sfLevel by remember { mutableStateOf(0) }
    val sfLabels = listOf("Off", "Lv 5", "Lv 10", "Max")
    val sfActions: List<Pair<String, () -> Unit>> =
        if (v != null && !v.over && v.kind == "chess" && v.mode == "") {
            listOf("Stockfish plays for me: ${sfLabels[sfLevel]}" to { sfLevel = (sfLevel + 1) % sfLabels.size })
        } else emptyList()
    LaunchedEffect(v?.ver, sfLevel) {
        val gv = v ?: return@LaunchedEffect
        if (sfLevel == 0 || gv.over || gv.kind != "chess" || gv.mode != "" || gv.turn != gv.human || busy) return@LaunchedEffect
        delay(400)
        val skill = when (sfLevel) { 1 -> 5; 2 -> 10; else -> 20 }
        val bm = Engine.best(sfCtx, gv.fen, if (sfLevel == 3) 3000 else 400, skill)
        if (bm == null) {
            error = "Stockfish is not available in this build"
            return@LaunchedEffect
        }
        val mv = if (bm in gv.legal) bm else gv.legal.firstOrNull { it.startsWith(bm.take(4)) } ?: return@LaunchedEffect
        send(mv)
    }

    // Stockfish as the opponent: the app computes its move and plays it on the AI seat.
    val sfOpp = v != null && v.mode == "" && v.kind == "chess" && isStockfish(v.ai)
    LaunchedEffect(v?.ver, resumed) {
        val gv = v ?: return@LaunchedEffect
        if (!resumed || !sfOpp || gv.over || gv.turn == gv.human) return@LaunchedEffect
        delay(500)
        val level = stockfishLevel(gv.ai)
        val bm = Engine.best(sfCtx, gv.fen, 200 + level * 90, level)
        if (bm == null) {
            error = "Stockfish is not available in this build"
            return@LaunchedEffect
        }
        val mv = if (bm in gv.legal) bm else gv.legal.firstOrNull { it.startsWith(bm.take(4)) } ?: bm
        val side = if (gv.human == "w") "b" else "w"
        while (true) {
            try {
                var token = Store.gameToken(id, side)
                if (token.isBlank()) {
                    token = Api.token(id, "", gv.ai).token
                    Store.setGameToken(id, side, token)
                }
                Api.aiMove(id, mv, token)
                error = null
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Stockfish move failed"
                delay(4000)
            }
        }
    }

    fun onCell(i: Int) {
        val gv = g ?: return
        if (gv.over || gv.turn != gv.human || busy) return
        val m = (i + 1).toString()
        if (m in gv.legal) send(m)
    }

    val pvp = v?.mode == "pvp"
    val ai = if (v != null && v.ai.isNotBlank()) aiKeyOf(v.ai) else Store.aiFor(id)
    val oppP = v?.opp() ?: Person()
    val aiName = if (pvp) oppP.name.ifBlank { "Opponent" } else if (sfOpp) v?.ai.orEmpty() else Ai.label(ai)
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseValue",
    )

    // The chat panel shows what the AI said. The server keeps the recent history, so reopening a game
    // brings it back; an older server only sends the latest line, which is appended as before.
    LaunchedEffect(v?.ver) {
        val vv = v ?: return@LaunchedEffect
        val s = vv.say
        if (vv.chat.isNotEmpty()) {
            if (vv.chat != chat.toList()) {
                chat.clear()
                chat.addAll(vv.chat)
                if (s.isNotBlank() && !chatOpen) unread = true
            }
        } else if (s.isNotBlank()) {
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
    val endBoard = if (decisive && v != null && !ttt) parseFen(v.fen) else null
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

    // Deep board-coloured look in light and dark mode: own palette, backdrop that also fills the system bars.
    val look = rememberGameLook()
    GameSystemBars()
    CompositionLocalProvider(LocalPal provides look.pal, LocalGlow provides look.glow) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().gameBackdrop(look)) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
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
                    label = if (ttt) (if (humanWhite) "X" else "O") else null,
                )
                if (ttt) TttEmblem(modifier = Modifier.weight(1f)) else ChessEmblem(
                    modifier = Modifier.weight(1f),
                )
                PlayerCard(
                    isAi = !pvp,
                    ai = if (ava) aiKeyOf(v.nameB) else ai,
                    name = if (ava) v.nameB else aiName,
                    white = !humanWhite,
                    active = if (ava) !v.over && v.turn == "b" else claudeTurn && !v.waiting,
                    thinking = if (ava) !v.over && v.turn == "b" else claudeTurn && !pvp,
                    pulse = pulse,
                    other = pvp,
                    photo = oppP.photo,
                    label = if (ttt) (if (humanWhite) "O" else "X") else null,
                )
            }

            Spacer(Modifier.weight(1f))

            val last = v.lastUci
            val targets: Set<Int> = sel?.let { s ->
                val pre = sqName(s)
                v.legal.filter { it.startsWith(pre) }.map { uciSq(it, 2) }.toSet()
            } ?: emptySet()
            val kingSq = if (v.check) parseFen(v.fen).indexOf(if (v.turn == "w") 'K' else 'k') else -1
            BoardFrame(Modifier.widerBy(14.dp).fillMaxWidth().boardGlow(glowTone(look.deep))) {
            if (ttt) {
                TttBoard(
                    fen = v.fen,
                    legal = if (myTurn && !busy) v.legal else emptyList(),
                    lastCell = v.lastUci?.toIntOrNull()?.minus(1),
                    onTap = { onCell(it) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else ChessBoard(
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
                loserStyle = if (v.reason.contains("resign", ignoreCase = true)) "flag" else "stamp",
                modifier = Modifier.fillMaxWidth(),
            )
            }

            val status = when {
                v.waiting -> "Waiting for opponent"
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
            if (v.waiting) {
                Spacer(Modifier.height(10.dp))
                RoomCodeCard(v.id)
            } else if (!v.over && !pvp && !aiJoined(v)) {
                Spacer(Modifier.height(8.dp))
                AiTokenHint(v, Modifier.align(Alignment.CenterHorizontally))
            }
            if (error != null) {
                Spacer(Modifier.height(4.dp))
                Text(error ?: "", color = pal.dim, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Spacer(Modifier.weight(1f))
            if (!ttt) MoveStrip(v.moves)
            Spacer(Modifier.height(12.dp))
        }

        GameBottomBar(
            canResign = v != null && !v.over && !v.waiting,
            showChat = !pvp && !sfOpp,
            copyActions = if (v != null) gameCopyActions(v) else emptyList(),
            keepOpenActions = sfActions,
            onReplay = if (v != null && !ttt && v.moves.isNotEmpty()) ({ replay = true }) else null,
            unread = unread,
            onBack = onBack,
            onChat = {
                chatOpen = true
                unread = false
            },
            onUndo = if (v != null && v.kind == "chess" && !pvp && !v.over && !v.waiting && v.moves.isNotEmpty()) ({
                if (!busy) {
                    busy = true
                    sfLevel = 0 // or Stockfish would replay the move right away
                    scope.launch {
                        try {
                            var now = Api.undo(id)
                            // Stockfish as opponent replies at once, so go back to your own turn
                            if (sfOpp && now.turn != now.human && now.moves.isNotEmpty()) now = Api.undo(id)
                            g = now
                            sel = null
                            error = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Undo failed"
                        }
                        busy = false
                    }
                }
            }) else null,
            onResign = { confirm = "resign" },
            onDelete = { confirm = "delete" },
        )
        Spacer(Modifier.height(12.dp))
    }
    if (chatOpen) {
        ChatPanel(ai = ai, aiName = aiName, gameId = id, messages = chat, over = v?.over == true, onClose = { chatOpen = false })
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
        if (!ttt) {
            ResultScreen(
                outcome = when {
                    humanLost -> Outcome.LOST
                    humanWon || decisive -> Outcome.WON
                    else -> Outcome.DRAW
                },
                title = when (head) {
                    "Victory" -> "You Won!"
                    "Defeat" -> "You Lost"
                    else -> head
                },
                reason = if (v.reason.equals(head, ignoreCase = true)) "" else v.reason,
                moves = v.moves,
                side = if (ava0) (if (v.result == "0-1") 1 else 0) else if (v.human == "w") 0 else 1,
                stats = gameStats(v.moves, v.human == "w" || ava0),
                onReview = {
                    showStats = false
                    replay = true
                },
                onBack = onBack,
                onClose = { showStats = false },
            )
        } else StatsCard(
            title = head,
            sub = if (v.reason.equals(head, ignoreCase = true)) "" else v.reason.replaceFirstChar { it.uppercase() },
            win = humanWon || (ava0 && decisive),
            left = if (ava0) v.nameW else me,
            right = if (ava0) v.nameB else aiName,
            st = if (ttt) GameStats(v.moves.size, 0, 0, 0, 0, v.moves.lastOrNull().orEmpty()) else gameStats(v.moves, v.human == "w" || ava0),
            onClose = { showStats = false },
            onBack = onBack,
            onReplay = if (ttt) null else ({
                showStats = false
                replay = true
            }),
            chess = !ttt,
        )
    }
    if (replay && v != null) {
        // names and avatars for the review header: AI vs AI, or the signed-in player against an AI or a person
        val mine = ReplayPlayer(Store.playerName.ifBlank { "You" }, me = true)
        val theirs = ReplayPlayer(aiName, ai = if (pvp) null else ai, photo = oppP.photo)
        ReplayScreen(
            moves = v.moves,
            humanWhite = v.human == "w" || ava0,
            whitePlayer = if (ava0) ReplayPlayer(v.nameW, ai = aiKeyOf(v.nameW)) else if (v.human == "w") mine else theirs,
            blackPlayer = if (ava0) ReplayPlayer(v.nameB, ai = aiKeyOf(v.nameB)) else if (v.human == "w") theirs else mine,
            onClose = { replay = false },
            result = v.result,
            reason = v.reason,
        )
    }
    if (party && ttt) Confetti()
    }
    }

    val pr = promo
    if (pr != null) {
        AppDialog(
            onDismissRequest = { promo = null },
            containerColor = pal.bg,
            title = { Text("Promote to", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                // pr is the move in from-to form: rank 8 as the target means White is promoting
                PromoChoices(white = pr.getOrNull(3) == '8', textColor = pal.fg) { c ->
                    promo = null
                    send(pr + c)
                }
            },
            dismissButton = { DialogCancel { promo = null } },
        )
    }

    val cf = confirm
    if (cf != null) {
        AppDialog(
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
                                Store.clearGameTokens(id)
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
            dismissButton = { DialogCancel { confirm = null } },
        )
    }
}
