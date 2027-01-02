package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

// The local Bot's face: a small robot on the pink tile, drawn on a 100 x 100 grid.
@Composable
internal fun BotAvatar(size: Dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 100f
        val white = Color.White
        val dark = Color(0xFF3A1F33)
        val pink = Color(0xFFFF80A6)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) =
            drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))

        box(0f, 0f, 100f, 100f, 22f, pink)
        drawRoundRect(Color(0xFFFFB3CA), Offset(2f * u, 2f * u), Size(96f * u, 96f * u), CornerRadius(20f * u), style = Stroke(4f * u))
        // Antenna, ears, head
        drawLine(white, Offset(50f * u, 34f * u), Offset(50f * u, 20f * u), 5f * u, StrokeCap.Round)
        drawCircle(white, 7f * u, Offset(50f * u, 18f * u))
        box(13f, 48f, 10f, 22f, 5f, white)
        box(77f, 48f, 10f, 22f, 5f, white)
        box(20f, 32f, 60f, 52f, 18f, white)
        // Screen, eyes, mouth
        box(27f, 42f, 46f, 32f, 12f, dark)
        drawCircle(Color(0xFF7CF5FF), 6f * u, Offset(39f * u, 55f * u))
        drawCircle(Color(0xFF7CF5FF), 6f * u, Offset(61f * u, 55f * u))
        drawLine(pink, Offset(43f * u, 66f * u), Offset(57f * u, 66f * u), 4f * u, StrokeCap.Round)
    }
}
