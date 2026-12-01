package com.akirou.akrplay

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private class Stats(val played: Int, val won: Int, val lost: Int, val draws: Int, val rate: String, val moves: Int)

private fun statsOf(games: List<GameSummary>?): Stats {
    val done = games.orEmpty().filter { it.over && it.mode != "ava" }
    val won = done.count { (it.result == "1-0" && it.human == "w") || (it.result == "0-1" && it.human == "b") }
    val draws = done.count { it.result != "1-0" && it.result != "0-1" }
    val rate = if (done.isEmpty()) "\u2013" else "${won * 100 / done.size}%"
    return Stats(done.size, won, done.size - won - draws, draws, rate, done.sumOf { it.n })
}

@Composable
private fun ProfileBanner(modifier: Modifier) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    // Drop a picture at res/drawable-nodpi/profile_banner.webp to use it instead of the drawn banner.
    val res = remember { ctx.resources.getIdentifier("profile_banner", "drawable", ctx.packageName) }
    val accent = Lavender
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(pal.bg)) {
        if (res != 0) {
            Image(painterResource(res), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.16f))))
                drawCircle(Color.White.copy(alpha = 0.22f), radius = h * 0.55f, center = Offset(w * 0.86f, h * 0.18f))
                val far = Path().apply {
                    moveTo(w * 0.40f, h)
                    lineTo(w * 0.70f, h * 0.34f)
                    lineTo(w * 1.02f, h)
                    close()
                }
                drawPath(far, accent.copy(alpha = 0.30f))
                val near = Path().apply {
                    moveTo(-w * 0.05f, h)
                    lineTo(w * 0.22f, h * 0.50f)
                    lineTo(w * 0.52f, h)
                    close()
                }
                drawPath(near, accent.copy(alpha = 0.40f))
                listOf(
                    Triple(0.08f, 0.25f, 0.030f), Triple(0.15f, 0.12f, 0.022f), Triple(0.27f, 0.30f, 0.026f),
                    Triple(0.38f, 0.14f, 0.020f), Triple(0.60f, 0.20f, 0.024f), Triple(0.93f, 0.52f, 0.028f),
                    Triple(0.74f, 0.10f, 0.018f), Triple(0.05f, 0.60f, 0.020f),
                ).forEach { (x, y, r) ->
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = h * r * 2f, center = Offset(w * x, h * y))
                }
            }
        }
    }
}

@Composable
private fun StatTile(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Lavender.copy(alpha = 0.12f)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AkIcon(icon, Lavender, 22.dp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = pal.fg, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = pal.dim, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun SettingRow(icon: String, title: String, sub: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, pal.line, shape)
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
    val st = remember(games) { statsOf(games) }
    var nameSheet by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Store.changeDp(ctx, uri)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Text("Profile", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 14.dp))

        // Banner with the photo centered on its bottom edge (half on the banner, half below).
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            ProfileBanner(Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).offset(y = 52.dp).size(108.dp)) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(pal.bg).padding(4.dp).clip(CircleShape)) {
                    HumanAvatar(Store.playerName, 100.dp)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(pal.bg)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Lavender)
                        .noRipple { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) {
                    AkIcon("camera", Color.White, 18.dp, stroke = 2.7f)
                }
            }
        }
        Spacer(Modifier.height(62.dp))

        // Tap the name to edit it in a bottom sheet.
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).noRipple { nameSheet = true }.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(Store.playerName.ifBlank { "You" }, color = pal.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                AkIcon("pencil", pal.dim, 16.dp)
            }
            Text(
                when (st.played) {
                    0 -> "No finished games yet"
                    1 -> "1 game played"
                    else -> "${st.played} games played"
                },
                color = pal.dim,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.height(22.dp))

        val cardShape = RoundedCornerShape(26.dp)
        Column(Modifier.fillMaxWidth().clip(cardShape).border(1.dp, pal.line, cardShape).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AkIcon("chart", Lavender, 24.dp)
                Spacer(Modifier.width(12.dp))
                Text("Game Stats", color = pal.fg, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("games", "Played", "${st.played}", Modifier.weight(1f))
                StatTile("trophy", "Won", "${st.won}", Modifier.weight(1f))
                StatTile("close", "Lost", "${st.lost}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("equals", "Draws", "${st.draws}", Modifier.weight(1f))
                StatTile("percent", "Win rate", st.rate, Modifier.weight(1f))
                StatTile("swap", "Moves", "${st.moves}", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(14.dp))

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

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(
                "Copy AI token",
                onClick = {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("akrplay token", Store.token))
                    android.widget.Toast.makeText(ctx, "Token copied", android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                filled = false,
            )
            val red = Color(0xFFFF5470)
            val outShape = RoundedCornerShape(16.dp)
            Row(
                Modifier
                    .weight(1f)
                    .clip(outShape)
                    .background(red.copy(alpha = 0.12f))
                    .border(1.dp, red.copy(alpha = 0.4f), outShape)
                    .noRipple(onDisconnect)
                    .padding(horizontal = 20.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AkIcon("logout", red, 20.dp, stroke = 2.2f)
                Spacer(Modifier.width(8.dp))
                Text("Sign out", color = red, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        Text(
            "AKR Play 1.1",
            color = pal.dim,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 22.dp, bottom = 130.dp),
        )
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
