package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Looks rendered by art/carrom_render.py.
object CarromStrikers {
    val all = listOf(
        "heart" to "Heart", "galaxy" to "Galaxy", "sakura" to "Sakura",
        "phoenix" to "Phoenix", "ocean" to "Ocean", "classic" to "Classic",
    )

    fun art(key: String) = if (key == "heart" || all.none { it.first == key }) "carrom_striker" else "carrom_striker_$key"
}

@Composable
fun CarromStrikerPicker(onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val board = CarromThemes.get(Store.carromBoard)
    AppDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("Strikers", color = pal.fg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CarromStrikers.all.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (key, name) ->
                            val on = Store.carromStrikerKey == key
                            val art = carromImage(CarromStrikers.art(key))
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .border(2.dp, if (on) pal.fg else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable { Store.changeCarromStriker(key) }.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(board.woodLight)) {
                                    carromStriker(Offset(size.width / 2, size.height / 2), size.width * 0.4f, art, 0f)
                                }
                                Text(name, color = pal.fg, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { AppButton("Done", onClick = onDismiss) },
        dismissButton = {},
    )
}
