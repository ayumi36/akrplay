package com.akirou.akrplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// The game screen looks the same in light and dark mode: a deep version of the board's colour as the
// background, with a soft glow of the board colour at the top and bottom edges and around the board.

@Immutable
class GameLook(val deep: Color, val glow: Color, val pal: Pal)

// Set inside the game screen; null everywhere else, so other screens keep their normal look.
val LocalGlow = compositionLocalOf<Color?> { null }

// Same hue as the board's dark squares, richer and a lot darker.
fun deepTone(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[1] = (hsv[1] * 1.2f).coerceAtMost(1f)
    hsv[2] = hsv[2].coerceAtLeast(0.55f) * 0.42f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

// Not remembered on purpose: it reads the board choice and the accent, so it follows them live.
@Composable
fun rememberGameLook(): GameLook {
    val t = Store.boardTheme
    val deep = deepTone(t.dark)
    val glow = lerp(t.light, t.dark, 0.5f)
    return GameLook(deep, glow, Pal(deep, Color.White))
}

fun Modifier.gameBackdrop(look: GameLook): Modifier = drawBehind {
    drawRect(look.deep)
    val w = size.width
    val h = size.height
    val r = w * 1.2f
    drawRect(Brush.radialGradient(listOf(look.glow.copy(alpha = 0.36f), Color.Transparent), center = Offset(w / 2f, 0f), radius = r))
    drawRect(Brush.radialGradient(listOf(look.glow.copy(alpha = 0.32f), Color.Transparent), center = Offset(w / 2f, h), radius = r))
}

// Makes a full-width child extend `extra` past the parent's horizontal padding on both sides (board edge-to-edge-ish).
fun Modifier.widerBy(extra: Dp): Modifier = layout { m, c ->
    val e = extra.roundToPx()
    val w = c.maxWidth + 2 * e
    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(c.maxWidth, p.height) { p.place(-e, 0) }
}

// Soft halo behind a rounded shape (the board, the status pill): stacked translucent layers, no blur needed.
fun Modifier.softGlow(glow: Color, corner: Dp = 22.dp, reach: Dp = 40.dp, layerAlpha: Float = 0.045f): Modifier = drawBehind {
    val c = corner.toPx()
    val layers = 8
    for (i in layers downTo 1) {
        val e = reach.toPx() * i / layers
        drawRoundRect(
            glow.copy(alpha = layerAlpha),
            topLeft = Offset(-e, -e),
            size = Size(size.width + 2 * e, size.height + 2 * e),
            cornerRadius = CornerRadius(c + e),
        )
    }
}

// Light status/navigation bar icons while the game is open, back to what they were when it closes.
@Composable
fun GameSystemBars() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val win = (view.context as? android.app.Activity)?.window
        val ctl = if (win != null) WindowCompat.getInsetsController(win, view) else null
        val prevStatus = ctl?.isAppearanceLightStatusBars
        val prevNav = ctl?.isAppearanceLightNavigationBars
        ctl?.isAppearanceLightStatusBars = false
        ctl?.isAppearanceLightNavigationBars = false
        onDispose {
            if (ctl != null && prevStatus != null && prevNav != null) {
                ctl.isAppearanceLightStatusBars = prevStatus
                ctl.isAppearanceLightNavigationBars = prevNav
            }
        }
    }
}
