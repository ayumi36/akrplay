package com.akirou.akrplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

// Centre designs, traced in board units around (0, 0). The board draws the ring at radius 172.

private val cache = HashMap<String, Path>()
private fun path(d: String) = cache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

internal fun DrawScope.carromEmblem(k: Float, t: CarromTheme) {
    val petal = lerp(t.wood, t.line, 0.25f)
    val pale = lerp(t.woodLight, Color.White, 0.35f)
    translate(center.x, center.y) {
        scale(k, k, pivot = Offset.Zero) {
            when (t.key) {
                "wood" -> compass(t.line, petal, pale)
                "lagoon" -> lotus(t.line)
                "slate" -> star(t.line, pale)
                "graphite" -> plumeria(t.line, petal, pale)
                "emerald" -> hearts(t.line)
                "blossom" -> sakura(t.line, petal, pale)
                else -> mandala(t.line, petal, pale)
            }
        }
    }
}

private fun DrawScope.around(n: Int, turn: Float = 0f, block: DrawScope.() -> Unit) {
    for (i in 0 until n) rotate(turn + i * 360f / n, Offset.Zero) { block() }
}

private fun DrawScope.fill(d: String, c: Color) = drawPath(path(d), c)

private fun DrawScope.line(d: String, c: Color, w: Float) = drawPath(path(d), c, style = Stroke(w))

private fun DrawScope.compass(ink: Color, soft: Color, pale: Color) {
    around(4) {
        line("M7 -137A137 137 0 0 1 137 -7", ink, 5f)
        fill("M0 -188L15 -172L0 -156L-15 -172Z", ink)
    }
    around(4) {
        fill("M75 -75L33 -19L5 -5L19 -31Z", ink)
        line("M68 -67L24 -22", soft, 3f)
    }
    around(4) {
        fill("M0 -155L17 -19L0 0L-17 -19Z", ink)
        line("M0 -130L0 -8", pale, 2f)
    }
}

private fun DrawScope.mandala(ink: Color, soft: Color, pale: Color) {
    around(4) {
        for (d in listOf(
            "M0 -152C30 -128 47 -98 48 -52L86 -52",
            "M152 0C128 -30 98 -47 52 -48L52 -86",
            "M0 -64C10 -82 22 -92 33 -98",
            "M64 0C82 -10 92 -22 98 -33",
            "M52 -103Q78 -111 101 -102Q110 -77 102 -52",
        )) line(d, ink, 13f)
    }
    around(5) { fill("M0 0C-12 -14 -24 -28 -21 -40C-19 -52 -6 -54 0 -47C6 -54 19 -52 21 -40C24 -28 12 -14 0 0Z", soft) }
    around(5, 36f) { fill("M-2 -4L0 -24L2 -4Z", pale) }
    drawCircle(pale, 11f, Offset.Zero)
    drawCircle(ink, 6f, Offset.Zero)
}

private fun DrawScope.sakura(ink: Color, soft: Color, pale: Color) {
    val tint = Brush.radialGradient(0.45f to pale, 0.72f to lerp(pale, soft, 0.2f), 1f to soft, center = Offset.Zero, radius = 148f)
    val petal = "M0 0C-10 -22 -48 -50 -48 -90C-48 -118 -28 -138 -9 -145L0 -129L9 -145C28 -138 48 -118 48 -90C48 -50 10 -22 0 0Z"
    around(5) {
        drawPath(path(petal), tint)
        line(petal, ink, 7f)
    }
    around(5) {
        line("M0 0L0 -49", ink, 3f)
        drawCircle(ink, 4.5f, Offset(0f, -49f))
        line("M0 0L-11 -36M0 0L11 -36", ink, 3f)
        drawCircle(ink, 3f, Offset(-11f, -36f))
        drawCircle(ink, 3f, Offset(11f, -36f))
    }
    drawCircle(ink, 11f, Offset.Zero)
}

private fun DrawScope.lotus(ink: Color) {
    for (side in listOf(1f, -1f)) scale(side, 1f, pivot = Offset.Zero) {
        fill("M0 -117C14 -92 50 -52 49 -12C49 30 28 55 3 69C22 48 36 22 36 -10C36 -40 16 -62 0 -80Z", ink)
        fill("M107 -59C108 -15 90 28 58 50C40 63 20 69 3 69C30 58 55 40 70 22C84 4 92 -14 93 -36L53 -18L50 -31Z", ink)
        fill("M153 22C132 60 100 87 60 88C38 88 18 80 3 70C22 76 42 78 58 75C85 70 112 55 130 36L95 30L101 18Z", ink)
    }
}

private fun DrawScope.star(ink: Color, pale: Color) {
    around(4) { fill("M83 -80L40 -20L0 0L26 -38Z", ink) }
    around(4) {
        val half = "M0 -150L-22 -32L0 0Z"
        fill(half, pale)
        line(half, ink, 4f)
        fill("M0 -152L27 -30L0 0Z", ink)
    }
}

private fun DrawScope.hearts(ink: Color) {
    val heart = path(
        "M0 -2C-14 -18 -40 -40 -50 -52C-64 -70 -66 -94 -62 -105C-56 -122 -40 -127 -26 -126C-14 -126 -5 -120 0 -113" +
            "C5 -120 14 -126 26 -126C40 -127 56 -122 62 -105C66 -94 64 -70 50 -52C40 -40 14 -18 0 -2Z" +
            "M0 -3C-8 -18 -28 -38 -40 -54C-48 -68 -48 -80 -44 -90C-38 -101 -30 -104 -23 -104C-13 -104 -4 -98 0 -93" +
            "C4 -98 13 -104 23 -104C30 -104 38 -101 44 -90C48 -80 48 -68 40 -54C28 -38 8 -18 0 -3Z",
    )
    heart.fillType = PathFillType.EvenOdd
    around(4) { drawPath(heart, ink) }
}

private fun DrawScope.plumeria(ink: Color, soft: Color, pale: Color) = around(5) {
    fill("M-5 -4C-30 -20 -50 -55 -49 -88C-48 -122 -14 -138 0 -158C16 -138 40 -122 39 -90C39 -70 28 -54 16 -42L3 -10Z", soft)
    fill("M0 -2L-22 -38L-27 -74L-13 -62L-1 -96L10 -73L20 -82L15 -44Z", pale)
    line("M-5 -4C-30 -20 -50 -55 -49 -88C-48 -122 -14 -138 0 -158C16 -138 40 -122 39 -90C39 -75 32 -60 24 -52", ink, 7f)
}
