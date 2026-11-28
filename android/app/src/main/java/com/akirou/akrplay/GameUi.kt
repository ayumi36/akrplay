package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// The glowing king + "Chess" title that sits between the two players.
@Composable
fun ChessEmblem(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val accent = Lavender
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(84.dp)) {
                val r = size.minDimension / 2f
                drawCircle(
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.5f), Color.Transparent), center = center, radius = r),
                    radius = r,
                    center = center,
                )
            }
            Text(
                "\u265A\uFE0E",
                color = pal.fg,
                fontSize = 50.sp,
                style = TextStyle(shadow = Shadow(color = accent, offset = Offset.Zero, blurRadius = 26f)),
            )
        }
        Text(
            "Chess",
            color = pal.fg,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif,
            style = TextStyle(shadow = Shadow(color = accent.copy(alpha = 0.7f), offset = Offset.Zero, blurRadius = 18f)),
        )
        Spacer(Modifier.height(6.dp))
        val lineColor = pal.fg.copy(alpha = 0.35f)
        Canvas(Modifier.width(110.dp).height(10.dp)) {
            val cy = size.height / 2f
            val cx = size.width / 2f
            val d = 5.dp.toPx()
            val gap = 9.dp.toPx()
            drawLine(lineColor, Offset(0f, cy), Offset(cx - gap, cy), strokeWidth = 1.5f)
            drawLine(lineColor, Offset(cx + gap, cy), Offset(size.width, cy), strokeWidth = 1.5f)
            val p = Path()
            p.moveTo(cx, cy - d)
            p.lineTo(cx + d, cy)
            p.lineTo(cx, cy + d)
            p.lineTo(cx - d, cy)
            p.close()
            drawPath(p, accent)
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
) {
    val pal = LocalPal.current
    val ringAlpha = if (!active) 0f else if (thinking) 0.35f + 0.65f * pulse else 1f
    Column(modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(72.dp)
                .border(2.dp, Lavender.copy(alpha = ringAlpha), RoundedCornerShape(22.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isAi) AiAvatar(ai, 64.dp) else HumanAvatar(name, 64.dp)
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
                Text(if (white) "White" else "Black", color = pal.dim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun StatusPill(text: String, active: Boolean) {
    val pal = LocalPal.current
    val accent = Lavender
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .clip(shape)
            .background(pal.soft)
            .border(1.5.dp, accent.copy(alpha = if (active) 0.9f else 0.35f), shape)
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
    Box(
        Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(pal.soft)
            .border(1.dp, pal.line, CircleShape)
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

// Back (bottom left), then the game menu and Chat (bottom right).
@Composable
fun GameBottomBar(
    canResign: Boolean,
    unread: Boolean,
    onBack: () -> Unit,
    onChat: () -> Unit,
    onResign: () -> Unit,
    onDelete: () -> Unit,
) {
    val pal = LocalPal.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundBtn(onClick = onBack) { BackIcon(pal.fg) }
        Spacer(Modifier.weight(1f))
        Box {
            RoundBtn(onClick = { menu = true }) { MoreIcon(pal.fg) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = pal.bg) {
                DropdownMenuItem(
                    text = { Text("Resign", color = pal.fg) },
                    enabled = canResign,
                    onClick = {
                        menu = false
                        onResign()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete game", color = pal.fg) },
                    onClick = {
                        menu = false
                        onDelete()
                    },
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        RoundBtn(onClick = onChat, badge = unread) { ChatIcon(pal.fg) }
    }
}

// Slide-up panel with the messages the AI has sent while playing.
@Composable
fun ChatPanel(ai: String, aiName: String, gameId: String, messages: List<String>, onClose: () -> Unit) {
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
            Spacer(Modifier.height(10.dp))
            Text("Tell $aiName to play game $gameId in your chat.", color = pal.dim, fontSize = 13.sp)
        }
    }
}
