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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.min

// ---------------------------------------------------------------------------------------------
// App opening animation. Plain background (white / black, follows the app theme), no gradients:
//   1. the AKR Play logo blooms in (soft scale + fade)
//   2. "AKR Play" is written out in Allura script, one smooth line, then fills in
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
    val total: Float,
)

private fun contoursLength(src: android.graphics.Path): Float {
    val pm = android.graphics.PathMeasure(src, false)
    var sum = 0f
    do {
        sum += pm.length
    } while (pm.nextContour())
    return sum
}

private fun buildGlyphs(textPx: Float, face: android.graphics.Typeface): Glyphs {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = textPx
        typeface = face
    }
    val akr = android.graphics.Path()
    val play = android.graphics.Path()
    paint.getTextPath("AKR", 0, 3, 0f, 0f, akr)
    val playX = paint.measureText("AKR ")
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
        total = contoursLength(akr) + contoursLength(play),
    )
}

// The first `budget` units of the path's outline (contour after contour, so it sweeps left to right).
private fun traceSegments(src: android.graphics.Path, budget: Float): Pair<android.graphics.Path, Float> {
    val out = android.graphics.Path()
    val pm = android.graphics.PathMeasure(src, false)
    var left = budget
    do {
        if (left <= 0f) break
        val take = min(pm.length, left)
        pm.getSegment(0f, take, out, true)
        left -= take
    } while (pm.nextContour())
    return out to left
}

@Composable
fun AkSplash(onDone: () -> Unit) {
    val pal = LocalPal.current
    val accent = Lavender
    val prog = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        prog.animateTo(1f, tween(3000, easing = LinearEasing))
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

    val trace = easeInOut(seg(p, 0.28f, 0.80f))
    val fill = easeOut(seg(p, 0.64f, 0.92f))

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
                val lt = easeOut(seg(p, 0f, 0.32f))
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

            // ---- "AKR Play" written out ----
            Canvas(
                Modifier.size(
                    with(density) { (glyphs.width + 2 * pad).toDp() },
                    with(density) { (glyphs.height + 2 * pad).toDp() },
                ),
            ) {
                translate(pad - glyphs.left, pad - glyphs.top) {
                    if (fill > 0f) {
                        drawPath(glyphs.akr.asComposePath(), pal.fg.copy(alpha = fill))
                        drawPath(glyphs.play.asComposePath(), accent.copy(alpha = fill))
                    }
                    val strokeA = 1f - fill
                    if (trace > 0f && strokeA > 0f) {
                        val st = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        val (a, rest) = traceSegments(glyphs.akr, glyphs.total * trace)
                        drawPath(a.asComposePath(), pal.fg.copy(alpha = strokeA), style = st)
                        if (rest > 0f) {
                            val (b, _) = traceSegments(glyphs.play, rest)
                            drawPath(b.asComposePath(), accent.copy(alpha = strokeA), style = st)
                        }
                    }
                }
            }
        }
    }
}
