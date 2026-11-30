package com.akirou.akrplay

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun ago(ms: Long): String {
    if (ms <= 0L) return ""
    val d = (System.currentTimeMillis() - ms) / 1000
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60}m ago"
        d < 86400 -> "${d / 3600}h ago"
        else -> "${d / 86400}d ago"
    }
}

@Composable
fun Pill(text: String, filled: Boolean, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(
        modifier
            .clip(CircleShape)
            .background(if (filled) Lavender else pal.line)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text,
            color = if (filled) Color.Black else pal.fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GameCard(g: GameSummary, onClick: () -> Unit) {
    if (g.mode == "ava") {
        AvaCard(g, onClick)
        return
    }
    val pal = LocalPal.current
    val ai = Store.aiFor(g.id)
    val aiName = Ai.label(ai)
    val me = Store.playerName.ifBlank { "You" }
    val mine = !g.over && g.turn == g.human
    val humanWhite = g.human == "w"
    val status = when {
        g.over -> resultLabel(g.result, g.human, g.reason, aiName)
        mine -> "Your move"
        else -> "$aiName's move"
    }
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.soft)
            .border(1.dp, if (mine) Lavender.copy(alpha = 0.7f) else pal.line, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Text(g.name, color = pal.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerRow(false, ai, me, humanWhite, Modifier.weight(1f), avatar = 44.dp)
            Text("vs", color = pal.dim, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp))
            PlayerRow(true, ai, aiName, !humanWhite, Modifier.weight(1f), avatar = 44.dp)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(status, filled = mine, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(10.dp))
            val meta = listOf("${g.n} moves", ago(g.u)).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
            Text(meta, color = pal.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Ai.all.forEach { AiAvatar(it, 52.dp) }
        }
        Spacer(Modifier.height(18.dp))
        Text("No games yet", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("Tap + to start a match.", color = pal.dim, fontSize = 15.sp)
    }
}

@Composable
fun OpponentChip(ai: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Lavender else pal.soft)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AiAvatar(ai, 22.dp)
        Spacer(Modifier.width(6.dp))
        Text(Ai.label(ai), color = if (on) Color.Black else pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun NewGameDialog(onDismiss: () -> Unit, onCreate: (String, String, String, Boolean, String, String) -> Unit) {
    val pal = LocalPal.current
    var side by remember { mutableStateOf("w") }
    var ai by remember { mutableStateOf("claude") }
    var name by remember { mutableStateOf("") }
    var ava by remember { mutableStateOf(false) }
    var wAi by remember { mutableStateOf("claude") }
    var bAi by remember { mutableStateOf("gpt") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.bg,
        title = { Text("New chess game", color = pal.fg, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("You vs AI", !ava) { ava = false }
                    Chip("AI vs AI", ava) { ava = true }
                }
                Spacer(Modifier.height(16.dp))
                Text(if (ava) "White" else "Opponent", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ai.all.forEach { k ->
                        OpponentChip(k, (if (ava) wAi else ai) == k, Modifier.weight(1f)) { if (ava) wAi = k else ai = k }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (ava) {
                    Text("Black", color = pal.dim, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ai.all.forEach { k ->
                            OpponentChip(k, bAi == k, Modifier.weight(1f)) { bAi = k }
                        }
                    }
                } else {
                Text("You play", color = pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("White", side == "w") { side = "w" }
                    Chip("Black", side == "b") { side = "b" }
                    Chip("Random", side == "r") { side = "r" }
                }
                }
                Spacer(Modifier.height(16.dp))
                Field(name, { name = it }, "Name (optional)", Modifier.fillMaxWidth())
            }
        },
        confirmButton = { AppButton("Start", onClick = { onCreate(side, name.trim(), ai, ava, wAi, bAi) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = pal.dim) } },
    )
}

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onSettings: () -> Unit, onExpired: () -> Unit) {
    val pal = LocalPal.current
    var games by remember { mutableStateOf<List<GameSummary>?>(Api.cachedList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        try {
            games = Api.list()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code == 401) onExpired() else error = e.message
        } catch (e: Exception) {
            error = "No connection"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            refresh()
            delay(5000)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("AkrPlay", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(pal.soft).clickable(onClick = onSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    GearIcon(pal.fg, 24.dp)
                }
            }
            val list = games
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (list != null && list.isEmpty()) EmptyState(Modifier.align(Alignment.Center))
                if (list != null) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 104.dp),
                    ) {
                        items(list, key = { it.id }) { g -> GameCard(g) { onOpen(g.id) } }
                    }
                }
                if (list == null && error != null) Text(error ?: "", color = pal.dim, modifier = Modifier.align(Alignment.Center))
                if (list == null && error == null) Text("Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.Center))
            }
            if (list != null && error != null) Text(error ?: "", color = pal.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }

        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 22.dp)
                .size(62.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Lavender)
                .clickable { showNew = true },
            contentAlignment = Alignment.Center,
        ) {
            PlusIcon(Color.Black, 26.dp)
        }
    }

    if (showNew) {
        NewGameDialog(
            onDismiss = { showNew = false },
            onCreate = { side, name, ai, ava, wAi, bAi ->
                showNew = false
                scope.launch {
                    try {
                        val g = Api.create(
                            side,
                            name.ifBlank { if (ava) "${Ai.label(wAi)} vs ${Ai.label(bAi)}" else "Chess vs ${Ai.label(ai)}" },
                            if (ava) "ava" else "",
                            Ai.label(wAi),
                            Ai.label(bAi),
                        )
                        Store.setAi(g.id, if (ava) wAi else ai)
                        onOpen(g.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "Could not create the game"
                    }
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val pal = LocalPal.current
    Text(text, color = pal.dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 26.dp, bottom = 10.dp))
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onDisconnect: () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "\u2039",
                color = pal.fg,
                fontSize = 34.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp),
            )
            Text("Settings", color = pal.fg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        SectionLabel("Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, label) ->
                Chip(label, Store.themeMode == k) { Store.changeTheme(k) }
            }
        }

        SectionLabel("Accent")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentOpts.forEach { a ->
                val sel = Store.accent == a.key
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { Store.changeAccent(a.key) }
                        .then(if (sel) Modifier.border(2.5.dp, pal.fg, CircleShape) else Modifier)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(a.color),
                )
            }
        }

        SectionLabel("Sound")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("On", Store.sound) { Store.changeSound(true) }
            Chip("Off", !Store.sound) { Store.changeSound(false) }
        }

        SectionLabel("Your photo")
        val ctx = LocalContext.current
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) Store.changeDp(ctx, uri)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            HumanAvatar(Store.playerName, 64.dp)
            Spacer(Modifier.width(14.dp))
            Chip("Change photo", false) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (Store.hasDp()) {
                Spacer(Modifier.width(8.dp))
                Chip("Remove", false) { Store.removeDp() }
            }
        }

        SectionLabel("Your name")
        Field(Store.playerName, { Store.changeName(it.take(20)) }, "You", Modifier.fillMaxWidth())

        SectionLabel("Your AI")
        Text("Give this token to your AI (Claude) so it can play your games.", color = pal.dim, fontSize = 13.sp)
        AppButton(
            "Copy token for my AI",
            onClick = {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("akrplay token", Store.token))
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            filled = false,
        )

        SectionLabel("Account")
        AppButton("Sign out", onClick = onDisconnect, modifier = Modifier.fillMaxWidth(), filled = false)

        Text(
            "AkrPlay 1.1",
            color = pal.dim,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 28.dp),
        )
    }
}
