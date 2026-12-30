package com.akirou.akrplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun copyText(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

private fun shareText(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(i, "Share room code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun sideName(s: String) = if (s == "w") "White" else "Black"

// pal.soft is see-through (6% of the text colour), so cards that float over content are solid:
// pure white in light mode, a lifted dark grey in dark mode.
private fun Pal.card(): Color = if (bg == Color.White) Color.White else fg.copy(alpha = 0.1f).compositeOver(bg)

// ---------- Keep-style speed dial on the chess list ----------

@Composable
fun SpeedDial(onCreate: () -> Unit, onJoin: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    // One progress value (0 = closed, 1 = open) drives the scrim, the plus rotation and both pills.
    // It is only read while drawing, so nothing re-lays out mid-animation and nothing can wobble.
    val p by animateFloatAsState(if (open) 1f else 0f, tween(300, easing = FastOutSlowInEasing), label = "dial")
    val shown by remember { derivedStateOf { p > 0.001f } }
    val none = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize()) {
        if (shown) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = p }
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(interactionSource = none, indication = null) { open = false },
            )
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (shown) {
                DialPill("Join game", { p }, 0.25f) {
                    open = false
                    onJoin()
                }
                DialPill("Create game", { p }, 0f) {
                    open = false
                    onCreate()
                }
            }
            Box(
                Modifier
                    .size(68.dp)
                    .softShadow(14.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Lavender)
                    .clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.graphicsLayer { rotationZ = 45f * p }) { PlusIcon(Color.White, 30.dp) }
            }
        }
    }
}

// Single + button for lists that only create games (Tic-Tac-Toe, Checkers). Same size and gaps as the speed dial.
@Composable
fun PlusFab(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier
            .padding(end = 28.dp, bottom = 36.dp)
            .size(68.dp)
            .softShadow(14.dp, CircleShape)
            .clip(CircleShape)
            .background(Lavender.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PlusIcon(Color.White, 30.dp)
    }
}

// A pill that fades, lifts and scales in from the + button. `delay` staggers it behind the first pill.
@Composable
private fun DialPill(text: String, progress: () -> Float, delay: Float, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .graphicsLayer {
                val t = ((progress() - delay) / (1f - delay)).coerceIn(0f, 1f)
                alpha = t
                translationY = (1f - t) * 24.dp.toPx()
                val s = 0.9f + 0.1f * t
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(1f, 1f)
            }
            .softShadow(16.dp, shape)
            .clip(shape)
            .background(pal.card())
            .border(1.dp, pal.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        Text(text, color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun JoinDialog(onDismiss: () -> Unit, onJoin: (String) -> Unit) {
    val pal = LocalPal.current
    var code by remember { mutableStateOf("") }
    AppDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("Join game", color = pal.fg, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Enter the room code your friend shared.", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Field(code, { code = it.filter { c -> c.isLetterOrDigit() }.take(8).uppercase() }, "ROOM CODE", Modifier.fillMaxWidth())
            }
        },
        confirmButton = { AppButton("Join", onClick = { onJoin(code) }, enabled = code.length >= 4) },
        dismissButton = { DialogCancel(onDismiss) },
    )
}

// ---------- Shared pieces ----------

// Popup menu drawn as a proper rounded card (used by the opponent + menu and the game menu).
@Composable
fun CardMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    MorphMenu(expanded, onDismiss, pal.card(), content = content)
}

@Composable
fun MenuLabel(text: String, danger: Boolean = false, dim: Boolean = false) {
    val pal = LocalPal.current
    Text(
        text,
        color = if (danger) Color(0xFFE5484D) else if (dim) pal.dim else pal.fg,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@Composable
fun RoomCodeCard(code: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val shown = code.uppercase()
    Column(
        modifier.fillMaxWidth().clip(shape).background(pal.soft).border(1.dp, pal.line, shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Room code", color = pal.dim, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Text(shown, color = pal.fg, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("Copy", onClick = { copyText(ctx, "room code", shown) }, modifier = Modifier.weight(1f), filled = false)
            AppButton(
                "Share",
                onClick = { shareText(ctx, "Join my chess game on AKR Play. Room code: $shown") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// (side, label) of the AI seats in this match whose token is stored on this phone.
private fun tokenSeats(v: GameView): List<Pair<String, String>> {
    // Stockfish's token is used by the app itself, so there is nothing to copy.
    if (v.mode == "" && isStockfish(v.ai)) return emptyList()
    val seats: List<Pair<String, String>> = when (v.mode) {
        "ava" -> listOf("w" to v.nameW, "b" to v.nameB)
        "" -> listOf((if (v.human == "w") "b" else "w") to v.ai.ifBlank { "Claude" })
        else -> emptyList()
    }
    return seats.filter { Store.gameToken(v.id, it.first).isNotBlank() }
}

// True once the AI that plays this match has opened it with its token.
fun aiJoined(v: GameView): Boolean = when (v.mode) {
    "pvp" -> false
    "ava" -> v.ajW && v.ajB
    else -> isStockfish(v.ai) || if (v.human == "w") v.ajB else v.ajW
}

// Copy actions for the game's 3-dot menu. Until the opponent has joined they stay on the screen
// (room code card / token buttons); once they have joined they live in the menu instead.
@Composable
fun gameCopyActions(v: GameView): List<Pair<String, () -> Unit>> {
    val ctx = LocalContext.current
    if (v.over) return emptyList()
    if (v.mode == "pvp") {
        if (v.waiting) return emptyList()
        return listOf("Copy room code" to { copyText(ctx, "room code", v.id.uppercase()) })
    }
    if (!aiJoined(v)) return emptyList()
    return tokenSeats(v).map { (side, label) ->
        val t = if (v.mode == "ava") "Copy ${sideName(side)} token" else "Copy $label token"
        t to { copyText(ctx, "akrplay token", Store.gameToken(v.id, side)) }
    }
}

// Copy buttons for the tokens of this match (kept on this phone).
@Composable
fun AiTokenHint(v: GameView, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val have = tokenSeats(v)
    if (have.isEmpty()) return
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            have.forEach { (side, label) ->
                val t = if (v.mode == "ava") "Copy ${sideName(side)} token" else "Copy $label token"
                Chip(t, false) { copyText(ctx, "akrplay token", Store.gameToken(v.id, side)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Paste it in your AI's chat. It only works for this match.", color = pal.dim, fontSize = 12.sp)
    }
}

@Composable
private fun SeatFrame(
    title: String,
    sub: String,
    dashed: Boolean,
    ring: Float,
    reveal: Float,
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(30.dp)
    Column(Modifier.width(124.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(116.dp)
                .clip(shape)
                .background(pal.soft)
                .then(
                    if (dashed) {
                        Modifier.drawBehind {
                            drawRoundRect(
                                color = Lavender.copy(alpha = 0.7f),
                                cornerRadius = CornerRadius(30.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
                            )
                        }
                    } else {
                        Modifier.border(2.dp, Lavender.copy(alpha = ring), shape)
                    },
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            // Until the player or AI arrives its picture sits dimmed and slightly small, fully visible
            // and upright. When they join it fades and grows to full size.
            Box(
                Modifier.graphicsLayer {
                    val s = 0.85f + 0.15f * reveal
                    scaleX = s
                    scaleY = s
                    alpha = 0.45f + 0.55f * reveal
                },
            ) { content() }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Spacer(Modifier.height(2.dp))
        Text(sub, color = pal.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

// White / Black / Random as one full-width control with a pill that slides to the choice.
@Composable
private fun SidePicker(selected: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    val sides = listOf("w" to "White", "b" to "Black", "r" to "Random")
    BoxWithConstraints(Modifier.fillMaxWidth().clip(CircleShape).background(pal.fg.copy(alpha = 0.09f)).padding(4.dp)) {
        val unit = maxWidth / 3
        val index = sides.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val x by animateDpAsState(unit * index, spring(dampingRatio = 0.8f, stiffness = 420f), label = "side")
        Box(Modifier.offset(x = x).width(unit).height(42.dp).clip(CircleShape).background(Lavender))
        Row(Modifier.fillMaxWidth()) {
            sides.forEach { (key, label) ->
                val color = if (key == selected) Color.White else pal.fg
                Row(
                    Modifier.width(unit).height(42.dp).clip(CircleShape).rippleClick { onPick(key) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (key == "r") {
                        AkIcon("swap", color, 16.dp)
                    } else {
                        Box(
                            Modifier.size(14.dp).clip(CircleShape)
                                .background(if (key == "w") Color.White else Color.Black)
                                .border(1.dp, Color.Gray, CircleShape),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// ---------- Create page ----------

@Composable
fun CreateScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sideSel by remember { mutableStateOf("w") }
    var gname by remember { mutableStateOf("") }
    var game by remember { mutableStateOf<GameView?>(null) }
    var mySideC by remember { mutableStateOf("w") }
    var oppAi by remember { mutableStateOf("") }
    var meAi by remember { mutableStateOf("") }
    var tokens by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var oppMenu by remember { mutableStateOf(false) }
    var meMenu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf("") }
    var countdown by remember { mutableStateOf(0) }
    var sfPick by remember { mutableStateOf(false) }
    var sfLevelSel by remember { mutableStateOf(5) }

    val g = game
    val mySide = g?.human?.takeIf { it.isNotBlank() } ?: mySideC
    val oppSide = if (mySide == "w") "b" else "w"
    val pvp = g?.mode == "pvp"
    val ava = g?.mode == "ava"
    val meAiJoined = g != null && (if (mySide == "w") g.ajW else g.ajB)
    val oppAiJoined = g != null && (if (oppSide == "w") g.ajW else g.ajB)
    val oppNone = g == null || (!pvp && oppAi.isBlank())
    val oppJoined = g != null && (if (pvp) !g.waiting else oppAiJoined)
    val ready = g != null && (if (ava) g.ajW && g.ajB else if (pvp) !g.waiting else oppAiJoined)

    val inf = rememberInfiniteTransition(label = "seatPulse")
    val pulse by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    val enterMe by animateFloatAsState(if (!ava || meAiJoined) 1f else 0f, tween(800, easing = FastOutSlowInEasing), label = "enterMe")
    val enterOpp by animateFloatAsState(if (oppJoined) 1f else 0f, tween(800, easing = FastOutSlowInEasing), label = "enterOpp")

    // Long-poll the game so a joining friend or AI shows up right away.
    val gid = g?.id
    LaunchedEffect(gid) {
        val id = gid ?: return@LaunchedEffect
        var since = game?.ver ?: -1
        while (true) {
            try {
                val v = Api.state(id, since, 20)
                game = v
                since = v.ver
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.kind == "game_not_found") {
                    onBack()
                    return@LaunchedEffect
                }
                delay(3000)
            } catch (e: Exception) {
                delay(3000)
            }
        }
    }

    // Everyone is in: 3-2-1, then the board.
    LaunchedEffect(ready, gid) {
        if (!ready || gid == null) return@LaunchedEffect
        Sfx.play("start")
        for (i in 3 downTo 1) {
            countdown = i
            delay(900)
        }
        countdown = 0
        onOpen(gid)
    }

    fun work(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong"
            }
            busy = false
        }
    }

    fun resolvedSide(): String = if (sideSel == "r") listOf("w", "b").random() else sideSel
    fun title(def: String) = gname.trim().ifBlank { def }

    fun keep(t: GameToken) {
        Store.setGameToken(t.game.id, t.side, t.token)
        tokens = tokens + (t.side to t.token)
        game = t.game
    }

    fun chooseCode() = work {
        val s = resolvedSide()
        mySideC = s
        game = Api.create(s, title("Chess PvP"), mode = "pvp")
    }

    fun chooseOppToken(ai: String) = work {
        val label = Ai.label(ai)
        val g0 = game
        if (g0 == null) {
            val s = resolvedSide()
            mySideC = s
            val v = Api.create(s, title("Chess vs $label"), ai = label)
            Store.setAi(v.id, ai)
            keep(Api.token(v.id, "", label))
        } else {
            val side = if ((g0.human.ifBlank { mySideC }) == "w") "b" else "w"
            keep(Api.token(g0.id, side, label))
        }
        oppAi = ai
    }

    // Stockfish runs inside the app, so the game opens straight away.
    fun chooseStockfish(level: Int) = work {
        val s = resolvedSide()
        val label = "Stockfish $level"
        val v = Api.create(s, title("Chess vs $label"), ai = label)
        Store.setAi(v.id, "stockfish")
        val t = Api.token(v.id, "", label)
        Store.setGameToken(t.game.id, t.side, t.token)
        Sfx.play("start")
        onOpen(v.id)
    }

    fun chooseMeToken(ai: String) = work {
        val label = Ai.label(ai)
        val g0 = game
        if (g0 == null) {
            val s = resolvedSide()
            mySideC = s
            val v = Api.create(
                s,
                title("AI vs AI"),
                mode = "ava",
                whiteAi = if (s == "w") label else "AI 1",
                blackAi = if (s == "b") label else "AI 2",
            )
            keep(Api.token(v.id, s, label))
        } else {
            keep(Api.token(g0.id, g0.human.ifBlank { mySideC }, label))
        }
        meAi = ai
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).rippleClick(onClick = onBack), contentAlignment = Alignment.Center) {
                    AkIcon("back", pal.fg, 24.dp)
                }
                Spacer(Modifier.width(6.dp))
                Text("Chess", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(pal.fg.copy(alpha = 0.05f)).padding(vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                // You (or your AI, when you picked a token for your own side)
                Box {
                    val meClick: (() -> Unit)? = if (!pvp && !busy && g?.over != true) ({ meMenu = true }) else null
                    SeatFrame(
                        title = if (meAi.isNotBlank()) Ai.label(meAi) else Store.playerName.ifBlank { "You" },
                        sub = when {
                            g == null -> "You"
                            ava && !meAiJoined -> "Waiting for AI\u2026"
                            else -> sideName(mySide)
                        },
                        dashed = false,
                        ring = if (ava && !meAiJoined) pulse else 1f,
                        reveal = enterMe,
                        onClick = meClick,
                    ) {
                        if (meAi.isNotBlank()) AiAvatar(meAi, 84.dp) else HumanAvatar(Store.playerName, 84.dp)
                    }
                    // the menu is anchored on the avatar itself, so it grows out of it
                    Box(Modifier.align(Alignment.TopCenter).offset(y = 58.dp)) {
                    CardMenu(expanded = meMenu, onDismiss = { meMenu = false }) {
                        DropdownMenuItem(
                            modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
                            text = { MenuLabel("Token (AI plays for you)") },
                            onClick = {
                                meMenu = false
                                picker = "me"
                            },
                        )
                    }
                    }
                }

                Text("vs", color = pal.dim, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 44.dp))

                // Opponent
                Box {
                    val oppClick: (() -> Unit)? = when {
                        busy || g?.over == true -> null
                        oppNone -> ({ oppMenu = true })
                        !pvp -> ({ picker = "opp" })
                        else -> null
                    }
                    SeatFrame(
                        title = when {
                            oppNone -> "Opponent"
                            pvp -> if (g!!.waiting) "Waiting\u2026" else g.opp().name.ifBlank { "Player" }
                            else -> Ai.label(oppAi)
                        },
                        sub = when {
                            oppNone -> "Tap + to add"
                            pvp -> if (g!!.waiting) "Share the code" else sideName(oppSide)
                            !oppAiJoined -> "Waiting for AI\u2026"
                            else -> sideName(oppSide)
                        },
                        dashed = oppNone || (pvp && g?.waiting == true),
                        ring = if (!oppNone && !oppJoined) pulse else 1f,
                        reveal = if (oppNone || (pvp && g?.waiting == true)) 1f else enterOpp,
                        onClick = oppClick,
                    ) {
                        when {
                            oppNone -> PlusIcon(Lavender, 44.dp)
                            pvp && g!!.waiting -> Text("\u2022\u2022\u2022", color = Lavender.copy(alpha = pulse), fontSize = 30.sp)
                            pvp -> PhotoAvatar(g!!.opp().name, g.opp().photo, 84.dp)
                            else -> AiAvatar(oppAi, 84.dp)
                        }
                    }
                    // anchored on the + so the menu grows out of it
                    Box(Modifier.align(Alignment.TopCenter).offset(y = 58.dp)) {
                    CardMenu(expanded = oppMenu, onDismiss = { oppMenu = false }) {
                        DropdownMenuItem(
                            modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
                            text = { MenuLabel("Code (Human)") },
                            onClick = {
                                oppMenu = false
                                chooseCode()
                            },
                        )
                        DropdownMenuItem(
                            modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
                            text = { MenuLabel("Token (AI)") },
                            onClick = {
                                oppMenu = false
                                picker = "opp"
                            },
                        )
                        if (g == null) {
                            DropdownMenuItem(
                                modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
                                text = { MenuLabel("Stockfish") },
                                onClick = {
                                    oppMenu = false
                                    sfPick = true
                                },
                            )
                        }
                    }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))

            if (g == null) {
                Text("You play", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                SidePicker(sideSel) { sideSel = it }
                Spacer(Modifier.height(14.dp))
                Field(gname, { gname = it.take(30) }, "Game name (optional)", Modifier.fillMaxWidth())
                Spacer(Modifier.height(22.dp))
                Text("Choose opponent", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                FlatRow("person", "Friend", { if (!busy) chooseCode() }, sub = "Invite with a room code", shape = groupShape(last = false))
                Spacer(Modifier.height(GroupGap))
                FlatRow("monitor", "AI", { if (!busy) picker = "opp" }, sub = "Play an AI with a token", shape = groupShape(first = false, last = false))
                Spacer(Modifier.height(GroupGap))
                FlatRow("knight", "Stockfish", { if (!busy) sfPick = true }, sub = "Offline engine, level 1 to 20", shape = groupShape(first = false))
            } else {
                if (pvp) RoomCodeCard(g.id)
                tokens.forEach { (side, tok) ->
                    val who = if (ava) (if (side == "w") g.nameW else g.nameB) else Ai.label(oppAi)
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape).background(pal.soft).border(1.dp, pal.line, shape).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(if (ava) "${sideName(side)} \u00B7 $who" else "$who token", color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(tok.take(18) + "\u2026", color = pal.dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                        }
                        Chip("Copy", false) { copyText(ctx, "akrplay token", tok) }
                    }
                }
                if (tokens.isNotEmpty()) {
                    Text(
                        "Paste each token into its AI's chat. A token only works for this match and stops when the game ends.",
                        color = pal.dim,
                        fontSize = 12.sp,
                    )
                }
                if (!ready) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "The game opens by itself as soon as your opponent arrives.",
                        color = pal.dim,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (busy) {
                Spacer(Modifier.height(10.dp))
                Text("Setting up\u2026", color = pal.dim, fontSize = 13.sp)
            }
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error ?: "", color = pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(60.dp))
        }

        if (countdown > 0 && g != null) {
            val sc = remember { Animatable(1f) }
            LaunchedEffect(countdown) {
                sc.snapTo(1.8f)
                sc.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        if (meAi.isNotBlank()) AiAvatar(meAi, 72.dp) else HumanAvatar(Store.playerName, 72.dp)
                        Text("VS", color = Lavender, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        if (pvp) PhotoAvatar(g.opp().name, g.opp().photo, 72.dp) else AiAvatar(oppAi.ifBlank { "claude" }, 72.dp)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("Match starts in", color = Color.White, fontSize = 16.sp)
                    Text(
                        "$countdown",
                        color = Lavender,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.graphicsLayer {
                            scaleX = sc.value
                            scaleY = sc.value
                        },
                    )
                }
            }
        }
    }

    if (sfPick) {
        AppDialog(
            onDismissRequest = { sfPick = false },
            containerColor = pal.bg,
            title = { Text("Stockfish level", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$sfLevelSel", color = Lavender, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.Slider(
                        value = sfLevelSel.toFloat(),
                        onValueChange = { sfLevelSel = Math.round(it) },
                        valueRange = 1f..20f,
                        steps = 18,
                    )
                    Text("1 is the easiest, 20 is full strength.", color = pal.dim, fontSize = 13.sp)
                }
            },
            confirmButton = {
                AppButton("Play", onClick = {
                    sfPick = false
                    chooseStockfish(sfLevelSel)
                })
            },
            dismissButton = { DialogCancel { sfPick = false } },
        )
    }

    if (picker.isNotBlank()) {
        AppDialog(
            onDismissRequest = { picker = "" },
            containerColor = pal.bg,
            title = { Text(if (picker == "me") "Which AI plays for you?" else "Which AI will play?", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ai.all.forEach { k ->
                        OpponentChip(k, false, Modifier.weight(1f)) {
                            val which = picker
                            picker = ""
                            if (which == "me") chooseMeToken(k) else chooseOppToken(k)
                        }
                    }
                }
            },
            dismissButton = { DialogCancel { picker = "" } },
        )
    }
}
