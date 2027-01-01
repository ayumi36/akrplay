package com.akirou.akrplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

private class PieceChoice(val label: String, val sub: String, val key: String)

private val PieceChoices = listOf(
    PieceChoice("Classic", "The original pieces", PieceSets.CLASSIC),
    PieceChoice("Gem", "Outlined pieces with a glossy stone", PieceSets.GEM),
)

// Tabs with a pill that slides under the selected one.
@Composable
private fun PickerTabs(tabs: List<Pair<String, String>>, selected: Int, onPick: (Int) -> Unit) {
    val pal = LocalPal.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(CircleShape).background(pal.fg.copy(alpha = 0.09f)).padding(4.dp),
    ) {
        val unit = maxWidth / tabs.size
        val x by animateDpAsState(unit * selected, spring<Dp>(dampingRatio = 0.8f, stiffness = 420f), label = "pickerTab")
        Box(Modifier.offset(x = x).width(unit).height(40.dp).clip(CircleShape).background(Lavender))
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, (icon, label) ->
                val color = if (i == selected) Color.White else pal.fg
                Row(
                    Modifier.width(unit).height(40.dp).clip(CircleShape).rippleClick { onPick(i) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AkIcon(icon, color, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// The start of a game in one set: two rows of each colour.
@Composable
private fun PiecePreview(key: String) {
    val th = Store.boardTheme
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
        val s = size.width / 4f
        listOf("rnbq", "pppp", "PPPP", "RNBQ").forEachIndexed { row, pieces ->
            pieces.forEachIndexed { col, p ->
                val white = p.isUpperCase()
                drawRect(if ((row + col) % 2 == 0) th.light else th.dark, Offset(col * s, row * s), Size(s + 0.5f, s + 0.5f))
                drawSetPiece(
                    p, (col + 0.5f) * s, (row + 0.5f) * s, s,
                    if (white) th.whiteFill else th.blackInk,
                    if (white) th.whiteEdge else th.blackEdge,
                    set = key,
                )
            }
        }
    }
}

// Piece set picker, laid out like the board carousel.
@Composable
private fun PieceCarousel() {
    val pal = LocalPal.current
    val start = PieceChoices.indexOfFirst { it.key == Store.pieceSet }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { PieceChoices.size }
    val scope = rememberCoroutineScope()
    val cur = PieceChoices[pager.currentPage]
    val active = Store.pieceSet == cur.key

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
                ThemedFrame(Modifier.fillMaxWidth(0.88f), t = Store.boardTheme) {
                    PiecePreview(PieceChoices[i].key)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(cur.label, color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(cur.sub, color = pal.dim, fontSize = 14.sp)

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PieceChoices.indices.forEach { i ->
                val on = i == pager.currentPage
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
                .rippleClick { Store.changePieceSet(cur.key) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                AkIcon("check", pal.fg, 18.dp)
                Spacer(Modifier.width(8.dp))
                Text("In use", color = pal.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text("Use these pieces", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val pal = LocalPal.current
    val themeIcon = when (Store.themeMode) {
        "light" -> "sun"
        "dark" -> "moon"
        else -> "monitor"
    }
    val themeKey = if (Store.themeMode == "light" || Store.themeMode == "dark") Store.themeMode else "system"
    // "" is the main list, "chess" and "carrom" are the pages behind its two rows
    var page by rememberSaveable { mutableStateOf("") }
    var chessTab by rememberSaveable { mutableStateOf(0) }
    var carromTab by rememberSaveable { mutableStateOf(0) }
    BackHandler(enabled = page.isNotEmpty()) { page = "" }
    val title = when (page) {
        "chess" -> "Chess appearance"
        "carrom" -> "Carrom appearance"
        else -> "Appearance"
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        // The header stays outside the scrolling area. It animates in like the rows below, so it is redrawn while the page slides in
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).appear(0), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).rippleClick { if (page.isEmpty()) onBack() else page = "" }, contentAlignment = Alignment.Center) {
                AkIcon("back", pal.fg, 24.dp)
            }
            Spacer(Modifier.width(6.dp))
            Text(title, color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }

        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val dir = if (targetState.isNotEmpty()) 1 else -1
                (slideInHorizontally(tween(260)) { it / 3 * dir } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(260)) { -it / 3 * dir } + fadeOut(tween(160)))
            },
            label = "appearancePage",
        ) { shown ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        if (shown.isEmpty()) {
        Column(Modifier.appear(0)) {
            FlatDropdown(
                themeIcon,
                "Theme",
                themeKey,
                listOf(
                    DropOption("system", "System") { AkIcon("monitor", pal.fg, 19.dp) },
                    DropOption("light", "Light") { AkIcon("sun", pal.fg, 19.dp) },
                    DropOption("dark", "Dark") { AkIcon("moon", pal.fg, 19.dp) },
                ),
                shape = groupShape(last = false),
            ) { Store.changeTheme(it) }
            Spacer(Modifier.height(GroupGap))
            FlatDropdown(
                "palette",
                "Accent color",
                Store.accent,
                AccentOpts.map { a -> DropOption(a.key, a.label) { ColorDot(a.color) } },
                shape = groupShape(first = false),
            ) { Store.changeAccent(it) }
        }

        Spacer(Modifier.height(22.dp))
        Column(Modifier.appear(1)) {
            FlatRow("chessset", "Chess appearance", { page = "chess" }, "Board and pieces", shape = groupShape(last = false)) { AkIcon("chevron", pal.dim, 16.dp) }
            Spacer(Modifier.height(GroupGap))
            FlatRow("grid", "Carrom appearance", { page = "carrom" }, "Board, trail and striker", shape = groupShape(first = false)) { AkIcon("chevron", pal.dim, 16.dp) }
        }
        } else {
        val chess = shown == "chess"
        Column {
            if (chess) PickerTabs(listOf("grid" to "Board", "chessset" to "Pieces"), chessTab) { chessTab = it }
            else PickerTabs(listOf("grid" to "Board", "sliders" to "Trail", "crown" to "Striker"), carromTab) { carromTab = it }
            Spacer(Modifier.height(18.dp))
            AnimatedContent(
                targetState = if (chess) chessTab else carromTab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(260)) { it / 3 * dir } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it / 3 * dir } + fadeOut(tween(160)))
                },
                label = "picker",
            ) { t ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        chess && t == 0 -> BoardCarousel()
                        chess -> PieceCarousel()
                        t == 0 -> CarromBoardCarousel()
                        t == 1 -> CarromTrailCarousel()
                        else -> CarromStrikerCarousel()
                    }
                }
            }
        }
        }

        Spacer(Modifier.height(40.dp))
        }
        }
    }
}
