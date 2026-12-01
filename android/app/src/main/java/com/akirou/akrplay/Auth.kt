package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Login screen: full-screen background art (logo + waves) with two buttons drawn in code,
// Continue with Google and Continue as Guest. Each button has its own spinner, so only the
// button you tapped shows "Please wait".
//
// Backgrounds are looked up by name so the app still builds before the art is added:
//   res/drawable-nodpi/login_light_bg.webp  (light theme)
//   res/drawable-nodpi/login_dark_bg.webp   (dark theme)
// Until a file exists, a plain gradient is shown instead.

private val ErrRed = Color(0xFFE5484D)

@Composable
private fun GoogleG(modifier: Modifier = Modifier) {
    Canvas(modifier.size(26.dp)) {
        val s = size.minDimension
        val w = s * 0.20f
        val r = (s - w) / 2f
        val tl = Offset(w / 2f, w / 2f)
        val sz = Size(2f * r, 2f * r)
        val st = Stroke(width = w)
        val blue = Color(0xFF4285F4)
        drawArc(Color(0xFFEA4335), 215f, 105f, false, tl, sz, style = st)
        drawArc(Color(0xFFFBBC05), 135f, 80f, false, tl, sz, style = st)
        drawArc(Color(0xFF34A853), 45f, 90f, false, tl, sz, style = st)
        drawArc(blue, 0f, 45f, false, tl, sz, style = st)
        drawRect(blue, Offset(s / 2f, s / 2f - w / 2f), Size(s / 2f, w))
    }
}

@Composable
private fun GamepadIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(28.dp)) {
        val s = size.minDimension / 24f
        val st = Stroke(width = 1.7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(7f * s, 7f * s)
            quadraticBezierTo(12f * s, 5.5f * s, 17f * s, 7f * s)
            cubicTo(20f * s, 8f * s, 21.5f * s, 14f * s, 21f * s, 17f * s)
            quadraticBezierTo(20.5f * s, 19.5f * s, 18.5f * s, 19f * s)
            quadraticBezierTo(16f * s, 18.5f * s, 14.5f * s, 16.5f * s)
            lineTo(9.5f * s, 16.5f * s)
            quadraticBezierTo(8f * s, 18.5f * s, 5.5f * s, 19f * s)
            quadraticBezierTo(3.5f * s, 19.5f * s, 3f * s, 17f * s)
            cubicTo(2.5f * s, 14f * s, 4f * s, 8f * s, 7f * s, 7f * s)
            close()
        }
        drawPath(body, tint, style = st)
        // d-pad
        drawLine(tint, Offset(6f * s, 11.5f * s), Offset(10f * s, 11.5f * s), strokeWidth = 1.7f * s, cap = StrokeCap.Round)
        drawLine(tint, Offset(8f * s, 9.5f * s), Offset(8f * s, 13.5f * s), strokeWidth = 1.7f * s, cap = StrokeCap.Round)
        // buttons
        drawCircle(tint, 1f * s, Offset(16f * s, 10f * s))
        drawCircle(tint, 1f * s, Offset(18f * s, 12f * s))
        drawCircle(tint, 1f * s, Offset(16f * s, 14f * s))
    }
}

@Composable
private fun AuthBackdrop(dark: Boolean) {
    val ctx = LocalContext.current
    val name = if (dark) "login_dark_bg" else "login_light_bg"
    val res = remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
    if (res != 0) {
        Image(
            painterResource(res),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    } else {
        val colors = if (dark) {
            listOf(Color(0xFF0A0616), Color(0xFF120A2A), Color(0xFF2B1B6B))
        } else {
            listOf(Color(0xFFD7EBFF), Color(0xFFF2F5FF), Color(0xFF8FB4FF))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)), contentAlignment = Alignment.Center) {
            Text("AKR Play", color = if (dark) Color.White else Color(0xFF0A1F6B), fontSize = 40.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// Icon (or this button's own spinner while it is the one signing in) + label.
@Composable
private fun PillContent(loading: Boolean, label: String, textColor: Color, spinnerColor: Color, icon: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(color = spinnerColor, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
            } else {
                icon()
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            if (loading) "Please wait\u2026" else label,
            color = textColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ErrorBanner(text: String, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFFF4F4))
            .border(1.dp, ErrRed.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable { onDismiss() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(ErrRed), contentAlignment = Alignment.Center) {
            Text("!", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, color = Color(0xFF7A1D1D), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
fun AuthScreen() {
    val view = LocalView.current
    val dark = isDarkTheme()
    DisposableEffect(dark) {
        val win = (view.context as? android.app.Activity)?.window
        val ctl = if (win != null) WindowCompat.getInsetsController(win, view) else null
        val prevStatus = ctl?.isAppearanceLightStatusBars
        val prevNav = ctl?.isAppearanceLightNavigationBars
        ctl?.isAppearanceLightStatusBars = !dark
        ctl?.isAppearanceLightNavigationBars = !dark
        onDispose {
            if (ctl != null && prevStatus != null && prevNav != null) {
                ctl.isAppearanceLightStatusBars = prevStatus
                ctl.isAppearanceLightNavigationBars = prevNav
            }
        }
    }

    // Which button is signing in right now: "google", "guest" or "" (none).
    var active by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    fun run(kind: String, block: suspend () -> Unit) {
        if (active.isNotEmpty()) return
        scope.launch {
            active = kind
            msg = ""
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                msg = AuthRepo.errorText(e)
            }
            active = ""
        }
    }

    Box(Modifier.fillMaxSize()) {
        AuthBackdrop(dark)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
        ) {
            if (msg.isNotBlank()) {
                ErrorBanner(msg) { msg = "" }
                Spacer(Modifier.height(14.dp))
            }

            // Continue with Google
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .alpha(if (active.isNotEmpty() && active != "google") 0.55f else 1f)
                    .shadow(10.dp, CircleShape, ambientColor = Color(0x33305BFF), spotColor = Color(0x33305BFF))
                    .clip(CircleShape)
                    .background(Color(0xFFF8FAFF))
                    .clickable { run("google") { AuthRepo.google(ctx) } },
            ) {
                PillContent(
                    loading = active == "google",
                    label = "Continue with Google",
                    textColor = Color(0xFF14141F),
                    spinnerColor = Color(0xFF4285F4),
                ) { GoogleG() }
            }

            Spacer(Modifier.height(12.dp))

            // Continue as Guest
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .alpha(if (active.isNotEmpty() && active != "guest") 0.55f else 1f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    .clickable { run("guest") { AuthRepo.guest() } },
            ) {
                PillContent(
                    loading = active == "guest",
                    label = "Continue as Guest",
                    textColor = Color.White,
                    spinnerColor = Color.White,
                ) { GamepadIcon(Color.White) }
            }
        }
    }
}
