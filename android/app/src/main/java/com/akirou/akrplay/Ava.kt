package com.akirou.akrplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// AI vs AI games: the server stores the two AI names ("Claude", "GPT", ...). Map a name back to its avatar key.
fun aiKeyOf(label: String): String = Ai.all.firstOrNull { Ai.label(it) == label } ?: Ai.all.first()

fun avaResult(result: String, reason: String, nameW: String, nameB: String): String {
    val r = when (result) {
        "1-0" -> "$nameW won"
        "0-1" -> "$nameB won"
        "1/2-1/2" -> "Draw"
        else -> "Stopped"
    }
    return if (reason.isBlank()) r else "$r \u00B7 $reason"
}

@Composable
fun AvaCard(g: GameSummary, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    val mover = if (g.turn == "w") g.nameW else g.nameB
    val status = if (g.over) avaResult(g.result, g.reason, g.nameW, g.nameB) else "$mover's move"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.soft)
            .border(1.dp, pal.line, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Text(g.name, color = pal.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerRow(true, aiKeyOf(g.nameW), g.nameW, true, Modifier.weight(1f), avatar = 44.dp)
            Text("vs", color = pal.dim, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp))
            PlayerRow(true, aiKeyOf(g.nameB), g.nameB, false, Modifier.weight(1f), avatar = 44.dp)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(status, filled = false, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(10.dp))
            val meta = listOf("${g.n} moves", ago(g.u)).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
            Text(meta, color = pal.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
