package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------------------------
// App opening animation, logo only, on the plain theme background:
//   1. the logo blooms in and keeps drifting slowly closer
//   2. the camera dives into it while everything fades into the app
// ---------------------------------------------------------------------------------------------

private fun seg(p: Float, a: Float, b: Float): Float = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

@Composable
fun AkSplash(onDone: () -> Unit) {
    val pal = LocalPal.current
    val prog = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        prog.animateTo(1f, tween(1500, easing = LinearEasing))
        exit.animateTo(1f, tween(650, easing = LinearEasing))
        onDone()
    }

    val p = prog.value
    val ex = exit.value
    val iconSize = (LocalConfiguration.current.screenWidthDp * 0.52f).dp

    Box(
        Modifier
            .fillMaxSize()
            // the background only starts to clear once the zoom is well under way
            .graphicsLayer { alpha = 1f - seg(ex, 0.35f, 1f) }
            .background(pal.bg)
            .noRipple { },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(iconSize)
                .graphicsLayer {
                    alpha = easeOut(seg(p, 0f, 0.3f))
                    // bloom, slow drift, then an accelerating dive
                    val sc = 0.78f + 0.22f * easeOut(seg(p, 0f, 0.55f)) + 0.07f * p + 5f * ex * ex * ex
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
}
