package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// A deeper shade of the current accent, used for the board frame.
val AccentDeep: Color
    get() = lerp(Lavender, Color.Black, 0.3f)

// Rounded accent frame around the board.
@Composable
fun BoardFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ThemedFrame(modifier, content = content)
}

// Centre piece between the two player cards: the Chess artwork (res/drawable-nodpi/chess_logo.webp, silver art)
// with a soft halo behind it. The game screen is always deep-coloured, so one artwork serves light and dark mode.
// Empty slot if the file is missing.
@Composable
fun ChessEmblem(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val glow = LocalGlow.current ?: Color.White
    val res = remember { ctx.resources.getIdentifier("chess_logo", "drawable", ctx.packageName) }
    Box(
        modifier.drawBehind {
            val c = Offset(size.width / 2f, size.width * 0.31f)
            val r = size.width * 0.4f
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.07f), Color.Transparent), center = c, radius = r), radius = r, center = c)
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (res != 0) {
            Image(
                painterResource(res),
                contentDescription = "Chess",
                modifier = Modifier.fillMaxWidth(0.62f).aspectRatio(1f),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

// Avatar + name + side, with a glowing ring while it is that player's turn.
@Composable
fun PlayerCard(
    isAi: Boolean,
    ai: String,
    name: String,
    white: Boolean,
    active: Boolean,
    thinking: Boolean,
    pulse: Float,
    modifier: Modifier = Modifier,
    other: Boolean = false,
    photo: String = "",
    label: String? = null,
) {
    val pal = LocalPal.current
    val ringColor = LocalGlow.current ?: Lavender
    val ringAlpha = if (!active) 0f else if (thinking) 0.35f + 0.65f * pulse else 1f
    Column(modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(72.dp)
                .border(2.dp, ringColor.copy(alpha = ringAlpha), RoundedCornerShape(22.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isAi) AiAvatar(ai, 64.dp) else if (other) PhotoAvatar(name, photo, 64.dp) else HumanAvatar(name, 64.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            color = pal.fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        if (thinking) {
            Text("thinking\u2026", color = pal.dim, fontSize = 12.sp, modifier = Modifier.alpha(pulse))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SideDot(white)
                Spacer(Modifier.width(5.dp))
                Text(label ?: if (white) "White" else "Black", color = pal.dim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun StatusPill(text: String, active: Boolean) {
    val pal = LocalPal.current
    val glow = LocalGlow.current
    val accent = glow ?: Lavender
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (glow != null) glow.copy(alpha = 0.10f) else pal.soft)
            .border(1.5.dp, accent.copy(alpha = if (active) 0.95f else if (glow != null) 0.6f else 0.35f), shape)
            .padding(horizontal = 26.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (active) {
            Canvas(Modifier.size(12.dp)) {
                val p = Path()
                p.moveTo(0f, 0f)
                p.lineTo(size.width, size.height / 2f)
                p.lineTo(0f, size.height)
                p.close()
                drawPath(p, accent)
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundBtn(onClick: () -> Unit, badge: Boolean = false, icon: @Composable () -> Unit) {
    val pal = LocalPal.current
    val glow = LocalGlow.current
    Box(
        Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(if (glow != null) glow.copy(alpha = 0.10f) else pal.soft)
            .border(if (glow != null) 1.5.dp else 1.dp, if (glow != null) glow.copy(alpha = 0.6f) else pal.line, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon()
        if (badge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(11.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Lavender),
            )
        }
    }
}

@Composable
fun BackIcon(color: Color, side: Dp = 24.dp) {
    Canvas(Modifier.size(side)) {
        val w = size.width
        val sw = w * 0.1f
        drawLine(color, Offset(w * 0.8f, w * 0.5f), Offset(w * 0.2f, w * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.45f, w * 0.25f), Offset(w * 0.2f, w * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.45f, w * 0.75f), Offset(w * 0.2f, w * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun ChatIcon(color: Color, side: Dp = 24.dp) {
    Canvas(Modifier.size(side)) {
        val w = size.width
        val st = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color,
            topLeft = Offset(w * 0.1f, w * 0.14f),
            size = Size(w * 0.8f, w * 0.56f),
            cornerRadius = CornerRadius(w * 0.16f),
            style = st,
        )
        val tail = Path()
        tail.moveTo(w * 0.3f, w * 0.7f)
        tail.lineTo(w * 0.26f, w * 0.88f)
        tail.lineTo(w * 0.5f, w * 0.7f)
        drawPath(tail, color, style = st)
        for (x in listOf(0.32f, 0.5f, 0.68f)) {
            drawCircle(color, w * 0.05f, Offset(w * x, w * 0.42f))
        }
    }
}

@Composable
fun MoreIcon(color: Color, side: Dp = 24.dp) {
    Canvas(Modifier.size(side)) {
        val w = size.width
        for (x in listOf(0.2f, 0.5f, 0.8f)) {
            drawCircle(color, w * 0.075f, Offset(w * x, w * 0.5f))
        }
    }
}

// Strip above the bottom bar: "Total moves - N" on top, the move list below it scrolled to the latest move.
@Composable
fun MoveStrip(moves: List<String>, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(16.dp)
    val scroll = rememberScrollState()
    LaunchedEffect(moves.size) {
        delay(30)
        scroll.scrollTo(scroll.maxValue)
    }
    val text = remember(moves) {
        val sb = StringBuilder()
        moves.forEachIndexed { i, m ->
            if (i % 2 == 0) sb.append(i / 2 + 1).append(". ")
            sb.append(m).append(' ')
        }
        sb.toString().trim()
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.soft)
            .border(1.dp, pal.line, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text("Total moves - ${moves.size}", color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            if (text.isEmpty()) "No moves yet" else text,
            color = pal.dim,
            fontSize = 14.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth().horizontalScroll(scroll),
        )
    }
}

// Back (bottom left), then the game menu and Chat (bottom right).
// copyActions (room code / AI tokens) show in the menu once the opponent has joined.
@Composable
fun GameBottomBar(
    canResign: Boolean,
    unread: Boolean,
    onBack: () -> Unit,
    onChat: () -> Unit,
    onResign: () -> Unit,
    onDelete: () -> Unit,
    showChat: Boolean = true,
    copyActions: List<Pair<String, () -> Unit>> = emptyList(),
    onReplay: (() -> Unit)? = null,
    keepOpenActions: List<Pair<String, () -> Unit>> = emptyList(),
    onUndo: (() -> Unit)? = null,
) {
    val pal = LocalPal.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundBtn(onClick = onBack) { BackIcon(pal.fg) }
        Spacer(Modifier.weight(1f))
        if (onUndo != null) {
            RoundBtn(onClick = onUndo) { Text("\u21B6", color = pal.fg, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
        }
        Box {
            RoundBtn(onClick = { menu = true }) { MoreIcon(pal.fg) }
            CardMenu(expanded = menu, onDismiss = { menu = false }) {
                // These stay in the menu after a tap (the card only closes when you tap outside it).
                keepOpenActions.forEach { (label, act) ->
                    DropdownMenuItem(
                        text = { MenuLabel(label) },
                        onClick = { act() },
                    )
                }
                copyActions.forEach { (label, act) ->
                    DropdownMenuItem(
                        text = { MenuLabel(label) },
                        onClick = {
                            menu = false
                            act()
                        },
                    )
                }
                if (onReplay != null) {
                    DropdownMenuItem(
                        text = { MenuLabel("Match replay") },
                        onClick = {
                            menu = false
                            onReplay()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { MenuLabel("Resign", dim = !canResign) },
                    enabled = canResign,
                    onClick = {
                        menu = false
                        onResign()
                    },
                )
                DropdownMenuItem(
                    text = { MenuLabel("Delete game", danger = true) },
                    onClick = {
                        menu = false
                        onDelete()
                    },
                )
            }
        }
        if (showChat) {
            Spacer(Modifier.width(10.dp))
            RoundBtn(onClick = onChat, badge = unread) { ChatIcon(pal.fg) }
        }
    }
}

// Slide-up panel with the messages the AI has sent while playing.
@Composable
fun ChatPanel(ai: String, aiName: String, gameId: String, messages: List<String>, over: Boolean, onClose: () -> Unit) {
    val pal = LocalPal.current
    val scrimSource = remember { MutableInteractionSource() }
    val panelSource = remember { MutableInteractionSource() }
    val panelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val scroll = rememberScrollState()
    LaunchedEffect(messages.size) {
        delay(30)
        scroll.scrollTo(scroll.maxValue)
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(interactionSource = scrimSource, indication = null, onClick = onClose),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .clip(panelShape)
                .background(pal.bg)
                .border(1.dp, pal.line, panelShape)
                .clickable(interactionSource = panelSource, indication = null, onClick = {})
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AiAvatar(ai, 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(aiName, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Chat", color = pal.dim, fontSize = 12.sp)
                }
                Text(
                    "\u2715",
                    color = pal.fg,
                    fontSize = 18.sp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(10.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
                if (messages.isEmpty()) {
                    Text("Nothing yet. $aiName's messages show up here while it plays.", color = pal.dim, fontSize = 15.sp)
                } else {
                    messages.forEach { m ->
                        Box(
                            Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(pal.soft)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(m, color = pal.fg, fontSize = 15.sp)
                        }
                    }
                }
            }
            if (!over) {
                Spacer(Modifier.height(10.dp))
                Text("Tell $aiName to play game $gameId in your chat.", color = pal.dim, fontSize = 13.sp)
            }
        }
    }
}
