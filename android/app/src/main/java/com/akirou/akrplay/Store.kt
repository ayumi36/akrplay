package com.akirou.akrplay

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream

object Store {
    private lateinit var sp: SharedPreferences
    private lateinit var dpFile: File
    private lateinit var gamesFile: File

    // UI settings are Compose state so the whole app redraws when they change.
    var themeMode by mutableStateOf("system")
        private set
    var accent by mutableStateOf("lavender")
        private set
    var playerName by mutableStateOf("")
        private set
    var sound by mutableStateOf(true)
        private set
    var boardKey by mutableStateOf("glass")
        private set
    var pieceSet by mutableStateOf(PieceSets.CLASSIC)
        private set
    var carromBoard by mutableStateOf("glass")
        private set
    var carromTrail by mutableStateOf("galaxy")
        private set
    var carromStrikerKey by mutableStateOf("heart")
        private set
    var carromAuraKey by mutableStateOf("core")
        private set
    val boardTheme: BoardTheme
        get() = BoardThemes.get(boardKey)

    // Bumped whenever the profile photo changes, so avatars reload.
    var dpVersion by mutableStateOf(0)
        private set

    fun init(c: Context) {
        sp = c.getSharedPreferences("akrplay", Context.MODE_PRIVATE)
        dpFile = File(c.filesDir, "dp.jpg")
        gamesFile = File(c.filesDir, "games.json")
        sp.edit().remove("games_cache").apply()
        themeMode = sp.getString("theme", "system") ?: "system"
        accent = sp.getString("accent", "lavender") ?: "lavender"
        playerName = sp.getString("name", "") ?: ""
        sound = sp.getBoolean("sound", true)
        boardKey = sp.getString("board", "glass") ?: "glass"
        pieceSet = sp.getString("pieces", PieceSets.CLASSIC) ?: PieceSets.CLASSIC
        carromBoard = sp.getString("carrom_board", "glass") ?: "glass"
        carromTrail = sp.getString("carrom_trail", "galaxy") ?: "galaxy"
        carromStrikerKey = sp.getString("carrom_striker", "heart") ?: "heart"
        carromAuraKey = sp.getString("carrom_aura", "core") ?: "core"
        dpVersion = if (dpFile.exists()) 1 else 0
    }

    fun changeTheme(v: String) {
        themeMode = v
        sp.edit().putString("theme", v).apply()
    }

    fun changeAccent(v: String) {
        accent = v
        sp.edit().putString("accent", v).apply()
    }

    fun changeSound(v: Boolean) {
        sound = v
        sp.edit().putBoolean("sound", v).apply()
    }

    fun changePieceSet(v: String) {
        pieceSet = v
        sp.edit().putString("pieces", v).apply()
    }

    fun changeBoard(v: String) {
        boardKey = v
        sp.edit().putString("board", v).apply()
    }

    fun changeCarromStriker(v: String) {
        carromStrikerKey = v
        sp.edit().putString("carrom_striker", v).apply()
    }

    fun changeCarromAura(v: String) {
        carromAuraKey = v
        sp.edit().putString("carrom_aura", v).apply()
    }

    fun changeCarromTrail(v: String) {
        carromTrail = v
        sp.edit().putString("carrom_trail", v).apply()
    }

    fun changeCarromBoard(v: String) {
        carromBoard = v
        sp.edit().putString("carrom_board", v).apply()
    }

    fun changeName(v: String) {
        playerName = v
        sp.edit().putString("name", v).apply()
    }

    fun hasDp(): Boolean = dpVersion > 0 && dpFile.exists()

    // Decoded once per dpVersion: list cards call this every time they scroll into view,
    // and decoding the file each time made scrolling lag.
    private var dpCache: ImageBitmap? = null
    private var dpCacheVer = -1

    fun loadDp(): ImageBitmap? {
        val v = dpVersion
        if (v == dpCacheVer) return dpCache
        val bmp = try {
            if (dpFile.exists()) BitmapFactory.decodeFile(dpFile.path)?.asImageBitmap() else null
        } catch (e: Exception) {
            null
        }
        dpCache = bmp
        dpCacheVer = v
        return bmp
    }

    // Saves the square cut in DpAdjuster.
    fun saveDp(square: Bitmap) {
        try {
            FileOutputStream(dpFile).use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            dpVersion += 1
        } catch (e: Exception) {
            // keep the old photo if the new one can't be read
        }
    }

    fun removeDp() {
        dpFile.delete()
        dpVersion += 1
    }

    // Which AI you chose to play against, remembered per game on this phone.
    fun aiFor(id: String): String = sp.getString("ai_$id", "claude") ?: "claude"

    fun setAi(id: String, v: String) {
        sp.edit().putString("ai_$id", v).apply()
    }

    // The token you give an AI for one match, kept so you can copy it again later.
    fun gameToken(id: String, side: String): String {
        val raw = sp.getString("tk_${id}_$side", "") ?: ""
        // A token saved as plain text by an older version gets sealed the first time it is read.
        if (raw.isNotEmpty() && !raw.startsWith("v1:")) {
            val sealed = Vault.seal(raw)
            if (sealed != raw) sp.edit().putString("tk_${id}_$side", sealed).apply()
        }
        return Vault.open(raw)
    }

    fun setGameToken(id: String, side: String, v: String) {
        sp.edit().putString("tk_${id}_$side", Vault.seal(v)).apply()
    }

    fun clearGameTokens(id: String) {
        sp.edit().remove("tk_${id}_w").remove("tk_${id}_b").apply()
    }

    // Every game loaded so far, kept as a file so the screens can show it instantly.
    fun readGames(): String = try {
        if (gamesFile.exists()) gamesFile.readText() else ""
    } catch (e: Exception) {
        ""
    }

    fun writeGames(v: String) {
        try {
            gamesFile.writeText(v)
        } catch (e: Exception) {
            // the list just loads from the server next time
        }
    }

    // A finished game's tokens are dead (the server revokes them), so forget them.
    fun dropTokensOfFinished(ids: List<String>) {
        val e = sp.edit()
        var any = false
        for (id in ids) {
            for (s in listOf("w", "b")) {
                if (sp.contains("tk_${id}_$s")) {
                    e.remove("tk_${id}_$s")
                    any = true
                }
            }
        }
        if (any) e.apply()
    }
}
