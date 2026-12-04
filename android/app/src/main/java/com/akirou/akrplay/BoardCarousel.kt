package com.akirou.akrplay

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

// Board picker: swipe through the boards, the centred one is big, neighbours peek and fade. Button applies it.
@Composable
fun BoardCarousel() {
    val pal = LocalPal.current
    // not remembered on purpose: the Default board reads the accent, so it must rebuild when the accent changes
    val themes = BoardThemes.all()
    val start = themes.indexOfFirst { it.key == Store.boardKey }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { themes.size }
    val scope = rememberCoroutineScope()
    val cur = themes[pager.currentPage]
    val active = Store.boardKey == cur.key

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 44.dp),
            pageSpacing = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { i ->
            val off = abs((pager.currentPage - i) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        val sc = 1f - 0.16f * off
                        scaleX = sc
                        scaleY = sc
                        alpha = 1f - 0.5f * off
                    }
                    .noRipple { scope.launch { pager.animateScrollToPage(i) } },
                contentAlignment = Alignment.Center,
            ) {
                // same board width for every theme, so artwork frames and coded frames line up
                ThemedFrame(Modifier.fillMaxWidth(0.88f), t = themes[i]) {
                    BoardPreview(themes[i], Modifier.fillMaxWidth())
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(cur.label, color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(cur.sub, color = pal.dim, fontSize = 14.sp)

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            themes.forEachIndexed { i, _ ->
                val on = i == pager.currentPage
                val w = animateDpAsState(if (on) 20.dp else 7.dp, tween(200), label = "dot").value
                Box(
                    Modifier
                        .height(7.dp)
                        .width(w)
                        .clip(CircleShape)
                        .background(if (on) Lavender else pal.line),
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(shape)
                .background(if (active) Lavender.copy(alpha = 0.14f) else Lavender)
                .noRipple { Store.changeBoard(cur.key) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) {
                    AkIcon("check", Color.White, 13.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text("In use", color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text("Use this board", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
