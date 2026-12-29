package com.akirou.akrplay

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

// A soft pool of light above and below the board. It is drawn behind the board and past its bounds,
// so it takes no room in the layout.
fun Modifier.boardGlow(color: Color): Modifier = drawBehind {
    val rx = size.width * 0.55f
    val ry = 120.dp.toPx()
    for (y in listOf(0f, size.height)) {
        val c = Offset(size.width / 2f, y)
        // a round gradient squashed into a wide oval
        scale(1f, ry / rx, pivot = c) {
            drawCircle(
                Brush.radialGradient(
                    0f to color.copy(alpha = 0.55f),
                    0.5f to color.copy(alpha = 0.24f),
                    1f to Color.Transparent,
                    center = c,
                    radius = rx,
                ),
                radius = rx,
                center = c,
            )
        }
    }
}
