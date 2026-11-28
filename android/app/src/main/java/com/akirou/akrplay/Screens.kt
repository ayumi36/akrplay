package com.akirou.akrplay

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
import androidx.compose.ui.text.TextStyle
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

fun resultLabel(result: String, human: String, reason: String): String {
    val won = (result == "1-0" && human == "w") || (result == "0-1" && human == "b")
    val head = when {
        result == "1/2-1/2" -> "Draw"
        won -> "You won"
        else -> "Claude won"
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
fun ConnectScreen(notice: String, onConnected: (String) -> Unit) {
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
        Text("akrplay", color = pal.fg, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Play chess against Claude.", color = pal.dim, fontSize = 17.sp)
        Spacer(Modifier.height(36.dp))
        Text("Paste an AKRM token", color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("Create it in AKRM (Tokens tab). Give Claude the same token in your chat.", color = pal.dim, fontSize = 14.sp)
        Spacer(Modifier.height(14.dp))
        Field(text, { text = it }, "akr_write_\u2026", Modifier.fillMaxWidth())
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
    }
}

@Composable
fun NewGameDialog(onDismiss: () -> Unit, onCreate: (String, String) -> Unit) {
    val pal = LocalPal.current
    var side by remember { mutableStateOf("w") }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("New chess game", color = pal.fg, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("You play", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("White", side == "w") { side = "w" }
                    Chip("Black", side == "b") { side = "b" }
                    Chip("Random", side == "r") { side = "r" }
                }
                Spacer(Modifier.height(16.dp))
                Field(name, { name = it }, "Name (optional)", Modifier.fillMaxWidth())
            }
        },
        confirmButton = { AppButton("Start", onClick = { onCreate(side, name.trim()) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = pal.dim) } },
    )
}

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onExpired: () -> Unit, onDisconnect: () -> Unit) {
    val pal = LocalPal.current
    var games by remember { mutableStateOf<List<GameSummary>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        try {
            games = Api.list()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code == 401) onExpired() else error = e.message
        } catch (e: Exception) {
            error = "No connection"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            delay(5000)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("akrplay", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "Disconnect",
                color = pal.dim,
                fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDisconnect).padding(8.dp),
            )
        }
        val list = games
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (list != null && list.isEmpty()) {
                Column(Modifier.align(Alignment.Center)) {
                    Text("No games yet", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Start one, then ask Claude to play it.", color = pal.dim, fontSize = 15.sp)
                }
            }
            if (list != null) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.id }) { g ->
                        val mine = !g.over && g.turn == g.human
                        val status = when {
                            g.over -> resultLabel(g.result, g.human, g.reason)
                            mine -> "Your move"
                            else -> "Claude's move"
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(pal.soft)
                                .clickable { onOpen(g.id) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(g.name, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("$status \u00B7 ${g.n} moves", color = pal.dim, fontSize = 14.sp)
                            }
                            if (mine) Box(Modifier.size(12.dp).clip(CircleShape).background(Lavender))
                        }
                    }
                }
            }
            if (list == null && error != null) Text(error ?: "", color = pal.dim, modifier = Modifier.align(Alignment.Center))
        }
        if (list != null && error != null) Text(error ?: "", color = pal.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        AppButton("New game", onClick = { showNew = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp))
    }

    if (showNew) {
        NewGameDialog(
            onDismiss = { showNew = false },
            onCreate = { side, name ->
                showNew = false
                scope.launch {
                    try {
                        val g = Api.create(side, name)
                        onOpen(g.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "Could not create the game"
                    }
                }
            },
        )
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
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var resumed by remember { mutableStateOf(true) }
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
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseValue",
    )

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "\u2039",
                color = pal.fg,
                fontSize = 34.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp),
            )
            Text(
                v?.name ?: "",
                color = pal.fg,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box {
                Text(
                    "\u22EF",
                    color = pal.fg,
                    fontSize = 26.sp,
                    modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(horizontal = 14.dp),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = pal.bg) {
                    DropdownMenuItem(
                        text = { Text("Resign", color = pal.fg) },
                        enabled = v != null && !v.over,
                        onClick = {
                            menu = false
                            confirm = "resign"
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete game", color = pal.fg) },
                        onClick = {
                            menu = false
                            confirm = "delete"
                        },
                    )
                }
            }
        }

        if (v == null) {
            Spacer(Modifier.height(80.dp))
            Text(error ?: "Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            val humanWhite = v.human == "w"
            val claudeTurn = !v.over && v.turn != v.human

            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Claude", color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (claudeTurn) Text("thinking\u2026", color = pal.dim, fontSize = 14.sp, modifier = Modifier.alpha(pulse))
            }
            if (v.say.isNotBlank()) {
                Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(pal.soft).padding(12.dp)) {
                    Text(v.say, color = pal.fg, fontSize = 15.sp)
                }
            }

            val last = v.lastUci
            val targets: Set<Int> = sel?.let { s ->
                val pre = sqName(s)
                v.legal.filter { it.startsWith(pre) }.map { uciSq(it, 2) }.toSet()
            } ?: emptySet()
            val kingSq = if (v.check) parseFen(v.fen).indexOf(if (v.turn == "w") 'K' else 'k') else -1
            ChessBoard(
                fen = v.fen,
                humanWhite = humanWhite,
                targets = targets,
                selected = sel,
                lastFrom = last?.let { uciSq(it, 0) },
                lastTo = last?.let { uciSq(it, 2) },
                checkSq = if (kingSq >= 0) kingSq else null,
                onTap = { onSquare(it) },
                modifier = Modifier.fillMaxWidth().border(1.dp, pal.line),
            )

            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("You", color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (!v.over && v.turn == v.human) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Lavender))
                }
            }

            val status = when {
                v.over -> resultLabel(v.result, v.human, v.reason)
                v.check && v.turn == v.human -> "Check \u00B7 your move"
                v.turn == v.human -> "Your move"
                v.check -> "Check \u00B7 Claude's move"
                else -> "Claude's move"
            }
            Text(status, color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (claudeTurn) {
                Spacer(Modifier.height(4.dp))
                Text("Tell Claude to play game ${v.id} in your chat.", color = pal.dim, fontSize = 14.sp)
            }
            if (error != null) {
                Spacer(Modifier.height(4.dp))
                Text(error ?: "", color = pal.dim, fontSize = 13.sp)
            }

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
                Spacer(Modifier.height(14.dp))
                Text(
                    sb.toString().trim(),
                    color = pal.dim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.fillMaxWidth().horizontalScroll(scroll),
                )
            }

            Spacer(Modifier.height(20.dp))
            if (v.over) {
                AppButton("Back to games", onClick = onBack, modifier = Modifier.fillMaxWidth())
            } else {
                AppButton("Resign", onClick = { confirm = "resign" }, modifier = Modifier.fillMaxWidth(), filled = false)
            }
            Spacer(Modifier.height(20.dp))
        }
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
