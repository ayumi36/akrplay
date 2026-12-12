package com.akirou.akrplay

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File

// Stockfish running on the phone as a child process, spoken to over UCI (stdin/stdout).
// The CI build downloads the official arm64 binary and ships it as jniLibs/arm64-v8a/libstockfish.so,
// which Android extracts into nativeLibraryDir, the one place an app may still execute files from.
object Engine {
    private var proc: Process? = null
    private var out: BufferedWriter? = null
    private var inp: BufferedReader? = null
    private val lock = Mutex()

    private fun send(s: String) {
        out?.write(s + "\n")
        out?.flush()
    }

    // Reads engine output until a line matches. Returns null if the engine died.
    private fun waitFor(token: String, prefix: Boolean): String? {
        val r = inp ?: return null
        while (true) {
            val line = r.readLine() ?: return null
            if (if (prefix) line.startsWith(token) else line.trim() == token) return line
        }
    }

    private fun start(ctx: Context): Boolean {
        val p = proc
        if (p != null && p.isAlive) return true
        val f = File(ctx.applicationInfo.nativeLibraryDir, "libstockfish.so")
        if (!f.exists()) return false
        return try {
            val np = ProcessBuilder(f.absolutePath).redirectErrorStream(true).start()
            proc = np
            out = np.outputStream.bufferedWriter()
            inp = np.inputStream.bufferedReader()
            send("uci")
            if (waitFor("uciok", false) == null) return false
            val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
            send("setoption name Threads value $cores")
            send("setoption name Hash value 512")
            send("isready")
            waitFor("readyok", false) != null
        } catch (e: Exception) {
            proc = null
            false
        }
    }

    // Best move in UCI form (e2e4, e7e8q) for the position, or null if the engine is unavailable.
    // skill: 0..20 (20 = full strength).
    suspend fun best(ctx: Context, fen: String, movetimeMs: Int, skill: Int): String? = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!start(ctx)) return@withContext null
            send("setoption name Skill Level value $skill")
            send("position fen $fen")
            send("go movetime $movetimeMs")
            val l = waitFor("bestmove", true) ?: return@withContext null
            l.split(' ').getOrNull(1)?.takeIf { it != "(none)" }
        }
    }

    // Score from the side to move (cp, or mate distance), the best move, and the second line's score.
    class Eval(val cp: Int, val mate: Int?, val best: String?, val second: Pair<Int, Int?>?)

    // Full-strength evaluation of the position after `moves` (UCI) from the start position.
    suspend fun analyse(ctx: Context, moves: List<String>, movetimeMs: Int): Eval? = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!start(ctx)) return@withContext null
            send("setoption name Skill Level value 20")
            send("setoption name MultiPV value 2")
            send("position startpos" + if (moves.isEmpty()) "" else " moves " + moves.joinToString(" "))
            send("go movetime $movetimeMs")
            val scores = HashMap<Int, Pair<Int, Int?>>()
            var best: String? = null
            while (true) {
                val line = inp?.readLine() ?: return@withContext null
                if (line.startsWith("bestmove")) {
                    best = line.split(' ').getOrNull(1)?.takeIf { it != "(none)" }
                    break
                }
                if (!line.startsWith("info") || line.contains("bound")) continue
                val t = line.split(' ')
                val at = t.indexOf("score")
                if (at < 0) continue
                val n = t.getOrNull(at + 2)?.toIntOrNull() ?: continue
                val pv = t.indexOf("multipv").let { if (it < 0) 1 else t.getOrNull(it + 1)?.toIntOrNull() ?: 1 }
                scores[pv] = if (t[at + 1] == "mate") 0 to n else n to null
            }
            send("setoption name MultiPV value 1")
            val top = scores[1] ?: return@withContext null
            Eval(top.first, top.second, best, scores[2])
        }
    }

    fun stop() {
        try {
            send("quit")
            proc?.destroy()
        } catch (e: Exception) {
        }
        proc = null
    }
}
