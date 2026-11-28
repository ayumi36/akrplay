package com.akirou.akrplay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(applicationContext)
        Api.token = Store.token
        setContent {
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

    fun clearToken(msg: String) {
        Store.token = ""
        Api.token = ""
        notice = msg
        openId = null
        token = ""
    }

    Box(Modifier.fillMaxSize().background(pal.bg).systemBarsPadding()) {
        val open = openId
        when {
            token.isBlank() -> ConnectScreen(notice) { t ->
                Store.token = t
                Api.token = t
                notice = ""
                token = t
            }
            open == null -> HomeScreen(
                onOpen = { openId = it },
                onExpired = { clearToken("Your token expired. Paste a new one.") },
                onDisconnect = { clearToken("") },
            )
            else -> {
                BackHandler { openId = null }
                GameScreen(open, onBack = { openId = null })
            }
        }
    }
}
