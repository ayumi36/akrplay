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

    fun stop() {
        try {
            send("quit")
            proc?.destroy()
        } catch (e: Exception) {
        }
        proc = null
    }
}
