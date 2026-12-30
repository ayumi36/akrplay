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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

// A tap target with no ripple / indication.
@Composable
fun Modifier.noRipple(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

// Solid eight-tooth gear with a round hole, on the 24x24 grid.
// One tooth is described around the centre (tip radius 255 units) and rotated eight times.
private fun gearPath(): Path {
    val k = 11f / 255f
    fun at(x: Float, y: Float, i: Int): Offset {
        val a = Math.toRadians(i * 45.0)
        val c = kotlin.math.cos(a).toFloat()
        val s = kotlin.math.sin(a).toFloat()
        return Offset(12f + (x * c - y * s) * k, 12f + (x * s + y * c) * k)
    }
    return Path().apply {
        fillType = PathFillType.EvenOdd
        val start = at(-61f, -188f, 0)
        moveTo(start.x, start.y)
        for (i in 0 until 8) {
            fun line(x: Float, y: Float) = at(x, y, i).let { lineTo(it.x, it.y) }
            fun curve(cx: Float, cy: Float, x: Float, y: Float, endTooth: Int = i) {
                val m = at(cx, cy, i)
                val e = at(x, y, endTooth)
                quadraticBezierTo(m.x, m.y, e.x, e.y)
            }
            line(-55f, -232f)
            curve(-51f, -255f, -28f, -255f)
            line(28f, -255f)
            curve(51f, -255f, 55f, -232f)
            line(61f, -188f)
            curve(76f, -183f, -61f, -188f, i + 1)
        }
        close()
        addOval(Rect(Offset(12f - 106f * k, 12f - 106f * k), Size(212f * k, 212f * k)))
    }
}

// Small line icons drawn in code (24x24 design grid), so no icon library is needed.
@Composable
fun AkIcon(kind: String, tint: Color, side: Dp, modifier: Modifier = Modifier, stroke: Float = 1.9f) {
    Canvas(modifier.size(side)) {
        val w = stroke
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.width / 24f, Offset.Zero) {
            when (kind) {
                "games" -> {
                    val p = Path().apply {
                        moveTo(7.5f, 6.5f)
                        lineTo(16.5f, 6.5f)
                        cubicTo(19.5f, 6.5f, 21.5f, 9f, 21.8f, 13f)
                        cubicTo(22f, 16f, 21f, 18.5f, 19f, 18.5f)
                        cubicTo(17.5f, 18.5f, 16.8f, 17.3f, 16f, 16f)
                        lineTo(8f, 16f)
                        cubicTo(7.2f, 17.3f, 6.5f, 18.5f, 5f, 18.5f)
                        cubicTo(3f, 18.5f, 2f, 16f, 2.2f, 13f)
                        cubicTo(2.5f, 9f, 4.5f, 6.5f, 7.5f, 6.5f)
                        close()
                    }
                    drawPath(p, tint, style = st)
                    drawLine(tint, Offset(6f, 11.2f), Offset(10f, 11.2f), w, StrokeCap.Round)
                    drawLine(tint, Offset(8f, 9.2f), Offset(8f, 13.2f), w, StrokeCap.Round)
                    drawCircle(tint, 1f, Offset(15.4f, 10.4f))
                    drawCircle(tint, 1f, Offset(17.8f, 12.6f))
                }
                "history" -> {
                    drawArc(tint, startAngle = 215f, sweepAngle = 325f, useCenter = false, topLeft = Offset(3.5f, 3.5f), size = Size(17f, 17f), style = st)
                    drawLine(tint, Offset(5.05f, 7.1f), Offset(5.05f, 3.6f), w, StrokeCap.Round)
                    drawLine(tint, Offset(5.05f, 7.1f), Offset(8.5f, 7.1f), w, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 7.5f), Offset(12f, 12f), w, StrokeCap.Round)
                    drawLine(tint, Offset(12f, 12f), Offset(15f, 13.8f), w, StrokeCap.Round)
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
                "monitor" -> {
                    drawRoundRect(tint, topLeft = Offset(3f, 4.5f), size = Size(18f, 12f), cornerRadius = CornerRadius(2.2f, 2.2f), style = st)
                    drawLine(tint, Offset(12f, 16.5f), Offset(12f, 20f), w, StrokeCap.Round)
                    drawLine(tint, Offset(8f, 20f), Offset(16f, 20f), w, StrokeCap.Round)
                }
                "sun" -> {
                    drawCircle(tint, 4f, Offset(12f, 12f), style = st)
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val c = kotlin.math.cos(a).toFloat()
                        val s = kotlin.math.sin(a).toFloat()
                        drawLine(tint, Offset(12f + 7f * c, 12f + 7f * s), Offset(12f + 9.2f * c, 12f + 9.2f * s), w, StrokeCap.Round)
                    }
                }
                "moon" -> {
                    val a = Path().apply { addOval(Rect(Offset(3f, 4f), Size(16f, 16f))) }
                    val b = Path().apply { addOval(Rect(Offset(9f, 2f), Size(14f, 14f))) }
                    drawPath(Path.combine(PathOperation.Difference, a, b), tint, style = st)
                }
                "eye" -> {
                    val p = Path().apply {
                        moveTo(2f, 12f)
                        cubicTo(5f, 6.5f, 8.5f, 5f, 12f, 5f)
                        cubicTo(15.5f, 5f, 19f, 6.5f, 22f, 12f)
                        cubicTo(19f, 17.5f, 15.5f, 19f, 12f, 19f)
                        cubicTo(8.5f, 19f, 5f, 17.5f, 2f, 12f)
                        close()
                    }
                    drawPath(p, tint, style = st)
                    drawCircle(tint, 3.2f, Offset(12f, 12f), style = st)
                }
                "check" -> {
                    val p = Path().apply {
                        moveTo(6.5f, 12.5f)
                        lineTo(10.3f, 16.3f)
                        lineTo(17.5f, 8.2f)
                    }
                    drawPath(p, tint, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                "logout" -> {
                    val p = Path().apply {
                        moveTo(9.5f, 4.5f)
                        lineTo(7f, 4.5f)
                        cubicTo(5.6f, 4.5f, 4.5f, 5.6f, 4.5f, 7f)
                        lineTo(4.5f, 17f)
                        cubicTo(4.5f, 18.4f, 5.6f, 19.5f, 7f, 19.5f)
                        lineTo(9.5f, 19.5f)
                    }
                    drawPath(p, tint, style = st)
                    drawLine(tint, Offset(10.5f, 12f), Offset(20f, 12f), w, StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(16.5f, 8.5f)
                        lineTo(20f, 12f)
                        lineTo(16.5f, 15.5f)
                    }
                    drawPath(head, tint, style = st)
                }
                "back" -> {
                    val p = Path().apply {
                        moveTo(15f, 5f)
                        lineTo(8f, 12f)
                        lineTo(15f, 19f)
                    }
                    drawPath(p, tint, style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                "copy" -> {
                    drawRoundRect(tint, topLeft = Offset(8.5f, 8.5f), size = Size(11.5f, 11.5f), cornerRadius = CornerRadius(2.5f, 2.5f), style = st)
                    val p = Path().apply {
                        moveTo(15.5f, 8.5f)
                        lineTo(15.5f, 6.5f)
                        cubicTo(15.5f, 5.4f, 14.6f, 4.5f, 13.5f, 4.5f)
                        lineTo(6.5f, 4.5f)
                        cubicTo(5.4f, 4.5f, 4.5f, 5.4f, 4.5f, 6.5f)
                        lineTo(4.5f, 13.5f)
                        cubicTo(4.5f, 14.6f, 5.4f, 15.5f, 6.5f, 15.5f)
                        lineTo(8.5f, 15.5f)
                    }
                    drawPath(p, tint, style = st)
                }
                "flag" -> {
                    val p = PathParser().parsePathString("M5 21V4M5 4.5h11.5L14 8.5l2.5 4H5").toPath()
                    drawPath(p, tint, style = st)
                }
                "trash" -> {
                    val p = PathParser().parsePathString("M4 7h16M9 7V4.5h6V7M6.5 7l1 12.5h9l1-12.5M10 11v5M14 11v5").toPath()
                    drawPath(p, tint, style = st)
                }
                "gear" -> drawPath(gearPath(), tint)
                "crown" -> {
                    val p = Path().apply {
                        moveTo(5f, 16f)
                        lineTo(3f, 7f)
                        lineTo(8f, 11f)
                        lineTo(12f, 5f)
                        lineTo(16f, 11f)
                        lineTo(21f, 7f)
                        lineTo(19f, 16f)
                        close()
                    }
                    drawPath(p, tint)
                    drawCircle(tint, 1.5f, Offset(3f, 7f))
                    drawCircle(tint, 1.5f, Offset(12f, 5f))
                    drawCircle(tint, 1.5f, Offset(21f, 7f))
                    drawLine(tint, Offset(5.5f, 19.5f), Offset(18.5f, 19.5f), 2.2f, StrokeCap.Round)
                }
                "grid" -> {
                    for (x in listOf(3.5f, 14f)) for (y in listOf(3.5f, 14f)) {
                        drawRoundRect(tint, topLeft = Offset(x, y), size = Size(6.5f, 6.5f), cornerRadius = CornerRadius(1.2f, 1.2f), style = st)
                    }
                    drawCircle(tint, 1.6f, Offset(12f, 12f))
                }
                "tttgrid" -> {
                    drawLine(tint, Offset(9f, 3f), Offset(9f, 21f), w, StrokeCap.Round)
                    drawLine(tint, Offset(15f, 3f), Offset(15f, 21f), w, StrokeCap.Round)
                    drawLine(tint, Offset(3f, 9f), Offset(21f, 9f), w, StrokeCap.Round)
                    drawLine(tint, Offset(3f, 15f), Offset(21f, 15f), w, StrokeCap.Round)
                }
                "knight" -> {
                    val p = PathParser().parsePathString(
                        "M7 21h11M8 18h9C17 12 17 6 11 4L10 2 8.8 4.6C6.5 6 5.5 9 4.5 12L7 13.8 10.8 11.5C11 14 9 15 8 18",
                    ).toPath()
                    drawPath(p, tint, style = st)
                }
                "handshake" -> {
                    val p = PathParser().parsePathString(
                        "M11 17l2 2a1 1 0 1 0 3-3M14 14l2.5 2.5a1 1 0 1 0 3-3l-3.88-3.88a3 3 0 0 0-4.24 0l-.88.88a1 1 0 1 1-3-3l2.81-2.81a5.79 5.79 0 0 1 7.06-.87l.47.28a2 2 0 0 0 1.42.25L21 4M21 3l1 11h-2M3 3L2 14l6.5 6.5a1 1 0 1 0 3-3M3 4h8",
                    ).toPath()
                    drawPath(p, tint, style = st)
                }
                "sliders" -> {
                    drawLine(tint, Offset(4f, 6f), Offset(20f, 6f), w, StrokeCap.Round)
                    drawLine(tint, Offset(4f, 12f), Offset(20f, 12f), w, StrokeCap.Round)
                    drawLine(tint, Offset(4f, 18f), Offset(20f, 18f), w, StrokeCap.Round)
                    drawCircle(tint, 2.6f, Offset(15f, 6f))
                    drawCircle(tint, 2.6f, Offset(8.5f, 12f))
                    drawCircle(tint, 2.6f, Offset(14f, 18f))
                }
                // the next three are drawn on a 512 grid
                "xoxo" -> scale(24f / 512f, Offset.Zero) {
                    val line = Stroke(width = 34f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val p = PathParser().parsePathString("M43 43L213 213M213 43L43 213M299 299L469 469M469 299L299 469").toPath()
                    drawPath(p, tint, style = line)
                    drawCircle(tint, 85f, Offset(384f, 128f), style = line)
                    drawArc(tint, startAngle = -38f, sweepAngle = 308f, useCenter = false, topLeft = Offset(43f, 299f), size = Size(170f, 170f), style = line)
                }
                "apps" -> scale(24f / 512f, Offset.Zero) {
                    val line = Stroke(width = 34f)
                    val side = Size(176f, 176f)
                    val round = CornerRadius(34f, 34f)
                    for (o in listOf(Offset(48f, 48f), Offset(48f, 288f), Offset(288f, 288f))) {
                        drawRoundRect(tint, topLeft = o, size = side, cornerRadius = round, style = line)
                    }
                    rotate(45f, Offset(376f, 136f)) {
                        drawRoundRect(tint, topLeft = Offset(296f, 56f), size = Size(160f, 160f), cornerRadius = round, style = line)
                    }
                }
                "chessset" -> scale(24f / 512f, Offset.Zero) {
                    // the two pawns are one shape, mirrored
                    val pawn = PathParser().parsePathString(
                        "M56 176a56 56 0 1 0 112 0a56 56 0 1 0 -112 0z" +
                            "M72 224h80a24 24 0 0 1 0 48h-80a24 24 0 0 1 0-48z" +
                            "M70 288h83l15 62l-6 18H52c10-28 16-56 18-80z" +
                            "M40 384h112c-10 4-16 14-16 24c0 16-6 28-18 40H8c-10 0-10-10-4-14c18-14 28-24 28-42q0-8 8-8z" +
                            "M4 464h99v16H24c-10 0-18-8-20-16z",
                    ).toPath()
                    drawPath(pawn, tint)
                    scale(-1f, 1f, Offset(256f, 256f)) { drawPath(pawn, tint) }
                    val king = PathParser().parsePathString(
                        "M232 24a24 24 0 0 1 48 0v8h8a24 24 0 0 1 0 48h-8v24h40c18 0 30 18 23 34l-18 38h4a8 8 0 0 1 0 16H193a8 8 0 0 1 0-16h4l-18-38c-7-16 5-34 23-34h40V80h-8a24 24 0 0 1 0-48h8z" +
                            "M216 208h80a24 24 0 0 1 0 48h-80a24 24 0 0 1 0-48z" +
                            "M205 272h102c6 40 16 76 33 112H172c17-36 27-72 33-112z" +
                            "M160 400h192q8 0 8 8c0 28 10 40 26 56c8 8 4 16-6 16H132c-10 0-14-8-6-16c16-16 26-28 26-56q0-8 8-8z" +
                            "M124 496h264c-6 10-14 16-26 16H150c-12 0-20-6-26-16z",
                    ).toPath()
                    drawPath(king, tint)
                }
                else -> {}
            }
        }
    }
}
