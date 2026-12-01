package com.akirou.akrplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

@Composable
private fun ThemeCard(key: String, title: String, sub: String, icon: String, modifier: Modifier) {
    val pal = LocalPal.current
    val sel = Store.themeMode == key
    val shape = RoundedCornerShape(22.dp)
    val fg = when (key) {
        "dark" -> Color.White
        "light" -> Color(0xFF1B1530)
        else -> pal.fg
    }
    val bg: Brush = when (key) {
        "dark" -> Brush.verticalGradient(listOf(Color(0xFF2A2250), Color(0xFF4B3F7C)))
        "light" -> SolidColor(Color(0xFFFAF8FF))
        else -> SolidColor(Lavender.copy(alpha = 0.14f))
    }
    Box(
        modifier
            .height(132.dp)
            .clip(shape)
            .background(bg)
            .border(if (sel) 2.5.dp else 1.dp, if (sel) Lavender else pal.line, shape)
            .noRipple { Store.changeTheme(key) },
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AkIcon(icon, fg, 30.dp)
            Spacer(Modifier.height(8.dp))
            Text(title, color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(sub, color = fg.copy(alpha = 0.6f), fontSize = 11.5f.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 14.sp)
        }
        if (sel) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape).background(Lavender),
                contentAlignment = Alignment.Center,
            ) {
                AkIcon("check", Color.White, 14.dp)
            }
        }
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(44.dp).clip(CircleShape).noRipple(onBack), contentAlignment = Alignment.Center) {
                AkIcon("back", pal.fg, 24.dp)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Appearance", color = pal.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Customize how AkrPlay looks for you", color = pal.dim, fontSize = 15.sp)
            }
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Lavender.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                AkIcon("palette", Lavender, 24.dp)
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionHead("moon", "Theme", "Choose your preferred interface theme")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeCard("system", "System", "Follow device theme", "monitor", Modifier.weight(1f))
            ThemeCard("light", "Light", "Always light", "sun", Modifier.weight(1f))
            ThemeCard("dark", "Dark", "Always dark", "moon", Modifier.weight(1f))
        }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(22.dp))
        SectionHead("palette", "Accent Color", "Pick a color that personalizes the app")
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            AccentOpts.forEach { a ->
                val sel = Store.accent == a.key
                Box(Modifier.size(50.dp).noRipple { Store.changeAccent(a.key) }, contentAlignment = Alignment.Center) {
                    if (sel) Box(Modifier.size(50.dp).border(2.5.dp, a.color, CircleShape))
                    Box(Modifier.size(if (sel) 38.dp else 42.dp).clip(CircleShape).background(a.color))
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(22.dp))
        SectionHead("eye", "Preview", "A quick look at your selected style")
        Spacer(Modifier.height(16.dp))
        val cardShape = RoundedCornerShape(26.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Lavender.copy(alpha = 0.07f))
                .border(1.dp, pal.line, cardShape)
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AkrPlay", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Lavender.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AkIcon("games", Lavender, 22.dp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(pal.bg).border(1.dp, pal.line, CircleShape).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("Games" to "games", "History" to "history", "Profile" to "person").forEachIndexed { i, (label, icon) ->
                    val c = if (i == 0) Color.White else pal.dim
                    Row(
                        Modifier.weight(1f).clip(CircleShape).background(if (i == 0) Lavender else Color.Transparent).padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AkIcon(icon, c, 18.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(label, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}
