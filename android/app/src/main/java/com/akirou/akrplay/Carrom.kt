package com.akirou.akrplay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.geometry.lerp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Carrom on a 1000 x 1000 board. Player 0 = white (bottom), player 1 = black (top).
// The physics constants must stay the same as crMove() in the akrm worker.
private const val COIN = 26f
private const val STRIKER = 36f // about the size of the lane-end circle
private const val POCKET = 48f // the hole as drawn
private const val GRAB = 43f // a centre this close to the middle of the hole falls in
private const val HARD = 3200f // faster than this hits the back of the pocket and bounces out
private const val BACK = 0.45f // bounciness of that back wall
private const val MAX_V = 3740f
private const val H = 1f / 600f
private const val FRICTION = 600f
private const val DRAG = 0.45f
private const val RAIL = 0.78f
private const val COIN_E = 0.86f // bounciness, coin on coin
private const val STRIKER_E = 0.84f // bounciness, striker on coin
private const val GRIP = 0.06f // rubbing friction between touching discs
private const val STRIKER_KEEP = 0.82f // speed the striker keeps after a real hit
private const val COIN_KEEP = 0.78f // speed a coin keeps when the striker hits it
private const val TURN_MS = 30_000f
// Striker travel: centre of one end circle to the other.
private const val LANE_LO = 226f
private const val LANE_HI = 774f
private const val DROP_TIME = 1.6f // seconds a pocketed piece rests in the pocket
private const val SLIDE_TIME = 0.55f
private const val FLY_AT = 0.5f // when a pocketed piece leaves for its owner's count
private const val ARRIVE = 1.1f

// Where the two sliders and the board were last laid out on screen, so a new turn's striker can come from its slider.
private val sliderMid = floatArrayOf(Float.NaN, Float.NaN)
private var boardTop = 0f
private var boardWide = 0f

private class Disc(var x: Float, var y: Float, val r: Float, val kind: Int) { // 0 white, 1 black, 2 queen, 3 striker
    var popped = false // bounced out of a pocket and not clear of it yet
    var vx = 0f
    var vy = 0f
    var on = true
    var angle = 0f // degrees, for drawing only, the physics ignores spin
    var spin = 0f // degrees per second
    val mass = if (kind == 3) 2.3f else 1f

    // Drawing only: 0..1 is the way from [from] to the real spot, below 0 is still waiting.
    var slide = 1f
    var from = Offset.Zero
    fun shown(): Offset? {
        if (slide < 0f) return null
        val left = 1f - slide
        return lerp(from, Offset(x, y), 1f - left * left * left)
    }
}

// A piece sinking into a pocket.
private class Drop(val disc: Disc, val from: Offset, val to: Offset, val side: Int) {
    var age = 0f
}

private class Carrom {
    val coins = mutableListOf<Disc>()
    val striker = Disc(500f, 843f, STRIKER, 3)
    var turn by mutableStateOf(0)
    var moving by mutableStateOf(false)
    var winner by mutableStateOf<Int?>(null)
    var frame by mutableStateOf(0)
    var shots by mutableStateOf(0)
    var aim by mutableStateOf(Offset.Zero) // shot velocity while dragging
    var note by mutableStateOf("")
    var alertText by mutableStateOf("")
    var alerts by mutableStateOf(0)
    val drops = mutableListOf<Drop>()
    val trail = CarromTrail()
    // True while a finger holds the striker slider.
    var held by mutableStateOf(false)
    var queenBy by mutableStateOf<Int?>(null)
    private var covered = false
    private var pending by mutableStateOf<Int?>(null)
    private val sunk = mutableListOf<Disc>()
    private var foul = false
    private var acc = 0f
    private var tick = 0
    private var quiet = false // a copy the bot plays in its head: no sound, no turn changes

    var me by mutableStateOf(0) // the person's colour in an AI game
    var seen by mutableStateOf(-1) // server moves already shown
    private var target: String? = null // server board to snap to after a replay
    var ahead = false // my online shot is on screen but the server has not confirmed it
        private set
    private var lastFen: String? = null // last board the server sent

    private fun alert(text: String) { alertText = text; alerts++ }

    // Starts a slide from [from], after the piece has left the pocket if it is still in one.
    private fun enter(d: Disc, from: Offset) {
        val wait = drops.firstOrNull { it.disc === d }?.let { DROP_TIME - it.age } ?: 0f
        d.from = from
        d.slide = -wait / SLIDE_TIME
    }

    private fun enterStriker(from: Offset) {
        striker.angle = 0f; striker.spin = 0f
        enter(striker, from)
    }

    // Where the striker comes back from: where it stopped, or the centre if it was pocketed.
    private fun strikerRest() = if (striker.on) Offset(striker.x, striker.y) else Offset(500f, 500f)

    // The spot nearest to [want] on the baseline where the striker touches no coin.
    private fun freeX(want: Float): Float {
        val w = want.coerceIn(LANE_LO, LANE_HI)
        for (i in 0..100) for (s in listOf(-1f, 1f)) {
            val x = w + s * i * 5f
            if (x in LANE_LO..LANE_HI && coins.none { it.on && hypot(x - it.x, baseY - it.y) < it.r + STRIKER + 1.5f }) return x
        }
        return w
    }

    fun animate(dt: Float) {
        var busy = drops.isNotEmpty()
        if (trail.update(dt)) busy = true
        drops.forEach { it.age += dt }
        drops.removeAll { it.age >= DROP_TIME }
        for (d in coins + striker) if (d.slide < 1f) {
            d.slide = (d.slide + dt / SLIDE_TIME).coerceAtMost(1f)
            busy = true
        }
        // Shots and slides leave a trail. The glide back to the baseline does not.
        trail.feed(if (striker.on && striker.slide >= 1f) striker.shown() else null)
        if (trail.active) busy = true
        if (busy) frame++
    }

    fun load(fen: String, slideBack: Boolean = false) {
        val s = org.json.JSONObject(fen)
        val c = s.getJSONArray("c")
        coins.forEachIndexed { i, d ->
            val a = c.getJSONArray(i)
            val was = d.on
            d.x = a.getDouble(0).toFloat(); d.y = a.getDouble(1).toFloat()
            d.on = d.x >= 0; d.vx = 0f; d.vy = 0f
            if (slideBack && !was && d.on) enter(d, Offset(d.x, if (turn == 0) 1000f - COIN else COIN))
        }
        covered = s.optBoolean("q")
        pending = if (s.isNull("p")) null else s.optInt("p")
        if (!covered) queenBy = null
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
            if (ahead && n == seen + 1) {
                // My shot is already playing (or done): just take the server's board.
                ahead = false
                if (moving) target = v.fen else load(v.fen, true)
                if (!v.over) winner = null
            } else if (seen >= 0 && n == seen + 1 && p?.size == 3) {
                target = v.fen
                play(p)
            } else {
                ahead = false
                target = null
                load(v.fen)
            }
            lastFen = v.fen
            seen = n
        }
        if (v.over) winner = if (v.result == "1-0") 0 else 1
    }

    // Plays "x angle power", rounded the same way the server gets it.
    private fun play(p: List<Float>) {
        place(p[0])
        striker.x = p[0] // the server's exact spot
        val a = Math.toRadians(p[1].toDouble())
        start(Offset(p[2] * 34 * cos(a).toFloat(), -p[2] * 34 * sin(a).toFloat()))
    }

    // Starts my online shot without waiting for the server.
    fun predict(shot: String) {
        val p = shot.split(" ").mapNotNull { it.toFloatOrNull() }
        if (moving || p.size != 3) return
        play(p)
        ahead = true
    }

    // The server didn't take the shot: go back to its last board.
    fun rollback() {
        if (!ahead) return
        ahead = false
        target = null
        winner = null
        drops.clear()
        CarromSfx.slide(0f)
        lastFen?.let { load(it) }
    }

    // The shot the other side just played, if the server sent exactly one new move.
    fun nextShot(v: GameView): Pair<Float, Offset>? {
        val p = v.lastUci?.split(" ")?.mapNotNull { it.toFloatOrNull() }
        if (ahead || seen < 0 || v.moves.size != seen + 1 || p?.size != 3 || turn == me) return null
        val a = Math.toRadians(p[1].toDouble())
        return p[0] to Offset(p[2] * 34 * cos(a).toFloat(), -p[2] * 34 * sin(a).toFloat())
    }

    init {
        coins += Disc(500f, 500f, COIN, 2)
        // Packed like a real break: corners two coins out, edge coins nearer (no gaps).
        // One of 12 turns, 10 degrees apart (the rack repeats every 120), so no colour always faces the same pocket.
        val spin = 18.0 + Random.nextInt(12) * 10
        // Half the time both rings move one place on, which swaps which colour sits on the corners.
        val swap = Random.nextInt(2)
        for (i in 0 until 6) coins += ring(52.2f, (i + swap) * 60.0 + spin, i % 2)
        for (i in 0 until 12) coins += ring(if ((i + swap) % 2 == 0) 104.4f else 90.42f, (i + swap) * 30.0 + spin, (i + 1) % 2)
    }

    private fun ring(d: Float, deg: Double, kind: Int) =
        Disc(500f + d * cos(Math.toRadians(deg)).toFloat(), 500f + d * sin(Math.toRadians(deg)).toFloat(), COIN, kind)

    val baseY get() = if (turn == 0) 843f else 157f
    fun left(kind: Int) = coins.count { it.on && it.kind == kind }

    private fun flying(kind: Int) = drops.count { it.disc.kind == kind && !it.disc.on && it.age < ARRIVE }

    // Pocketed coins that have reached the count.
    fun pocketed(kind: Int) = coins.count { !it.on && it.kind == kind } - flying(kind)

    // Where the Queen is when the player to move has to take her: one coin left and she is still uncovered.
    fun queenDue(): Offset? = if (!moving && winner == null && !covered && coins[0].on && left(turn) == 1) coins[0].shown() else null

    // For [side]'s count: 0 no Queen, 1 waiting for a cover, 2 covered.
    fun queenState(side: Int): Int {
        val waiting = pending == side || (moving && turn == side && !coins[0].on && !covered)
        return if (flying(2) > 0) 0 else if (queenBy == side) 2 else if (waiting) 1 else 0
    }

    fun place(x: Float) {
        if (moving) return
        striker.x = freeX(x)
        striker.y = baseY
        striker.slide = 1f
        frame++
    }

    fun blocked() = coins.any { it.on && hypot(it.x - striker.x, it.y - striker.y) < it.r + STRIKER }

    // Follows the finger on the slider, even over a coin.
    fun hover(x: Float) {
        if (moving) return
        striker.x = x.coerceIn(LANE_LO, LANE_HI)
        striker.y = baseY
        striker.slide = 1f
        frame++
    }

    // Finger lifted on a coin: glide softly to the nearest free spot.
    fun settle() {
        if (moving || !blocked()) return
        striker.from = Offset(striker.x, striker.y)
        striker.x = freeX(striker.x)
        striker.slide = 0f
        frame++
    }

    private fun start(v: Offset) {
        sunk.clear(); foul = false; acc = 0f; tick = 0
        (coins + striker).forEach { it.slide = 1f }
        striker.vx = v.x; striker.vy = v.y
        striker.spin = 0f // a flick through the middle gives no spin
        moving = true
        CarromSfx.play("strike", 0.35f + v.getDistance() / MAX_V)
    }

    fun shoot(v: Offset) {
        if (moving || winner != null || v.getDistance() < 150f) return
        if (blocked()) { note = "Striker is touching a coin, move it"; return }
        start(v)
    }

    fun step(dt: Float) {
        acc += dt
        while (moving && acc >= H) {
            acc -= H
            substep()
        }
        // Fed right after the move, so the trail never lags a frame behind the striker.
        trail.feed(if (striker.on && striker.slide >= 1f) striker.shown() else null)
        CarromSfx.slide(if (moving && striker.on) hypot(striker.vx, striker.vy) / 2200f else 0f)
        frame++
    }

    private fun substep() {
        val all = coins + striker
        for (d in all) {
            if (!d.on) continue
            val s = hypot(d.vx, d.vy)
            if (s > 0f) {
                val k = (s - (FRICTION + s * DRAG) * H).coerceAtLeast(0f) / s
                d.vx *= k; d.vy *= k
                d.x += d.vx * H; d.y += d.vy * H
            }
            d.angle = (d.angle + d.spin * H) % 360f
            // Spin dies quickly, and a resting disc never turns.
            d.spin = if (s < 20f) 0f else d.spin * 0.994f
            if (d.x < d.r || d.x > 1000 - d.r) {
                // Bounce only when heading into the rail, a disc pushed there must not be thrown back.
                val into = if (d.x < d.r) d.vx < 0f else d.vx > 0f
                d.x = d.x.coerceIn(d.r, 1000 - d.r)
                if (into) {
                    if (!quiet) CarromSfx.play("rail", kotlin.math.abs(d.vx) / 2000f)
                    d.spin += d.vy * 0.06f * if (d.vx < 0f) 1f else -1f
                    d.vx *= -RAIL; d.vy *= 0.98f
                }
            }
            if (d.y < d.r || d.y > 1000 - d.r) {
                val into = if (d.y < d.r) d.vy < 0f else d.vy > 0f
                d.y = d.y.coerceIn(d.r, 1000 - d.r)
                if (into) {
                    if (!quiet) CarromSfx.play("rail", kotlin.math.abs(d.vy) / 2000f)
                    d.spin += d.vx * 0.06f * if (d.vy < 0f) -1f else 1f
                    d.vy *= -RAIL; d.vx *= 0.98f
                }
            }
            var hole = CARROM_POCKETS.firstOrNull { hypot(it.x - d.x, it.y - d.y) < POCKET }
            if (hole == null) d.popped = false
            else {
                val v = hypot(d.vx, d.vy)
                // (nx, ny) points from the middle of the board into the corner.
                val nx = if (hole.x < 500f) -0.7071f else 0.7071f
                val ny = if (hole.y < 500f) -0.7071f else 0.7071f
                if (hypot(hole.x - d.x, hole.y - d.y) >= GRAB || (d.popped && v > 120f)) hole = null
                else if (v > HARD) {
                    // Too fast to drop: it flies over the hole, hits the back and comes out.
                    val into = d.vx * nx + d.vy * ny
                    if (into > 0f && (d.x - hole.x) * nx + (d.y - hole.y) * ny >= 0f) {
                        d.vx -= (1f + BACK) * into * nx
                        d.vy -= (1f + BACK) * into * ny
                        d.popped = true
                        if (!quiet) CarromSfx.play("rail", v / 2000f)
                    }
                    hole = null
                }
            }
            if (hole != null) {
                val rest = Offset(hole.x + if (hole.x < 500f) 6f else -6f, hole.y + if (hole.y < 500f) 6f else -6f)
                drops += Drop(d, Offset(d.x, d.y), rest, turn)
                d.on = false; d.vx = 0f; d.vy = 0f
                if (!quiet) CarromSfx.play("pocket")
                if (d === striker) foul = true else sunk += d
            }
        }
        for (i in all.indices) for (j in i + 1 until all.size) collide(all[i], all[j])
        tick++
        if (!quiet && tick % 10 == 0 && all.none { it.on && hypot(it.vx, it.vy) > 4f }) finish()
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
        if (!quiet && rel < -40f) CarromSfx.play("hit", -rel / 1800f)
        val inv = 1 / a.mass + 1 / b.mass
        val e = if (a.kind == 3 || b.kind == 3) STRIKER_E else COIN_E
        val j = -(1 + e) * rel / inv
        // Friction along the contact, never more than it takes to stop the rubbing.
        val slip = (b.vx - a.vx) * -ny + (b.vy - a.vy) * nx
        val jt = (-slip / inv).coerceIn(-GRIP * j, GRIP * j)
        // A glancing hit sets both discs spinning.
        a.spin = (a.spin - slip * 0.15f / a.mass).coerceIn(-450f, 450f)
        b.spin = (b.spin - slip * 0.15f / b.mass).coerceIn(-450f, 450f)
        val px = j * nx - jt * ny
        val py = j * ny + jt * nx
        a.vx -= px / a.mass; a.vy -= py / a.mass
        b.vx += px / b.mass; b.vy += py / b.mass
        if (rel < -40f && (a.kind == 3 || b.kind == 3)) for (s in listOf(a, b)) {
            val keep = if (s.kind == 3) STRIKER_KEEP else COIN_KEEP
            s.vx *= keep; s.vy *= keep
        }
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
        enter(c, Offset(c.x, if (turn == 0) 1000f - COIN else COIN))
    }

    // A new player's striker comes out of their own slider to the middle of the baseline.
    private fun entry(): Offset {
        val at = sliderMid[turn]
        val y = if (!at.isNaN() && boardWide > 0f) (at - boardTop) * 1000f / boardWide else if (turn == 0) 1250f else -250f
        return Offset(500f, y)
    }

    // The same player's striker glides back from where it stopped.
    private fun resetStriker(newTurn: Boolean) {
        val from = if (newTurn) entry() else strikerRest()
        striker.on = true
        place(500f) // nearest free spot to the centre
        enterStriker(from)
        shots++
    }

    // The turn clock ran out (offline games only).
    fun timeout() {
        if (moving || winner != null) return
        if (pending == turn) { putBack(coins.first { it.kind == 2 }); pending = null }
        aim = Offset.Zero
        turn = 1 - turn
        note = "Time's up!"
        alert("Time's up!")
        resetStriker(true)
    }

    private fun finish() {
        moving = false
        CarromSfx.slide(0f)
        (coins + striker).forEach { it.vx = 0f; it.vy = 0f; it.spin = 0f }
        val p = turn
        target?.let {
            target = null
            val from = strikerRest()
            load(it, true)
            if (foul) alert("Foul! Striker pocketed")
            enterStriker(if (turn != p) entry() else from)
            if (covered && queenBy == null) queenBy = p
            shots++
            return
        }
        val queen = coins.first { it.kind == 2 }
        val own = sunk.count { it.kind == p }
        val gotQueen = queen in sunk
        var again = false
        if (foul) {
            sunk.filter { it.kind == p }.forEach { putBack(it) }
            putBack(coins.firstOrNull { !it.on && it.kind == p })
            if (gotQueen || pending == p) { putBack(queen); pending = null }
            note = "Foul! Striker pocketed"
            alert(note)
        } else {
            if (gotQueen) pending = p
            if (pending == p && own > 0) { covered = true; queenBy = p; pending = null; note = "Queen covered!" }
            else if (pending == p && gotQueen) note = "Cover the Queen"
            else if (pending == p) { putBack(queen); pending = null; note = "Queen not covered, it's back"; alert(note) }
            else note = ""
            again = own > 0 || gotQueen
            // The last coin of a colour can't go before the Queen is covered.
            for (k in 0..1) if (left(k) == 0 && !covered) {
                putBack(coins.first { !it.on && it.kind == k })
                note = "Cover the Queen first"
                alert(note)
            }
            winner = if (left(p) == 0) p else if (left(1 - p) == 0) 1 - p else null
            if (winner != null) Sfx.play("win")
        }
        if (!again) turn = 1 - p
        resetStriker(!again)
    }

    // Bot: line up many shots, play each one out on a copy of the board, keep the best result.
    suspend fun botShot(): Pair<Float, Offset> {
        val lined = mutableListOf<Triple<Float, Float, Offset>>() // score, x, velocity
        val targets = coins.filter { it.on && (it.kind == turn || it.kind == 2) }
        for (c in targets) for (p in CARROM_POCKETS) for (i in 0..14) {
            val sx = LANE_LO + i * (LANE_HI - LANE_LO) / 14f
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
            val power = sqrt((len + toP.getDistance() * 1.64f / (cut * cut)) * 1900f) + 450f
            lined += Triple(score, sx, toG / len * power)
        }
        val tries = mutableListOf<Pair<Float, Offset>>()
        for ((_, x, v) in lined.sortedByDescending { it.first }.take(45)) for (m in listOf(1f, 0.85f, 1.35f)) {
            tries += x to v * min(m, MAX_V / v.getDistance())
        }
        // Random shots find the banks and combos that straight lines miss.
        repeat(150) {
            val x = LANE_LO + Random.nextFloat() * (LANE_HI - LANE_LO)
            val c = targets.randomOrNull() ?: return@repeat
            val a = kotlin.math.atan2(c.y - baseY, c.x - x) + Random.nextFloat() * 0.6f - 0.3f
            tries += x to Offset(cos(a), sin(a)) * (1500f + Random.nextFloat() * (MAX_V - 1500f))
        }
        val open = tries.filter { freeX(it.first) == it.first }
        val board = coins.map { Triple(it.x, it.y, it.on) }
        val side = turn
        val cov = covered
        val pend = pending
        return withContext(Dispatchers.Default) {
            val until = System.currentTimeMillis() + 800
            var best = -1e9f
            var pick = open.firstOrNull() ?: (500f to Offset(0f, if (side == 0) -2400f else 2400f))
            for (shot in open) {
                if (System.currentTimeMillis() > until) break
                val score = tryShot(board, side, cov, pend, shot.first, shot.second)
                if (score > best) { best = score; pick = shot }
            }
            pick
        }
    }

    // Plays one shot with the real physics on a copy of the board and rates what is left.
    private fun tryShot(board: List<Triple<Float, Float, Boolean>>, side: Int, cov: Boolean, pend: Int?, x: Float, v: Offset): Float {
        val g = Carrom()
        g.quiet = true
        g.coins.forEachIndexed { i, d -> d.x = board[i].first; d.y = board[i].second; d.on = board[i].third }
        g.striker.x = x
        g.striker.y = if (side == 0) 843f else 157f
        g.striker.vx = v.x; g.striker.vy = v.y
        g.moving = true
        for (n in 1..8000) {
            g.substep()
            if (n % 10 == 0 && (g.coins + g.striker).none { it.on && hypot(it.vx, it.vy) > 4f }) break
        }
        val own = g.sunk.count { it.kind == side }
        val queen = g.sunk.any { it.kind == 2 }
        var score = 0f
        for (c in g.coins) if (c.on && c.kind != 2) {
            val near = CARROM_POCKETS.minOf { hypot(it.x - c.x, it.y - c.y) }
            score += if (c.kind == side) -near * 0.03f else near * 0.01f
        }
        if (g.foul) return score - 500f
        score += own * 200f - g.sunk.count { it.kind == 1 - side } * 120f
        val covers = own > 0 && (queen || pend == side)
        if (covers) score += 250f else if (queen) score += 80f
        if (g.left(side) == 0) score += if (cov || covers) 10000f else -300f
        else if (g.left(1 - side) == 0 && (cov || covers)) score -= 10000f
        return score
    }

    private fun near(c: Disc, a: Offset, b: Offset, r: Float): Boolean {
        val ab = b - a
        val t = (((c.x - a.x) * ab.x + (c.y - a.y) * ab.y) / (ab.x * ab.x + ab.y * ab.y)).coerceIn(0f, 1f)
        return hypot(a.x + ab.x * t - c.x, a.y + ab.y * t - c.y) < r + c.r - 3f
    }
}

// Runs [step] from 0 to 1 over [ms], easing in and out.
private suspend fun glide(ms: Int, step: (Float) -> Unit) {
    val start = withFrameMillis { it }
    var p = 0f
    while (p < 1f) withFrameMillis {
        p = ((it - start) / ms.toFloat()).coerceAtMost(1f)
        step(p * p * (3f - 2f * p))
    }
}

// The bot slides the striker over, then draws back its aim where it can be seen.
private suspend fun Carrom.showShot(x: Float, v: Offset) {
    while (striker.slide < 1f) delay(50)
    delay(100)
    val from = striker.x
    glide(300) { place(from + (x - from) * it) }
    delay(50)
    glide(350) {
        val swing = 0.12f * (1f - it)
        aim = Offset(v.x * cos(swing) - v.y * sin(swing), v.x * sin(swing) + v.y * cos(swing)) * (0.25f + 0.75f * it)
    }
    delay(100)
    aim = Offset.Zero
}

// Compact avatar with a turn-clock shade that sweeps away, then name and coins pocketed.
@Composable
private fun CarromPlayer(
    name: String, color: Int, pocketed: Int, queen: Int, active: Boolean, time: () -> Float, mirror: Boolean, rim: Color,
    onSpot: (Offset) -> Unit,
    avatar: @Composable () -> Unit,
) {
    val pal = LocalPal.current
    Column(Modifier.width(74.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(66.dp * 0.28f) // same corners as the avatars
        Box(Modifier.size(66.dp).clip(shape), contentAlignment = Alignment.Center) {
            avatar()
            Canvas(Modifier.fillMaxSize()) {
                if (active) {
                    val t = time()
                    val c = if (t > 0.5f) Color(0xFF7CE06A) else if (t > 0.2f) Color(0xFFFFC928) else Color(0xFFFF4D5E)
                    drawArc(c.copy(alpha = 0.45f), -90f + 360f * (1f - t), 360f * t, true, Offset(-size.width / 2, -size.height / 2), size * 2f)
                }
            }
            Box(Modifier.fillMaxSize().border(2.dp, if (active) rim else pal.fg.copy(alpha = 0.3f), shape))
        }
        Spacer(Modifier.height(3.dp))
        Text(name, color = pal.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val count: @Composable () -> Unit = { Text("$pocketed", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.Medium) }
            if (!mirror) count()
            // Pocketed pieces fly to this spot.
            val spot = Modifier.onGloballyPositioned { onSpot(it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)) }
            Canvas(Modifier.size(20.dp).then(spot)) { carromCoin(center, size.width * 0.47f, color) }
            // Washed out until she is covered.
            if (queen > 0) Canvas(Modifier.size(20.dp).alpha(if (queen == 1) 0.45f else 1f)) { carromCoin(center, size.width * 0.47f, 2) }
            if (mirror) count()
        }
    }
}

// Striker slider for one baseline. It is as tall as the striker on the board.
@Composable
private fun CarromSlider(g: Carrom, side: Int, enabled: Boolean, t: CarromTheme, art: ImageBitmap?, height: Dp, modifier: Modifier) {
    Canvas(
        modifier.height(height).pointerInput(g, enabled) {
            if (!enabled) return@pointerInput
            fun move(x: Float) {
                val r = size.height / 2f
                if (g.winner == null) g.hover(LANE_LO + ((x - r) / (size.width - 2 * r)) * (LANE_HI - LANE_LO))
            }
            awaitEachGesture {
                var c = awaitFirstDown()
                g.held = true
                try {
                    do {
                        move(c.position.x)
                        c.consume()
                        c = awaitPointerEvent().changes.first()
                    } while (c.pressed)
                } finally {
                    g.held = false
                    g.settle()
                }
            }
        },
    ) {
        val r = size.height / 2f
        // Wooden track in a dark frame, with a soft drop shadow.
        val e = size.height * 0.11f
        val inner = Size(size.width - 2 * e, size.height - 2 * e)
        drawRoundRect(t.rimDark, cornerRadius = CornerRadius(r))
        drawRoundRect(Brush.verticalGradient(listOf(t.wood, t.woodLight, t.wood)), Offset(e, e), inner, CornerRadius(r - e))
        drawRoundRect(t.rim, Offset(e, e), inner, CornerRadius(r - e), style = Stroke(size.height * 0.035f))
        // The handle rests in the middle while a shot rolls or on the other player's turn.
        val at = if (g.frame >= 0 && !g.moving && g.turn == side) (g.striker.shown()?.x ?: g.striker.x).coerceIn(LANE_LO, LANE_HI) else 500f
        val x = r + (at - LANE_LO) / (LANE_HI - LANE_LO) * (size.width - 2 * r)
        translate(x, r) { carromStriker(Offset.Zero, r * 0.88f, art) }
    }
}

// Shrinking dots up to the first coin or rail; animated power arrow and dark dots on the pull side.
private fun DrawScope.carromAim(g: Carrom, k: Float, phase: () -> Float) {
    val len = g.aim.getDistance()
    if (len <= 0f) return
    val dir = g.aim / len
    val power = len / MAX_V
    val from = Offset(g.striker.x, g.striker.y)
    fun at(d: Float) = (from + dir * d) * k
    // Capped length. No stop at the rails: the dots run on over the frame.
    val hit = 625f + 160f * power
    val reach = 96f + 128f * power
    drawCircle(Color(0x12000000), reach * k, from * k)
    drawCircle(Color(0x66000000), reach * k, from * k, style = Stroke(2 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * k, 9 * k))))
    // White dots carry on past the circle, getting smaller towards the end.
    val first = reach + 16f
    var d = first
    while (d < hit) {
        val r = 7.5f - 4.5f * ((d - first) / (hit - first).coerceAtLeast(1f))
        drawCircle(Color(0x33000000), r * k, at(d) + Offset(0f, 2 * k))
        drawCircle(Color.White, r * k, at(d))
        d += 26f
    }
    // Dark dots on the pull side.
    d = STRIKER + 18f
    while (d < reach) {
        drawCircle(Color(0x55000000), 5.5f * k, at(-d))
        d += 22f
    }
    // Orange-yellow arrow inside the circle, its colours flowing towards the tip.
    val start = STRIKER + 8f
    val neck = reach - 30f
    val side = Offset(-dir.y, dir.x) * k
    val arrow = Path().apply {
        fun p(along: Float, across: Float) = at(along) + side * across
        p(start, -5f).let { moveTo(it.x, it.y) }
        listOf(p(neck, -5f), p(neck, -15f), p(reach, 0f), p(neck, 15f), p(neck, 5f), p(start, 5f)).forEach { lineTo(it.x, it.y) }
        close()
    }
    val flow = start + phase() * 90f
    drawPath(arrow, Brush.linearGradient(listOf(Color(0xFFFFC814), Color(0xFFFF2A14), Color(0xFFFFC814)), at(flow), at(flow + 90f), TileMode.Repeated))
    drawPath(arrow, Color(0x99702000), style = Stroke(2.5f * k, join = StrokeJoin.Round))
}

@Composable
fun CarromScreen(onBack: () -> Unit, openId: String? = null, bot: Boolean = true) {
    var round by remember { mutableStateOf(0) }
    val online = openId
    var busy by remember { mutableStateOf(false) }
    var aiName by remember { mutableStateOf("AI") }
    var boards by remember { mutableStateOf(false) }
    val g = remember(round, online) { Carrom() }
    val botTurn = if (online != null) busy || g.seen < 0 || g.turn != g.me else bot && g.turn == 1
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { CarromSfx.init(ctx.applicationContext) }
    DisposableEffect(g) { onDispose { CarromSfx.slide(0f) } }
    val strikerArt = CarromStrikers.art(Store.carromStrikerKey)
    val artId = remember(strikerArt) { ctx.resources.getIdentifier(strikerArt, "drawable", ctx.packageName) }
    val art: ImageBitmap? = if (artId != 0) ImageBitmap.imageResource(artId) else null
    val trailStyle = CarromTrails.get(Store.carromTrail)
    val trailArt = carromImage(trailStyle.art)
    val bitArt = carromImage(trailStyle.bitArt)
    var trails by remember { mutableStateOf(false) }
    var strikers by remember { mutableStateOf(false) }

    LaunchedEffect(g) {
        val id = online ?: return@LaunchedEffect
        var ver = 0
        while (g.winner == null) {
            try {
                val v = Api.state(id, ver, 20)
                while (g.moving || busy) delay(100)
                ver = v.ver
                aiName = v.ai
                g.nextShot(v)?.let { (x, shot) -> g.showShot(x, shot) }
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
        if (g.moving || g.seen < 0) return
        if (g.ahead) { g.note = "Saving the last shot, wait"; return }
        if (g.blocked()) { g.note = "Striker is touching a coin, move it"; return }
        val deg = Math.toDegrees(kotlin.math.atan2(-v.y, v.x).toDouble())
        val shot = String.format(java.util.Locale.US, "%.0f %.1f %.1f", g.striker.x, deg, v.getDistance() / 34f)
        g.predict(shot)
        server {
            try {
                g.apply(Api.move(id, shot))
            } catch (e: Exception) {
                g.rollback()
                throw e
            }
        }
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

    LaunchedEffect(g, g.moving) {
        var last = withFrameNanos { it }
        while (g.moving) withFrameNanos {
            g.step(((it - last) / 1e9f).coerceAtMost(0.033f))
            last = it
        }
    }
    LaunchedEffect(g, g.shots) {
        if (online == null && bot && g.turn == 1 && g.winner == null) {
            delay(300)
            val (x, v) = g.botShot()
            g.showShot(x, v)
            g.place(x) // the exact spot it tried
            g.shoot(v)
        }
    }

    LaunchedEffect(g) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos {
            g.animate(((it - last) / 1e9f).coerceAtMost(0.033f))
            last = it
        }
    }
    var banner by remember(g) { mutableStateOf(false) }
    LaunchedEffect(g, g.alerts) {
        if (g.alerts == 0) return@LaunchedEffect
        banner = true
        delay(1800)
        banner = false
    }

    // 30 second turn clock.
    var time by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(g, g.turn, g.shots, g.moving) {
        time = 1f
        if (g.moving || g.winner != null) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (time > 0f && g.winner == null) withFrameMillis { time = (1f - (it - start) / TURN_MS).coerceAtLeast(0f) }
        if (online == null && !(bot && g.turn == 1)) g.timeout()
    }

    var menu by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "aim").animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "pulse")
    val spin = rememberInfiniteTransition(label = "aura").animateFloat(0f, 360f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "spin")
    // The ring pulls in while the striker is held.
    val grip = androidx.compose.animation.core.animateFloatAsState(if (g.held) 1.18f else 1.45f, tween(180), label = "grip")
    val look = rememberGameLook()
    val t = CarromThemes.get(Store.carromBoard)
    GameSystemBars()
    if (boards) CarromBoardPicker { boards = false }
    if (trails) CarromTrailPicker { trails = false }
    if (strikers) CarromStrikerPicker { strikers = false }
    CompositionLocalProvider(LocalPal provides look.pal, LocalGlow provides look.glow) {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(t.bg, t.bgGlow, t.bg))).systemBarsPadding().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val f = g.frame
        val mine = if (online != null) g.me else 0
        val meName = if (online == null && !bot) "White" else Store.playerName.ifBlank { "You" }
        val oppName = if (online != null) aiName else if (bot) "Bot" else "Black"
        val names = if (mine == 0) listOf(meName, oppName) else listOf(oppName, meName)
        // The striker on the board sets the height of both sliders.
        var boardPx by remember { mutableIntStateOf(0) }
        val sliderH = with(LocalDensity.current) { if (boardPx > 0) (boardPx * STRIKER * 2.36f / 1000f).toDp() else 30.dp }
        // Where each colour's count icon and the board sit on screen, for pocketed pieces to fly across.
        val spots = remember { arrayOfNulls<Offset>(2) }
        var boardAt by remember { mutableStateOf(Offset.Zero) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            CarromPlayer(meName, mine, if (f >= 0) g.pocketed(mine) else 0, if (f >= 0) g.queenState(mine) else 0, g.turn == mine && g.winner == null, { time }, false, t.corner, { spots[mine] = it }) {
                HumanAvatar(meName, 66.dp)
            }
            // The far side has a person only in a two player game, not against the bot or an AI.
            if (online == null && !bot) CarromSlider(g, 1, g.turn == 1, t, art, sliderH, Modifier.weight(1f).padding(horizontal = 8.dp).onGloballyPositioned { sliderMid[1] = it.positionInRoot().y + it.size.height / 2f })
            else Spacer(Modifier.weight(1f))
            CarromPlayer(oppName, 1 - mine, if (f >= 0) g.pocketed(1 - mine) else 0, if (f >= 0) g.queenState(1 - mine) else 0, g.turn != mine && g.winner == null, { time }, true, t.corner, { spots[1 - mine] = it }) {
                if (online != null) AiAvatar(aiKeyOf(aiName), 66.dp) else if (bot) BotAvatar(66.dp) else PhotoAvatar(oppName, "", 66.dp)
            }
        }
        Spacer(Modifier.weight(0.94f))
        Box(Modifier.zIndex(1f).widerBy(12.dp).fillMaxWidth().boardGlow(androidx.compose.ui.graphics.lerp(t.bgGlow, Color.White, 0.12f)).carromRim(t).padding(6.dp)) {
            Canvas(
                Modifier.fillMaxWidth().aspectRatio(1f).onSizeChanged { boardPx = it.width }.onGloballyPositioned { boardAt = it.positionInRoot(); boardTop = boardAt.y; boardWide = it.size.width.toFloat() }.pointerInput(g, botTurn) {
                    if (botTurn) return@pointerInput
                    // A finger resting on the striker counts as holding it. Nothing is consumed, so aiming still works.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val k = size.width / 1000f
                        if ((down.position - Offset(g.striker.x, g.striker.y) * k).getDistance() <= STRIKER * 2.6f * k) {
                            g.held = true
                            try {
                                do { val event = awaitPointerEvent() } while (event.changes.any { it.pressed })
                            } finally {
                                g.held = false
                            }
                        }
                    }
                }.pointerInput(g, botTurn) {
                    if (botTurn) return@pointerInput
                    var mine = true
                    detectDragGestures(
                        // Aiming starts only on the striker. The extra reach covers the finger's first movement.
                        onDragStart = { start ->
                            val k = size.width / 1000f
                            mine = (start - Offset(g.striker.x, g.striker.y) * k).getDistance() <= STRIKER * 2.6f * k
                        },
                        onDragEnd = { if (mine) { if (online == null) g.shoot(g.aim) else send(g.aim) }; g.aim = Offset.Zero },
                        onDragCancel = { g.aim = Offset.Zero },
                    ) { change, _ ->
                        change.consume()
                        // Pull back: the shot goes away from the finger, measured from the striker.
                        // Near the striker is the cancel zone. A third of the board beyond it is full power.
                        val k = size.width / 1000f
                        val pull = change.position - Offset(g.striker.x, g.striker.y) * k
                        val len = pull.getDistance()
                        val dead = STRIKER * 2f * k
                        if (mine && !g.moving) g.aim = if (len <= dead) Offset.Zero else pull / len * -(min((len - dead) / (size.width / 3f), 1f) * MAX_V)
                    }
                },
            ) {
                val k = size.width / 1000f
                if (g.frame >= 0) {
                    carromBoard(k, t)
                    g.coins.forEach { c -> if (c.on) c.shown()?.let { carromCoin(it * k, c.r * k, c.kind, c.angle) } }
                    if (!botTurn) g.queenDue()?.let {
                        val beat = sin(pulse.value * Math.PI.toFloat())
                        drawCircle(Color(0xFFFFC928).copy(alpha = 0.25f + 0.3f * beat), (COIN + 6f + 5f * beat) * k, it * k, style = Stroke(7 * k))
                        drawCircle(Color(0xFFFFD75A), (COIN + 2f) * k, it * k, style = Stroke(3 * k))
                    }
                    with(g.trail) { draw(k, trailStyle, trailArt, bitArt) }
                    val bad = g.striker.on && !g.moving && g.winner == null && g.blocked()
                    if (!bad && g.striker.on && !g.moving && g.winner == null && g.striker.slide >= 1f && g.aim == Offset.Zero) g.striker.shown()?.let { carromAura(Store.carromAuraKey, it * k, STRIKER * k * grip.value, spin.value) }
                    // An online AI plays with its own striker.
                    val ai = if (online != null) aiKeyOf(aiName).takeIf { it != "stockfish" } else null
                    val puck = { o: Offset, r: Float, angle: Float, theirs: Boolean -> if (theirs && ai != null) aiStriker(ai, o, r) else if (theirs && bot && online == null) botStriker(o, r) else carromStriker(o, r, art, angle) }
                    if (g.striker.on) g.striker.shown()?.let {
                        val o = it * k
                        val r = STRIKER * k
                        if (bad) {
                            // See-through and red: it can't stay here.
                            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(o, r * 1.1f), androidx.compose.ui.graphics.Paint().apply { alpha = 0.6f })
                            puck(o, r, g.striker.angle, g.turn != g.me)
                            drawCircle(Color(0x99E50914), r, o)
                            drawContext.canvas.restore()
                            drawCircle(Color(0x55E50914), r * 1.3f, o, style = Stroke(r * 0.3f))
                            drawCircle(Color(0xFFE50914), r * 1.25f, o, style = Stroke(r * 0.12f))
                        } else if (g.striker.slide < 1f && (g.striker.from.y < 0f || g.striker.from.y > 1000f)) {
                            // Faded as it leaves the slider, solid by the time it lands.
                            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(o, r * 1.2f), androidx.compose.ui.graphics.Paint().apply { alpha = 0.4f + 0.6f * g.striker.slide.coerceIn(0f, 1f) })
                            puck(o, r, g.striker.angle, g.turn != g.me)
                            drawContext.canvas.restore()
                        } else puck(o, r, g.striker.angle, g.turn != g.me)
                    }
                    g.drops.forEach {
                        // Full size all the way: into the pocket, a short rest, then across to its count.
                        val home = if (it.disc.kind == 3 || it.disc.on) null else spots[if (it.disc.kind == 2) it.side else it.disc.kind]
                        if (home != null && it.age >= ARRIVE) return@forEach
                        val fly = if (home == null) 0f else ((it.age - FLY_AT) / (ARRIVE - FLY_AT)).coerceIn(0f, 1f)
                        var o = lerp(it.from, it.to, (it.age / 0.18f).coerceAtMost(1f)) * k
                        if (home != null) o = lerp(o, home - boardAt, fly * fly * (3f - 2f * fly))
                        val r = it.disc.r * k
                        if (it.disc.kind == 3) puck(o, r, it.disc.angle, it.side != g.me) else carromCoin(o, r, it.disc.kind, it.disc.angle, 1f - 0.65f * fly)
                        if (fly == 0f) drawCircle(Color(0x40000000), r, o)
                    }
                    carromAim(g, k) { pulse.value }
                }
            }
            FoulBanner(banner, g.alertText, Modifier.align(Alignment.Center))
        }
        // Only results and short messages show here.
        val w = g.winner
        Box(Modifier.padding(top = 10.dp).height(24.dp), contentAlignment = Alignment.Center) {
            if (!banner) Text(if (w != null) "${names[w]} won!" else g.note, color = pal.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.weight(1.46f))
        CarromSlider(g, 0, !botTurn && g.turn == 0, t, art, sliderH, Modifier.fillMaxWidth(0.62f).onGloballyPositioned { sliderMid[0] = it.positionInRoot().y + it.size.height / 2f })
        Spacer(Modifier.weight(0.2f))
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton("\u2190", pal.fg, onBack)
            Box {
                RoundButton("\u22EF", pal.fg) { menu = true }
                MorphMenu(menu, { menu = false }, pal.bg) {
                    MenuRow("grid", "Boards", { menu = false; boards = true })
                    MenuRow("sliders", "Trails", { menu = false; trails = true })
                    MenuRow("crown", "Strikers", { menu = false; strikers = true })
                    // Tapping steps through Core, Flare and Off.
                    val aura = CARROM_AURAS.indexOfFirst { it.first == Store.carromAuraKey }.coerceAtLeast(0)
                    MenuRow("crown", "Aura: ${CARROM_AURAS[aura].second}", { Store.changeCarromAura(CARROM_AURAS[(aura + 1) % CARROM_AURAS.size].first) })
                    MenuRow("sound", if (Store.sound) "Sound off" else "Sound on", { menu = false; Store.changeSound(!Store.sound) })
                    if (online != null) MenuRow("copy", "Copy invite", { menu = false; invite() })
                    else MenuRow("swap", "New game", { menu = false; round++ })
                }
            }
        }
    }
    }
}

@Composable
private fun FoulBanner(visible: Boolean, text: String, modifier: Modifier) {
    AnimatedVisibility(
        visible, modifier,
        enter = fadeIn() + scaleIn(initialScale = 1.15f),
        exit = fadeOut(),
    ) {
        // A see-through band across the board between two red lines.
        val red = Color(0xFFFF3B3F)
        val line = Brush.horizontalGradient(listOf(Color.Transparent, red, red, red, Color.Transparent))
        val shade = Color(0xFF140C0C)
        val foul = text.startsWith("Foul! ")
        val late = text == "Time's up!"
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(2.5.dp).background(line))
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(shade.copy(alpha = 0.35f), shade.copy(alpha = 0.82f), shade.copy(alpha = 0.82f), shade.copy(alpha = 0.35f))))
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (foul) "Foul" else if (late) "Time's up" else "Queen", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black, maxLines = 1)
                Text(if (foul) text.removePrefix("Foul! ") else if (late) "Turn passes" else text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(2.5.dp).background(line))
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

// Games tab card. Tapping it opens the Carrom rooms.
@Composable
fun CarromHeroCard(onClick: () -> Unit) {
    // res/drawable-nodpi/carrom_card.webp is the card image, as for Chess and Tic-Tac-Toe; the art below is the fallback.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val res = remember { ctx.resources.getIdentifier("carrom_card", "drawable", ctx.packageName) }
    if (res != 0) {
        val shape = RoundedCornerShape(28.dp)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).softShadow(18.dp, shape).clip(shape).clickable(onClick = onClick)) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(res), contentDescription = "Carrom",
                modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
        return
    }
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
            carromBoard(k, CarromThemes.get(Store.carromBoard))
            carromCoin(Offset(500 * k, 500 * k), 55 * k, 2)
            carromCoin(Offset(400 * k, 450 * k), 55 * k, 0)
            carromCoin(Offset(605 * k, 545 * k), 55 * k, 1)
            carromStriker(Offset(500 * k, 843 * k), 65 * k, null)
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
