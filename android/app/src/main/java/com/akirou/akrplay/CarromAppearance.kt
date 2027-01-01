package com.akirou.akrplay

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

// Board, trail and striker pickers, laid out like the chess board carousel.
@Composable
private fun CarromCarousel(
    keys: List<String>,
    labels: List<String>,
    selected: String,
    useText: String,
    onUse: (String) -> Unit,
    preview: @Composable (Int) -> Unit,
) {
    val pal = LocalPal.current
    val pager = rememberPagerState(initialPage = keys.indexOf(selected).coerceAtLeast(0)) { keys.size }
    val scope = rememberCoroutineScope()
    val cur = pager.currentPage
    val active = keys[cur] == selected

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
                Box(Modifier.fillMaxWidth(0.88f).aspectRatio(1f)) { preview(i) }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(labels[cur], color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            keys.indices.forEach { i ->
                val on = i == cur
                val w by animateDpAsState(if (on) 20.dp else 7.dp, tween(200), label = "dot")
                Box(Modifier.height(7.dp).width(w).clip(CircleShape).background(if (on) Lavender else pal.line))
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (active) Color.Transparent else Lavender)
                .rippleClick { onUse(keys[cur]) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                AkIcon("check", pal.fg, 18.dp)
                Spacer(Modifier.width(8.dp))
                Text("In use", color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text(useText, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun CarromBoardCarousel() {
    val themes = CarromThemes.all
    val art = carromImage(CarromStrikers.art(Store.carromStrikerKey))
    CarromCarousel(
        themes.map { it.key }, themes.map { it.name }, CarromThemes.get(Store.carromBoard).key,
        "Use this board", { Store.changeCarromBoard(it) },
    ) { i ->
        val t = themes[i]
        Canvas(Modifier.fillMaxSize().carromRim(t).padding(6.dp)) {
            val k = size.width / 1000f
            carromBoard(k, t)
            carromCoin(Offset(500 * k, 500 * k), 34 * k, 2)
            carromCoin(Offset(438 * k, 470 * k), 34 * k, 0)
            carromCoin(Offset(562 * k, 530 * k), 34 * k, 1)
            carromStriker(Offset(500 * k, 830 * k), 40 * k, art)
        }
    }
}

@Composable
fun CarromTrailCarousel() {
    val all = CarromTrails.all
    CarromCarousel(
        all.map { it.key }, all.map { it.name }, CarromTrails.get(Store.carromTrail).key,
        "Use this trail", { Store.changeCarromTrail(it) },
    ) { i ->
        CarromTrailSwatch(all[i], Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)), radius = 0.1f)
    }
}

@Composable
fun CarromStrikerCarousel() {
    val all = CarromStrikers.all
    val board = CarromThemes.get(Store.carromBoard)
    val selected = if (all.any { it.first == Store.carromStrikerKey }) Store.carromStrikerKey else all.first().first
    CarromCarousel(
        all.map { it.first }, all.map { it.second }, selected,
        "Use this striker", { Store.changeCarromStriker(it) },
    ) { i ->
        val art = carromImage(CarromStrikers.art(all[i].first))
        Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(board.woodLight)) {
            carromStriker(Offset(size.width / 2, size.height / 2), size.width * 0.32f, art, 0f)
        }
    }
}
