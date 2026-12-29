package com.akirou.akrplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

enum class Outcome { WON, LOST, DRAW }

private val Night = Color(0xFF0A0A0B)
private val Faint = Color.White.copy(alpha = 0.55f)
private val Hairline = Color.White.copy(alpha = 0.18f)

// The full-screen chess result: the picture for the outcome, the title, three numbers and the ways on.
// The screen is always dark, to match the artwork. side: whose accuracy is shown, 0 = White, 1 = Black.
@Composable
fun ResultScreen(
    outcome: Outcome,
    title: String,
    reason: String,
    moves: List<String>,
    side: Int,
    stats: GameStats,
    onReview: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(700)) }

    // the same engine review the replay uses (and caches), so opening Game Review afterwards is instant
    var accuracy by remember { mutableStateOf(if (moves.size > side) "0%" else "\u2013") }
    LaunchedEffect(moves, side) {
        if (moves.size <= side) return@LaunchedEffect
        val reviews = reviewGame(ctx, buildReplay(moves)) { done -> accuracy = "${done * 100 / (moves.size + 1)}%\u2026" }
        accuracy = if (reviews == null) "\u2013" else String.format(Locale.US, "%.1f%%", SideStats(reviews, side).accuracy * 100f)
    }

    val src = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value }
            .background(Night)
            .clickable(interactionSource = src, indication = null, onClick = {}),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val art = when (outcome) {
                Outcome.WON -> R.drawable.won
                Outcome.LOST -> R.drawable.lost
                Outcome.DRAW -> R.drawable.draw
            }
            Image(
                painterResource(art),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    // the picture settles in from slightly closer
                    val s = 1.08f - 0.08f * appear.value
                    scaleX = s
                    scaleY = s
                },
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.75f to Color.Transparent, 1f to Night)))
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                color = Color.White,
                fontSize = 46.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(reason.uppercase(), color = Faint, fontSize = 12.sp, letterSpacing = 6.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            val card = RoundedCornerShape(22.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(card)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Hairline, card)
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Number("Accuracy", accuracy, Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(Hairline))
                Number("Captures", "${stats.capA} \u2013 ${stats.capB}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(34.dp).background(Hairline))
                Number("Moves", "${stats.moves}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            if (moves.isNotEmpty()) {
                Choice("Game Review", true, onReview)
                Spacer(Modifier.height(10.dp))
            }
            Choice("Back to games", false, onBack)
            Text(
                "View board",
                color = Faint,
                fontSize = 14.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Number(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Faint, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Choice(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.Transparent)
            .border(1.dp, if (filled) Color.White else Color.White.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (filled) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
