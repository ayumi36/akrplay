package com.akirou.akrplay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun SectionHead(icon: String, title: String, sub: String) {
    val pal = LocalPal.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        AkIcon(icon, Lavender, 26.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = pal.fg, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = pal.dim, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Divider() {
    val pal = LocalPal.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
}

// Small chevron that turns 90 degrees when its row is open.
@Composable
private fun Chevron(color: Color, open: Boolean) {
    val rot by animateFloatAsState(if (open) 90f else 0f, tween(220), label = "chev")
    Canvas(Modifier.size(20.dp).graphicsLayer { rotationZ = rot }) {
        val w = size.width
        val h = size.height
        val st = 2.2.dp.toPx()
        drawLine(color, Offset(w * 0.36f, h * 0.2f), Offset(w * 0.66f, h * 0.5f), st, StrokeCap.Round)
        drawLine(color, Offset(w * 0.66f, h * 0.5f), Offset(w * 0.36f, h * 0.8f), st, StrokeCap.Round)
    }
}

// One tidy row: icon tile, title, current value, chevron.
@Composable
private fun SettingRow(icon: String, title: String, value: String, dot: Color?, open: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.soft)
            .border(if (open) 1.5.dp else 1.dp, if (open) Lavender else pal.line, shape)
            .noRipple(onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Lavender.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            AkIcon(icon, Lavender, 24.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(6.dp))
                }
                Text(value, color = pal.dim, fontSize = 14.sp)
            }
        }
        Chevron(pal.dim, open)
    }
}

// The card that opens under a row.
@Composable
private fun OptionCard(content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .softShadow(12.dp, shape, strength = 0.08f)
            .clip(shape)
            .background(pal.bg)
            .border(1.dp, pal.line, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
private fun OptionItem(title: String, sub: String?, sel: Boolean, onClick: () -> Unit, lead: @Composable () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (sel) Lavender.copy(alpha = 0.14f) else Color.Transparent)
            .noRipple(onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { lead() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = pal.dim, fontSize = 12.5f.sp)
        }
        if (sel) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) {
                AkIcon("check", Color.White, 14.dp)
            }
        } else {
            Box(Modifier.size(24.dp).border(1.5.dp, pal.line, CircleShape))
        }
    }
}

// A piece set choice: a card with a small two-row board showing both colours in that set.
@Composable
private fun PieceSetItem(title: String, sub: String, key: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val sel = Store.pieceSet == key
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (sel) Lavender.copy(alpha = 0.14f) else pal.soft)
            .border(if (sel) 2.dp else 1.dp, if (sel) Lavender else pal.line, shape)
            .noRipple { Store.changePieceSet(key) }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val th = Store.boardTheme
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
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (sel) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(18.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) {
                    AkIcon("check", Color.White, 11.dp)
                }
            }
        }
        Text(sub, color = pal.dim, fontSize = 12.sp, textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf("") }
    val themeLabel = when (Store.themeMode) {
        "light" -> "Light"
        "dark" -> "Dark"
        else -> "System"
    }
    val accentOpt = AccentOpts.firstOrNull { it.key == Store.accent } ?: AccentOpts[0]
    val enter = expandVertically(tween(220)) + fadeIn(tween(220))
    val exit = shrinkVertically(tween(180)) + fadeOut(tween(150))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(44.dp).clip(CircleShape).noRipple(onBack), contentAlignment = Alignment.Center) {
                AkIcon("back", pal.fg, 24.dp)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Appearance", color = pal.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Lavender.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                AkIcon("palette", Lavender, 24.dp)
            }
        }

        Spacer(Modifier.height(24.dp))
        SettingRow("moon", "Theme", themeLabel, null, open == "theme") { open = if (open == "theme") "" else "theme" }
        AnimatedVisibility(open == "theme", enter = enter, exit = exit) {
            OptionCard {
                OptionItem("System", "Follow device theme", Store.themeMode == "system", { Store.changeTheme("system") }) {
                    AkIcon("monitor", pal.fg, 24.dp)
                }
                OptionItem("Light", "Always light", Store.themeMode == "light", { Store.changeTheme("light") }) {
                    AkIcon("sun", pal.fg, 24.dp)
                }
                OptionItem("Dark", "Always dark", Store.themeMode == "dark", { Store.changeTheme("dark") }) {
                    AkIcon("moon", pal.fg, 24.dp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SettingRow("palette", "Accent Color", accentOpt.label, accentOpt.color, open == "accent") { open = if (open == "accent") "" else "accent" }
        AnimatedVisibility(open == "accent", enter = enter, exit = exit) {
            OptionCard {
                AccentOpts.forEach { a ->
                    OptionItem(a.label, null, Store.accent == a.key, { Store.changeAccent(a.key) }) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(a.color))
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(22.dp))
        SectionHead("palette", "Chess Board", "Pick how your board looks")
        Spacer(Modifier.height(16.dp))
        BoardCarousel()

        Spacer(Modifier.height(28.dp))
        SectionHead("palette", "Chess Pieces", "Pick your piece set")
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PieceSetItem("Classic", "The original pieces", PieceSets.CLASSIC, Modifier.weight(1f))
            PieceSetItem("Gem", "Outlined pieces with a glossy stone", PieceSets.GEM, Modifier.weight(1f))
        }

        Spacer(Modifier.height(40.dp))
    }
}
