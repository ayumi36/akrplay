package com.akirou.akrplay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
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
    val moves: Int,
    val recent: List<Char>, // last five results, oldest first
    val streak: Int, // wins in a row up to the latest game
    val best: Int, // longest winning run
)

private val GameFilters = listOf(
    "all" to "All",
    "chess" to "Chess",
    "ttt" to "Tic-Tac-Toe",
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
    val latest = done.sortedByDescending { it.u }
    val recent = latest.take(5).reversed().map {
        if (isWin(it)) 'W' else if (it.result == "1-0" || it.result == "0-1") 'L' else 'D'
    }
    val streak = latest.takeWhile { isWin(it) }.size
    var run = 0
    var best = 0
    latest.forEach {
        run = if (isWin(it)) run + 1 else 0
        best = maxOf(best, run)
    }
    return Stats(done.size, won, done.size - won - draws, draws, rate, done.sumOf { it.n }, recent, streak, best)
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
    Row(Modifier.fillMaxWidth().glass(CircleShape).padding(4.dp)) {
        GameFilters.forEach { (key, label) ->
            val on = key == selected
            Text(
                label,
                color = if (on) Lavender else pal.dim,
                fontSize = 13.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (on) Lavender.copy(alpha = 0.18f) else Color.Transparent)
                    .noRipple { onPick(key) }
                    .padding(vertical = 9.dp),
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

private val LostRed = Color(0xFFFF5470)

// Won, drawn and lost as shares of one thin bar.
@Composable
private fun ResultBar(st: Stats) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(pal.line),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(st.won to Lavender, st.draws to Lavender.copy(alpha = 0.4f), st.lost to LostRed).forEach { (count, color) ->
            if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
        }
    }
}

// The last five results as small round chips, newest on the right.
@Composable
private fun RecentForm(recent: List<Char>) {
    val pal = LocalPal.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        recent.forEach { r ->
            val color = when (r) {
                'W' -> Lavender
                'L' -> LostRed
                else -> pal.dim
            }
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(r.toString(), color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// One quiet card: the win rate large, its bar, won / drawn / lost, then recent form.
@Composable
private fun StatsCard(st: Stats) {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(st.rate, color = pal.fg, fontSize = 44.sp, fontWeight = FontWeight.Light)
        Text("Win rate", color = pal.dim, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        ResultBar(st)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth()) {
            Figure("Won", "${st.won}", Modifier.weight(1f))
            Figure("Draws", "${st.draws}", Modifier.weight(1f))
            Figure("Lost", "${st.lost}", Modifier.weight(1f))
        }
        if (st.recent.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            RecentForm(st.recent)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "${st.played} played \u00B7 ${st.moves} moves",
            color = pal.dim,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

// Three small cards under the main one.
@Composable
private fun Highlights(st: Stats) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val tile = Modifier.weight(1f).glass(RoundedCornerShape(18.dp)).padding(vertical = 14.dp)
        Figure("Streak", "${st.streak}", tile)
        Figure("Best streak", "${st.best}", tile)
        Figure("Avg moves", if (st.played == 0) "\u2013" else "${st.moves / st.played}", tile)
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onAppearance: () -> Unit, onSignOut: () -> Unit) {
    val pal = LocalPal.current
    var confirmOut by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).noRipple(onBack), contentAlignment = Alignment.Center) {
                    AkIcon("back", pal.fg, 24.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text("Settings", color = pal.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Lavender.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AkIcon("gear", Lavender, 24.dp)
                }
            }
            Spacer(Modifier.height(24.dp))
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
            }
            Spacer(Modifier.height(12.dp))
            Group {
                Line("logout", "Sign out", LostRed, { confirmOut = true })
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
fun ProfileScreen(games: List<GameSummary>?, onSettings: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("all") }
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
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                Identity(
                    playerId = playerId,
                    onEdit = { nameSheet = true },
                    onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
            }
            Box(
                Modifier.align(Alignment.TopEnd).size(42.dp).glass(CircleShape).noRipple(onSettings),
                contentAlignment = Alignment.Center,
            ) {
                AkIcon("gear", pal.fg, 21.dp)
            }
        }
        Spacer(Modifier.height(20.dp))
        FilterTabs(filter) { filter = it }
        Spacer(Modifier.height(12.dp))
        StatsCard(st)
        Spacer(Modifier.height(10.dp))
        Highlights(st)
        Spacer(Modifier.height(130.dp))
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
