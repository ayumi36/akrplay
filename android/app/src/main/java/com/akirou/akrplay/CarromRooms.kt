package com.akirou.akrplay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CarromGamesScreen(
    games: List<GameSummary>?,
    feedError: String?,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onLocal: (vsBot: Boolean) -> Unit,
) {
    val pal = LocalPal.current
    var createError by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val error = createError ?: feedError
    val list = games?.filter { it.kind == "carrom" }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("\u2039", color = pal.fg, fontSize = 34.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 14.dp))
                Text("Carrom", color = pal.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (list == null) Text(error ?: "Loading\u2026", color = pal.dim, modifier = Modifier.align(Alignment.Center))
                else if (list.isEmpty()) Text("No rooms yet. Tap + to make one.", color = pal.dim, modifier = Modifier.align(Alignment.Center))
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 124.dp)) {
                    items(list, key = { it.id }) { g -> GameCard(g) { onOpen(g.id) } }
                }
            }
            if (list != null && error != null) Text(error, color = pal.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        PlusFab(onClick = { createError = null; showNew = true }, modifier = Modifier.align(Alignment.BottomEnd), enabled = !busy)
    }

    if (showNew) {
        var mode by remember { mutableStateOf("ai") }
        var ai by remember { mutableStateOf("claude") }
        var name by remember { mutableStateOf("") }
        AppDialog(
            onDismissRequest = { showNew = false },
            containerColor = pal.bg,
            title = { Text("New room", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("AI room", mode == "ai") { mode = "ai" }
                        Chip("Bot", mode == "bot") { mode = "bot" }
                        Chip("2 Players", mode == "two") { mode = "two" }
                    }
                    if (mode == "ai") {
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ai.all.forEach { k -> OpponentChip(k, ai == k, Modifier.weight(1f)) { ai = k } }
                        }
                        Spacer(Modifier.height(16.dp))
                        Field(name, { name = it }, "Room name (optional)", Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                AppButton("Start", onClick = {
                    showNew = false
                    if (mode != "ai") onLocal(mode == "bot")
                    else scope.launch {
                        busy = true
                        try {
                            val label = Ai.label(ai)
                            val v = Api.create("w", name.trim().ifBlank { "Carrom vs $label" }, ai = label, kind = "carrom")
                            Store.setAi(v.id, ai)
                            val t = Api.token(v.id, "", label)
                            Store.setGameToken(t.game.id, t.side, t.token)
                            onOpen(v.id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            createError = e.message ?: "Could not create the room"
                        }
                        busy = false
                    }
                })
            },
            dismissButton = { DialogCancel({ showNew = false }) },
        )
    }
}
