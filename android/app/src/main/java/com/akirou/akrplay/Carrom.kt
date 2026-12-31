package com.akirou.akrplay

import androidx.compose.foundation.Canvas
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
import kotlinx.coroutines.delay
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
    val fill = when (d.kind) {
        0 -> Color(0xFFF6EBD0)
        1 -> Color(0xFF2B2622)
        2 -> Color(0xFFD13B54)
        else -> Color(0xFF7C6CF0)
    }
    drawCircle(Color(0x44000000), d.r * k, o + Offset(0f, 4 * k))
    drawCircle(fill, d.r * k, o)
    drawCircle(Color(0x55888888), d.r * k * 0.6f, o, style = Stroke(3 * k))
}

private fun DrawScope.board(k: Float) {
    val line = Color(0xFF8A5A33)
    drawRoundRect(Color(0xFFEBC89A), size = size, cornerRadius = CornerRadius(28 * k))
    pockets.forEach { drawCircle(Color(0xFF241A14), POCKET * k, it * k) }
    drawCircle(line, 140 * k, center, style = Stroke(3 * k))
    drawCircle(Color(0x66D13B54), COIN * k, center)
    for (y in listOf(170f, 830f)) {
        drawRoundRect(line, Offset(180 * k, (y - 34) * k), Size(640 * k, 68 * k), CornerRadius(34 * k), style = Stroke(3 * k))
    }
    for (x in listOf(170f, 830f)) {
        drawRoundRect(line, Offset((x - 34) * k, 180 * k), Size(68 * k, 640 * k), CornerRadius(34 * k), style = Stroke(3 * k))
    }
}

@Composable
fun CarromScreen(onBack: () -> Unit) {
    val pal = LocalPal.current
    var vsBot by remember { mutableStateOf(true) }
    var round by remember { mutableStateOf(0) }
    val g = remember(round, vsBot) { Carrom() }
    val botTurn = vsBot && g.turn == 1

    LaunchedEffect(g, g.moving) {
        var last = withFrameNanos { it }
        while (g.moving) withFrameNanos {
            g.step(((it - last) / 1e9f).coerceAtMost(0.033f))
            last = it
        }
    }
    LaunchedEffect(g, g.shots) {
        if (vsBot && g.turn == 1 && g.winner == null) {
            delay(700)
            val (x, v) = g.botShot()
            g.place(x)
            delay(500)
            g.shoot(v)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back", color = pal.fg) }
            Text("Carrom", color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { vsBot = !vsBot }) { Text(if (vsBot) "vs Bot" else "2 Players", color = pal.fg) }
            TextButton(onClick = { round++ }) { Text("New", color = pal.fg) }
        }
        Spacer(Modifier.weight(1f))
        val f = g.frame
        val top = if (vsBot) "Bot" else "Black"
        val bottom = if (vsBot) "You" else "White"
        Text(if (f >= 0) "$top (black): ${g.left(1)} left" else "", color = if (g.turn == 1) pal.fg else pal.dim)
        Canvas(
            Modifier.padding(vertical = 12.dp).fillMaxWidth().aspectRatio(1f).pointerInput(g, botTurn) {
                if (botTurn) return@pointerInput
                var drag = Offset.Zero
                detectDragGestures(
                    onDragStart = { drag = Offset.Zero },
                    onDragEnd = { g.shoot(g.aim); g.aim = Offset.Zero },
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
                    drawLine(Color(0xFF7C6CF0), from, from + g.aim * (0.12f * k), 6 * k)
                }
            }
        }
        Text("$bottom (white): ${g.left(0)} left", color = if (g.turn == 0) pal.fg else pal.dim)
        Slider(
            value = if (f >= 0) g.striker.x else 500f,
            onValueChange = { g.place(it) },
            valueRange = 220f..780f,
            enabled = !g.moving && !botTurn && g.winner == null,
        )
        val w = g.winner
        Text(
            if (w != null) "${if (w == 0) bottom else top} won!" else g.note,
            color = if (w != null) pal.fg else pal.dim,
            fontSize = if (w != null) 24.sp else 14.sp,
        )
        Spacer(Modifier.weight(1f))
    }
}

// Games tab card. Tapping it opens Carrom.
@Composable
fun CarromHeroCard(onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(96.dp)) {
            val k = size.width / 1000f
            board(k)
            disc(Disc(500f, 500f, 90f, 2), k)
            disc(Disc(360f, 400f, 90f, 0), k)
            disc(Disc(640f, 600f, 90f, 1), k)
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text("Carrom", color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("vs Bot or 2 players", color = pal.dim, fontSize = 14.sp)
        }
    }
}
