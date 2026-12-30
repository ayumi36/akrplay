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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

// A popup that grows out of the button that opens it, and shrinks back into it when closed.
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
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .padding(pad)
                // the whole card grows out of the corner that touches its button, and shrinks back into it
                .graphicsLayer {
                    transformOrigin = TransformOrigin(if (right) 1f else 0f, if (bottom) 1f else 0f)
                    scaleX = p
                    scaleY = p
                    alpha = (p * 3f).coerceIn(0f, 1f)
                }
                .softShadow(12.dp, shape, strength = 0.14f)
                .clip(shape)
                .background(color)
                .border(1.dp, pal.line, shape)
                .then(modifier.width(IntrinsicSize.Max).widthIn(min = 112.dp, max = 280.dp))
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            content = content,
        )
    }
}
