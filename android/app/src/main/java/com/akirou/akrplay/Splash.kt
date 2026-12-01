package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// App opening animation: the app icon fades + zooms in with a soft glow, a ring bursts out, sparks
// drift up, then the name fades in and the whole thing dissolves into the app.
// ---------------------------------------------------------------------------------------------

private val SpCyan = Color(0xFF00E5FF)
private val SpBlue = Color(0xFF2D5BFF)
private val SpViolet = Color(0xFF7A1FFF)
private val SpMagenta = Color(0xFFFF1FC8)
private val SpBg = Color(0xFF05040C)

// Spark positions are in 0..1 of the icon size.
private class Spark(val x: Float, val y: Float, val dx: Float, val rise: Float, val size: Float, val delay: Float, val c: Int)

private val Sparks = run {
    val r = kotlin.random.Random(11)
    List(20) {
        Spark(
            x = 0.15f + r.nextFloat() * 0.7f,
            y = 0.15f + r.nextFloat() * 0.55f,
            dx = r.nextFloat() - 0.5f,
            rise = 0.15f + r.nextFloat() * 0.35f,
            size = r.nextFloat(),
            delay = r.nextFloat() * 0.35f,
            c = r.nextInt(4),
        )
    }
}

private fun seg(p: Float, a: Float, b: Float): Float = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)
private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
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
    val iconSize = (screenW * 0.42f).dp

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
                val s = 0.94f + 0.06f * easeOut(seg(p, 0f, 0.7f)) + 0.07f * ex
                scaleX = s
                scaleY = s
            },
        ) {
            Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
                // Glow, ring and sparks behind / around the icon.
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.minDimension
                    val c = Offset(size.width / 2f, size.height / 2f)

                    // Ambient glow, gently breathing.
                    val glowA = easeOut(seg(p, 0.05f, 0.7f)) * (0.88f + 0.12f * sin(p * 14f))
                    val gr = s * 1.1f
                    drawCircle(
                        Brush.radialGradient(
                            listOf(SpBlue.copy(alpha = 0.40f * glowA), SpViolet.copy(alpha = 0.16f * glowA), Color.Transparent),
                            center = c,
                            radius = gr,
                        ),
                        radius = gr,
                        center = c,
                    )

                    // Shockwave ring.
                    val rt = seg(p, 0.50f, 1f)
                    if (rt > 0f && rt < 1f) {
                        val rr = s * (0.45f + 0.85f * easeOut(rt))
                        drawCircle(
                            brush = Brush.sweepGradient(listOf(SpCyan, SpViolet, SpMagenta, SpCyan), center = c),
                            radius = rr,
                            center = c,
                            alpha = (1f - rt) * 0.75f,
                            style = Stroke(width = 1.5f + 5f * (1f - rt)),
                        )
                    }

                    // Sparks drifting up.
                    val cols = listOf(SpCyan, SpMagenta, SpViolet, Color.White)
                    for (sp in Sparks) {
                        val pt = seg(p, 0.45f + sp.delay * 0.5f, 1f)
                        if (pt <= 0f || pt >= 1f) continue
                        val a = sin(PI * pt).toFloat() * 0.9f
                        drawCircle(
                            cols[sp.c].copy(alpha = a),
                            radius = (s * 0.012f + sp.size * s * 0.022f) * (1f - pt * 0.4f),
                            center = Offset(sp.x * s + sp.dx * 0.18f * s * pt, sp.y * s - sp.rise * s * pt),
                        )
                    }
                }

                // The icon: fade + zoom (with a little overshoot).
                val fade = easeOut(seg(p, 0f, 0.35f))
                val zoom = easeOutBack(seg(p, 0f, 0.6f))
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = fade
                            val sc = 0.7f + 0.3f * zoom
                            scaleX = sc
                            scaleY = sc
                        }
                        .clip(RoundedCornerShape(percent = 22)),
                ) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        // slight overscale trims the 1px export border on the artwork edges
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.012f
                                scaleY = 1.012f
                            },
                    )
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
