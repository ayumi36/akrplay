package com.akirou.akrplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

// The one pop-up card of the app. It takes the same slots as AlertDialog.
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Color.Unspecified,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(28.dp)
    // lifted off the page colour, so the card stays visible on a pure black background
    val surface = lerp(pal.bg, pal.fg, 0.07f)
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(surface)
                .border(1.dp, Brush.verticalGradient(listOf(Lavender.copy(alpha = 0.55f), pal.line)), shape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (title != null) {
                ProvideTextStyle(TextStyle(fontSize = 21.sp, textAlign = TextAlign.Center)) { title() }
            }
            if (text != null) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { text() }
            }
            Spacer(Modifier.height(22.dp))
            // both buttons share the width; a single one takes all of it
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (dismissButton != null) {
                    Box(Modifier.weight(1f), propagateMinConstraints = true) { dismissButton() }
                }
                if (confirmButton != null) {
                    Box(Modifier.weight(1f), propagateMinConstraints = true) { confirmButton() }
                }
            }
        }
    }
}

@Composable
fun DialogCancel(onClick: () -> Unit) {
    AppButton("Cancel", onClick = onClick, filled = false)
}
