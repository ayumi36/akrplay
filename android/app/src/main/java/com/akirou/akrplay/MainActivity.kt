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
    var user by remember { mutableStateOf(AuthRepo.auth.currentUser) }
    DisposableEffect(Unit) {
        val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener {
            user = it.currentUser
            if (it.currentUser == null) {
                token = ""
                Api.token = ""
                openId = null
                settings = false
            }
        }
        AuthRepo.auth.addAuthStateListener(l)
        onDispose { AuthRepo.auth.removeAuthStateListener(l) }
    }

    fun clearToken(msg: String) {
        Store.token = ""
        Api.token = ""
        notice = msg
        openId = null
        settings = false
        token = ""
    }

    if (user == null) {
        AuthScreen()
        return
    }

    Box(Modifier.fillMaxSize().background(pal.bg).systemBarsPadding()) {
        val open = openId
        when {
            token.isBlank() -> LinkScreen(notice, { AuthRepo.signOut() }) { t ->
                Store.token = t
                Api.token = t
                notice = ""
                token = t
            }
            settings -> {
                BackHandler { settings = false }
                SettingsScreen(onBack = { settings = false }, onDisconnect = { AuthRepo.signOut() })
            }
            open == null -> HomeScreen(
                onOpen = { openId = it },
                onSettings = { settings = true },
                onExpired = { clearToken("") },
            )
            else -> {
                BackHandler { openId = null }
                GameScreen(open, onBack = { openId = null })
            }
        }
    }
}
