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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        Api.token = Store.token
        setContent {
            val dark = isDarkTheme()
            var splash by rememberSaveable { mutableStateOf(true) }
            DisposableEffect(dark, splash) {
                val clear = android.graphics.Color.TRANSPARENT
                val d = dark || splash
                val style = if (d) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                this@MainActivity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    Root()
                    if (splash) AkSplash { splash = false }
                }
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
    var tab by remember { mutableStateOf(0) }
    var chessOpen by remember { mutableStateOf(false) }
    var appearance by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf<List<GameSummary>?>(Api.cachedList()) }
    var feedError by remember { mutableStateOf<String?>(null) }
    var user by remember { mutableStateOf(AuthRepo.auth.currentUser) }
    DisposableEffect(Unit) {
        val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener {
            user = it.currentUser
            if (it.currentUser == null) {
                token = ""
                Api.token = ""
                openId = null
                chessOpen = false
                appearance = false
                tab = 0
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
        chessOpen = false
        appearance = false
        tab = 0
        token = ""
    }

    // One shared games feed for every tab (Games, History, Profile stats, the chess list).
    val signedIn = user != null && token.isNotBlank()
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        while (true) {
            try {
                games = Api.list()
                feedError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.code == 401) {
                    clearToken("")
                    return@LaunchedEffect
                }
                feedError = e.message
            } catch (e: Exception) {
                feedError = "No connection"
            }
            delay(5000)
        }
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
            open != null -> {
                BackHandler { openId = null }
                GameScreen(open, onBack = { openId = null })
            }
            appearance -> {
                BackHandler { appearance = false }
                AppearanceScreen(onBack = { appearance = false })
            }
            chessOpen -> {
                BackHandler { chessOpen = false }
                ChessGamesScreen(
                    games = games,
                    feedError = feedError,
                    onBack = { chessOpen = false },
                    onOpen = { openId = it },
                )
            }
            else -> {
                BackHandler(enabled = tab != 0) { tab = 0 }
                when (tab) {
                    0 -> GamesTab(games, onOpenChess = { chessOpen = true })
                    1 -> HistoryScreen(games, onOpen = { openId = it })
                    else -> ProfileScreen(games, onAppearance = { appearance = true }, onDisconnect = { AuthRepo.signOut() })
                }
                PillNav(tab, { tab = it }, Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
            }
        }
    }
}
