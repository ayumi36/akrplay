package com.akirou.akrplay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException

// Shown right after sign-in while the app gets this player's own game token from the server.
// No pasting: the token is tied to the signed-in account, so every player has their own games.
@Composable
fun LinkScreen(notice: String, onSignOut: () -> Unit, onLinked: (String) -> Unit) {
    val pal = LocalPal.current
    var error by remember { mutableStateOf(notice) }
    var busy by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        busy = true
        error = ""
        try {
            val idToken = AuthRepo.auth.currentUser?.getIdToken(true)?.await()?.token
                ?: throw IllegalStateException("You are signed out.")
            val t = Api.link(idToken)
            Api.token = t
            onLinked(t)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            error = e.message ?: "Error ${e.code}"
        } catch (e: IOException) {
            error = "Can't reach the server."
        } catch (e: Exception) {
            error = AuthRepo.errorText(e)
        }
        busy = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            buildAnnotatedString {
                append("Akr")
                withStyle(SpanStyle(color = Lavender)) { append("Play") }
            },
            color = pal.fg,
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Text(if (busy) "Setting up your games\u2026" else "Couldn't set up your games.", color = pal.dim, fontSize = 17.sp)
        if (error.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = pal.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        if (!busy) {
            Spacer(Modifier.height(24.dp))
            AppButton("Try again", onClick = { attempt += 1 }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(18.dp))
        Text("Sign out", color = pal.dim, fontSize = 15.sp, modifier = Modifier.clickable { onSignOut() })
    }
}
