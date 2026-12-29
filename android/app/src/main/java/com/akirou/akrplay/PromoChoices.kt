package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Four equal tiles, each showing the piece in the chosen set and the promoting side's colour.
@Composable
internal fun PromoChoices(white: Boolean, textColor: Color, onPick: (String) -> Unit) {
    val th = Store.boardTheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("q" to "Queen", "r" to "Rook", "b" to "Bishop", "n" to "Knight").forEach { (c, label) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onPick(c) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(th.light)) {
                    drawSetPiece(
                        if (white) c[0].uppercaseChar() else c[0],
                        size.width / 2f, size.height / 2f, size.width,
                        if (white) th.whiteFill else th.blackInk,
                        if (white) th.whiteEdge else th.blackEdge,
                    )
                }
                Text(
                    label, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, softWrap = false, modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}
