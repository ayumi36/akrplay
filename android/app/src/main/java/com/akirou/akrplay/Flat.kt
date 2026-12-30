package com.akirou.akrplay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

// Fade and slide up when a screen opens; higher index starts a little later.
@Composable
fun Modifier.appear(index: Int): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(360, delayMillis = index * 55, easing = FastOutSlowInEasing)) }
    return graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 18.dp.toPx()
    }
}

// Rows stacked with a small gap read as one card: big corners outside, small corners where they meet.
val GroupGap = 3.dp

fun groupShape(first: Boolean = true, last: Boolean = true): Shape {
    val top = if (first) 22.dp else 5.dp
    val bottom = if (last) 22.dp else 5.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

// An avatar inside a slowly turning gradient ring with a soft glow.
@Composable
fun RingAvatar(side: Dp, modifier: Modifier = Modifier) {
    val turn by rememberInfiniteTransition(label = "ring").animateFloat(
        0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "turn",
    )
    val a = Lavender
    val colors = listOf(a, lerp(a, Color.White, 0.75f), a, lerp(a, Color(0xFFFF7EB3), 0.8f), a)
    Box(modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }) {
            val brush = Brush.sweepGradient(colors)
            val line = 3.dp.toPx()
            val r = size.minDimension / 2f - line
            drawCircle(brush, r, alpha = 0.22f, style = Stroke(line * 2f))
            drawCircle(brush, r, style = Stroke(line))
        }
        HumanAvatar(Store.playerName, side - 16.dp, circle = true)
    }
}

// A tap with a ripple that follows the theme (white on dark, black on light). Clip first for rounded corners.
@Composable
fun Modifier.rippleClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = androidx.compose.material3.ripple(color = LocalPal.current.fg),
    enabled = enabled,
    onClick = onClick,
)

// A settings row on a card surface: bare icon, title, optional sub text, something on the right.
@Composable
fun FlatRow(
    icon: String,
    title: String,
    onClick: () -> Unit,
    sub: String = "",
    color: Color = LocalPal.current.fg,
    shape: Shape = groupShape(),
    trailing: @Composable () -> Unit = {},
) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.fg.copy(alpha = 0.09f))
            .rippleClick(onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkIcon(icon, color, 23.dp)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = 17.sp)
            if (sub.isNotEmpty()) Text(sub, color = pal.dim, fontSize = 12.5f.sp, maxLines = 1)
        }
        trailing()
    }
}

class DropOption(
    val key: String,
    val label: String,
    val lead: @Composable () -> Unit,
)

// A row with the current value on the right; tapping it opens a small menu under that value.
@Composable
fun FlatDropdown(
    icon: String,
    title: String,
    selected: String,
    options: List<DropOption>,
    shape: Shape = groupShape(),
    onSelect: (String) -> Unit,
) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = open
    var rowHeight by remember { mutableStateOf(0) }
    val gap = with(LocalDensity.current) { 14.dp.roundToPx() }
    val current = options.firstOrNull { it.key == selected } ?: options.first()
    val rot by animateFloatAsState(if (open) 270f else 90f, tween(220), label = "chev")

    Box(Modifier.fillMaxWidth().onSizeChanged { rowHeight = it.height }) {
        FlatRow(icon, title, { open = !open }, shape = shape) {
            Text(current.label, color = pal.dim, fontSize = 15.sp)
            Spacer(Modifier.width(8.dp))
            AkIcon("chevron", pal.dim, 15.dp, Modifier.graphicsLayer { rotationZ = rot })
        }
        if (visible.currentState || visible.targetState) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, rowHeight - gap),
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
            ) {
                AnimatedVisibility(
                    visibleState = visible,
                    enter = scaleIn(tween(200, easing = FastOutSlowInEasing), 0.8f, TransformOrigin(1f, 0f)) + fadeIn(tween(160)),
                    exit = scaleOut(tween(140), 0.85f, TransformOrigin(1f, 0f)) + fadeOut(tween(130)),
                ) {
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier
                            .padding(8.dp)
                            .width(184.dp)
                            .softShadow(12.dp, shape, strength = 0.12f)
                            .clip(shape)
                            .background(pal.bg)
                            .border(1.dp, pal.line, shape)
                            .padding(vertical = 6.dp),
                    ) {
                        options.forEach { o ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .rippleClick {
                                        onSelect(o.key)
                                        open = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { o.lead() }
                                Spacer(Modifier.width(12.dp))
                                Text(o.label, color = pal.fg, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                if (o.key == selected) AkIcon("check", pal.fg, 16.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// One line of a popup menu: white icon, label, and a ripple clipped to a rounded shape.
@Composable
fun MenuRow(icon: String, label: String, onClick: () -> Unit, danger: Boolean = false, enabled: Boolean = true) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .rippleClick(enabled = enabled, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .padding(start = 14.dp, end = 28.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkIcon(icon, pal.fg, 20.dp)
        Spacer(Modifier.width(14.dp))
        Text(label, color = if (danger) Color(0xFFFF5470) else pal.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

// The colour dot used by the accent menu.
@Composable
fun ColorDot(color: Color) {
    Box(Modifier.size(16.dp).clip(CircleShape).background(color))
}
