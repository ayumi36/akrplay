package com.akirou.akrplay

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

// The visible part of the menu at progress p: a small pill in the corner nearest the button, growing to the full card.
private fun morphRect(size: Size, p: Float, right: Boolean, bottom: Boolean): Rect {
    val w = (size.width * (0.3f + 0.7f * p)).coerceIn(0f, size.width)
    val h = (size.height * (0.12f + 0.88f * p)).coerceIn(0f, size.height)
    val x = if (right) size.width - w else 0f
    val y = if (bottom) size.height - h else 0f
    return Rect(Offset(x, y), Size(w, h))
}

private fun Density.morphCorner(rect: Rect, p: Float): Float {
    val t = p.coerceIn(0f, 1f)
    return (rect.height / 2f) * (1f - t) + 20.dp.toPx() * t
}

// A popup that morphs out of the button that opens it, and morphs back into it when closed.
@Composable
fun MorphMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    overlap: Dp = 0.dp,
    inset: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = expanded
    if (!state.currentState && !state.targetState) return

    val pal = LocalPal.current
    val transition = updateTransition(state, label = "morph")
    val p by transition.animateFloat(
        transitionSpec = {
            if (targetState) spring(dampingRatio = 0.82f, stiffness = 380f) else tween(200, easing = FastOutSlowInEasing)
        },
        label = "morphProgress",
    ) { if (it) 1f else 0f }

    var right by remember { mutableStateOf(true) }
    var bottom by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // room around the card so its shadow is not cut off by the popup window
    val pad = 12.dp
    val position = remember(density, overlap, inset) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val m = with(density) { pad.roundToPx() }
                val o = with(density) { overlap.roundToPx() }
                val n = with(density) { inset.roundToPx() }
                right = anchorBounds.left + anchorBounds.right >= windowSize.width
                val below = anchorBounds.bottom - o + popupContentSize.height - m <= windowSize.height
                bottom = !below
                val x = if (right) anchorBounds.right - n - popupContentSize.width + m else anchorBounds.left + n - m
                val y = if (below) anchorBounds.bottom - o - m else anchorBounds.top + o - popupContentSize.height + m
                return IntOffset(x, y)
            }
        }
    }

    Popup(position, onDismiss, PopupProperties(focusable = true)) {
        Column(
            Modifier
                .padding(pad)
                .graphicsLayer {
                    val now = p
                    val r = right
                    val b = bottom
                    shape = object : Shape {
                        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                            val rect = morphRect(size, now, r, b)
                            val c = density.morphCorner(rect, now)
                            return Outline.Rounded(RoundRect(rect, CornerRadius(c, c)))
                        }
                    }
                    clip = true
                    shadowElevation = 6.dp.toPx()
                    alpha = (now * 4f).coerceIn(0f, 1f)
                }
                .drawWithContent {
                    drawRect(color)
                    drawContent()
                    val rect = morphRect(size, p, right, bottom)
                    val c = morphCorner(rect, p)
                    drawRoundRect(pal.line, rect.topLeft, rect.size, CornerRadius(c, c), style = Stroke(2.dp.toPx()))
                }
                .then(modifier.width(IntrinsicSize.Max).widthIn(min = 112.dp, max = 280.dp))
                // the rows fade in once the card has started to open
                .graphicsLayer { alpha = ((p - 0.25f) / 0.6f).coerceIn(0f, 1f) }
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            content = content,
        )
    }
}
