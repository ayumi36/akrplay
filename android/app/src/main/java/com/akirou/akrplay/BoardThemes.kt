package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Everything that decides how the chess board looks. Add a new board = add one entry in build() + keys.
class BoardTheme(
    val key: String,
    val label: String,
    val sub: String,
    val light: Color,
    val dark: Color,
    val frameTop: Color,
    val frameBottom: Color,
    val frameEdge: Color,
    val whiteFill: Color,
    val whiteEdge: Color,
    val blackInk: Color,
    val hl: Color,
    val hint: Color,
    val check: Color = Color(0xFFFF3B4E),
    val frame: String = "plain",
    val rim: Color = Color.Unspecified,
    val coords: Boolean = false,
    val frameRes: Int = 0,
    val accent: Color = Lavender,
    val insets: List<Float> = listOf(0.0517f, 0.05f, 0.0883f, 0.0817f),
    val frameCorner: Float = 0.03f,
    val blackEdge: Color = Color.Unspecified,
    val winStyle: String = "sparkle",
)

object BoardThemes {
    val keys = listOf("glass", "wood", "lagoon", "slate", "graphite", "emerald", "blossom")

    fun all(): List<BoardTheme> = keys.map { build(it) }

    fun get(key: String): BoardTheme = build(if (key in keys) key else "glass")

    private fun build(key: String): BoardTheme = when (key) {
        "wood" -> BoardTheme(
            "wood", "Classic Wood", "Warm walnut and maple",
            light = Color(0xFFF0D9B5), dark = Color(0xFFB58863),
            frameTop = Color(0xFF7A4E2D), frameBottom = Color(0xFF4A2C17), frameEdge = Color(0x66000000),
            whiteFill = Color(0xFFFFF8EA), whiteEdge = Color(0xFF3B2412), blackInk = Color(0xFF2B1A0E),
            hl = Color(0xFFF6E05E), hint = Color(0xFF3B2412), frame = "royal", check = Color(0xFFD7263D), accent = Color(0xFFF2B93B),
        )
        "lagoon" -> BoardTheme(
            "lagoon", "Lagoon", "Glossy teal and deep blue",
            light = Color(0xFFC5DDEB), dark = Color(0xFF3F7FAE),
            frameTop = Color(0xFF2F63A8), frameBottom = Color(0xFF1E4783), frameEdge = Color(0x66000000),
            whiteFill = Color.White, whiteEdge = Color(0xFF0F2F52), blackInk = Color(0xFF0B1F38),
            hl = Color(0xFFFFE27A), hint = Color(0xFF0F2F52),
            frame = "bevel", rim = Color(0xFF3FD0C0), check = Color(0xFFFF5A5F), accent = Color(0xFF3FD0C0),
        )
        "graphite" -> BoardTheme(
            "graphite", "Graphite", "Charcoal with ivory pieces",
            light = Color(0xFF8895B2), dark = Color(0xFF303B52),
            frameTop = Color(0xFF2A2D3A), frameBottom = Color(0xFF14151D), frameEdge = Color(0x66E8C468),
            whiteFill = Color(0xFFF6EDDA), whiteEdge = Color(0xFF15161C), blackInk = Color(0xFF0A0E1A), blackEdge = Color(0xFF8FA3CC),
            hl = Color(0xFFE8C468), hint = Color(0xFF6C8CF0), frame = "image", frameRes = R.drawable.board_frame_graphite,
            insets = listOf(0.0486f, 0.0486f, 0.0720f, 0.0507f), frameCorner = 0.032f,
            check = Color(0xFFFF5A6E), accent = Color(0xFF7C9BFF),
        )
        "slate" -> BoardTheme(
            "slate", "Slate Blue", "Clean tournament look",
            light = Color(0xFFE2EAEE), dark = Color(0xFF84A0AD),
            frameTop = Color(0xFF55707E), frameBottom = Color(0xFF2F3E48), frameEdge = Color(0x4D000000),
            whiteFill = Color.White, whiteEdge = Color(0xFF1F2D36), blackInk = Color(0xFF18242B),
            hl = Color(0xFFF2E27A), hint = Color(0xFF1F2D36), frame = "image", frameRes = R.drawable.board_frame_slate,
            insets = listOf(0.0618f, 0.0602f, 0.0919f, 0.0886f), frameCorner = 0.028f,
            check = Color(0xFFE5484D), accent = Color(0xFF4FA3E0), winStyle = "brackets",
        )
        "emerald" -> BoardTheme(
            "emerald", "Emerald Marble", "Cool marble with deep green",
            light = Color(0xFFEDEFE6), dark = Color(0xFF4F7A5E),
            frameTop = Color(0xFF2B5240), frameBottom = Color(0xFF16291F), frameEdge = Color(0x66000000),
            whiteFill = Color(0xFFFFFFF0), whiteEdge = Color(0xFF14281E), blackInk = Color(0xFF0F1F17),
            hl = Color(0xFFFFF176), hint = Color(0xFF14281E), frame = "marble", check = Color(0xFFE8505B), accent = Color(0xFFD4AF37),
        )
        "blossom" -> BoardTheme(
            "blossom", "Blossom Pink", "Soft rose with ornate trim",
            light = Color(0xFFFDDAE9), dark = Color(0xFFCB658A),
            frameTop = Color(0xFF9E4365), frameBottom = Color(0xFF7A2E4D), frameEdge = Color(0x40000000),
            whiteFill = Color(0xFFFFF8FB), whiteEdge = Color(0xFF5A1D3A), blackInk = Color(0xFF2E0F1F),
            hl = Color(0xFFFFE27A), hint = Color(0xFF5A1D3A),
            frame = "image", coords = false, frameRes = R.drawable.board_frame_blossom,
            check = Color(0xFFB0123F), accent = Color(0xFFFFB84D),
        )
        else -> {
            val a = Lavender
            BoardTheme(
                "glass", "Purple Glass", "Soft, follows your accent",
                light = lerp(a, Color.White, 0.9f), dark = lerp(a, Color.White, 0.08f),
                frameTop = lerp(a, Color.Black, 0.2f), frameBottom = lerp(a, Color.Black, 0.45f), frameEdge = Color(0x40000000),
                whiteFill = Color.White, whiteEdge = lerp(a, Color.Black, 0.75f), blackInk = lerp(a, Color.Black, 0.8f),
                hl = Color(0xFFFFE27A), hint = lerp(a, Color.Black, 0.7f), frame = "glass", check = Color(0xFFFF4D8D), accent = Lavender,
            )
        }
    }
}

// Gold trim for the royal frame: an outer line, an inner line hugging the board, corner studs and edge studs.
private fun DrawScope.royalTrim(corner: Float, pad: Float) {
    val gold = Brush.linearGradient(listOf(Color(0xFFF6E3A1), Color(0xFFC79B42), Color(0xFFF6E3A1), Color(0xFF9A7230)))
    val w = size.width
    val h = size.height
    val sw = (pad * 0.11f).coerceAtLeast(1f)
    val o = pad * 0.2f
    drawRoundRect(gold, Offset(o, o), Size(w - 2 * o, h - 2 * o), CornerRadius(corner - o), style = Stroke(sw))
    val i = pad - sw * 2.2f
    drawRoundRect(gold, Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius((corner - i).coerceAtLeast(0f)), style = Stroke(sw))
    val c = pad * 0.6f
    val r = pad * 0.2f
    for (p in listOf(Offset(c, c), Offset(w - c, c), Offset(c, h - c), Offset(w - c, h - c))) {
        drawCircle(gold, r, p)
        drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.4f, p)
    }
    val mr = pad * 0.13f
    for (p in listOf(Offset(w / 2f, c), Offset(w / 2f, h - c), Offset(c, h / 2f), Offset(w - c, h / 2f))) {
        drawCircle(gold, mr, p)
    }
}

// Royal board frame: themed wood/stone body with a gold inlay. Used by the game board and the picker previews.
@Composable
fun RoyalFrame(
    modifier: Modifier = Modifier,
    t: BoardTheme = Store.boardTheme,
    pad: Dp = 12.dp,
    corner: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val inner = RoundedCornerShape((corner - pad).coerceAtLeast(0.dp))
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(t.frameTop, t.frameBottom)))
            .drawBehind { royalTrim(corner.toPx(), pad.toPx()) }
            .padding(pad),
    ) {
        Box(Modifier.clip(inner).border(1.dp, t.frameEdge, inner)) { content() }
    }
}

// Glossy bevel frame: light rim, deep band, diagonal slashes in every corner, dark inset around the board.
private fun DrawScope.bevelTrim(b: Float, light: Color) {
    val w = size.width
    val h = size.height
    val sw = (b * 0.14f).coerceAtLeast(1f)
    fun corner(x0: Float, y0: Float, sx: Float, sy: Float) {
        for (k in listOf(0f, 0.55f)) {
            drawLine(
                light.copy(alpha = 0.85f),
                Offset(x0 + sx * b * 0.25f, y0 + sy * b * (1.5f - k)),
                Offset(x0 + sx * b * (1.5f - k), y0 + sy * b * 0.25f),
                sw, StrokeCap.Round,
            )
        }
    }
    corner(0f, 0f, 1f, 1f)
    corner(w, 0f, -1f, 1f)
    corner(0f, h, 1f, -1f)
    corner(w, h, -1f, -1f)
}

@Composable
fun BevelFrame(
    modifier: Modifier = Modifier,
    t: BoardTheme = Store.boardTheme,
    pad: Dp = 13.dp,
    corner: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val rimW = pad * 0.3f
    val inner = RoundedCornerShape((corner - pad).coerceAtLeast(0.dp))
    val rim = if (t.rim == Color.Unspecified) t.frameTop else t.rim
    val rimLight = lerp(rim, Color.White, 0.5f)
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(lerp(rim, Color.White, 0.45f), rim, lerp(rim, Color.Black, 0.25f))))
            .padding(rimW)
            .clip(RoundedCornerShape(corner - rimW))
            .background(Brush.verticalGradient(listOf(t.frameTop, t.frameBottom)))
            .drawBehind { bevelTrim((pad - rimW).toPx(), rimLight) }
            .padding(pad - rimW),
    ) {
        Box(Modifier.clip(inner).border(1.5.dp, Color.Black.copy(alpha = 0.4f), inner)) { content() }
    }
}

@Composable
fun PlainFrame(
    modifier: Modifier = Modifier,
    t: BoardTheme = Store.boardTheme,
    pad: Dp = 9.dp,
    corner: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val inner = RoundedCornerShape((corner - pad).coerceAtLeast(0.dp))
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(t.frameTop, t.frameBottom)))
            .padding(pad),
    ) {
        Box(Modifier.clip(inner).border(1.5.dp, t.frameEdge, inner)) { content() }
    }
}

private val GoldBrush = Brush.linearGradient(listOf(Color(0xFFF6E3A1), Color(0xFFC79B42), Color(0xFFF6E3A1), Color(0xFF9A7230)))

private fun DrawScope.sparkle(c: Offset, r: Float, col: Color) {
    val sw = (r * 0.18f).coerceAtLeast(1f)
    drawLine(col, Offset(c.x - r, c.y), Offset(c.x + r, c.y), sw, StrokeCap.Round)
    drawLine(col, Offset(c.x, c.y - r), Offset(c.x, c.y + r), sw, StrokeCap.Round)
    drawCircle(col, r * 0.22f, c)
}

private fun DrawScope.corners(pad: Float): List<Offset> {
    val c = pad * 0.55f
    return listOf(Offset(c, c), Offset(size.width - c, c), Offset(c, size.height - c), Offset(size.width - c, size.height - c))
}

// Purple Glass: frosted gradient edge, top gloss, soft inner line, corner sparkles.
private fun DrawScope.glassTrim(corner: Float, pad: Float) {
    val w = size.width
    val h = size.height
    val sw = (pad * 0.12f).coerceAtLeast(1f)
    val o = pad * 0.18f
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), Lavender.copy(alpha = 0.4f), Color.White.copy(alpha = 0.7f)), start = Offset.Zero, end = Offset(w, h)),
        Offset(o, o), Size(w - 2 * o, h - 2 * o), CornerRadius(corner - o), style = Stroke(sw),
    )
    val i = pad - sw * 1.6f
    drawRoundRect(Color.White.copy(alpha = 0.4f), Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius((corner - i).coerceAtLeast(0f)), style = Stroke(sw * 0.8f))
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), startY = 0f, endY = h * 0.45f), size = Size(w, h * 0.45f))
    for (p in corners(pad)) sparkle(p, pad * 0.3f, Color.White.copy(alpha = 0.95f))
}

// Slate Blue: brushed steel lines, light edge, rivets at corners and edge centres.
private fun DrawScope.steelTrim(corner: Float, pad: Float) {
    val w = size.width
    val h = size.height
    val gap = (pad * 0.3f).coerceAtLeast(2f)
    var y = 0f
    var n = 0
    while (y < h) {
        drawLine(Color.White.copy(alpha = if (n % 2 == 0) 0.07f else 0.02f), Offset(0f, y), Offset(w, y), 1f)
        y += gap
        n++
    }
    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(0.5f, 0.5f), Size(w - 1f, h - 1f), CornerRadius(corner), style = Stroke(pad * 0.1f))
    val c = pad * 0.5f
    val r = pad * 0.2f
    val pts = listOf(Offset(c, c), Offset(w - c, c), Offset(c, h - c), Offset(w - c, h - c), Offset(w / 2f, c), Offset(w / 2f, h - c), Offset(c, h / 2f), Offset(w - c, h / 2f))
    for (p in pts) {
        drawCircle(Color.Black.copy(alpha = 0.35f), r * 1.25f, p + Offset(0f, r * 0.15f))
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), Color(0xFF9AA9B2), Color(0xFF55646D)), center = p - Offset(r * 0.3f, r * 0.3f), radius = r * 1.3f),
            r, p,
        )
    }
}

// Graphite: carbon-fibre weave in the frame band with a thin gold pinstripe.
private fun DrawScope.carbonTrim(corner: Float, pad: Float) {
    val w = size.width
    val h = size.height
    val q = (pad * 0.45f).coerceAtLeast(2f)
    val cols = (w / q).toInt() + 1
    val rows = (h / q).toInt() + 1
    for (ix in 0 until cols) for (iy in 0 until rows) {
        val x = ix * q
        val y = iy * q
        if (x > pad - q && x < w - pad && y > pad - q && y < h - pad) continue
        val col = if ((ix + iy) % 2 == 0) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.18f)
        drawRect(col, Offset(x, y), Size(q, q))
    }
    val sw = (pad * 0.07f).coerceAtLeast(1f)
    val o = pad * 0.22f
    drawRoundRect(GoldBrush, Offset(o, o), Size(w - 2 * o, h - 2 * o), CornerRadius(corner - o), style = Stroke(sw))
    val i = pad - sw * 2.4f
    drawRoundRect(GoldBrush, Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius((corner - i).coerceAtLeast(0f)), style = Stroke(sw))
}

// Emerald Marble: pale veins across the frame, gold inlay lines and corner studs.
private fun DrawScope.marbleTrim(corner: Float, pad: Float) {
    val w = size.width
    val h = size.height
    val sw = (pad * 0.1f).coerceAtLeast(1f)
    val veins = listOf(0.08f to 0.30f, 0.22f to 0.12f, 0.45f to 0.70f, 0.62f to 0.50f, 0.80f to 0.95f, 0.93f to 0.74f)
    for ((k, v) in veins.withIndex()) {
        drawLine(Color.White.copy(alpha = if (k % 2 == 0) 0.12f else 0.07f), Offset(w * v.first, 0f), Offset(w * v.second, h), sw * (if (k % 2 == 0) 1.1f else 0.6f))
    }
    val o = pad * 0.2f
    drawRoundRect(GoldBrush, Offset(o, o), Size(w - 2 * o, h - 2 * o), CornerRadius(corner - o), style = Stroke(sw))
    val i = pad - sw * 2.2f
    drawRoundRect(GoldBrush, Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius((corner - i).coerceAtLeast(0f)), style = Stroke(sw))
    val r = pad * 0.18f
    for (p in corners(pad)) {
        drawCircle(GoldBrush, r, p)
        drawCircle(Color.Black.copy(alpha = 0.35f), r * 0.4f, p)
    }
}

@Composable
private fun DecoFrame(
    modifier: Modifier,
    t: BoardTheme,
    pad: Dp,
    corner: Dp,
    trim: DrawScope.(Float, Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val inner = RoundedCornerShape((corner - pad).coerceAtLeast(0.dp))
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.verticalGradient(listOf(t.frameTop, t.frameBottom)))
            .drawBehind { trim(corner.toPx(), pad.toPx()) }
            .padding(pad),
    ) {
        Box(Modifier.clip(inner).border(1.dp, t.frameEdge, inner)) { content() }
    }
}

// Artwork frame: the PNG/WebP border is stretched around a square board (insets measured from the art).
@Composable
fun ImageFrame(modifier: Modifier = Modifier, t: BoardTheme = Store.boardTheme, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        Image(painterResource(t.frameRes), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        Box(
            Modifier
                .padding(start = w * t.insets[0], end = w * t.insets[1], top = w * t.insets[2], bottom = w * t.insets[3])
                .clip(RoundedCornerShape(w * t.frameCorner)),
        ) { content() }
    }
}

// Picks the frame that belongs to the board: each board has its own personality.
@Composable
fun ThemedFrame(
    modifier: Modifier = Modifier,
    t: BoardTheme = Store.boardTheme,
    small: Boolean = false,
    content: @Composable () -> Unit,
) {
    val corner = if (small) 12.dp else 18.dp
    when (t.frame) {
        "royal" -> RoyalFrame(modifier, t, if (small) 8.dp else 12.dp, corner, content)
        "bevel" -> BevelFrame(modifier, t, if (small) 9.dp else 13.dp, corner, content)
        "glass" -> DecoFrame(modifier, t, if (small) 8.dp else 12.dp, corner, { c, p -> glassTrim(c, p) }, content)
        "steel" -> DecoFrame(modifier, t, if (small) 8.dp else 12.dp, corner, { c, p -> steelTrim(c, p) }, content)
        "carbon" -> DecoFrame(modifier, t, if (small) 8.dp else 12.dp, corner, { c, p -> carbonTrim(c, p) }, content)
        "marble" -> DecoFrame(modifier, t, if (small) 8.dp else 12.dp, corner, { c, p -> marbleTrim(c, p) }, content)
        "image" -> ImageFrame(modifier, t, content)
        else -> PlainFrame(modifier, t, if (small) 5.dp else 9.dp, corner, content)
    }
}

// Small board used in the Appearance picker.
@OptIn(ExperimentalTextApi::class)
@Composable
fun BoardPreview(t: BoardTheme, modifier: Modifier = Modifier) {
    val m = rememberTextMeasurer()
    Canvas(modifier.aspectRatio(1f)) {
        val n = 5
        val s = size.width / n
        for (r in 0 until n) for (c in 0 until n) {
            drawRect(if ((r + c) % 2 == 0) t.light else t.dark, Offset(c * s, r * s), Size(s + 0.6f, s + 0.6f))
        }
        drawRect(t.hl.copy(alpha = 0.42f), Offset(2 * s, 2 * s), Size(s + 0.6f, s + 0.6f))
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.08f)),
                start = Offset.Zero, end = Offset(size.width, size.height),
            ),
            size = size,
        )
        fun pc(ch: Char, c: Int, r: Int) {
            val tr = m.measure(AnnotatedString(glyph(ch)), TextStyle(fontSize = (s * 0.8f).toSp()))
            val tl = Offset(c * s + s / 2f - tr.size.width / 2f, r * s + s / 2f - tr.size.height / 2f)
            drawText(tr, color = Color.Black.copy(alpha = 0.22f), topLeft = tl + Offset(0f, s * 0.035f))
            if (ch.isUpperCase()) {
                val o = s * 0.032f
                for (k in 0 until 8) {
                    val ang = k * (PI / 4).toFloat()
                    drawText(tr, color = t.whiteEdge, topLeft = tl + Offset(cos(ang) * o, sin(ang) * o))
                }
                drawText(tr, color = t.whiteFill, topLeft = tl)
            } else {
                drawText(tr, color = t.blackInk, topLeft = tl)
            }
        }
        pc('k', 3, 0)
        pc('p', 3, 2)
        pc('q', 0, 1)
        pc('P', 2, 3)
        pc('N', 1, 3)
        pc('K', 2, 4)
    }
}

@Composable
fun BoardCard(t: BoardTheme, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val sel = Store.boardKey == t.key
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(pal.soft)
            .border(if (sel) 2.5.dp else 1.dp, if (sel) Lavender else pal.line, shape)
            .noRipple { Store.changeBoard(t.key) }
            .padding(10.dp),
    ) {
        ThemedFrame(Modifier.fillMaxWidth(), t = t, small = true) {
            BoardPreview(t, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.label, color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(t.sub, color = pal.dim, fontSize = 11.5f.sp, maxLines = 2, lineHeight = 14.sp)
            }
            if (sel) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(22.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) {
                    AkIcon("check", Color.White, 13.dp)
                }
            }
        }
    }
}
