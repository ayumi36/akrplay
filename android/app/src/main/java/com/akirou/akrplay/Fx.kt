package com.akirou.akrplay

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ---------- Sound: everything is synthesized in code, no audio files ----------
object Sfx {
    private const val RATE = 44100
    private val pool = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val cache = HashMap<String, ShortArray>()

    private class Note(val at: Int, val hz: Float, val ms: Int, val vol: Float, val decay: Float, val noise: Boolean = false)

    private fun synth(totalMs: Int, notes: List<Note>): ShortArray {
        val n = RATE * totalMs / 1000
        val buf = FloatArray(n)
        val rnd = Random(7)
        for (nt in notes) {
            val start = RATE * nt.at / 1000
            val len = RATE * nt.ms / 1000
            for (i in 0 until len) {
                val k = start + i
                if (k >= n) break
                val t = i / RATE.toFloat()
                val env = exp(-nt.decay * t) * minOf(1f, i / (RATE * 0.004f))
                val w = if (nt.noise) {
                    rnd.nextFloat() * 2f - 1f
                } else {
                    sin(2.0 * PI * nt.hz * t).toFloat() + 0.35f * sin(4.0 * PI * nt.hz * t).toFloat()
                }
                buf[k] += w * env * nt.vol
            }
        }
        return ShortArray(n) { (buf[it].coerceIn(-1f, 1f) * 30000f).toInt().toShort() }
    }

    private fun tock(at: Int, hz: Float, vol: Float) = listOf(
        Note(at, hz, 130, vol, 45f),
        Note(at, 0f, 14, vol * 0.45f, 300f, true),
    )

    private class Hit(val at: Int, val hz: Float, val vol: Float)

    // Wooden piece on a wooden board: a soft slide, then a short bright click on top of a hollow wood body.
    private fun wood(totalMs: Int, hits: List<Hit>, scrapeMs: Int, gain: Float): ShortArray {
        val n = RATE * totalMs / 1000
        val buf = FloatArray(n)
        val rnd = Random(11)
        val twoPi = 2.0 * PI
        if (scrapeMs > 0) {
            val len = minOf(n, RATE * scrapeMs / 1000)
            var lp = 0f
            for (i in 0 until len) {
                lp += 0.16f * ((rnd.nextFloat() * 2f - 1f) - lp)
                val r = i / len.toFloat()
                buf[i] += lp * r * r * 1.3f
            }
        }
        for (h in hits) {
            val st = RATE * h.at / 1000
            var lp = 0f
            var k = 0
            while (st + k < n) {
                val t = k / RATE.toFloat()
                if (t > 0.3f) break
                lp += 0.42f * ((rnd.nextFloat() * 2f - 1f) - lp)
                val atk = minOf(1f, k / (RATE * 0.0010f))
                var s = lp * exp(-300f * t) * 0.9f
                s += sin(twoPi * h.hz * t).toFloat() * exp(-42f * t) * 0.9f
                s += sin(twoPi * h.hz * 2.17 * t).toFloat() * exp(-70f * t) * 0.45f
                s += sin(twoPi * h.hz * 3.9 * t).toFloat() * exp(-125f * t) * 0.25f
                s += sin(twoPi * h.hz * 0.5 * t).toFloat() * exp(-55f * t) * 0.5f
                buf[st + k] += s * atk * h.vol
                k++
            }
        }
        var peak = 0.0001f
        for (v in buf) if (kotlin.math.abs(v) > peak) peak = kotlin.math.abs(v)
        val sc = 0.9f * gain / peak
        return ShortArray(n) { (buf[it] * sc * 30000f).toInt().coerceIn(-32000, 32000).toShort() }
    }

    private fun build(kind: String): ShortArray = when (kind) {
        "move" -> wood(230, listOf(Hit(32, 150f, 1f)), 34, 0.8f)
        "capture" -> wood(320, listOf(Hit(30, 125f, 1f), Hit(82, 185f, 0.6f)), 30, 1f)
        "castle" -> wood(430, listOf(Hit(32, 150f, 1f), Hit(215, 130f, 0.9f)), 34, 0.85f)
        "check" -> synth(420, listOf(
            Note(0, 880f, 160, 0.4f, 14f),
            Note(130, 1175f, 280, 0.4f, 9f),
        ))
        "win" -> synth(1300, listOf(
            Note(0, 523f, 700, 0.35f, 5f),
            Note(140, 659f, 700, 0.35f, 5f),
            Note(280, 784f, 700, 0.35f, 5f),
            Note(420, 1047f, 850, 0.4f, 4f),
        ))
        "lose" -> synth(1700, listOf(
            Note(0, 392f, 800, 0.4f, 4f),
            Note(280, 311f, 800, 0.4f, 4f),
            Note(560, 262f, 1100, 0.45f, 3f),
        ))
        else -> synth(900, listOf(
            Note(0, 330f, 500, 0.35f, 6f),
            Note(260, 330f, 600, 0.35f, 5f),
        ))
    }

    private var sp: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val files = mapOf(
        "move" to "move-self", "move_opp" to "move-opponent", "capture" to "capture",
        "castle" to "castle", "check" to "move-check", "start" to "game-start", "promote" to "promote",
    )

    // Optional real sound files in android/app/src/main/assets/sounds/<name>.mp3.
    // Any file that is missing falls back to the synthesized sound, so the app never breaks.
    fun init(c: android.content.Context) {
        try {
            val s = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .build()
            for ((kind, name) in files) {
                try {
                    c.assets.openFd("sounds/$name.mp3").use { ids[kind] = s.load(it, 1) }
                } catch (e: Exception) {
                    // file not there, synth fallback
                }
            }
            sp = s
        } catch (e: Exception) {
            // sound is optional
        }
    }

    fun has(kind: String): Boolean = ids.containsKey(kind)

    fun play(kind: String) {
        if (!Store.sound) return
        val id = ids[kind]
        val s = sp
        if (id != null && s != null) {
            s.play(id, 1f, 1f, 1, 0, 1f)
            return
        }
        val fb = when (kind) {
            "move_opp" -> "move"
            "promote" -> "capture"
            "start" -> ""
            else -> kind
        }
        if (fb.isEmpty()) return
        pool.execute {
            try {
                val data = synchronized(cache) { cache.getOrPut(fb) { build(fb) } }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                main.postDelayed({
                    try {
                        track.release()
                    } catch (e: Exception) {
                    }
                }, data.size * 1000L / RATE + 200L)
            } catch (e: Exception) {
                // sound is optional, never crash for it
            }
        }
    }
}

// ---------- Confetti ----------
private class Bit(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val wob: Float,
    val size: Float,
    val spin: Float,
    val rot0: Float,
    val color: Color,
)

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val colors = listOf(Lavender, Color(0xFFFFC857), Color(0xFFFF6B8B), Color(0xFF4FD1C5), Color(0xFF7AA2FF), Color.White)
    val bits = remember {
        val r = Random(System.nanoTime())
        List(130) {
            Bit(
                x = r.nextFloat(),
                delay = r.nextFloat() * 0.18f,
                speed = 0.75f + r.nextFloat() * 0.6f,
                wob = 1f + r.nextFloat() * 2.5f,
                size = 0.014f + r.nextFloat() * 0.016f,
                spin = (r.nextFloat() - 0.5f) * 1200f,
                rot0 = r.nextFloat() * 360f,
                color = colors[r.nextInt(colors.size)],
            )
        }
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(4200, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        if (t.value >= 1f) return@Canvas
        for (b in bits) {
            val lt = ((t.value - b.delay) / (1f - b.delay)).coerceIn(0f, 1f)
            if (lt <= 0f) continue
            // two cannons in the lower corners: a fast burst upwards, air drag, then a slow flutter down
            val secs = lt * (1f - b.delay) * 4.2f
            val left = b.x < 0.5f
            val u = (b.x * 2f) % 1f
            val drag = 1.6f
            val glide = (1f - kotlin.math.exp(-drag * secs)) / drag
            val vx = (0.2f + 1.2f * u) * size.width * (if (left) 1f else -1f)
            val up = 1.5f + (b.speed - 0.75f) / 0.6f * 1.2f
            val g = 0.9f
            val y = (0.82f - up * glide + g / drag * (secs - glide)) * size.height
            if (y > size.height + 20f) continue
            val x = (if (left) 0f else size.width) + vx * glide +
                sin(secs * b.wob * 2f) * size.width * 0.025f
            val a = if (lt > 0.85f) (1f - lt) / 0.15f else 1f
            val sz = b.size * size.width
            rotate(b.rot0 + lt * b.spin, Offset(x, y)) {
                drawRect(b.color.copy(alpha = a), Offset(x - sz / 2f, y - sz / 4f), Size(sz, sz / 2f))
            }
        }
    }
}

// ---------- Stats ----------
class GameStats(val moves: Int, val capA: Int, val capB: Int, val chkA: Int, val chkB: Int, val last: String)

// Side A is the human (or White in AI vs AI), side B is the opponent. Works from the SAN move list.
fun gameStats(moves: List<String>, aIsWhite: Boolean): GameStats {
    var capA = 0
    var capB = 0
    var chkA = 0
    var chkB = 0
    moves.forEachIndexed { i, m ->
        val a = (i % 2 == 0) == aIsWhite
        if (m.contains('x')) if (a) capA++ else capB++
        if (m.endsWith("+") || m.endsWith("#")) if (a) chkA++ else chkB++
    }
    return GameStats((moves.size + 1) / 2, capA, capB, chkA, chkB, moves.lastOrNull().orEmpty())
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(pal.soft).padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = pal.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, color = pal.dim, fontSize = 12.sp)
    }
}

@Composable
fun StatsCard(
    title: String,
    sub: String,
    win: Boolean,
    left: String,
    right: String,
    st: GameStats,
    onClose: () -> Unit,
    onBack: () -> Unit,
    onReplay: (() -> Unit)? = null,
    chess: Boolean = true,
) {
    val pal = LocalPal.current
    val appear = remember { Animatable(0f) }
    val count = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 220f)) }
        delay(350)
        count.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f * appear.value.coerceIn(0f, 1f)))
            .clickable(interactionSource = src, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val sc = 0.8f + 0.2f * appear.value
                    scaleX = sc
                    scaleY = sc
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(pal.bg)
                .border(1.5.dp, if (win) WinGold.copy(alpha = 0.8f) else Lavender.copy(alpha = 0.7f), shape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ResultHeader(win, chess, title)
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(sub, color = pal.dim, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            Text("$left  vs  $right", color = pal.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            val c = count.value
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Moves", "${(st.moves * c).roundToInt()}", Modifier.weight(1f))
                StatTile("Final move", st.last.ifBlank { "-" }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            if (chess) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Captures", "${(st.capA * c).roundToInt()} \u2013 ${(st.capB * c).roundToInt()}", Modifier.weight(1f))
                StatTile("Checks", "${(st.chkA * c).roundToInt()} \u2013 ${(st.chkB * c).roundToInt()}", Modifier.weight(1f))
            }
            }
            Spacer(Modifier.height(20.dp))
            AppButton("Back to games", onBack, Modifier.fillMaxWidth())
            if (onReplay != null && st.moves > 0) {
                Spacer(Modifier.height(8.dp))
                AppButton("Match replay", onReplay, Modifier.fillMaxWidth(), filled = false)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Review board",
                color = pal.dim,
                fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClose).padding(12.dp),
            )
        }
    }
}
