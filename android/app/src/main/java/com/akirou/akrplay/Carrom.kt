package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Offline Carrom on a 1000 x 1000 board. Player 0 = white (bottom), player 1 = black (top).
private const val COIN = 26f
private const val STRIKER = 34f
private const val POCKET = 48f
private const val MAX_V = 3400f
private val pockets = listOf(Offset(48f, 48f), Offset(952f, 48f), Offset(48f, 952f), Offset(952f, 952f))

private class Disc(var x: Float, var y: Float, val r: Float, val kind: Int) { // 0 white, 1 black, 2 queen, 3 striker
    var vx = 0f
    var vy = 0f
    var on = true
    val mass = if (kind == 3) 2.6f else 1f
}

private class Carrom {
    val coins = mutableListOf<Disc>()
    val striker = Disc(500f, 830f, STRIKER, 3)
    var turn by mutableStateOf(0)
    var moving by mutableStateOf(false)
    var winner by mutableStateOf<Int?>(null)
    var frame by mutableStateOf(0)
    var shots by mutableStateOf(0)
    var aim by mutableStateOf(Offset.Zero) // shot velocity while dragging
    var note by mutableStateOf("Drag back to aim, release to shoot")
    private var covered = false
    private var pending: Int? = null
    private val sunk = mutableListOf<Disc>()
    private var foul = false

    var me by mutableStateOf(0) // the person's colour in an AI game
    var seen by mutableStateOf(-1) // server moves already shown
    private var target: String? = null // server board to snap to after a replay

    fun load(fen: String) {
        val s = org.json.JSONObject(fen)
        val c = s.getJSONArray("c")
        coins.forEachIndexed { i, d ->
            val a = c.getJSONArray(i)
            d.x = a.getDouble(0).toFloat(); d.y = a.getDouble(1).toFloat()
            d.on = d.x >= 0; d.vx = 0f; d.vy = 0f
        }
        moving = false
        turn = s.getInt("t")
        striker.on = true
        place(500f)
    }

    // Shows a server move: replays "x angle power", then snaps to the server's board.
    fun apply(v: GameView) {
        me = if (v.human == "w") 0 else 1
        val n = v.moves.size
        if (n > seen) {
            val p = v.lastUci?.split(" ")?.mapNotNull { it.toFloatOrNull() }
            if (seen >= 0 && n == seen + 1 && p?.size == 3) {
                place(p[0])
                val a = Math.toRadians(p[1].toDouble())
                sunk.clear(); foul = false; target = v.fen
                striker.vx = p[2] * 34 * cos(a).toFloat(); striker.vy = -p[2] * 34 * sin(a).toFloat()
                moving = true
            } else load(v.fen)
            seen = n
        }
        if (v.over) winner = if (v.result == "1-0") 0 else 1
    }

    init {
        coins += Disc(500f, 500f, COIN, 2)
        for (i in 0 until 6) coins += ring(52.5f, i * 60.0, i % 2)
        for (i in 0 until 12) coins += ring(105f, i * 30.0, (i + 1) % 2)
    }

    private fun ring(d: Float, deg: Double, kind: Int) =
        Disc(500f + d * cos(Math.toRadians(deg)).toFloat(), 500f + d * sin(Math.toRadians(deg)).toFloat(), COIN, kind)

    val baseY get() = if (turn == 0) 830f else 170f
    fun left(kind: Int) = coins.count { it.on && it.kind == kind }

    fun place(x: Float) {
        if (moving) return
        striker.x = x.coerceIn(220f, 780f)
        striker.y = baseY
        frame++
    }

    fun blocked() = coins.any { it.on && hypot(it.x - striker.x, it.y - striker.y) < it.r + STRIKER }

    fun shoot(v: Offset) {
        if (moving || winner != null || v.getDistance() < 150f) return
        if (blocked()) { note = "Striker is touching a coin, move it"; return }
        sunk.clear(); foul = false
        striker.vx = v.x; striker.vy = v.y
        moving = true
    }

    fun step(dt: Float) {
        val h = dt / 10
        val all = coins + striker
        repeat(10) {
            for (d in all) {
                if (!d.on) continue
                val s = hypot(d.vx, d.vy)
                if (s > 0f) {
                    val k = (s - (850f + s * 0.35f) * h).coerceAtLeast(0f) / s
                    d.vx *= k; d.vy *= k
                    d.x += d.vx * h; d.y += d.vy * h
                }
                if (d.x < d.r || d.x > 1000 - d.r) { d.x = d.x.coerceIn(d.r, 1000 - d.r); d.vx *= -0.75f }
                if (d.y < d.r || d.y > 1000 - d.r) { d.y = d.y.coerceIn(d.r, 1000 - d.r); d.vy *= -0.75f }
                if (pockets.any { hypot(it.x - d.x, it.y - d.y) < POCKET }) {
                    d.on = false; d.vx = 0f; d.vy = 0f
                    if (d === striker) foul = true else sunk += d
                }
            }
            for (i in all.indices) for (j in i + 1 until all.size) collide(all[i], all[j])
        }
        frame++
        if (all.none { it.on && hypot(it.vx, it.vy) > 4f }) finish()
    }

    private fun collide(a: Disc, b: Disc) {
        if (!a.on || !b.on) return
        val dx = b.x - a.x
        val dy = b.y - a.y
        val d = hypot(dx, dy)
        val gap = a.r + b.r - d
        if (gap <= 0f || d == 0f) return
        val nx = dx / d
        val ny = dy / d
        val total = a.mass + b.mass
        a.x -= nx * gap * b.mass / total; a.y -= ny * gap * b.mass / total
        b.x += nx * gap * a.mass / total; b.y += ny * gap * a.mass / total
        val rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
        if (rel >= 0f) return
        val j = -1.92f * rel / (1 / a.mass + 1 / b.mass)
        a.vx -= j / a.mass * nx; a.vy -= j / a.mass * ny
        b.vx += j / b.mass * nx; b.vy += j / b.mass * ny
    }

    // Puts a pocketed coin back on the nearest free spot around the centre.
    private fun putBack(c: Disc?) {
        if (c == null) return
        var n = 0
        do {
            val d = (n / 12) * 55f
            val a = n * Math.PI / 6
            c.x = 500f + d * cos(a).toFloat(); c.y = 500f + d * sin(a).toFloat()
            n++
        } while (n < 120 && coins.any { it !== c && it.on && hypot(it.x - c.x, it.y - c.y) < COIN * 2 })
        c.on = true
    }

    private fun finish() {
        moving = false
        (coins + striker).forEach { it.vx = 0f; it.vy = 0f }
        target?.let { target = null; load(it); shots++; return }
        val p = turn
        val queen = coins.first { it.kind == 2 }
        val own = sunk.count { it.kind == p }
        val gotQueen = queen in sunk
        var again = false
        if (foul) {
            sunk.filter { it.kind == p }.forEach { putBack(it) }
            putBack(coins.firstOrNull { !it.on && it.kind == p })
            if (gotQueen || pending == p) { putBack(queen); pending = null }
            note = "Foul! Striker pocketed"
        } else {
            if (gotQueen) pending = p
            if (pending == p && own > 0) { covered = true; pending = null; note = "Queen covered!" }
            else if (pending == p && gotQueen) note = "Cover the Queen"
            else if (pending == p) { putBack(queen); pending = null; note = "Queen not covered, it's back" }
            else note = ""
            again = own > 0 || gotQueen
            // The last coin of a colour can't go before the Queen is covered.
            for (k in 0..1) if (left(k) == 0 && !covered) {
                putBack(coins.first { !it.on && it.kind == k })
                note = "Cover the Queen first"
            }
            winner = if (left(p) == 0) p else if (left(1 - p) == 0) 1 - p else null
        }
        if (!again) turn = 1 - p
        striker.on = true
        place(500f)
        // Slide to a free spot if a coin sits on the middle of the baseline.
        var x = 220f
        while (blocked() && x <= 780f) { place(x); x += 20f }
        shots++
    }

    // Bot: try every coin/pocket pair from several striker spots, keep the straightest clear line.
    fun botShot(): Pair<Float, Offset> {
        var best = -1e9f
        var bx = 500f
        var bv = Offset(0f, 2000f)
        val targets = coins.filter { it.on && (it.kind == turn || it.kind == 2) }
        for (c in targets) for (p in pockets) for (i in 0..14) {
            val sx = 220f + i * 40f
            val toP = Offset(p.x - c.x, p.y - c.y)
            val u = toP / toP.getDistance()
            val from = Offset(sx, baseY)
            val ghost = Offset(c.x, c.y) - u * (COIN + STRIKER)
            val toG = ghost - from
            val len = toG.getDistance()
            if (coins.any { it.on && hypot(it.x - sx, it.y - baseY) < COIN + STRIKER }) continue
            val cut = (toG.x * u.x + toG.y * u.y) / len
            if (cut < 0.35f) continue
            val hits = coins.count { it !== c && it.on && (near(it, from, ghost, STRIKER) || near(it, Offset(c.x, c.y), p, COIN)) }
            val score = cut * 1000 - (len + toP.getDistance()) * 0.4f - hits * 600
            if (score > best) {
                best = score
                bx = sx
                val power = min(MAX_V, sqrt((len + toP.getDistance() / (cut * cut)) * 2600f) + 500f)
                bv = toG / len * power
            }
        }
        if (best == -1e9f) targets.firstOrNull()?.let {
            val t = Offset(it.x - bx, it.y - baseY)
            bv = t / t.getDistance() * 2600f
        }
        val wobble = Random.nextFloat() * 0.05f - 0.025f // a little human error
        return bx to Offset(bv.x * cos(wobble) - bv.y * sin(wobble), bv.x * sin(wobble) + bv.y * cos(wobble))
    }

    private fun near(c: Disc, a: Offset, b: Offset, r: Float): Boolean {
        val ab = b - a
        val t = (((c.x - a.x) * ab.x + (c.y - a.y) * ab.y) / (ab.x * ab.x + ab.y * ab.y)).coerceIn(0f, 1f)
        return hypot(a.x + ab.x * t - c.x, a.y + ab.y * t - c.y) < r + c.r - 3f
    }
}

private fun DrawScope.disc(d: Disc, k: Float) {
    val o = Offset(d.x * k, d.y * k)
    val r = d.r * k
    val (light, dark) = when (d.kind) {
        0 -> Color(0xFFFFF8E6) to Color(0xFFD9C193)
        1 -> Color(0xFF5A504A) to Color(0xFF15110F)
        2 -> Color(0xFFFF6B81) to Color(0xFFA5142F)
        else -> Color(0xFFFFFFFF) to Color(0xFFBFC6F5)
    }
    drawCircle(Color(0x55000000), r, o + Offset(r * 0.08f, r * 0.2f))
    drawCircle(Brush.radialGradient(listOf(light, dark), o - Offset(r * 0.35f, r * 0.4f), r * 1.7f), r, o)
    drawCircle(dark, r, o, style = Stroke(r * 0.1f))
    if (d.kind == 3) {
        drawCircle(Color(0xFF6C5CE7), r * 0.72f, o, style = Stroke(r * 0.16f))
        drawCircle(Color(0xFFD13B54), r * 0.28f, o)
        for (i in 0 until 8) {
            val a = i * Math.PI / 4
            val v = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color(0xFF6C5CE7), o + v * (r * 0.36f), o + v * (r * 0.58f), r * 0.08f)
        }
    } else {
        drawCircle(light.copy(alpha = 0.7f), r * 0.66f, o, style = Stroke(r * 0.08f))
        drawCircle(light.copy(alpha = 0.45f), r * 0.34f, o, style = Stroke(r * 0.07f))
    }
}

private fun DrawScope.board(k: Float) {
    val teal = Color(0xFF86BDAE)
    val green = Color(0xFF5FA27F)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFEEC48A), Color(0xFFF7D7A2), Color(0xFFE9BC7E))), cornerRadius = CornerRadius(POCKET * k))
    for (i in 1..24) drawLine(Color(0x12A86A2C), Offset(0f, i * 40 * k), Offset(size.width, (i * 40 + if (i % 2 == 0) 9 else -7) * k), (2 + i % 4) * k)
    pockets.forEach { drawCircle(Brush.radialGradient(listOf(Color(0xFF3A3A3A), Color(0xFF050505)), it * k, POCKET * k), POCKET * k, it * k) }
    // Four separate baseline lanes with a gap at every corner.
    for (side in 0 until 4) rotate(side * 90f, center) {
        val top = Offset(218 * k, 798 * k)
        val lane = Size(564 * k, 64 * k)
        drawRoundRect(Color(0x45FFF4DC), top, lane, CornerRadius(32 * k))
        drawRoundRect(teal, top, lane, CornerRadius(32 * k), style = Stroke(5 * k))
        drawLine(Color(0x55A07848), Offset(310 * k, 830 * k), Offset(690 * k, 830 * k), 2 * k)
        for (x in listOf(310f, 690f)) drawCircle(Color(0x88A07848), 7 * k, Offset(x * k, 830 * k))
        for (x in listOf(250f, 750f)) {
            drawCircle(green, 24 * k, Offset(x * k, 830 * k))
            drawCircle(teal, 32 * k, Offset(x * k, 830 * k), style = Stroke(5 * k))
        }
        drawLine(teal, Offset(115 * k, 885 * k), Offset(305 * k, 695 * k), 4 * k)
        drawCircle(teal, 8 * k, Offset(115 * k, 885 * k))
        drawCircle(teal, 8 * k, Offset(305 * k, 695 * k))
    }
    drawCircle(teal, 172 * k, center, style = Stroke(3 * k))
    drawCircle(teal, 36 * k, center, style = Stroke(5 * k))
    for (i in 0 until 8) rotate(i * 45f, center) {
        fun petal(from: Float, tip: Float, w: Float) = Path().apply {
            moveTo(center.x, center.y - from * k)
            quadraticBezierTo(center.x + w * k, center.y - (from + tip) / 2 * k, center.x, center.y - tip * k)
            quadraticBezierTo(center.x - w * k, center.y - (from + tip) / 2 * k, center.x, center.y - from * k)
        }
        drawPath(petal(36f, 137f, 56f), teal, style = Stroke(5 * k))
        drawPath(petal(52f, 108f, 24f), teal, style = Stroke(3 * k))
    }
}

// Teal rim with gold corners and side strips. Its corners curve around the pockets.
private fun Modifier.carromFrame(): Modifier = drawBehind {
    val b = 14.dp.toPx()
    val r = POCKET * (size.width - 2 * b) / 1000f + b
    val gold = Color(0xFFFFC928)
    drawRoundRect(Color(0x55000000), Offset(0f, 7.dp.toPx()), size, CornerRadius(r))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3F928C), Color(0xFF1C5955))), cornerRadius = CornerRadius(r))
    val arm = r * 1.9f
    for (x in listOf(0f, size.width - arm)) for (y in listOf(0f, size.height - arm)) {
        clipRect(x, y, x + arm, y + arm) { drawRoundRect(gold, cornerRadius = CornerRadius(r)) }
    }
    val len = size.height * 0.26f
    for (x in listOf(2.dp.toPx(), size.width - 7.dp.toPx())) drawRoundRect(gold, Offset(x, (size.height - len) / 2), Size(5.dp.toPx(), len), CornerRadius(3.dp.toPx()))
}

@Composable
fun CarromScreen(onBack: () -> Unit, openId: String? = null) {
    val pal = LocalPal.current
    var vsBot by remember { mutableStateOf(true) }
    var round by remember { mutableStateOf(0) }
    var online by remember { mutableStateOf(openId) }
    var pick by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var aiName by remember { mutableStateOf("AI") }
    val g = remember(round, vsBot, online) { Carrom() }
    val botTurn = if (online != null) busy || g.seen < 0 || g.turn != g.me else vsBot && g.turn == 1
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(g) {
        val id = online ?: return@LaunchedEffect
        var ver = 0
        while (g.winner == null) {
            try {
                val v = Api.state(id, ver, 20)
                while (g.moving || busy) delay(100)
                ver = v.ver
                aiName = v.ai
                g.apply(v)
                delay(300)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                g.note = e.message ?: "No connection"
                delay(4000)
            }
        }
    }

    // Runs a server call and keeps the error on screen if it fails.
    fun server(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                g.note = e.message ?: "Something went wrong"
            }
            busy = false
        }
    }

    fun send(v: Offset) {
        val id = online ?: return
        if (v.getDistance() < 170f) return
        if (g.blocked()) { g.note = "Striker is touching a coin, move it"; return }
        val deg = Math.toDegrees(kotlin.math.atan2(-v.y, v.x).toDouble())
        val shot = String.format(java.util.Locale.US, "%.0f %.1f %.1f", g.striker.x, deg, v.getDistance() / 34f)
        server { g.apply(Api.move(id, shot)) }
    }

    // The AI joins with this message: it needs the game id and its own token.
    fun invite() {
        val id = online ?: return
        server {
            val side = if (g.me == 0) "b" else "w"
            var token = Store.gameToken(id, side)
            if (token.isBlank()) {
                token = Api.token(id, "", aiName).token
                Store.setGameToken(id, side, token)
            }
            val text = "Play carrom with me on AKR MANAGER. Game id: $id, token: $token. Use game_state with wait_seconds=20 and game_move until the game ends."
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("invite", text))
            g.note = "Invite copied, paste it to $aiName"
        }
    }

    if (pick) {
        var ai by remember { mutableStateOf("claude") }
        AppDialog(
            onDismissRequest = { pick = false },
            containerColor = pal.bg,
            title = { Text("Play an AI", color = pal.fg, fontWeight = FontWeight.Bold) },
            text = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ai.all.forEach { k -> OpponentChip(k, ai == k, Modifier.weight(1f)) { ai = k } }
                }
            },
            confirmButton = {
                AppButton("Start", onClick = {
                    pick = false
                    server {
                        val label = Ai.label(ai)
                        val v = Api.create("w", "Carrom vs $label", ai = label, kind = "carrom")
                        Store.setAi(v.id, ai)
                        val t = Api.token(v.id, "", label)
                        Store.setGameToken(t.game.id, t.side, t.token)
                        aiName = label
                        online = v.id
                    }
                })
            },
            dismissButton = { DialogCancel({ pick = false }) },
        )
    }

    LaunchedEffect(g, g.moving) {
        var last = withFrameNanos { it }
        while (g.moving) withFrameNanos {
            g.step(((it - last) / 1e9f).coerceAtMost(0.033f))
            last = it
        }
    }
    LaunchedEffect(g, g.shots) {
        if (online == null && vsBot && g.turn == 1 && g.winner == null) {
            delay(700)
            val (x, v) = g.botShot()
            g.place(x)
            delay(500)
            g.shoot(v)
        }
    }

    var menu by remember { mutableStateOf(false) }
    val look = rememberGameLook()
    GameSystemBars()
    CompositionLocalProvider(LocalPal provides look.pal, LocalGlow provides look.glow) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize().gameBackdrop(look).systemBarsPadding().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val f = g.frame
        val mine = if (online != null) g.me else 0
        val meName = if (online == null && !vsBot) "White" else Store.playerName.ifBlank { "You" }
        val oppName = if (online != null) aiName else if (vsBot) "Bot" else "Black"
        val names = if (mine == 0) listOf(meName, oppName) else listOf(oppName, meName)
        fun side(c: Int) = (if (c == 0) "White " else "Black ") + if (f >= 0) g.left(c) else 0
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
            PlayerCard(isAi = false, ai = "claude", name = meName, white = mine == 0, active = g.turn == mine, thinking = false, pulse = 1f, label = side(mine))
            Text("Carrom", color = pal.fg, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f).padding(top = 24.dp))
            PlayerCard(isAi = online != null, ai = aiKeyOf(aiName), name = oppName, white = mine == 1, active = g.turn != mine, thinking = false, pulse = 1f, other = online == null, label = side(1 - mine))
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.widerBy(12.dp).fillMaxWidth().boardGlow(glowTone(look.deep)).carromFrame().padding(14.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(g, botTurn) {
                if (botTurn) return@pointerInput
                var drag = Offset.Zero
                detectDragGestures(
                    onDragStart = { drag = Offset.Zero },
                    onDragEnd = { if (online == null) g.shoot(g.aim) else send(g.aim); g.aim = Offset.Zero },
                    onDragCancel = { g.aim = Offset.Zero },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                    // Pull back: the shot goes opposite to the drag. A third of the board is full power.
                    val len = drag.getDistance()
                    if (len > 0f && !g.moving) g.aim = drag / len * -(min(len / (size.width / 3f), 1f) * MAX_V)
                }
            },
        ) {
            val k = size.width / 1000f
            if (g.frame >= 0) {
                board(k)
                g.coins.forEach { if (it.on) disc(it, k) }
                if (g.striker.on) disc(g.striker, k)
                if (g.aim != Offset.Zero) {
                    val from = Offset(g.striker.x, g.striker.y) * k
                    val end = from + g.aim * (0.12f * k)
                    val power = g.aim.getDistance() / MAX_V
                    drawLine(Color.White, from, end, 6 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18 * k, 14 * k)))
                    drawCircle(Color.White, 10 * k, end)
                    drawCircle(Color(0xFF6C5CE7), (STRIKER + 10 + 40 * power) * k, from, style = Stroke(5 * k))
                }
            }
        }
        }
        Spacer(Modifier.height(18.dp))
        val w = g.winner
        StatusPill(
            if (w != null) "${names[w]} won!" else g.note.ifBlank { if (g.turn == mine) "Your move" else "$oppName's move" },
            active = w == null && !botTurn,
        )
        Spacer(Modifier.weight(1f))
        // Striker pill: drag or tap to slide the striker along the baseline.
        Canvas(
            Modifier.fillMaxWidth(0.66f).height(40.dp).pointerInput(g, botTurn) {
                if (botTurn) return@pointerInput
                fun move(x: Float) {
                    val r = size.height / 2f
                    if (g.winner == null) g.place(220f + ((x - r) / (size.width - 2 * r)) * 560f)
                }
                awaitEachGesture {
                    var c = awaitFirstDown()
                    do {
                        move(c.position.x)
                        c.consume()
                        c = awaitPointerEvent().changes.first()
                    } while (c.pressed)
                }
            },
        ) {
            val r = size.height / 2f
            val round = CornerRadius(r)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFD9A462), Color(0xFFF0C788))), cornerRadius = round)
            drawRoundRect(Color(0xFF1C5955), cornerRadius = round, style = Stroke(5.dp.toPx()))
            // While a shot is rolling the striker is anywhere on the board, so rest the handle in the middle.
            val at = if (g.frame >= 0 && !g.moving) g.striker.x.coerceIn(220f, 780f) else 500f
            val x = r + (at - 220f) / 560f * (size.width - 2 * r)
            translate(x, r) { disc(Disc(0f, 0f, r * 0.95f, 3), 1f) }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton("\u2190", pal.fg, onBack)
            Box {
                RoundButton("\u22EF", pal.fg) { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Play an AI") }, { menu = false; pick = true })
                    if (online != null) DropdownMenuItem({ Text("Copy invite") }, { menu = false; invite() })
                    DropdownMenuItem({ Text(if (vsBot) "2 Players" else "vs Bot") }, { menu = false; online = null; vsBot = !vsBot })
                    DropdownMenuItem({ Text("New game") }, { menu = false; online = null; round++ })
                }
            }
        }
    }
    }
}

@Composable
private fun RoundButton(icon: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(26.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(icon, color = color, fontSize = 22.sp) }
}

// Games tab card. Tapping it opens Carrom.
@Composable
fun CarromHeroCard(onClick: () -> Unit) {
    val ink = Color(0xFF06403F)
    val teal = Color(0xFF0E9C97)
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(1.78f).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF2FFFD), Color(0xFFBFF0EA), Color(0xFF3FC3BB))))
            .clickable(onClick = onClick),
    ) {
        val u = maxWidth / 360f
        val dens = androidx.compose.ui.platform.LocalDensity.current
        fun t(n: Float) = with(dens) { (u * n).toSp() }
        Canvas(Modifier.align(Alignment.CenterEnd).padding(end = u * 14f).size(u * 142f).rotate(5f)) {
            val k = size.width / 1000f
            drawRoundRect(ink, Offset(-40 * k, -40 * k), Size(1080 * k, 1080 * k), CornerRadius(70 * k))
            board(k)
            disc(Disc(500f, 500f, 55f, 2), k)
            disc(Disc(400f, 450f, 55f, 0), k)
            disc(Disc(605f, 545f, 55f, 1), k)
            disc(Disc(500f, 830f, 65f, 3), k)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = u * 22f).width(u * 170f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Carrom", color = ink, fontSize = t(44f), fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
            Text("Classic Board Game", color = ink, fontSize = t(12f), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(u * 8f))
            Text("Aim \u00B7 Strike \u00B7 Pocket", color = teal, fontSize = t(11f))
            Spacer(Modifier.height(u * 12f))
            Text(
                "\u25B6  Play Now", color = Color.White, fontSize = t(13f), fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(u * 20f)).background(teal).padding(horizontal = u * 22f, vertical = u * 8f),
            )
        }
    }
}
