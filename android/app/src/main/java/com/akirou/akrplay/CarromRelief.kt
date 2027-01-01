package com.akirou.akrplay

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

// Coins are lit from a height map (top-left light), so ridges and hollows are soft shading, not drawn lines.
private const val SIZE = 128
private const val LX = -0.45f
private const val LY = -0.65f
private const val LZ = 0.61f

private fun bump(d: Float, at: Float, w: Float) = exp(-((d - at) / w) * ((d - at) / w))

// 1 inside [at], 0 outside, with a short slope between.
private fun step(d: Float, at: Float, w: Float): Float {
    val t = ((at + w - d) / (2f * w)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// A rounded ridge running from [from] to [to].
private fun ridge(d: Float, from: Float, to: Float) =
    exp(-abs((d - (from + to) / 2f) / ((to - from) / 2f + 0.01f)).pow(2.6f))

// Height at distance d from the middle (0..1): raised rim, groove, raised ring, groove, raised centre.
private fun coinHeight(d: Float): Float {
    val dome = (1f - (d / 0.505f) * (d / 0.505f)).coerceIn(0f, 1f)
    return 0.046f * (step(d, 0.505f, 0.065f) + 0.25f * dome) + 0.036f * ridge(d, 0.685f, 0.81f) + 0.030f * ridge(d, 0.885f, 0.99f)
}

private fun strikerHeight(d: Float): Float {
    val edge = ((d - 0.76f) / 0.24f).coerceAtLeast(0f)
    return -0.09f * edge * edge - 0.022f * bump(d, 0.76f, 0.085f)
}

// Calls [pixel] with how lit the spot is (1 = flat), its extra shine, distance and edge alpha.
private fun light(
    height: (Float) -> Float,
    lx: Float = LX, ly: Float = LY, lz: Float = LZ, sharp: Int = 16,
    pixel: (Float, Float, Float, Float, Float) -> Int,
): ImageBitmap {
    val half = SIZE / 2f
    val hl = sqrt(lx * lx + ly * ly + (lz + 1f) * (lz + 1f))
    val flat = ((lz + 1f) / hl).pow(sharp)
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
        val lit = (nx * lx + ny * ly + nz * lz).coerceAtLeast(0f) / lz
        val shine = (((nx * lx + ny * ly + nz * (lz + 1f)) / hl).coerceAtLeast(0f).pow(sharp) - flat).coerceAtLeast(0f)
        pixel(lit, shine, d, alpha, y)
    }
    return Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

// Coins are lit from almost straight above. [sky] brightens the top half, [inner] and [outer] shade the two grooves.
private fun coin(r: Int, g: Int, b: Int, lift: Float, gloss: Float, sky: Float, inner: Float, outer: Float, rim: Float) =
    light(::coinHeight, -0.155f, -0.891f, 0.426f, 24) { lit, shine, d, alpha, y ->
    val hollow = 1f - inner * bump(d, 0.555f, 0.045f) - outer * bump(d, 0.848f, 0.035f)
    val tone = hollow * (1f - sky * y * 0.5f) * (1f - rim * ((d - 0.9f) / 0.1f).coerceIn(0f, 1f))
    fun ch(c: Int) = ((c * (1f + (lit - 1f) * 0.36f) + (lit - 1f) * lift) * tone + shine * gloss * 255f).toInt().coerceIn(0, 255)
    argb((alpha * 255).toInt(), ch(r), ch(g), ch(b))
}

// Index is the coin kind: 0 white, 1 black, 2 queen.
internal val COIN_ART: List<ImageBitmap> by lazy {
    listOf(
        coin(235, 212, 192, 0f, 0.22f, 0.03f, 0.17f, 0.16f, 0.08f),
        coin(58, 58, 59, 52f, 0.42f, 0.25f, 0.16f, 0.45f, 0.55f),
        coin(218, 28, 42, 14f, 0.34f, 0.08f, 0.15f, 0.28f, 0.08f),
    )
}

// Transparent light and shadow laid over the striker's artwork.
internal val STRIKER_SHADE: ImageBitmap by lazy {
    light(::strikerHeight) { lit, shine, _, alpha, _ ->
        val up = ((lit - 1f) * 0.55f + shine * 0.3f).coerceIn(-0.3f, 0.45f)
        val v = if (up > 0f) 255 else 30
        argb((kotlin.math.abs(up) * alpha * 255).toInt(), v, v, v)
    }
}
