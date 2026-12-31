package com.akirou.akrplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MAX_ZOOM = 5f

// The picked photo, scaled down to about 2048px. Returns null if it can't be read.
private fun decode(c: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        // ImageDecoder also turns camera photos the right way up.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > 2048) d.setTargetSize((info.size.width * 2048L / big).toInt().coerceAtLeast(1), (info.size.height * 2048L / big).toInt().coerceAtLeast(1))
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }
} catch (e: Exception) {
    null
}

// Drag to move and pinch (or use the slider) to zoom; the box is exactly what the DP will show.
@Composable
fun DpAdjuster(uri: Uri, onDone: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var box by remember { mutableIntStateOf(0) }
    var zoom by remember(uri) { mutableFloatStateOf(1f) }
    var off by remember(uri) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(uri) {
        val b = withContext(Dispatchers.IO) { decode(ctx, uri) }
        if (b == null) onDone() else bmp = b
    }

    // Screen pixels per photo pixel; at zoom 1 the photo just covers the box.
    fun scale(b: Bitmap, z: Float) = box.toFloat() / minOf(b.width, b.height) * z

    // Keeps the box filled with photo.
    fun move(z: Float, want: Offset) {
        val b = bmp ?: return
        val s = scale(b, z)
        val mx = ((b.width * s - box) / 2f).coerceAtLeast(0f)
        val my = ((b.height * s - box) / 2f).coerceAtLeast(0f)
        zoom = z
        off = Offset(want.x.coerceIn(-mx, mx), want.y.coerceIn(-my, my))
    }

    fun save() {
        val b = bmp ?: return
        if (box == 0) return
        val s = scale(b, zoom)
        val side = (box / s).roundToInt().coerceIn(1, minOf(b.width, b.height))
        val x = (b.width / 2f - off.x / s - side / 2f).roundToInt().coerceIn(0, b.width - side)
        val y = (b.height / 2f - off.y / s - side / 2f).roundToInt().coerceIn(0, b.height - side)
        val cut = Bitmap.createBitmap(b, x, y, side, side)
        Store.saveDp(if (side > 512) Bitmap.createScaledBitmap(cut, 512, 512, true) else cut)
        onDone()
    }

    AppDialog(
        onDismissRequest = onDone,
        containerColor = pal.bg,
        title = { Text("Adjust photo", color = pal.fg) },
        text = {
            Column {
                val shape = RoundedCornerShape(percent = 28)
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).border(2.dp, pal.fg, shape)
                        .onSizeChanged { box = it.width }
                        .pointerInput(bmp, box) {
                            detectTransformGestures { centroid, pan, gesture, _ ->
                                val z = (zoom * gesture).coerceIn(1f, MAX_ZOOM)
                                val c = centroid - Offset(size.width / 2f, size.height / 2f)
                                move(z, c - (c - off) * (z / zoom) + pan)
                            }
                        },
                ) {
                    val b = bmp ?: return@Canvas
                    if (box == 0) return@Canvas
                    val s = scale(b, zoom)
                    val w = b.width * s
                    val h = b.height * s
                    drawImage(
                        b.asImageBitmap(),
                        dstOffset = IntOffset(((size.width - w) / 2f + off.x).roundToInt(), ((size.height - h) / 2f + off.y).roundToInt()),
                        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                        filterQuality = FilterQuality.High,
                    )
                }
                Slider(value = zoom, onValueChange = { move(it, off * (it / zoom)) }, valueRange = 1f..MAX_ZOOM)
            }
        },
        confirmButton = { AppButton("Save", onClick = { save() }) },
        dismissButton = { AppButton("Cancel", onClick = onDone) },
    )
}
