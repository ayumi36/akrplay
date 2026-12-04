package com.akirou.akrplay

import androidx.compose.foundation.Canvas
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
)

object BoardThemes {
    val keys = listOf("glass", "wood", "slate", "graphite", "emerald")

    fun all(): List<BoardTheme> = keys.map { build(it) }

    fun get(key: String): BoardTheme = build(if (key in keys) key else "glass")

    private fun build(key: String): BoardTheme = when (key) {
        "wood" -> BoardTheme(
            "wood", "Classic Wood", "Warm walnut and maple",
            light = Color(0xFFF0D9B5), dark = Color(0xFFB58863),
            frameTop = Color(0xFF7A4E2D), frameBottom = Color(0xFF4A2C17), frameEdge = Color(0x66000000),
            whiteFill = Color(0xFFFFF8EA), whiteEdge = Color(0xFF3B2412), blackInk = Color(0xFF2B1A0E),
            hl = Color(0xFFF6E05E), hint = Color(0xFF3B2412),
        )
        "graphite" -> BoardTheme(
            "graphite", "Graphite", "Charcoal with ivory pieces",
            light = Color(0xFF8A8F9E), dark = Color(0xFF5C6275),
            frameTop = Color(0xFF2A2D3A), frameBottom = Color(0xFF14151D), frameEdge = Color(0x66E8C468),
            whiteFill = Color(0xFFF6EDDA), whiteEdge = Color(0xFF15161C), blackInk = Color(0xFF0B0B10),
            hl = Color(0xFFE8C468), hint = Color(0xFF15161C),
        )
        "slate" -> BoardTheme(
            "slate", "Slate Blue", "Clean tournament look",
            light = Color(0xFFDEE3E6), dark = Color(0xFF8CA2AD),
            frameTop = Color(0xFF55707E), frameBottom = Color(0xFF2F3E48), frameEdge = Color(0x4D000000),
            whiteFill = Color.White, whiteEdge = Color(0xFF1F2D36), blackInk = Color(0xFF18242B),
            hl = Color(0xFFF2E27A), hint = Color(0xFF1F2D36),
        )
        "emerald" -> BoardTheme(
            "emerald", "Emerald Marble", "Cool marble with deep green",
            light = Color(0xFFEDEFE6), dark = Color(0xFF4F7A5E),
            frameTop = Color(0xFF2B5240), frameBottom = Color(0xFF16291F), frameEdge = Color(0x66000000),
            whiteFill = Color(0xFFFFFFF0), whiteEdge = Color(0xFF14281E), blackInk = Color(0xFF0F1F17),
            hl = Color(0xFFFFF176), hint = Color(0xFF14281E),
        )
        else -> {
            val a = Lavender
            BoardTheme(
                "glass", "Purple Glass", "Soft, follows your accent",
                light = lerp(a, Color.White, 0.9f), dark = lerp(a, Color.White, 0.08f),
                frameTop = lerp(a, Color.Black, 0.2f), frameBottom = lerp(a, Color.Black, 0.45f), frameEdge = Color(0x40000000),
                whiteFill = Color.White, whiteEdge = lerp(a, Color.Black, 0.75f), blackInk = lerp(a, Color.Black, 0.8f),
                hl = Color(0xFFFFE27A), hint = lerp(a, Color.Black, 0.7f),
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
    drawRoundRect(gold, Offset(i, i), Size(w - 2 * i, h - 2 * i), CornerRadius(corner * 0.4f), style = Stroke(sw))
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
    val inner = RoundedCornerShape(corner * 0.3f)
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
        RoyalFrame(Modifier.fillMaxWidth(), t = t, pad = 8.dp, corner = 12.dp) {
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
