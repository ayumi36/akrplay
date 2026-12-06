package com.akirou.akrplay

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class AccentOpt(val key: String, val label: String, val color: Color)

val AccentOpts = listOf(
    AccentOpt("lavender", "Lavender", Color(0xFFA67DF3)),
    AccentOpt("sky", "Sky", Color(0xFF5BA8FF)),
    AccentOpt("mint", "Mint", Color(0xFF45D6A4)),
    AccentOpt("rose", "Rose", Color(0xFFFF7FA5)),
    AccentOpt("amber", "Amber", Color(0xFFFFB84D)),
    AccentOpt("coral", "Coral", Color(0xFFFF7B5C)),
)

// The current accent color (still called Lavender, the default). It reads Compose state,
// so everything that uses it recomposes / redraws when the accent is changed in Settings.
val Lavender: Color
    get() = (AccentOpts.firstOrNull { it.key == Store.accent } ?: AccentOpts[0]).color

@Immutable
class Pal(val bg: Color, val fg: Color) {
    val dim = fg.copy(alpha = 0.55f)
    val soft = fg.copy(alpha = 0.06f)
    val line = fg.copy(alpha = 0.14f)
}

val LightPal = Pal(Color.White, Color.Black)
val DarkPal = Pal(Color.Black, Color.White)
val LocalPal = staticCompositionLocalOf { LightPal }

// A wide, faint shadow instead of the default hard one. Bigger elevation = more spread, strength = how dark.
fun Modifier.softShadow(
    elevation: Dp = 16.dp,
    shape: Shape,
    color: Color = Color.Black,
    strength: Float = 0.10f,
): Modifier = shadow(
    elevation,
    shape,
    ambientColor = color.copy(alpha = strength * 0.5f),
    spotColor = color.copy(alpha = strength),
)

@Composable
fun isDarkTheme(): Boolean = when (Store.themeMode) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isDarkTheme()
    val pal = if (dark) DarkPal else LightPal
    val accent = Lavender
    val scheme = if (dark) {
        darkColorScheme(primary = accent, onPrimary = Color.Black, background = pal.bg, surface = pal.bg, onBackground = pal.fg, onSurface = pal.fg)
    } else {
        lightColorScheme(primary = accent, onPrimary = Color.Black, background = pal.bg, surface = pal.bg, onBackground = pal.fg, onSurface = pal.fg)
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPal provides pal) {
            content()
        }
    }
}

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    val pal = LocalPal.current
    val bg = if (filled) Lavender else pal.soft
    val fg = if (filled) Color.White else pal.fg
    Box(
        modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
