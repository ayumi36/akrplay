package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// App opening animation: the controller outline traces itself, the buttons pop in, the flame "A"
// rises, sparks fly, a ring bursts out, then the name fades in and the whole thing dissolves
// into the app. The logo is drawn as vector paths (design space = the 1254px logo artwork).
// ---------------------------------------------------------------------------------------------

private val SpCyan = Color(0xFF00E5FF)
private val SpBlue = Color(0xFF2D5BFF)
private val SpViolet = Color(0xFF7A1FFF)
private val SpMagenta = Color(0xFFFF1FC8)
private val SpBg = Color(0xFF05040C)

// Logo artwork bounds (in artwork px): x 271..978, y 182..1017.
private const val LOGO_X = 271f
private const val LOGO_Y = 182f
private const val LOGO_W = 707f
private const val LOGO_H = 835f

private val SpBlade1 = Path().apply {
    moveTo(638f, 182f)
    cubicTo(740f, 230f, 790f, 330f, 750f, 430f)
    cubicTo(720f, 520f, 640f, 570f, 560f, 605f)
    cubicTo(470f, 650f, 420f, 680f, 392f, 683f)
    cubicTo(372f, 620f, 380f, 560f, 420f, 515f)
    cubicTo(470f, 455f, 560f, 420f, 620f, 350f)
    cubicTo(668f, 295f, 672f, 230f, 638f, 182f)
    close()
}

private val SpBlade2 = Path().apply {
    moveTo(795f, 432f)
    cubicTo(800f, 490f, 770f, 550f, 700f, 595f)
    cubicTo(640f, 635f, 575f, 665f, 545f, 722f)
    cubicTo(600f, 695f, 700f, 690f, 780f, 670f)
    cubicTo(815f, 662f, 835f, 655f, 838f, 648f)
    cubicTo(870f, 600f, 860f, 500f, 795f, 432f)
    close()
}

// The controller body, as two halves that start at the bottom centre and run outwards.
private val SpBodyLeft = Path().apply {
    moveTo(640f, 880f)
    cubicTo(590f, 880f, 540f, 890f, 500f, 925f)
    cubicTo(460f, 955f, 430f, 985f, 385f, 985f)
    cubicTo(320f, 985f, 285f, 930f, 300f, 880f)
    cubicTo(310f, 830f, 360f, 770f, 410f, 700f)
}

private val SpBodyRight = Path().apply {
    moveTo(640f, 880f)
    cubicTo(700f, 880f, 740f, 890f, 780f, 925f)
    cubicTo(820f, 955f, 840f, 985f, 870f, 985f)
    cubicTo(935f, 985f, 975f, 935f, 950f, 875f)
    cubicTo(930f, 820f, 880f, 745f, 835f, 700f)
    cubicTo(820f, 688f, 805f, 690f, 790f, 690f)
}

private class Spark(val x: Float, val y: Float, val dx: Float, val rise: Float, val size: Float, val delay: Float, val c: Int)

private val Sparks = run {
    val r = kotlin.random.Random(11)
    List(18) {
        Spark(
            x = 560f + r.nextFloat() * 260f,
            y = 220f + r.nextFloat() * 330f,
            dx = (r.nextFloat() - 0.5f),
            rise = 120f + r.nextFloat() * 220f,
            size = r.nextFloat(),
            delay = r.nextFloat() * 0.35f,
            c = r.nextInt(4),
        )
    }
}

private fun seg(p: Float, a: Float, b: Float): Float = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)
private fun easeInOut(t: Float): Float = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f
private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun DrawScope.trace(path: Path, t: Float, brush: Brush, width: Float) {
    if (t <= 0f) return
    val pm = PathMeasure()
    pm.setPath(path, false)
    val len = pm.length
    val part = Path()
    pm.getSegment(0f, len * t, part, true)
    // soft halo under the line, then the line itself
    drawPath(part, brush, alpha = 0.14f, style = Stroke(width = width * 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(part, brush, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (t < 0.995f) {
        val pos = pm.getPosition(len * t)
        drawCircle(
            Brush.radialGradient(listOf(Color.White, SpCyan.copy(alpha = 0.55f), Color.Transparent), center = pos, radius = 80f),
            radius = 80f,
            center = pos,
        )
    }
}

@Composable
fun AkSplash(onDone: () -> Unit) {
    val prog = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        prog.animateTo(1f, tween(2000, easing = LinearEasing))
        delay(250)
        exit.animateTo(1f, tween(420, easing = LinearEasing))
        onDone()
    }

    val p = prog.value
    val ex = exit.value
    val ta = easeOut(seg(p, 0.70f, 0.96f))
    val screenW = LocalConfiguration.current.screenWidthDp
    val logoH = (screenW * 0.50f).dp
    val logoW = logoH * (LOGO_W / LOGO_H)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - ex }
            .background(SpBg)
            .noRipple { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = 0.90f + 0.10f * easeOut(seg(p, 0f, 0.7f)) + 0.07f * ex
                scaleX = s
                scaleY = s
            },
        ) {
            Canvas(Modifier.size(logoW, logoH)) {
                val k = size.height / LOGO_H

                // Ambient glow behind the logo, gently breathing.
                val glowA = easeOut(seg(p, 0.15f, 0.75f)) * (0.88f + 0.12f * sin(p * 14f))
                val gc = Offset(size.width / 2f, size.height * 0.58f)
                val gr = size.height * 1.05f
                drawCircle(
                    Brush.radialGradient(
                        listOf(SpViolet.copy(alpha = 0.38f * glowA), SpMagenta.copy(alpha = 0.12f * glowA), Color.Transparent),
                        center = gc,
                        radius = gr,
                    ),
                    radius = gr,
                    center = gc,
                )

                // Shockwave ring.
                val rt = seg(p, 0.64f, 1f)
                if (rt > 0f && rt < 1f) {
                    val rr = size.height * (0.25f + 0.95f * easeOut(rt))
                    drawCircle(
                        brush = Brush.sweepGradient(listOf(SpCyan, SpViolet, SpMagenta, SpCyan), center = gc),
                        radius = rr,
                        center = gc,
                        alpha = (1f - rt) * 0.75f,
                        style = Stroke(width = 1.5f + 5f * (1f - rt)),
                    )
                }

                withTransform({
                    scale(k, k, Offset.Zero)
                    translate(-LOGO_X, -LOGO_Y)
                }) {
                    // 1) controller outline traces itself from the bottom centre outwards
                    val bodyBrush = Brush.linearGradient(
                        listOf(SpCyan, SpBlue, SpViolet, SpMagenta),
                        start = Offset(285f, 800f),
                        end = Offset(965f, 900f),
                    )
                    val tr = easeInOut(seg(p, 0.04f, 0.58f))
                    trace(SpBodyLeft, tr, bodyBrush, 56f)
                    trace(SpBodyRight, tr, bodyBrush, 56f)

                    // 2) d-pad + buttons pop in
                    val dpS = easeOutBack(seg(p, 0.46f, 0.62f))
                    if (dpS > 0f) {
                        val dpBrush = Brush.linearGradient(listOf(SpBlue, SpViolet), Offset(407f, 720f), Offset(550f, 860f))
                        withTransform({ scale(dpS, dpS, Offset(480f, 790f)) }) {
                            drawRoundRect(dpBrush, Offset(407f, 768f), Size(143f, 44f), CornerRadius(22f))
                            drawRoundRect(dpBrush, Offset(458f, 720f), Size(44f, 140f), CornerRadius(22f))
                        }
                    }
                    val btnBrush = Brush.linearGradient(listOf(SpViolet, SpMagenta), Offset(700f, 720f), Offset(850f, 860f))
                    val btns = listOf(Offset(777f, 745f) to 0.50f, Offset(726f, 790f) to 0.54f, Offset(826f, 790f) to 0.58f, Offset(777f, 835f) to 0.62f)
                    for ((c, d) in btns) {
                        val s = easeOutBack(seg(p, d, d + 0.12f))
                        if (s > 0f) drawCircle(btnBrush, radius = 27f * s, center = c)
                    }

                    // 3) the flame "A" rises (liquid reveal from the base) and sways a little
                    val pivot = Offset(640f, 690f)
                    val sway = sin(p * 16f) * 1.4f * seg(p, 0.8f, 1f)
                    val t1 = easeOut(seg(p, 0.42f, 0.80f))
                    if (t1 > 0f) {
                        val b1 = Brush.linearGradient(listOf(SpCyan, SpBlue, SpViolet), Offset(420f, 560f), Offset(770f, 330f))
                        withTransform({
                            rotate(sway, pivot)
                            scale(0.92f + 0.08f * t1, 0.92f + 0.08f * t1, pivot)
                            clipRect(200f, 725f - 560f * t1, 1000f, 725f)
                        }) { drawPath(SpBlade1, b1) }
                    }
                    val t2 = easeOut(seg(p, 0.52f, 0.88f))
                    if (t2 > 0f) {
                        val b2 = Brush.linearGradient(listOf(SpViolet, SpMagenta), Offset(700f, 470f), Offset(860f, 680f))
                        withTransform({
                            rotate(sway * 1.3f, pivot)
                            scale(0.92f + 0.08f * t2, 0.92f + 0.08f * t2, pivot)
                            clipRect(200f, 725f - 340f * t2, 1000f, 725f)
                        }) { drawPath(SpBlade2, b2) }
                    }

                    // 4) sparks drifting up off the flame
                    val cols = listOf(SpCyan, SpMagenta, SpViolet, Color.White)
                    for (s in Sparks) {
                        val pt = seg(p, 0.55f + s.delay * 0.5f, 1f)
                        if (pt <= 0f || pt >= 1f) continue
                        val a = sin(PI * pt).toFloat() * 0.9f
                        drawCircle(
                            cols[s.c].copy(alpha = a),
                            radius = (4f + s.size * 8f) * (1f - pt * 0.4f),
                            center = Offset(s.x + s.dx * 70f * pt, s.y - s.rise * pt),
                        )
                    }
                }
            }

            Spacer(Modifier.height(34.dp))
            Text(
                "AkrPlay",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (10f - 7f * ta).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = ta
                    translationY = (1f - ta) * 28f
                },
            )
        }
    }
}
