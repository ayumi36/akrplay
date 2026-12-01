package com.akirou.akrplay

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import java.io.IOException

// Shown right after sign-in while the app gets this player's own game token from the server.
// No pasting: the token is tied to the signed-in account, so every player has their own games.
//
// Loading: icon with a spinning gradient ring + pulsing glow, drifting background light, a
// shimmer bar and status lines that change every couple of seconds.
// Error: the same screen turns red-ish with a "!" badge, the reason, Try again and Sign out.

private val LinkRed = Color(0xFFE5484D)
private val LinkBlue = Color(0xFF2D5BFF)
private val LinkMsgs = listOf("Connecting to your account", "Getting your games ready", "Almost there")

@Composable
fun LinkScreen(notice: String, onSignOut: () -> Unit, onLinked: (String) -> Unit) {
    val pal = LocalPal.current
    var error by remember { mutableStateOf(notice) }
    var busy by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        busy = true
        error = ""
        step = 0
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

    // Status line rotates while loading.
    LaunchedEffect(busy) {
        while (busy) {
            delay(1800)
            step = (step + 1) % LinkMsgs.size
        }
    }

    val accent = Lavender
    val inf = rememberInfiniteTransition(label = "link")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val sweep by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "sweep")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        // Soft drifting light behind everything.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val glowTop = if (busy) accent else LinkRed
            val c1 = Offset(w * (0.15f + 0.30f * drift), h * 0.16f)
            drawCircle(
                Brush.radialGradient(listOf(glowTop.copy(alpha = 0.26f), Color.Transparent), center = c1, radius = w * 0.95f),
                radius = w * 0.95f,
                center = c1,
            )
            val c2 = Offset(w * (0.95f - 0.30f * drift), h * 0.88f)
            drawCircle(
                Brush.radialGradient(listOf(LinkBlue.copy(alpha = 0.18f), Color.Transparent), center = c2, radius = w),
                radius = w,
                center = c2,
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(28.dp)
                .graphicsLayer {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 40f
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Logo with spinning ring.
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.minDimension
                    val c = center
                    val tone = if (busy) accent else LinkRed

                    val gr = s * 0.62f * (1f + 0.08f * pulse)
                    drawCircle(
                        Brush.radialGradient(listOf(tone.copy(alpha = 0.34f), Color.Transparent), center = c, radius = gr),
                        radius = gr,
                        center = c,
                    )

                    val stroke = 4.dp.toPx()
                    val inset = stroke / 2f + 2.dp.toPx()
                    val tl = Offset(inset, inset)
                    val sz = Size(s - 2f * inset, s - 2f * inset)
                    drawArc(pal.line, 0f, 360f, false, tl, sz, style = Stroke(stroke))
                    if (busy) {
                        rotate(spin, c) {
                            drawArc(
                                Brush.sweepGradient(0f to Color.Transparent, 0.75f to accent, 1f to accent, center = c),
                                0f,
                                270f,
                                false,
                                tl,
                                sz,
                                style = Stroke(stroke, cap = StrokeCap.Round),
                            )
                        }
                    } else {
                        drawArc(LinkRed.copy(alpha = 0.55f), 0f, 360f, false, tl, sz, style = Stroke(stroke))
                    }
                }
                Image(
                    painterResource(R.mipmap.ic_launcher),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            val sc = if (busy) 1f + 0.05f * pulse else 1f
                            scaleX = sc
                            scaleY = sc
                        }
                        .clip(RoundedCornerShape(percent = 22)),
                )
                if (!busy) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(LinkRed)
                            .border(3.dp, pal.bg, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("!", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(26.dp))
            Text(
                buildAnnotatedString {
                    append("AKR ")
                    withStyle(SpanStyle(color = accent)) { append("Play") }
                },
                color = pal.fg,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(18.dp))

            Crossfade(targetState = busy, label = "linkState") { loading ->
                if (loading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Setting up your games", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Crossfade(targetState = step, label = "linkMsg") { i ->
                            Text(LinkMsgs[i], color = pal.dim, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(24.dp))
                        Canvas(Modifier.width(160.dp).height(4.dp)) {
                            val w = size.width
                            val h = size.height
                            drawRoundRect(pal.line, size = size, cornerRadius = CornerRadius(h / 2f))
                            val segW = w * 0.4f
                            val x = -segW + (w + segW) * sweep
                            clipRect(0f, 0f, w, h) {
                                drawRoundRect(
                                    Brush.horizontalGradient(listOf(Color.Transparent, accent, Color.Transparent), startX = x, endX = x + segW),
                                    topLeft = Offset(x, 0f),
                                    size = Size(segW, h),
                                    cornerRadius = CornerRadius(h / 2f),
                                )
                            }
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Couldn't set up your games", color = pal.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        if (error.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LinkRed.copy(alpha = 0.10f))
                                    .border(1.dp, LinkRed.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    error,
                                    color = pal.fg,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        AppButton("Try again", onClick = { attempt += 1 }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text("Sign out", color = pal.dim, fontSize = 15.sp, modifier = Modifier.clickable { onSignOut() }.padding(8.dp))
        }
    }
}
