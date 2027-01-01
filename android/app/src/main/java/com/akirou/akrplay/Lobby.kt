package com.akirou.akrplay

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Converts a size in dp to a text size that scales with the card, ignoring the system font scale.
@Composable
private fun Dp.fit(): TextUnit = with(LocalDensity.current) { this@fit.toSp() }

private val ArtInk = Color(0xFF2B1A63)
private val ArtMid = Color(0xFF7E57E0)

// ---------------------------------------------------------------------------------------------
// Games tab: one big Chess card. Tapping it opens the list of chess games.
// ---------------------------------------------------------------------------------------------

@Composable
fun GamesTab(games: List<GameSummary>?, onOpenChess: () -> Unit, onOpenTtt: () -> Unit, onOpenCarrom: () -> Unit) {
    val pal = LocalPal.current
    val waiting = games?.count { !it.over && it.mode != "ava" && it.turn == it.human } ?: 0
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Text("AKR Play", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text("Pick a game", color = pal.dim, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp, bottom = 18.dp))
        ChessHeroCard(onOpenChess)
        Spacer(Modifier.height(16.dp))
        TttHeroCard(onOpenTtt)
        Spacer(Modifier.height(16.dp))
        CarromHeroCard(onOpenCarrom)
        if (waiting > 0) {
            Spacer(Modifier.height(14.dp))
            Pill(if (waiting == 1) "Your move in 1 game" else "Your move in $waiting games", filled = true)
        }
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
fun ChessHeroCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val ctx = LocalContext.current
    // If a drawable named chess_card exists (res/drawable-nodpi/chess_card.webp) it is used as the
    // card image; otherwise the card art below is drawn in code.
    val res = remember { ctx.resources.getIdentifier("chess_card", "drawable", ctx.packageName) }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .softShadow(18.dp, shape)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        if (res != 0) {
            Image(painterResource(res), contentDescription = "Chess", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            ChessArt()
        }
    }
}

@Composable
private fun ChessArt() {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFFF4EEFF), Color(0xFFDCCBFF), Color(0xFFB99CF6)))),
    ) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.40f), radius = size.height * 0.75f, center = Offset(size.width * 0.92f, size.height * 0.05f))
            drawCircle(ArtMid.copy(alpha = 0.16f), radius = size.height * 0.55f, center = Offset(size.width * 0.02f, size.height * 1.05f))
        }
        Text(
            "\u265A\uFE0E",
            fontSize = (h * 1.05f).fit(),
            color = ArtMid.copy(alpha = 0.12f),
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = w * 0.055f).width(w * 0.48f)) {
            Text("Chess", fontSize = (h * 0.27f).fit(), fontWeight = FontWeight.ExtraBold, color = ArtInk, maxLines = 1)
            Text(
                "Classic Strategy Game",
                fontSize = (h * 0.062f).fit(),
                color = Color(0xFF5B3FA8),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.height(h * 0.06f))
            Row(horizontalArrangement = Arrangement.spacedBy(w * 0.012f)) {
                listOf("Strategy", "Tactics", "vs AI").forEach { t ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.6f))
                            .padding(horizontal = w * 0.02f, vertical = h * 0.02f),
                    ) {
                        Text(t, fontSize = (h * 0.052f).fit(), color = ArtInk, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(h * 0.07f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF6D4AE0), Color(0xFF9B6DF2))))
                    .padding(horizontal = w * 0.05f, vertical = h * 0.035f),
            ) {
                Text("\u25BA  Play Now", fontSize = (h * 0.07f).fit(), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        MiniBoard(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = w * 0.045f)
                .size(minOf(h * 0.84f, w * 0.40f)),
        )
    }
}

@Composable
private fun MiniBoard(modifier: Modifier) {
    val rows = listOf("rnbqkbnr", "pppppppp", "        ", "        ", "   P    ", "        ", "PPP PPPP", "RNBQKBNR")
    val frame = RoundedCornerShape(12.dp)
    Box(modifier.softShadow(14.dp, frame).clip(frame).background(ArtMid).padding(3.dp)) {
        BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))) {
            val cell = maxWidth / 8
            Column {
                rows.forEachIndexed { r, row ->
                    Row {
                        row.forEachIndexed { c, p ->
                            Box(
                                Modifier.size(cell).background(if ((r + c) % 2 == 0) Color(0xFFF6F1FF) else Color(0xFFA98BF0)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (p != ' ') {
                                    val white = p.isUpperCase()
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawSetPiece(
                                            p, size.width / 2f, size.height / 2f, size.width,
                                            if (white) Color.White else Color(0xFF1B1530),
                                            if (white) ArtInk else Color.Unspecified,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Floating pill navigation: Games | History | Profile
// ---------------------------------------------------------------------------------------------

@Composable
fun PillNav(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(50)
    val edge = if (isDarkTheme()) Color.White.copy(alpha = 0.95f) else Lavender.copy(alpha = 0.65f)
    val icons = listOf("apps", "history", "person")
    BoxWithConstraints(
        modifier
            .width(270.dp)
            .height(60.dp)
            .softShadow(18.dp, shape, strength = 0.08f)
            .clip(shape)
            .background(pal.bg)
            .border(
                1.5.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    colorStops = arrayOf(
                        0f to edge,
                        0.3f to Color.Transparent,
                        0.7f to Color.Transparent,
                        1f to edge,
                    ),
                ),
                shape,
            )
            .padding(6.dp),
    ) {
        val itemW = maxWidth / 3
        // A soft highlight slides to the selected tab.
        val slide by animateDpAsState(itemW * tab, spring(dampingRatio = 0.85f, stiffness = 500f), label = "navSlide")
        Box(
            Modifier
                .offset(x = slide)
                .width(itemW)
                .fillMaxHeight()
                .softShadow(14.dp, shape, Lavender, 0.30f)
                .clip(shape)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(androidx.compose.ui.graphics.lerp(Lavender, Color.White, 0.22f), Lavender),
                    ),
                ),
        )
        Row(Modifier.fillMaxHeight()) {
            icons.forEachIndexed { i, icon ->
                Box(
                    Modifier.width(itemW).fillMaxHeight().noRipple { onTab(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    AkIcon(icon, if (tab == i) Color.White else pal.dim, 22.dp)
                }
            }
        }
    }
}

const val GAMES_STEP = 20

// Shows the first `shown` games; reaching the end of them asks for the next batch.
fun LazyListScope.pagedGames(list: List<GameSummary>, shown: Int, onNext: () -> Unit, onOpen: (String) -> Unit) {
    items(list.take(shown), key = { it.id }) { g -> GameCard(g) { onOpen(g.id) } }
    if (shown < list.size) {
        item(key = "next") {
            LaunchedEffect(shown) { onNext() }
            Spacer(Modifier.height(1.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// History tab: finished games, newest first
// ---------------------------------------------------------------------------------------------

@Composable
fun HistoryScreen(games: List<GameSummary>?, onOpen: (String) -> Unit, onMore: suspend () -> Unit) {
    val pal = LocalPal.current
    val pageBg = rememberPageBg()
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(GAMES_STEP) }
    val loadMore = {
        if (!loading) {
            loading = true
            failed = false
            scope.launch {
                try {
                    onMore()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                }
                loading = false
            }
        }
    }
    val done = remember(games) { games?.filter { it.over }?.sortedByDescending { it.u } }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("History", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text(
            when (done?.size) {
                null -> "Your finished matches"
                1 -> "1 finished match"
                else -> "${done?.size} finished matches"
            },
            color = pal.dim,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 0.dp),
        )
        // Cards fade out under the header: a cheap gradient overlay in the page color (no offscreen layer).
        val fadeH = 24.dp
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (done == null) {
                Text("Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.Center))
            } else if (done.isEmpty() && !Api.hasMore) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No finished games yet", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Completed matches show up here.", color = pal.dim, fontSize = 15.sp)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = fadeH, bottom = 120.dp),
                ) {
                    pagedGames(done, shown, { shown += GAMES_STEP }, onOpen)
                    if (Api.hasMore && shown >= done.size) {
                        item(key = "more") {
                            Box(Modifier.fillMaxWidth().clickable { loadMore() }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    if (loading) "Loading\u2026" else if (failed) "Couldn't load. Tap to retry" else "Load more",
                                    color = pal.fg,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(fadeH)
                    .background(Brush.verticalGradient(listOf(pageBg, Color.Transparent))),
            )
        }
    }
}
