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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// App opening animation. Plain background (white / black, follows the app theme), no gradients:
//   1. the AKR Play logo blooms in (soft scale + fade)
//   2. "AKR Play" is written on in Allura script: normal filled text that is drawn on from left
//      to right like a pen moving across the page (soft leading edge, no outline)
//   3. everything fades into the app
// ---------------------------------------------------------------------------------------------

private fun seg(p: Float, a: Float, b: Float): Float = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)
private fun easeInOut(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - Math.pow((-2.0 * t + 2.0), 3.0).toFloat() / 2f

private class Glyphs(
    val akr: android.graphics.Path,
    val play: android.graphics.Path,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

private fun buildGlyphs(textPx: Float, face: android.graphics.Typeface): Glyphs {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = textPx
        typeface = face
    }
    val akr = android.graphics.Path()
    val play = android.graphics.Path()
    paint.getTextPath("AKR", 0, 3, 0f, 0f, akr)
    // A little extra word gap so it reads "AKR Play", not "AKRPlay".
    val playX = paint.measureText("AKR ") + textPx * 0.14f
    paint.getTextPath("Play", 0, 4, playX, 0f, play)

    // Tight bounds of the written text (script swashes reach past the normal advance).
    val a = android.graphics.RectF()
    val b = android.graphics.RectF()
    akr.computeBounds(a, true)
    play.computeBounds(b, true)
    a.union(b)

    return Glyphs(
        akr = akr,
        play = play,
        left = a.left,
        top = a.top,
        width = a.width(),
        height = a.height(),
    )
}

@Composable
fun AkSplash(onDone: () -> Unit) {
    val pal = LocalPal.current
    val accent = Lavender
    val prog = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        prog.animateTo(1f, tween(3200, easing = LinearEasing))
        delay(350)
        exit.animateTo(1f, tween(420, easing = LinearEasing))
        onDone()
    }

    val p = prog.value
    val ex = exit.value
    val screenW = LocalConfiguration.current.screenWidthDp
    val iconSize = (screenW * 0.52f).dp

    val context = LocalContext.current
    val density = LocalDensity.current
    val face = remember {
        ResourcesCompat.getFont(context, R.font.allura_regular) ?: android.graphics.Typeface.DEFAULT
    }
    // Size the text so it is as wide as the logo (a touch wider).
    val refWidth = remember { buildGlyphs(100f, face).width }
    val iconPx = with(density) { iconSize.toPx() }
    val textPx = 100f * (iconPx * 1.05f) / refWidth
    val glyphs = remember(textPx) { buildGlyphs(textPx, face) }
    val pad = with(density) { 8.dp.toPx() }

    // How far the "pen" has travelled across the text (0 to 1).
    val write = easeInOut(seg(p, 0.26f, 0.90f))

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - ex }
            .background(pal.bg)
            .noRipple { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = 1f + 0.04f * ex
                scaleX = s
                scaleY = s
            },
        ) {
            // ---- Logo bloom ----
            Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
                val lt = easeOut(seg(p, 0f, 0.30f))
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = easeOut(seg(p, 0f, 0.2f))
                            val sc = 0.78f + 0.22f * lt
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

            Spacer(Modifier.height(20.dp))

            // ---- "AKR Play" drawn on, left to right ----
            Canvas(
                Modifier
                    .size(
                        with(density) { (glyphs.width + 2 * pad).toDp() },
                        with(density) { (glyphs.height + 2 * pad).toDp() },
                    )
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                // 1) the finished text, in full
                translate(pad - glyphs.left, pad - glyphs.top) {
                    drawPath(glyphs.akr.asComposePath(), pal.fg)
                    drawPath(glyphs.play.asComposePath(), accent)
                }
                // 2) hide everything the pen has not reached yet (soft leading edge)
                val feather = glyphs.height * 0.55f
                val head = (size.width + feather) * write
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.White, Color.Transparent),
                        startX = head - feather,
                        endX = head,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}
