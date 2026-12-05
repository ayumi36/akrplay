package com.akirou.akrplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/*
 * Image assets (all optional, a drawn fallback is used when one is missing).
 * Drop them in android/app/src/main/res/drawable-nodpi/ (png or webp):
 *   profile_top_dark / profile_top_light     hero with the "Profile" title baked in (4:3)
 *   profile_trophy_1 / _2 / _3 / _crown      win-rate trophy by tier (transparent background):
 *                                            <50% one star, 50-79.99% two, 80-94.99% three, 95-100% crown
 * profile_top (no suffix) works as a single image for both themes,
 * profile_trophy (no suffix) as a single trophy for every tier.
 */

private class Stats(
    val played: Int,
    val won: Int,
    val lost: Int,
    val draws: Int,
    val rate: String,
    val rateF: Float,
    val moves: Int,
    val tier: Int, // 1 = one star, 2 = two stars, 3 = three stars, 4 = crown
)

private val GameFilters = listOf(
    "all" to "All Games",
    "chess" to "Chess",
    "ttt" to "Tic-Tac-Toe",
    "checkers" to "Checkers",
)

private fun statsOf(games: List<GameSummary>?, kind: String): Stats {
    val done = games.orEmpty().filter { it.over && it.mode != "ava" && (kind == "all" || it.kind == kind) }
    val won = done.count { (it.result == "1-0" && it.human == "w") || (it.result == "0-1" && it.human == "b") }
    val draws = done.count { it.result != "1-0" && it.result != "0-1" }
    // Win rate: a draw counts as a win but costs 1%, so 8 wins + 2 draws in 10 games = 100% - 2% = 98%.
    // Losses are the only games that pull it down. Whole numbers (hundredths of a percent, rounded down).
    val bp = if (done.isEmpty()) 0 else ((won + draws) * 10000 / done.size - draws * 100).coerceIn(0, 10000)
    val rate = if (done.isEmpty()) "\u2013" else "${bp / 100}%"
    val rateF = bp / 10000f
    val tier = when {
        bp < 5000 -> 1
        bp < 8000 -> 2
        bp < 9500 -> 3
        else -> 4
    }
    return Stats(done.size, won, done.size - won - draws, draws, rate, rateF, done.sumOf { it.n }, tier)
}

private fun copyId(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("player id", text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

// First drawable that exists out of the given names, or 0.
@Composable
private fun assetRes(vararg names: String): Int {
    val ctx = LocalContext.current
    val key = names.joinToString("|")
    return remember(key) {
        names.firstNotNullOfOrNull { n ->
            ctx.resources.getIdentifier(n, "drawable", ctx.packageName).takeIf { it != 0 }
        } ?: 0
    }
}

// Average color of the hero picture's bottom row, so the page background continues the hero without a seam.
@Composable
private fun heroEdgeColor(res: Int, fallback: Color): Color {
    if (res == 0) return fallback
    val bmp = ImageBitmap.imageResource(res)
    return remember(res) {
        val w = bmp.width
        val px = IntArray(w)
        bmp.readPixels(px, startX = 0, startY = bmp.height - 1, width = w, height = 1)
        var r = 0L
        var g = 0L
        var b = 0L
        for (p in px) {
            r += (p shr 16) and 0xFF
            g += (p shr 8) and 0xFF
            b += p and 0xFF
        }
        Color((r / w).toInt(), (g / w).toInt(), (b / w).toInt())
    }
}

// The page tint shared by every screen: the Profile hero's bottom-edge color, so all tabs match.
@Composable
fun rememberPageBg(): Color {
    val pal = LocalPal.current
    val res = assetRes(if (isDarkTheme()) "profile_top_dark" else "profile_top_light", "profile_top")
    return heroEdgeColor(res, pal.bg)
}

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

@Composable
private fun ProfileHero(res: Int, modifier: Modifier) {
    val pal = LocalPal.current
    val dark = isDarkTheme()
    Box(modifier) {
        if (res != 0) {
            // The picture already carries the "Profile" title and subtitle.
            Image(painterResource(res), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Lavender.copy(alpha = if (dark) 0.38f else 0.30f), Color.Transparent))),
            )
            Column(Modifier.statusBarsPadding().padding(start = 18.dp, top = 44.dp)) {
                Text("Profile", color = pal.fg, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("Manage your game identity and preferences.", color = pal.dim, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun UserCard(played: Int, playerId: String, onEdit: () -> Unit, onPhoto: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    // No card behind the identity block: avatar, name, games played and ID sit straight on the hero art.
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(3.dp, Lavender, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    // Circle crop so the photo fills the ring evenly with no clipped corners.
                    HumanAvatar(Store.playerName, 102.dp, circle = true)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Lavender)
                        .noRipple(onPhoto),
                    contentAlignment = Alignment.Center,
                ) {
                    AkIcon("camera", Color.White, 16.dp, stroke = 2.7f)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).noRipple(onEdit),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        Store.playerName.ifBlank { "You" },
                        color = pal.fg,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    AkIcon("pencil", pal.dim, 14.dp)
                }
                Text(
                    when (played) {
                        0 -> "No finished games yet"
                        1 -> "1 game played"
                        else -> "$played games played"
                    },
                    color = pal.dim,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Lavender.copy(alpha = 0.14f))
                        .border(1.dp, Lavender.copy(alpha = 0.35f), CircleShape)
                        .noRipple { copyId(ctx, playerId) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ID: $playerId", color = pal.fg.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1)
                    Spacer(Modifier.width(5.dp))
                    AkIcon("copy", pal.dim, 14.dp)
                }
            }
        }
    }
}

// Game filter popup: a rounded card under the pill, selected game highlighted with a check.
@Composable
private fun FilterPopup(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val dark = isDarkTheme()
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val pos = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset = IntOffset(anchorBounds.right - popupContentSize.width, anchorBounds.bottom + gap)
        }
    }
    val shape = RoundedCornerShape(22.dp)
    Popup(popupPositionProvider = pos, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .width(210.dp)
                .clip(shape)
                .background(pal.bg)
                .background(Lavender.copy(alpha = if (dark) 0.14f else 0.07f))
                .border(1.dp, Lavender.copy(alpha = 0.4f), shape)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            GameFilters.forEach { (key, label) ->
                val on = key == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) Lavender.copy(alpha = 0.18f) else Color.Transparent)
                        .noRipple { onPick(key) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        color = if (on) Lavender else pal.fg,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    if (on) AkIcon("check", Lavender, 18.dp, stroke = 2.4f)
                }
            }
        }
    }
}

@Composable
private fun StatTile(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(
        modifier.glass(RoundedCornerShape(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AkIcon(icon, Lavender, 20.dp)
        Text(value, color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = pal.dim, fontSize = 12.sp, maxLines = 1)
    }
}

// Trophy art with its transparent margins trimmed off, so the gap above it can match the gap below the bar.
@Composable
private fun TrimmedImage(res: Int, modifier: Modifier) {
    val bmp = ImageBitmap.imageResource(res)
    val trimmed = remember(res) {
        val src = bmp.asAndroidBitmap()
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if ((px[y * w + x] ushr 24) > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) bmp
        else android.graphics.Bitmap.createBitmap(src, minX, minY, maxX - minX + 1, maxY - minY + 1).asImageBitmap()
    }
    Image(bitmap = trimmed, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
}

@Composable
private fun WinRateCard(rate: String, frac: Float, tier: Int, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val trophy = assetRes(
        when (tier) {
            1 -> "profile_trophy_1"
            2 -> "profile_trophy_2"
            3 -> "profile_trophy_3"
            else -> "profile_trophy_crown"
        },
        "profile_trophy",
    )
    val shown by animateFloatAsState(frac.coerceIn(0f, 1f), label = "winRate")
    Column(
        // Same 16dp above the trophy and below the bar.
        modifier.glass(RoundedCornerShape(24.dp)).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            if (trophy != 0) {
                TrimmedImage(trophy, Modifier.fillMaxSize())
            } else {
                AkIcon("trophy", Lavender, 64.dp, stroke = 1.6f)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Win Rate", color = pal.dim, fontSize = 14.sp)
        Text(rate, color = pal.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(6.dp)
                .clip(CircleShape)
                .background(Lavender.copy(alpha = 0.2f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(shown)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Lavender.copy(alpha = 0.65f), Lavender))),
            )
        }
    }
}

@Composable
private fun SettingRow(icon: String, title: String, sub: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(22.dp))
            .noRipple(onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkIcon(icon, Lavender, 26.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = pal.dim, fontSize = 14.sp)
        }
        trailing()
    }
}

@Composable
fun ProfileScreen(games: List<GameSummary>?, onAppearance: () -> Unit, onDisconnect: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("all") }
    var menu by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    val total = remember(games) { statsOf(games, "all") }
    val st = remember(games, filter) { statsOf(games, filter) }
    val uid = AuthRepo.auth.currentUser?.uid.orEmpty()
    val playerId = if (uid.isBlank()) "#AKR" else "#AKR" + uid.take(5).uppercase()
    var nameSheet by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Store.changeDp(ctx, uri)
    }

    val heroRes = assetRes(if (isDarkTheme()) "profile_top_dark" else "profile_top_light", "profile_top")
    val pageBg = heroEdgeColor(heroRes, pal.bg)

    BoxWithConstraints(Modifier.fillMaxSize().background(pageBg)) {
        val heroH = maxWidth * 0.75f // hero art is 4:3
        val cardTop = maxWidth * 0.38f // the user card overlaps the lower part of the hero
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ProfileHero(heroRes, Modifier.fillMaxWidth().height(heroH))
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(cardTop))
                UserCard(
                    played = total.played,
                    playerId = playerId,
                    onEdit = { nameSheet = true },
                    onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                Spacer(Modifier.height(22.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AkIcon("chart", Lavender, 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Game Stats", color = pal.fg, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Box {
                        Row(
                            Modifier
                                .glass(RoundedCornerShape(50))
                                .noRipple { menu = true }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(GameFilters.first { it.first == filter }.second, color = pal.fg, fontSize = 15.sp, maxLines = 1)
                            Spacer(Modifier.width(6.dp))
                            AkIcon("chevron", pal.dim, 16.dp, Modifier.rotate(90f))
                        }
                        if (menu) {
                            FilterPopup(
                                selected = filter,
                                onPick = {
                                    filter = it
                                    menu = false
                                },
                                onDismiss = { menu = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth().height(222.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WinRateCard(st.rate, st.rateF, st.tier, Modifier.weight(0.44f).fillMaxHeight())
                    Column(Modifier.weight(0.56f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().weight(70f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("games", "Played", "${st.played}", Modifier.weight(1f).fillMaxHeight())
                            StatTile("trophy", "Won", "${st.won}", Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(Modifier.fillMaxWidth().weight(70f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("equals", "Draws", "${st.draws}", Modifier.weight(1f).fillMaxHeight())
                            StatTile("close", "Lost", "${st.lost}", Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .weight(66f)
                                .glass(RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AkIcon("swap", Lavender, 26.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${st.moves}", color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("Total Moves", color = pal.dim, fontSize = 13.sp, maxLines = 1)
                            }
                            AkIcon("chevron", pal.dim, 18.dp)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AkIcon("sliders", Lavender, 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Settings", color = pal.fg, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                SettingRow("palette", "Appearance", "Theme, Accent color", onAppearance) {
                    AkIcon("chevron", pal.dim, 20.dp)
                }
                Spacer(Modifier.height(10.dp))
                SettingRow("sound", "Sound", if (Store.sound) "On" else "Off", { Store.changeSound(!Store.sound) }) {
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
                Spacer(Modifier.height(22.dp))

                val red = Color(0xFFFF5470)
                val outShape = RoundedCornerShape(16.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(outShape)
                        .background(red.copy(alpha = 0.12f))
                        .border(1.dp, red.copy(alpha = 0.4f), outShape)
                        .noRipple { confirmOut = true }
                        .padding(horizontal = 20.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AkIcon("logout", red, 20.dp, stroke = 2.2f)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign out", color = red, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Text(
                    "AKR Play 1.1",
                    color = pal.dim,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 22.dp, bottom = 130.dp),
                )
            }
        }
    }

    if (nameSheet) NameSheet(onDismiss = { nameSheet = false })

    if (confirmOut) {
        AlertDialog(
            onDismissRequest = { confirmOut = false },
            containerColor = pal.bg,
            title = { Text("Sign out?", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = { Text("You will need to sign in again to play.", color = pal.dim) },
            confirmButton = {
                AppButton("Sign out", onClick = {
                    confirmOut = false
                    onDisconnect()
                })
            },
            dismissButton = { TextButton(onClick = { confirmOut = false }) { Text("Cancel", color = pal.dim) } },
        )
    }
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
