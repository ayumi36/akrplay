package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val WinGold = Color(0xFFFFC857)
private val GoldLight = Color(0xFFFFEBA8)
private val GoldDeep = Color(0xFFE89B1C)

// Top of the result card. A win gets turning light rays, a gold medal that bounces in,
// a gold title and three stars that land one by one with a tap of haptics.
@Composable
fun ResultHeader(win: Boolean, chess: Boolean, title: String) {
    val pal = LocalPal.current
    if (!win) {
        Text(if (chess) "\u265A\uFE0E" else "\u2715", color = pal.dim, fontSize = 46.sp)
        Spacer(Modifier.height(4.dp))
        Text(title, color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        return
    }
    val haptic = LocalHapticFeedback.current
    val medal = remember { Animatable(0f) }
    val stars = remember { List(3) { Animatable(0f) } }
    LaunchedEffect(Unit) {
        delay(120)
        medal.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f))
    }
    stars.forEachIndexed { i, star ->
        LaunchedEffect(Unit) {
            delay(550L + i * 260L)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            star.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 380f))
        }
    }
    val loop = rememberInfiniteTransition(label = "win")
    val turn by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "turn")
    val pulse by loop.animateFloat(0.96f, 1.05f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")

    Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
        // the rays are drawn larger than the box, behind the medal
        Canvas(Modifier.size(140.dp).graphicsLayer { rotationZ = turn; alpha = medal.value.coerceIn(0f, 1f) }) {
            val r = size.width * 1.1f
            val rays = Brush.radialGradient(listOf(WinGold.copy(alpha = 0.4f), Color.Transparent), center, r)
            for (i in 0 until 12) {
                drawArc(rays, i * 30f, 13f, true, Offset(center.x - r, center.y - r), Size(r * 2f, r * 2f))
            }
            drawCircle(Brush.radialGradient(listOf(WinGold.copy(alpha = 0.45f), Color.Transparent), center, size.width / 2f))
        }
        Box(
            Modifier
                .size(92.dp)
                .graphicsLayer {
                    val s = medal.value * pulse
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(GoldLight, WinGold, GoldDeep)))
                .border(3.dp, GoldLight, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (chess) "\u265B\uFE0E" else "\u2713", color = Color(0xFF5A3A00), fontSize = 50.sp)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        stars.forEachIndexed { i, star ->
            val side = if (i == 1) 40.dp else 30.dp
            Canvas(
                Modifier.size(side).graphicsLayer {
                    scaleX = star.value
                    scaleY = star.value
                    rotationZ = (1f - star.value) * -90f
                },
            ) {
                val path = Path()
                val outer = size.width / 2f
                for (k in 0 until 10) {
                    val a = (-PI / 2 + k * PI / 5).toFloat()
                    val r = if (k % 2 == 0) outer else outer * 0.46f
                    val x = center.x + cos(a) * r
                    val y = center.y + sin(a) * r
                    if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, Brush.verticalGradient(listOf(GoldLight, GoldDeep)))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Column(
        Modifier.graphicsLayer {
            val s = 1.6f - 0.6f * medal.value
            scaleX = s
            scaleY = s
        },
    ) {
        Text(
            title.uppercase(),
            style = TextStyle(brush = Brush.verticalGradient(listOf(GoldLight, WinGold, GoldDeep))),
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center,
        )
    }
}
