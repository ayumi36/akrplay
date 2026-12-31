package com.akirou.akrplay

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

// Coins are lit from a height map (top-left light), so ridges and hollows are soft shading, not drawn lines.
private const val SIZE = 128
private const val LX = -0.45f
private const val LY = -0.65f
private const val LZ = 0.61f

private fun bump(d: Float, at: Float, w: Float) = exp(-((d - at) / w) * ((d - at) / w))

// Height at distance d from the middle (0..1): rounded edge, hollow, raised band, hollow, soft dome.
private fun coinHeight(d: Float): Float {
    val edge = ((d - 0.78f) / 0.22f).coerceAtLeast(0f)
    return -0.08f * edge * edge - 0.050f * bump(d, 0.66f, 0.11f) + 0.015f * bump(d, 0.50f, 0.10f) -
        0.032f * bump(d, 0.32f, 0.09f) + 0.025f * bump(d, 0f, 0.24f)
}

private fun strikerHeight(d: Float): Float {
    val edge = ((d - 0.76f) / 0.24f).coerceAtLeast(0f)
    return -0.09f * edge * edge - 0.022f * bump(d, 0.76f, 0.085f)
}

// Calls [pixel] with how lit the spot is (1 = flat), its extra shine, distance and edge alpha.
private fun light(height: (Float) -> Float, pixel: (Float, Float, Float, Float) -> Int): ImageBitmap {
    val half = SIZE / 2f
    val hl = sqrt(LX * LX + LY * LY + (LZ + 1f) * (LZ + 1f))
    val flat = ((LZ + 1f) / hl).pow(16)
    val px = IntArray(SIZE * SIZE) { i ->
        val x = (i % SIZE + 0.5f - half) / half
        val y = (i / SIZE + 0.5f - half) / half
        val d = sqrt(x * x + y * y)
        val alpha = ((1f - d) * half).coerceIn(0f, 1f)
        if (alpha == 0f) return@IntArray 0
        val slope = (height(d + 0.008f) - height((d - 0.008f).coerceAtLeast(0f))) / 0.016f
        var nx = if (d > 0f) -slope * x / d else 0f
        var ny = if (d > 0f) -slope * y / d else 0f
        val len = sqrt(nx * nx + ny * ny + 1f)
        nx /= len; ny /= len
        val nz = 1f / len
        val lit = (nx * LX + ny * LY + nz * LZ).coerceAtLeast(0f) / LZ
        val shine = (((nx * LX + ny * LY + nz * (LZ + 1f)) / hl).coerceAtLeast(0f).pow(16) - flat).coerceAtLeast(0f)
        pixel(lit, shine, d, alpha)
    }
    return Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

private fun coin(r: Int, g: Int, b: Int, lift: Float, gloss: Float) = light(::coinHeight) { lit, shine, d, alpha ->
    val hollow = 1f - 0.07f * bump(d, 0.66f, 0.10f) - 0.045f * bump(d, 0.32f, 0.08f)
    fun ch(c: Int) = ((c * (1f + (lit - 1f) * 0.42f) + (lit - 1f) * lift) * hollow + shine * gloss * 255f).toInt().coerceIn(0, 255)
    argb((alpha * 255).toInt(), ch(r), ch(g), ch(b))
}

// Index is the coin kind: 0 white, 1 black, 2 queen.
internal val COIN_ART: List<ImageBitmap> by lazy {
    listOf(coin(244, 229, 208, 0f, 0.2f), coin(40, 40, 46, 30f, 0.22f), coin(212, 26, 40, 10f, 0.25f))
}

// Transparent light and shadow laid over the striker's artwork.
internal val STRIKER_SHADE: ImageBitmap by lazy {
    light(::strikerHeight) { lit, shine, _, alpha ->
        val up = ((lit - 1f) * 0.55f + shine * 0.3f).coerceIn(-0.3f, 0.45f)
        val v = if (up > 0f) 255 else 30
        argb((kotlin.math.abs(up) * alpha * 255).toInt(), v, v, v)
    }
}
