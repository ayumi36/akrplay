package com.akirou.akrplay

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Two colors only: black/white and lavender.
val Lavender = Color(0xFFA67DF3)

@Immutable
class Pal(val bg: Color, val fg: Color) {
    val dim = fg.copy(alpha = 0.55f)
    val soft = fg.copy(alpha = 0.06f)
    val line = fg.copy(alpha = 0.14f)
}

val LightPal = Pal(Color.White, Color.Black)
val DarkPal = Pal(Color.Black, Color.White)
val LocalPal = staticCompositionLocalOf { LightPal }

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val pal = if (dark) DarkPal else LightPal
    val scheme = if (dark) {
        darkColorScheme(primary = Lavender, onPrimary = Color.Black, background = pal.bg, surface = pal.bg, onBackground = pal.fg, onSurface = pal.fg)
    } else {
        lightColorScheme(primary = Lavender, onPrimary = Color.Black, background = pal.bg, surface = pal.bg, onBackground = pal.fg, onSurface = pal.fg)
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
    val fg = if (filled) Color.Black else pal.fg
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp),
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
