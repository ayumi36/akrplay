package com.akirou.akrplay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        loadCarromWood(applicationContext)
        Sfx.init(applicationContext)
        setContent {
            val dark = isDarkTheme()
            var splash by rememberSaveable { mutableStateOf(true) }
            DisposableEffect(dark, splash) {
                val clear = android.graphics.Color.TRANSPARENT
                val d = dark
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
    val pageBg = rememberPageBg()
    var openId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(0) }
    var chessOpen by remember { mutableStateOf(false) }
    var tttOpen by remember { mutableStateOf(false) }
    var carromOpen by remember { mutableStateOf(false) }
    var createOpen by remember { mutableStateOf(false) }
    var appearance by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf<List<GameSummary>?>(Api.cachedList()) }
    var feedError by remember { mutableStateOf<String?>(null) }
    var user by remember { mutableStateOf(AuthRepo.auth.currentUser) }
    DisposableEffect(Unit) {
        val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener {
            user = it.currentUser
            if (it.currentUser == null) {
                openId = null
                chessOpen = false
                tttOpen = false
                carromOpen = false
                createOpen = false
                appearance = false
                settings = false
                tab = 0
                games = null
            }
        }
        AuthRepo.auth.addAuthStateListener(l)
        onDispose { AuthRepo.auth.removeAuthStateListener(l) }
    }

    // One shared games feed for every tab (Games, History, Profile stats, the chess list).
    // It pauses while the app is in the background, and only signs you out after three 401s in a row
    // (a single hiccup never does).
    val signedIn = user != null
    val owner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(true) }
    DisposableEffect(owner) {
        val ob = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) resumed = true
            else if (e == Lifecycle.Event.ON_STOP) resumed = false
        }
        owner.lifecycle.addObserver(ob)
        onDispose { owner.lifecycle.removeObserver(ob) }
    }
    LaunchedEffect(signedIn, resumed) {
        if (!signedIn || !resumed) return@LaunchedEffect
        var strikes = 0
        var tag = ""
        while (true) {
            try {
                val (l, t) = Api.listLive(tag)
                tag = t
                games = l
                feedError = null
                strikes = 0
                Store.dropTokensOfFinished(l.filter { it.over }.map { it.id })
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.code == 401 && ++strikes >= 3) {
                    AuthRepo.signOut()
                    return@LaunchedEffect
                }
                feedError = e.message
            } catch (e: Exception) {
                feedError = "No connection"
            }
            // The server holds each request until something changes, so a short pause is enough.
            // No tag means an older server: fall back to the 5s timer.
            delay(if (feedError != null) 15000L else if (tag.isEmpty()) 5000L else 300L)
        }
    }

    // Fetches the games older than the first page once, then they stay in the cache.
    LaunchedEffect(signedIn, resumed, Api.hasMore) {
        if (!signedIn || !resumed || !Api.hasMore) return@LaunchedEffect
        try {
            Api.syncOlder { games = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // tried again the next time the app is opened; History still has Load more
        }
    }

    if (user == null) {
        AuthScreen()
        return
    }

    // The game screen paints its own backdrop under the system bars and pads itself.
    // The Profile tab paints its own backdrop edge to edge (hero under the status bar), so the root adds no padding for it.
    val profileTab = openId == null && !createOpen && !tttOpen && !carromOpen && !chessOpen && tab >= 2
    // Carrom: the room just made (the games feed may not list it yet) and the offline game, if one is open.
    var carromRoom by remember { mutableStateOf<String?>(null) }
    var carromLocal by remember { mutableStateOf<String?>(null) }

    val barsPad = when {
        openId != null || (carromOpen && carromLocal != null) || profileTab -> Modifier
        else -> Modifier.systemBarsPadding()
    }
    // Every screen except the live game sits on the same lavender page tint as the Profile.
    Box(Modifier.fillMaxSize().background(if (openId != null) pal.bg else pageBg).then(barsPad)) {
        val open = openId
        when {
            open != null && (open == carromRoom || games?.any { it.id == open && it.kind == "carrom" } == true) -> {
                BackHandler { openId = null }
                CarromScreen(onBack = { openId = null }, openId = open)
            }
            open != null -> {
                BackHandler { openId = null }
                GameScreen(open, onBack = { openId = null })
            }
            createOpen -> {
                BackHandler { createOpen = false }
                CreateScreen(
                    onBack = { createOpen = false },
                    onOpen = {
                        createOpen = false
                        openId = it
                    },
                )
            }
            tttOpen -> {
                BackHandler { tttOpen = false }
                TttGamesScreen(
                    games = games,
                    feedError = feedError,
                    onBack = { tttOpen = false },
                    onOpen = { openId = it },
                )
            }
            carromOpen && carromLocal != null -> {
                BackHandler { carromLocal = null }
                CarromScreen(onBack = { carromLocal = null }, bot = carromLocal == "bot")
            }
            carromOpen -> {
                BackHandler { carromOpen = false }
                CarromGamesScreen(
                    games = games,
                    feedError = feedError,
                    onBack = { carromOpen = false },
                    onOpen = { carromRoom = it; openId = it },
                    onLocal = { carromLocal = if (it) "bot" else "two" },
                )
            }
            chessOpen -> {
                BackHandler { chessOpen = false }
                ChessGamesScreen(
                    games = games?.filter { it.kind != "ttt" && it.kind != "carrom" },
                    feedError = feedError,
                    onBack = { chessOpen = false },
                    onOpen = { openId = it },
                    onCreate = { createOpen = true },
                )
            }
            else -> {
                BackHandler(enabled = tab != 0) { tab = 0 }
                when (tab) {
                    0 -> GamesTab(games, onOpenChess = { chessOpen = true }, onOpenTtt = { tttOpen = true }, onOpenCarrom = { carromOpen = true })
                    1 -> HistoryScreen(games, onOpen = { openId = it }, onMore = { games = Api.older() })
                    else -> ProfileScreen(games, onSettings = { settings = true }, onHistory = { tab = 1 })
                }
                PillNav(tab, { tab = it }, Modifier.align(Alignment.BottomCenter).then(if (profileTab) Modifier.navigationBarsPadding() else Modifier).padding(bottom = 20.dp))
            }
        }
        // Settings and Appearance slide in over the tabs, and slide back out on close.
        SlidePage(settings, pageBg) {
            BackHandler(enabled = settings) { settings = false }
            SettingsScreen(
                onBack = { settings = false },
                onAppearance = { appearance = true },
                onSignOut = { AuthRepo.signOut() },
            )
        }
        SlidePage(appearance, pageBg) {
            BackHandler(enabled = appearance) { appearance = false }
            AppearanceScreen(onBack = { appearance = false })
        }
    }
}

@Composable
private fun SlidePage(visible: Boolean, bg: Color, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(280)),
    ) {
        // The empty tap handler stops touches reaching the screen underneath
        Box(Modifier.fillMaxSize().background(bg).pointerInput(Unit) { detectTapGestures { } }.systemBarsPadding()) {
            content()
        }
    }
}
