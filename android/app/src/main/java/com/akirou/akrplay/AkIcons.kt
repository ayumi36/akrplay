package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp

// A tap target with no ripple / indication.
@Composable
fun Modifier.noRipple(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

// Small line icons drawn in code (24x24 design grid), so no icon library is needed.
@Composable
fun AkIcon(kind: String, tint: Color, side: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(side)) {
        val w = 1.9f
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.width / 24f, Offset.Zero) {
            when (kind) {
                "games" -> {
                    drawRoundRect(tint, topLeft = Offset(2.5f, 7f), size = Size(19f, 11f), cornerRadius = CornerRadius(5.5f, 5.5f), style = st)
                    drawLine(tint, Offset(8f, 10.5f), Offset(8f, 14.5f), w, StrokeCap.Round)
                    drawLine(tint, Offset(6f, 12.5f), Offset(10f, 12.5f), w, StrokeCap.Round)
                    drawCircle(tint, 1.1f, Offset(15.5f, 11.5f))
                    drawCircle(tint, 1.1f, Offset(18f, 14f))
                }
                "history" -> {
                    drawCircle(tint, 9f, Offset(12f, 12f), style = st)
                    drawLine(tint, Offset(12f, 7f), Offset(12f, 12f), w, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 12f), Offset(15.5f, 14.5f), w, StrokeCap.Round)
                }
                "person" -> {
                    drawCircle(tint, 4f, Offset(12f, 8f), style = st)
                    val p = Path().apply {
                        moveTo(4.5f, 20.5f)
                        cubicTo(4.5f, 16.5f, 8f, 14f, 12f, 14f)
                        cubicTo(16f, 14f, 19.5f, 16.5f, 19.5f, 20.5f)
                    }
                    drawPath(p, tint, style = st)
                }
                "chart" -> {
                    drawLine(tint, Offset(6f, 19f), Offset(6f, 12f), 2.6f, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 19f), Offset(12f, 5f), 2.6f, StrokeCap.Round)
                    drawLine(tint, Offset(18f, 19f), Offset(18f, 9f), 2.6f, StrokeCap.Round)
                }
                "trophy" -> {
                    val p = Path().apply {
                        moveTo(7f, 4f)
                        lineTo(17f, 4f)
                        lineTo(17f, 9.5f)
                        cubicTo(17f, 12.3f, 14.8f, 14f, 12f, 14f)
                        cubicTo(9.2f, 14f, 7f, 12.3f, 7f, 9.5f)
                        close()
                        moveTo(7f, 6f)
                        lineTo(4f, 6f)
                        lineTo(4f, 8f)
                        cubicTo(4f, 10f, 5.3f, 11f, 7f, 11f)
                        moveTo(17f, 6f)
                        lineTo(20f, 6f)
                        lineTo(20f, 8f)
                        cubicTo(20f, 10f, 18.7f, 11f, 17f, 11f)
                    }
                    drawPath(p, tint, style = st)
                    drawLine(tint, Offset(12f, 14f), Offset(12f, 18f), w, StrokeCap.Round)
                    drawLine(tint, Offset(8f, 20f), Offset(16f, 20f), w, StrokeCap.Round)
                }
                "close" -> {
                    drawLine(tint, Offset(6f, 6f), Offset(18f, 18f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(18f, 6f), Offset(6f, 18f), 2.2f, StrokeCap.Round)
                }
                "equals" -> {
                    drawLine(tint, Offset(6f, 9f), Offset(18f, 9f), 2.2f, StrokeCap.Round)
                    drawLine(tint, Offset(6f, 15f), Offset(18f, 15f), 2.2f, StrokeCap.Round)
                }
                "percent" -> {
                    drawLine(tint, Offset(18f, 5f), Offset(6f, 19f), 2.2f, StrokeCap.Round)
                    drawCircle(tint, 2.3f, Offset(7.3f, 7.3f), style = st)
                    drawCircle(tint, 2.3f, Offset(16.7f, 16.7f), style = st)
                }
                "swap" -> {
                    val p = Path().apply {
                        moveTo(4f, 8f)
                        lineTo(20f, 8f)
                        moveTo(16.5f, 4.5f)
                        lineTo(20f, 8f)
                        lineTo(16.5f, 11.5f)
                        moveTo(20f, 16f)
                        lineTo(4f, 16f)
                        moveTo(7.5f, 12.5f)
                        lineTo(4f, 16f)
                        lineTo(7.5f, 19.5f)
                    }
                    drawPath(p, tint, style = st)
                }
                "palette" -> {
                    val p = Path().apply {
                        moveTo(12f, 3f)
                        cubicTo(6.5f, 3f, 3f, 7f, 3f, 11.5f)
                        cubicTo(3f, 16.5f, 7f, 20f, 11f, 20f)
                        cubicTo(12.5f, 20f, 13f, 19f, 13f, 18f)
                        cubicTo(13f, 17f, 12.5f, 16.5f, 13f, 15.5f)
                        cubicTo(13.5f, 14.5f, 14.5f, 14.5f, 16f, 14.5f)
                        cubicTo(19f, 14.5f, 21f, 13f, 21f, 11f)
                        cubicTo(21f, 6.5f, 17f, 3f, 12f, 3f)
                        close()
                    }
                    drawPath(p, tint, style = st)
                    drawCircle(tint, 1.1f, Offset(7.8f, 11f))
                    drawCircle(tint, 1.1f, Offset(10f, 7.6f))
                    drawCircle(tint, 1.1f, Offset(14f, 7.6f))
                    drawCircle(tint, 1.1f, Offset(16.5f, 10.6f))
                }
                "camera" -> {
                    drawRoundRect(tint, topLeft = Offset(2.5f, 7.5f), size = Size(19f, 12f), cornerRadius = CornerRadius(3.5f, 3.5f), style = st)
                    val p = Path().apply {
                        moveTo(8f, 7.5f)
                        lineTo(9.6f, 4.5f)
                        lineTo(14.4f, 4.5f)
                        lineTo(16f, 7.5f)
                    }
                    drawPath(p, tint, style = st)
                    drawCircle(tint, 3.2f, Offset(12f, 13.5f), style = st)
                }
                "pencil" -> {
                    val p = Path().apply {
                        moveTo(4f, 20f)
                        lineTo(4.8f, 16f)
                        lineTo(16.5f, 4.3f)
                        lineTo(19.7f, 7.5f)
                        lineTo(8f, 19.2f)
                        close()
                    }
                    drawPath(p, tint, style = st)
                }
                "chevron" -> {
                    val p = Path().apply {
                        moveTo(9f, 5f)
                        lineTo(16f, 12f)
                        lineTo(9f, 19f)
                    }
                    drawPath(p, tint, style = st)
                }
                "sound" -> {
                    val p = Path().apply {
                        moveTo(4f, 9.5f)
                        lineTo(8f, 9.5f)
                        lineTo(13f, 5.5f)
                        lineTo(13f, 18.5f)
                        lineTo(8f, 14.5f)
                        lineTo(4f, 14.5f)
                        close()
                        moveTo(16.2f, 9.2f)
                        cubicTo(17.6f, 10.6f, 17.6f, 13.4f, 16.2f, 14.8f)
                        moveTo(18.8f, 6.6f)
                        cubicTo(21.8f, 9.6f, 21.8f, 14.4f, 18.8f, 17.4f)
                    }
                    drawPath(p, tint, style = st)
                }
                else -> {}
            }
        }
    }
}
