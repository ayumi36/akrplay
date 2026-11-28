package com.akirou.akrplay

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Store {
    private lateinit var sp: SharedPreferences

    // UI settings are Compose state so the whole app redraws when they change.
    var themeMode by mutableStateOf("system")
        private set
    var accent by mutableStateOf("lavender")
        private set
    var playerName by mutableStateOf("")
        private set

    fun init(c: Context) {
        sp = c.getSharedPreferences("akrplay", Context.MODE_PRIVATE)
        themeMode = sp.getString("theme", "system") ?: "system"
        accent = sp.getString("accent", "lavender") ?: "lavender"
        playerName = sp.getString("name", "") ?: ""
    }

    fun setThemeMode(v: String) {
        themeMode = v
        sp.edit().putString("theme", v).apply()
    }

    fun setAccent(v: String) {
        accent = v
        sp.edit().putString("accent", v).apply()
    }

    fun setPlayerName(v: String) {
        playerName = v
        sp.edit().putString("name", v).apply()
    }

    // Which AI you chose to play against, remembered per game on this phone.
    fun aiFor(id: String): String = sp.getString("ai_$id", "claude") ?: "claude"

    fun setAi(id: String, v: String) {
        sp.edit().putString("ai_$id", v).apply()
    }

    var token: String
        get() = sp.getString("token", "") ?: ""
        set(v) {
            sp.edit().putString("token", v).apply()
        }
}
