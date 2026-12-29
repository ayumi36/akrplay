package com.akirou.akrplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
)

private val GameFilters = listOf(
    "all" to "All",
    "chess" to "Chess",
    "ttt" to "Tic-Tac-Toe",
)

private fun statsOf(games: List<GameSummary>?, kind: String): Stats {
    val done = games.orEmpty().filter { it.over && it.mode != "ava" && (kind == "all" || it.kind == kind) }
    val won = done.count { (it.result == "1-0" && it.human == "w") || (it.result == "0-1" && it.human == "b") }
    val draws = done.count { it.result != "1-0" && it.result != "0-1" }
    // Win rate: a draw counts as a win but costs 1%, so 8 wins + 2 draws in 10 games = 100% - 2% = 98%.
    // Losses are the only games that pull it down. Whole numbers (hundredths of a percent, rounded down).
    val bp = if (done.isEmpty()) 0 else ((won + draws) * 10000 / done.size - draws * 100).coerceIn(0, 10000)
    val rate = if (done.isEmpty()) "\u2013" else "${bp / 100}%"
    return Stats(done.size, won, done.size - won - draws, draws, rate, bp / 10000f, done.sumOf { it.n })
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

// Average color of the hero picture's bottom row.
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

// The page tint shared by every screen, so all tabs match.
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

// Avatar, name and ID, centred with nothing around them.
@Composable
private fun Identity(playerId: String, onEdit: () -> Unit, onPhoto: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(104.dp).noRipple(onPhoto)) {
            HumanAvatar(Store.playerName, 104.dp, circle = true)
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Lavender),
                contentAlignment = Alignment.Center,
            ) {
                AkIcon("camera", Color.White, 15.dp, stroke = 2.4f)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.noRipple(onEdit).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                Store.playerName.ifBlank { "You" },
                color = pal.fg,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            AkIcon("pencil", pal.dim, 14.dp)
        }
        Row(
            Modifier.noRipple { copyId(ctx, playerId) }.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(playerId, color = pal.dim, fontSize = 13.sp)
            Spacer(Modifier.width(6.dp))
            AkIcon("copy", pal.dim, 13.dp)
        }
    }
}

// Which games the numbers below count.
@Composable
private fun FilterTabs(selected: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        GameFilters.forEach { (key, label) ->
            val on = key == selected
            Text(
                label,
                color = if (on) Lavender else pal.dim,
                fontSize = 13.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (on) Lavender.copy(alpha = 0.14f) else Color.Transparent)
                    .noRipple { onPick(key) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) {
    val pal = LocalPal.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(label, color = pal.dim, fontSize = 12.sp, maxLines = 1)
    }
}

// One quiet card: the win rate large, its bar, then won / drawn / lost.
@Composable
private fun StatsCard(st: Stats) {
    val pal = LocalPal.current
    val shown by animateFloatAsState(st.rateF.coerceIn(0f, 1f), label = "winRate")
    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(st.rate, color = pal.fg, fontSize = 44.sp, fontWeight = FontWeight.Light)
        Text("Win rate", color = pal.dim, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(pal.line)) {
            Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(Lavender))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth()) {
            Figure("Won", "${st.won}", Modifier.weight(1f))
            Figure("Draws", "${st.draws}", Modifier.weight(1f))
            Figure("Lost", "${st.lost}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "${st.played} played \u00B7 ${st.moves} moves",
            color = pal.dim,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(vertical = 4.dp), content = content)
}

@Composable
private fun Line(icon: String, title: String, color: Color, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().noRipple(onClick).height(56.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkIcon(icon, color, 20.dp)
        Spacer(Modifier.width(14.dp))
        Text(title, color = color, fontSize = 16.sp, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun ProfileScreen(games: List<GameSummary>?, onAppearance: () -> Unit, onDisconnect: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("all") }
    var confirmOut by remember { mutableStateOf(false) }
    var nameSheet by remember { mutableStateOf(false) }
    val st = remember(games, filter) { statsOf(games, filter) }
    val uid = AuthRepo.auth.currentUser?.uid.orEmpty()
    val playerId = if (uid.isBlank()) "#AKR" else "#AKR" + uid.take(5).uppercase()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Store.changeDp(ctx, uri)
    }
    val pageBg = rememberPageBg()

    Column(
        Modifier
            .fillMaxSize()
            .background(pageBg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Identity(
            playerId = playerId,
            onEdit = { nameSheet = true },
            onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
        Spacer(Modifier.height(28.dp))
        FilterTabs(filter) { filter = it }
        Spacer(Modifier.height(12.dp))
        StatsCard(st)
        Spacer(Modifier.height(16.dp))
        Group {
            Line("palette", "Appearance", pal.fg, onAppearance) { AkIcon("chevron", pal.dim, 18.dp) }
            Line("sound", "Sound", pal.fg, { Store.changeSound(!Store.sound) }) {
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
            Line("logout", "Sign out", Color(0xFFFF5470), { confirmOut = true })
        }
        Text(
            "AKR Play 1.1",
            color = pal.dim,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp, bottom = 130.dp),
        )
    }

    if (nameSheet) NameSheet(onDismiss = { nameSheet = false })

    if (confirmOut) {
        AppDialog(
            onDismissRequest = { confirmOut = false },
            title = { Text("Sign out?", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = { Text("You will need to sign in again to play.", color = pal.dim) },
            confirmButton = {
                AppButton("Sign out", onClick = {
                    confirmOut = false
                    onDisconnect()
                })
            },
            dismissButton = { DialogCancel { confirmOut = false } },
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
