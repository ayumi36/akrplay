package com.akirou.akrplay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun SectionHead(icon: String, title: String, sub: String) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AkIcon(icon, pal.fg, 23.dp)
        Spacer(Modifier.width(18.dp))
        Column {
            Text(title, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = pal.dim, fontSize = 12.5f.sp)
        }
    }
}

// A piece set choice: a small two-row board showing both colours, the name under it.
@Composable
private fun PieceSetItem(title: String, sub: String, key: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val sel = Store.pieceSet == key
    val ring by animateColorAsState(if (sel) Lavender else Color.Transparent, tween(220), label = "ring")
    Column(
        modifier.noRipple { Store.changePieceSet(key) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val th = Store.boardTheme
        Box(Modifier.border(2.dp, ring, RoundedCornerShape(16.dp)).padding(4.dp)) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(12.dp))) {
                val s = size.width / 4f
                listOf("kqnp", "KQNP").forEachIndexed { row, pieces ->
                    pieces.forEachIndexed { col, p ->
                        val white = p.isUpperCase()
                        drawRect(if ((row + col) % 2 == 0) th.light else th.dark, Offset(col * s, row * s), Size(s + 0.5f, s + 0.5f))
                        drawSetPiece(
                            p, (col + 0.5f) * s, (row + 0.5f) * s, s,
                            if (white) th.whiteFill else th.blackInk,
                            if (white) th.whiteEdge else th.blackEdge,
                            set = key,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (sel) {
                Spacer(Modifier.width(6.dp))
                AkIcon("check", pal.fg, 15.dp)
            }
        }
        Text(sub, color = pal.dim, fontSize = 12.sp, textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val pal = LocalPal.current
    val themeIcon = when (Store.themeMode) {
        "light" -> "sun"
        "dark" -> "moon"
        else -> "monitor"
    }
    val themeKey = if (Store.themeMode == "light" || Store.themeMode == "dark") Store.themeMode else "system"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).noRipple(onBack), contentAlignment = Alignment.CenterStart) {
                AkIcon("back", pal.fg, 24.dp)
            }
            Spacer(Modifier.width(6.dp))
            Text("Appearance", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(18.dp))
        Column(Modifier.appear(0)) {
            FlatDropdown(
                themeIcon,
                "Theme",
                themeKey,
                listOf(
                    DropOption("system", "System") { AkIcon("monitor", pal.fg, 19.dp) },
                    DropOption("light", "Light") { AkIcon("sun", pal.fg, 19.dp) },
                    DropOption("dark", "Dark") { AkIcon("moon", pal.fg, 19.dp) },
                ),
                shape = groupShape(last = false),
            ) { Store.changeTheme(it) }
            Spacer(Modifier.height(GroupGap))
            FlatDropdown(
                "palette",
                "Accent color",
                Store.accent,
                AccentOpts.map { a -> DropOption(a.key, a.label) { ColorDot(a.color) } },
                shape = groupShape(first = false),
            ) { Store.changeAccent(it) }
        }

        Spacer(Modifier.height(22.dp))
        Column(Modifier.appear(1), horizontalAlignment = Alignment.CenterHorizontally) {
            SectionHead("grid", "Chess board", "Pick how your board looks")
            Spacer(Modifier.height(16.dp))
            BoardCarousel()
        }

        Spacer(Modifier.height(18.dp))
        Column(Modifier.appear(2)) {
            Spacer(Modifier.height(8.dp))
            SectionHead("knight", "Chess pieces", "Pick your piece set")
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PieceSetItem("Classic", "The original pieces", PieceSets.CLASSIC, Modifier.weight(1f))
                PieceSetItem("Gem", "Outlined pieces with a glossy stone", PieceSets.GEM, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}
