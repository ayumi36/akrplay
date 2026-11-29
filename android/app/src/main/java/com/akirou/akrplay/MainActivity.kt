package com.akirou.akrplay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        Api.token = Store.token
        setContent {
            val dark = isDarkTheme()
            DisposableEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                this@MainActivity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            AppTheme {
                Root()
            }
        }
    }
}

@Composable
fun Root() {
    val pal = LocalPal.current
    var token by remember { mutableStateOf(Store.token) }
    var notice by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<String?>(null) }
    var settings by remember { mutableStateOf(false) }
    var legacy by remember { mutableStateOf(false) }

    fun clearToken(msg: String) {
        Store.token = ""
        Api.token = ""
        notice = msg
        openId = null
        settings = false
        legacy = false
        token = ""
    }

    if (token.isBlank() && !legacy) {
        AuthScreen(onGuest = { legacy = true })
        return
    }

    Box(Modifier.fillMaxSize().background(pal.bg).systemBarsPadding()) {
        if (token.isBlank()) BackHandler { legacy = false }
        val open = openId
        when {
            token.isBlank() -> ConnectScreen(notice) { t ->
                Store.token = t
                Api.token = t
                notice = ""
                token = t
            }
            settings -> {
                BackHandler { settings = false }
                SettingsScreen(onBack = { settings = false }, onDisconnect = { clearToken("") })
            }
            open == null -> HomeScreen(
                onOpen = { openId = it },
                onSettings = { settings = true },
                onExpired = { clearToken("Your token expired. Paste a new one.") },
            )
            else -> {
                BackHandler { openId = null }
                GameScreen(open, onBack = { openId = null })
            }
        }
    }
}
