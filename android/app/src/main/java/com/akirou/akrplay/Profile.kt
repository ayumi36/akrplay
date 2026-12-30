package com.akirou.akrplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private class Stats(
    val played: Int,
    val won: Int,
    val lost: Int,
    val draws: Int,
    val rate: String,
    val rateF: Float,
    val moves: Int,
    val recent: List<Pair<Char, Long>>, // last five results with their time, newest first
)

private val GameFilters = listOf(
    Triple("all", "All", "grid"),
    Triple("chess", "Chess", "knight"),
    Triple("ttt", "Tic-Tac-Toe", "tttgrid"),
)

private fun statsOf(games: List<GameSummary>?, kind: String): Stats {
    val done = games.orEmpty().filter { it.over && it.mode != "ava" && (kind == "all" || it.kind == kind) }
    fun isWin(g: GameSummary) = (g.result == "1-0" && g.human == "w") || (g.result == "0-1" && g.human == "b")
    val won = done.count { isWin(it) }
    val draws = done.count { it.result != "1-0" && it.result != "0-1" }
    // Win rate: a draw counts as a win but costs 1%, so 8 wins + 2 draws in 10 games = 100% - 2% = 98%.
    // Losses are the only games that pull it down. Whole numbers (hundredths of a percent, rounded down).
    val bp = if (done.isEmpty()) 0 else ((won + draws) * 10000 / done.size - draws * 100).coerceIn(0, 10000)
    val rate = if (done.isEmpty()) "\u2013" else "${bp / 100}%"
    val recent = done.sortedByDescending { it.u }.take(5).map {
        val r = if (isWin(it)) 'W' else if (it.result == "1-0" || it.result == "0-1") 'L' else 'D'
        r to it.u
    }
    return Stats(done.size, won, done.size - won - draws, draws, rate, bp / 10000f, done.sumOf { it.n }, recent)
}

private fun copyId(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("player id", text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

// The page tint shared by every screen, so all tabs match.
@Composable
fun rememberPageBg(): Color = LocalPal.current.bg

// Frosted card: white glass with a soft lavender shadow in light, faint white glass in dark.
@Composable
fun Modifier.glass(shape: Shape): Modifier {
    val dark = isDarkTheme()
    val lift = if (dark) Modifier else Modifier.softShadow(10.dp, shape, Lavender, 0.22f)
    return this
        .then(lift)
        .clip(shape)
        .background(if (dark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.78f))
        .border(1.dp, if (dark) Color.White.copy(alpha = 0.12f) else Lavender.copy(alpha = 0.25f), shape)
}

// The king on the right of the header. Uses drawable-nodpi/profile_king if present (dark theme),
// otherwise a flat drawn silhouette.
@Composable
private fun KingArt(modifier: Modifier) {
    val ctx = LocalContext.current
    val res = remember { ctx.resources.getIdentifier("profile_king", "drawable", ctx.packageName) }
    if (res != 0 && isDarkTheme()) {
        Image(painterResource(res), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
        return
    }
    val tint = Lavender.copy(alpha = 0.22f)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun box(x: Float, y: Float, bw: Float, bh: Float) =
            drawRoundRect(tint, Offset(w * x, h * y), Size(w * bw, h * bh), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
        box(0.47f, 0.08f, 0.07f, 0.17f)
        box(0.41f, 0.13f, 0.19f, 0.05f)
        val body = Path().apply {
            moveTo(w * 0.28f, h * 0.27f)
            lineTo(w * 0.73f, h * 0.27f)
            lineTo(w * 0.62f, h * 0.45f)
            lineTo(w * 0.39f, h * 0.45f)
            close()
            moveTo(w * 0.40f, h * 0.51f)
            lineTo(w * 0.61f, h * 0.51f)
            quadraticBezierTo(w * 0.62f, h * 0.70f, w * 0.75f, h * 0.83f)
            lineTo(w * 0.26f, h * 0.83f)
            quadraticBezierTo(w * 0.39f, h * 0.70f, w * 0.40f, h * 0.51f)
            close()
        }
        drawPath(body, tint)
        box(0.33f, 0.45f, 0.35f, 0.055f)
        box(0.20f, 0.84f, 0.61f, 0.08f)
    }
}

// Avatar on the left, name and ID beside it, king art behind on the right.
@Composable
private fun Header(playerId: String, onEdit: () -> Unit, onPhoto: () -> Unit, onSettings: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val banner = remember { ctx.resources.getIdentifier("profile_header", "drawable", ctx.packageName) }
    if (banner != 0 && isDarkTheme()) {
        BannerHeader(banner, playerId, onEdit, onPhoto, onSettings)
        return
    }
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(200.dp)) {
        KingArt(Modifier.align(Alignment.BottomEnd).width(148.dp).height(200.dp))
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = 30.dp, end = 70.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RingAvatar(118.dp, Modifier.noRipple(onPhoto))
            Spacer(Modifier.width(18.dp))
            Column {
                Row(Modifier.noRipple(onEdit), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Store.playerName.ifBlank { "You" },
                        color = pal.fg,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                    AkIcon("pencil", pal.dim, 15.dp)
                }
                Row(
                    Modifier.noRipple { copyId(ctx, playerId) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(playerId, color = pal.dim, fontSize = 13.sp)
                    Spacer(Modifier.width(10.dp))
                    AkIcon("copy", pal.dim, 14.dp)
                }
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 16.dp).size(40.dp).glass(CircleShape).noRipple(onSettings),
            contentAlignment = Alignment.Center,
        ) {
            AkIcon("gear", pal.fg, 20.dp)
        }
    }
}

// Full-width art running under the status bar, with the avatar, name and ID placed on top of it.
// Positions are fractions of the picture, taken from the design.
@Composable
private fun BannerHeader(res: Int, playerId: String, onEdit: () -> Unit, onPhoto: () -> Unit, onSettings: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1588f / 991f)) {
        val w = maxWidth
        val h = maxHeight
        val side = w * 0.283f
        Image(painterResource(res), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // Fade the bottom edge into the page
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.82f to Color.Transparent, 1f to pal.bg)))
        RingAvatar(
            side + 8.dp,
            Modifier
                .offset(w * 0.216f - side / 2 - 4.dp, h * 0.575f - side / 2 - 4.dp)
                .noRipple(onPhoto),
        )
        // Same top and height as the avatar, so name and ID sit at its vertical centre
        Column(
            Modifier.offset(w * 0.404f, h * 0.575f - side / 2).width(w * 0.34f).height(side),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(Modifier.noRipple(onEdit), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Store.playerName.ifBlank { "You" },
                    color = pal.fg,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(10.dp))
                AkIcon("pencil", pal.fg, 16.dp)
            }
            Row(
                Modifier.noRipple { copyId(ctx, playerId) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(playerId, color = pal.dim, fontSize = 13.sp, maxLines = 1)
                Spacer(Modifier.width(10.dp))
                AkIcon("copy", pal.dim, 15.dp)
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 4.dp, end = 12.dp).size(36.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).noRipple(onSettings),
            contentAlignment = Alignment.Center,
        ) {
            AkIcon("gear", Color.White, 18.dp)
        }
    }
}

// Which games the numbers below count.
@Composable
private fun FilterTabs(selected: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    BoxWithConstraints(Modifier.fillMaxWidth().glass(CircleShape).padding(3.dp)) {
        // Tic-Tac-Toe gets a little more room for its longer name
        val unit = maxWidth / 3.25f
        val index = GameFilters.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        val slide = spring<Dp>(dampingRatio = 0.8f, stiffness = 420f)
        val x by animateDpAsState(unit * index, slide, label = "tabX")
        val width by animateDpAsState(if (index == 2) unit * 1.25f else unit, slide, label = "tabW")
        Box(Modifier.offset(x = x).width(width).height(36.dp).clip(CircleShape).background(Lavender))
        Row(Modifier.fillMaxWidth()) {
            GameFilters.forEach { (key, label, icon) ->
                val color by animateColorAsState(
                    if (key == selected) Color.White else pal.fg.copy(alpha = 0.75f), tween(220), label = "tabC",
                )
                Row(
                    Modifier
                        .width(if (key == "ttt") unit * 1.25f else unit)
                        .height(36.dp)
                        .noRipple { onPick(key) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AkIcon(icon, color, 17.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

// Win-rate ring with a crown in the middle, starting at the top and running clockwise.
@Composable
private fun WinRing(frac: Float) {
    val pal = LocalPal.current
    val accent = Lavender
    val track = pal.line
    val shown by animateFloatAsState(frac.coerceIn(0f, 1f), label = "winRate")
    Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 9.dp.toPx()
            val arc = Size(size.width - w, size.height - w)
            val at = Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, at, arc, style = Stroke(w))
            if (shown > 0f) drawArc(accent, -90f, 360f * shown, false, at, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        AkIcon("crown", pal.fg, 34.dp)
    }
}

@Composable
private fun RateCard(st: Stats) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp))) {
        // Soft wave across the bottom of the card
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val wave = Path().apply {
                moveTo(w * 0.25f, h)
                cubicTo(w * 0.45f, h * 0.95f, w * 0.5f, h * 0.6f, w * 0.68f, h * 0.62f)
                cubicTo(w * 0.82f, h * 0.64f, w * 0.85f, h * 0.9f, w, h * 0.8f)
                lineTo(w, h)
                close()
            }
            drawPath(wave, pal.fg.copy(alpha = 0.04f))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Win Rate", color = pal.dim, fontSize = 14.sp)
                Text(st.rate, color = pal.fg, fontSize = 48.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AkIcon("chart", pal.fg, 18.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("${st.won}W \u00B7 ${st.draws}D \u00B7 ${st.lost}L", color = pal.dim, fontSize = 13.sp)
                }
            }
            WinRing(st.rateF)
        }
    }
}

@Composable
private fun CountTile(icon: String, value: Int, label: String, modifier: Modifier) {
    val pal = LocalPal.current
    Column(
        modifier.glass(RoundedCornerShape(18.dp)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AkIcon(icon, pal.fg, 22.dp)
        Text("$value", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = pal.dim, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun TotalTile(icon: String, value: Int, label: String, modifier: Modifier) {
    val pal = LocalPal.current
    Row(
        modifier.glass(RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkIcon(icon, pal.fg, 24.dp)
        Spacer(Modifier.width(18.dp))
        Column {
            Text("$value", color = pal.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = pal.dim, fontSize = 12.sp, maxLines = 1)
        }
    }
}

// The last five results, newest first.
@Composable
private fun RecentCard(recent: List<Pair<Char, Long>>, onViewAll: () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(12.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(3.dp, 16.dp).clip(CircleShape).background(pal.fg))
            Spacer(Modifier.width(9.dp))
            Text("Recent Results", color = pal.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("View All", color = Lavender, fontSize = 12.sp, modifier = Modifier.noRipple(onViewAll).padding(4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(5) { i ->
                val item = recent.getOrNull(i)
                if (item == null) {
                    Spacer(Modifier.weight(1f))
                } else {
                    val (r, time) = item
                    val color = when (r) {
                        'W' -> pal.fg
                        'L' -> LostRed
                        else -> pal.dim
                    }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(pal.soft).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(r.toString(), color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            when (r) {
                                'W' -> "Win"
                                'L' -> "Loss"
                                else -> "Draw"
                            },
                            color = pal.fg,
                            fontSize = 11.sp,
                        )
                        Text(ago(time), color = pal.dim, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

private val LostRed = Color(0xFFFF5470)

@Composable
fun SettingsScreen(onBack: () -> Unit, onAppearance: () -> Unit, onSignOut: () -> Unit) {
    val pal = LocalPal.current
    var confirmOut by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).noRipple(onBack), contentAlignment = Alignment.CenterStart) {
                    AkIcon("back", pal.fg, 24.dp)
                }
                Spacer(Modifier.width(6.dp))
                Text("Settings", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(26.dp))
            Column(Modifier.fillMaxWidth().appear(0), horizontalAlignment = Alignment.CenterHorizontally) {
                RingAvatar(104.dp)
                Spacer(Modifier.height(12.dp))
                    Text(
                        Store.playerName.ifBlank { "You" },
                        color = pal.fg,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(AuthRepo.auth.currentUser?.email.orEmpty(), color = pal.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.appear(1)) {
                FlatRow("palette", "Appearance", onAppearance, "Theme, accent color, board", shape = groupShape(last = false)) { AkIcon("chevron", pal.dim, 16.dp) }
                Spacer(Modifier.height(GroupGap))
                FlatRow("sound", "Sound", { Store.changeSound(!Store.sound) }, if (Store.sound) "Game sounds on" else "Muted", shape = groupShape(first = false)) {
                    Switch(
                        checked = Store.sound,
                        onCheckedChange = { Store.changeSound(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Lavender,
                            checkedBorderColor = Lavender,
                            uncheckedThumbColor = pal.dim,
                            uncheckedTrackColor = pal.soft,
                            uncheckedBorderColor = pal.line,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Column(Modifier.appear(2)) {
                FlatRow("logout", "Sign out", { confirmOut = true }, color = LostRed)
            }
            Text(
                "AKR Play 1.1",
                color = pal.dim,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp, bottom = 20.dp),
            )
    }

    if (confirmOut) {
        AppDialog(
            onDismissRequest = { confirmOut = false },
            title = { Text("Sign out?", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = { Text("You will need to sign in again to play.", color = pal.dim) },
            confirmButton = {
                AppButton("Sign out", onClick = {
                    confirmOut = false
                    onSignOut()
                })
            },
            dismissButton = { DialogCancel { confirmOut = false } },
        )
    }
}

@Composable
fun ProfileScreen(games: List<GameSummary>?, onSettings: () -> Unit, onHistory: () -> Unit) {
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("all") }
    var nameSheet by remember { mutableStateOf(false) }
    val st = remember(games, filter) { statsOf(games, filter) }
    val uid = AuthRepo.auth.currentUser?.uid.orEmpty()
    val playerId = if (uid.isBlank()) "#AKR" else "#AKR" + uid.take(5).uppercase()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Store.changeDp(ctx, uri)
    }

    Column(Modifier.fillMaxSize().background(rememberPageBg()).verticalScroll(rememberScrollState())) {
        Header(
            playerId = playerId,
            onEdit = { nameSheet = true },
            onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onSettings = onSettings,
        )
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterTabs(filter) { filter = it }
            RateCard(st)
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                CountTile("crown", st.won, "Won", Modifier.weight(1f))
                CountTile("handshake", st.draws, "Draws", Modifier.weight(1f))
                CountTile("close", st.lost, "Lost", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TotalTile("grid", st.played, "Total Matches", Modifier.weight(1f))
                TotalTile("swap", st.moves, "Total Moves", Modifier.weight(1f))
            }
            if (st.recent.isNotEmpty()) RecentCard(st.recent, onHistory)
        }
        // Just enough to clear the pill nav, so the page fits without scrolling
        Spacer(Modifier.height(92.dp))
    }

    if (nameSheet) NameSheet(onDismiss = { nameSheet = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(Store.playerName) }
    fun close() {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = pal.bg, contentColor = pal.fg) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding().imePadding()) {
            Text("Your name", color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Field(text, { text = it.take(20) }, "You", Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (Store.hasDp()) {
                    AppButton("Remove photo", onClick = { Store.removeDp() }, modifier = Modifier.weight(1f), filled = false)
                }
                AppButton("Save", onClick = {
                    Store.changeName(text.trim())
                    close()
                }, modifier = Modifier.weight(1f))
            }
        }
    }
}
