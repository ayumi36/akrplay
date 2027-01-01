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
                else -> mandala(t.line)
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

// Traced from the HD art, in its pixels (ring radius 533): one quarter of the knot, mirrored, then the flower.
private const val KNOT =
    "M333 -159 328 -140 319 -120 360 -96 392 -68 416 -44 445 -4 442 1 502 1 504 -3 480 -42 460 -70 436 -95 404 -121 382 -136 354 -152 336 -160Z" +
        "M106 -319 79 -306 55 -289 25 -260 12 -243 4 -226 -1 -232 -1 -184 2 -178 22 -212 47 -238 82 -264 122 -284Z" +
        "M316 -328 276 -339 240 -344 200 -343 164 -336 178 -296 194 -298 228 -298 256 -294 274 -290 283 -264 288 -228 287 -198 281 -164 273 -138 256 -100 240 -74 220 -48 190 -19 170 -5 168 1 202 0 220 -10 246 -28 282 -64 302 -94 312 -116 332 -174 338 -222 338 -258 334 -281 324 -314 318 -326Z" +
        "M-1 -502 -1 -442 2 -444 36 -418 78 -373 108 -329 131 -277 139 -248 144 -214 142 -170 132 -136 162 -146 197 -150 230 -148 266 -140 276 -178 232 -185 201 -184 174 -178 178 -192 182 -216 182 -241 178 -267 172 -298 164 -322 148 -357 124 -395 80 -444 60 -463 26 -489 4 -503Z"

private const val BLOOM =
    "M3 146 -6 172 12 172Z" +
        "M-32 14 -100 30 -108 35 -117 46 -122 61 -122 72 -116 88 -107 99 -104 112 -99 120 -80 124 -71 132 -59 136 -36 138 -20 132 -6 118 0 98 0 72 -2 38 -14 33 -46 60 -24 28Z" +
        "M39 13 31 26 53 60 51 60 22 33 9 37 7 100 10 112 16 122 28 132 47 138 64 136 76 132 88 120 108 116 114 95 124 78 126 70 126 55 118 39 104 27Z" +
        "M156 4 171 14 172 -5Z" +
        "M-172 -9 -170 14 -152 3Z" +
        "M-1 -25 -9 -22 -16 -16 -21 -5 -21 4 -16 14 -10 20 -3 22 10 22 18 18 24 12 28 4 28 -7 24 -15 18 -21 8 -25Z" +
        "M85 -101 69 -90 30 -28 38 -20 76 -30 41 -9 42 4 97 18 118 18 132 10 146 -6 154 -28 152 -48 142 -58 142 -77 124 -93 108 -101Z" +
        "M-82 -102 -92 -103 -103 -101 -122 -91 -136 -78 -136 -60 -147 -50 -148 -28 -141 -6 -126 12 -107 20 -88 20 -34 4 -34 -9 -69 -28 -70 -30 -32 -20 -28 -20 -24 -28 -62 -90 -70 -98Z" +
        "M-29 -153 -44 -143 -55 -127 -58 -117 -58 -102 -55 -92 -40 -68 -14 -34 -2 -38 4 -84 9 -40 11 -38 22 -34 48 -70 62 -92 64 -104 64 -116 60 -129 46 -147 32 -155 12 -156 5 -153 -3 -159Z"

private fun DrawScope.mandala(ink: Color) = scale(172f / 533f, pivot = Offset.Zero) {
    for (x in listOf(1f, -1f)) for (y in listOf(1f, -1f)) scale(x, y, pivot = Offset.Zero) { fill(KNOT, ink) }
    fill(BLOOM, ink)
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
