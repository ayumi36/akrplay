package com.akirou.akrplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Login screen. Design only for now: Log In, Forgot password, Google, AKR and Guest do nothing yet,
// except Guest, which temporarily opens the old Game-token screen so the app stays usable.

// Light / dark palette. authDark is set by AuthScreen from the app theme.
private var authDark by mutableStateOf(false)
private val Ink get() = if (authDark) Color(0xFFF4F0FF) else Color(0xFF1E1A3C)
private val IconInk get() = if (authDark) Color(0xFFDCD3F5) else Color(0xFF3B3856)
private val Hint get() = if (authDark) Color(0xFF9A92B8) else Color(0xFF77718F)
private val Deep get() = if (authDark) Color(0xFFB79CFF) else Color(0xFF4B1FB8)
private val Edge get() = if (authDark) Color(0x66A67DF3) else Color(0xFFB7A0EE)
private val LogoInk get() = if (authDark) Color(0xFFF2EEFF) else Color(0xFF22096E)
private val LogoGlow get() = if (authDark) Color(0x99A67DF3) else Color(0x66A67DF3)
private val FieldBg get() = if (authDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.35f)
private val RoundBg get() = if (authDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
private val RoundEdge get() = if (authDark) Color(0x55A67DF3) else Color(0x66B7A0EE)
private val Rule get() = if (authDark) Color(0xFF4F4770) else Color(0xFF8C86A8)

// AKR wordmark as polygons, x/y normalised to the logo box (1027 x 299).
private val LOGO = listOf(
    floatArrayOf(0.191f, 0.000f, 0.369f, 0.880f, 0.316f, 0.880f, 0.191f, 0.274f, 0.057f, 0.880f, 0.000f, 0.880f),
    floatArrayOf(0.377f, 0.020f, 0.423f, 0.020f, 0.423f, 0.880f, 0.377f, 0.880f),
    floatArrayOf(0.662f, 0.017f, 0.569f, 0.017f, 0.426f, 0.441f, 0.581f, 0.880f, 0.654f, 0.880f, 0.496f, 0.431f),
    floatArrayOf(
        0.696f, 0.020f, 0.878f, 0.017f, 0.901f, 0.029f, 0.922f, 0.065f, 0.938f, 0.121f, 0.949f, 0.192f,
        0.952f, 0.271f, 0.949f, 0.349f, 0.938f, 0.420f, 0.922f, 0.477f, 0.901f, 0.513f, 0.878f, 0.525f,
        0.805f, 0.475f, 0.999f, 1.000f, 0.869f, 0.876f, 0.696f, 0.425f, 0.878f, 0.398f, 0.889f, 0.389f,
        0.899f, 0.371f, 0.907f, 0.344f, 0.913f, 0.309f, 0.914f, 0.271f, 0.913f, 0.233f, 0.907f, 0.198f,
        0.899f, 0.171f, 0.889f, 0.153f, 0.878f, 0.151f, 0.734f, 0.151f,
    ),
)

@Composable
fun AkrWordmark(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1027f / 299f)) {
        val w = size.width
        val h = size.height
        for (pts in LOGO) {
            val p = Path()
            for (i in 0 until pts.size / 2) {
                val x = pts[2 * i] * w
                val y = pts[2 * i + 1] * h
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, LogoGlow, style = Stroke(width = 7f, join = StrokeJoin.Round))
            drawPath(p, LogoInk)
        }
    }
}

@Composable
private fun Ico(kind: String, modifier: Modifier = Modifier, tint: Color = IconInk) {
    Canvas(modifier.size(24.dp)) {
        val s = size.minDimension / 24f
        val st = Stroke(width = 1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            "mail" -> {
                drawRoundRect(tint, Offset(2.5f * s, 5f * s), Size(19f * s, 14f * s), CornerRadius(3f * s), style = st)
                val p = Path().apply {
                    moveTo(3.5f * s, 7.5f * s)
                    lineTo(12f * s, 13.5f * s)
                    lineTo(20.5f * s, 7.5f * s)
                }
                drawPath(p, tint, style = st)
            }
            "lock" -> {
                drawRoundRect(tint, Offset(4.5f * s, 10.5f * s), Size(15f * s, 10f * s), CornerRadius(2.5f * s), style = st)
                drawArc(tint, 180f, 180f, false, Offset(8f * s, 4f * s), Size(8f * s, 8f * s), style = st)
                drawLine(tint, Offset(8f * s, 8f * s), Offset(8f * s, 10.5f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                drawLine(tint, Offset(16f * s, 8f * s), Offset(16f * s, 10.5f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                drawCircle(tint, 1.4f * s, Offset(12f * s, 15.5f * s))
            }
            "eye", "eye-off" -> {
                val p = Path().apply {
                    moveTo(2.5f * s, 12f * s)
                    quadraticBezierTo(12f * s, 3f * s, 21.5f * s, 12f * s)
                    quadraticBezierTo(12f * s, 21f * s, 2.5f * s, 12f * s)
                }
                drawPath(p, tint, style = st)
                drawCircle(tint, 3f * s, Offset(12f * s, 12f * s), style = st)
                if (kind == "eye-off") {
                    drawLine(tint, Offset(4.5f * s, 4.5f * s), Offset(19.5f * s, 19.5f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                }
            }
            "person" -> {
                drawCircle(tint, 4f * s, Offset(12f * s, 8f * s), style = st)
                val p = Path().apply {
                    moveTo(4.5f * s, 20.5f * s)
                    lineTo(4.5f * s, 19f * s)
                    quadraticBezierTo(4.5f * s, 14.5f * s, 12f * s, 14.5f * s)
                    quadraticBezierTo(19.5f * s, 14.5f * s, 19.5f * s, 19f * s)
                    lineTo(19.5f * s, 20.5f * s)
                    close()
                }
                drawPath(p, tint, style = st)
            }
        }
    }
}

@Composable
private fun GoogleG(modifier: Modifier = Modifier) {
    Canvas(modifier.size(30.dp)) {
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
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    icon: String,
    keyboard: KeyboardType,
    password: Boolean = false,
) {
    var shown by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(FieldBg)
            .border(1.dp, Edge, CircleShape)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Hint, fontSize = 17.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Ink, fontSize = 17.sp),
                cursorBrush = SolidColor(Deep),
                visualTransformation = if (password && !shown) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (password) {
            Box(
                Modifier
                    .size(32.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { shown = !shown },
                contentAlignment = Alignment.Center,
            ) {
                Ico(if (shown) "eye" else "eye-off")
            }
        }
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(66.dp)
            .shadow(8.dp, CircleShape, ambientColor = Color(0x44A67DF3), spotColor = Color(0x44A67DF3))
            .clip(CircleShape)
            .background(RoundBg)
            .border(1.dp, RoundEdge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun DarkBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0616), Color(0xFF0E0820), Color(0xFF080512))))
        drawRect(Brush.radialGradient(listOf(Color(0x66A67DF3), Color.Transparent), center = Offset(0f, 0f), radius = size.width * 0.9f))
        drawRect(Brush.radialGradient(listOf(Color(0x558E62F2), Color.Transparent), center = Offset(size.width, size.height), radius = size.width))
    }
}

@Composable
fun AuthScreen() {
    val view = LocalView.current
    val dark = isDarkTheme()
    authDark = dark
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

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var signUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var msgOk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    fun run(block: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            msg = ""
            msgOk = false
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                msg = AuthRepo.errorText(e)
            }
            busy = false
        }
    }
    val screenH = LocalConfiguration.current.screenHeightDp.dp

    Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF080512) else Color(0xFFF1EAFE))) {
        if (dark) {
            DarkBackdrop()
        } else {
            Image(
                painterResource(R.drawable.auth_bg),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(screenH * 0.14f))
            AkrWordmark(Modifier.width(240.dp))
            Spacer(Modifier.height(56.dp))
            if (signUp) {
                AuthField(username, { v -> username = v.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) }, "Username", "person", KeyboardType.Text)
                Spacer(Modifier.height(14.dp))
            }
            AuthField(email, { email = it }, "Email", "mail", KeyboardType.Email)
            Spacer(Modifier.height(14.dp))
            AuthField(password, { password = it }, "Password", "lock", KeyboardType.Password, password = true)
            Spacer(Modifier.height(12.dp))
            Text(
                "Forget Password?",
                color = Deep,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 8.dp)
                    .clickable {
                        run {
                            AuthRepo.reset(email.trim())
                            msg = "Reset link sent. Check your email."
                            msgOk = true
                        }
                    },
            )
            if (msg.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(msg, color = if (msgOk) Deep else Color(0xFFD64545), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(22.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(14.dp, CircleShape, ambientColor = Color(0x66A67DF3), spotColor = Color(0x66A67DF3))
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFC9ABFB), Color(0xFF8E62F2))))
                    .clickable {
                        run {
                            if (signUp) AuthRepo.signUp(email.trim(), password, username) else AuthRepo.signIn(email.trim(), password)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (busy) "Please wait\u2026" else if (signUp) "Create Account" else "Log In", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Row {
                Text(if (signUp) "Already have an account? " else "New here? ", color = Hint, fontSize = 15.sp)
                Text(
                    if (signUp) "Log in" else "Create account",
                    color = Deep,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        signUp = !signUp
                        msg = ""
                    },
                )
            }
            Spacer(Modifier.height(26.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(Rule))
                Text("Or continue with", color = Hint, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 14.dp))
                Box(Modifier.weight(1f).height(1.dp).background(Rule))
            }
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                RoundButton(onClick = { run { AuthRepo.google(ctx) } }) { GoogleG() }
                RoundButton(onClick = {
                    msg = "Continue with AKR is coming soon."
                    msgOk = false
                }) {
                    Image(
                        painterResource(R.drawable.akr_logo),
                        contentDescription = "AKR",
                        modifier = Modifier.size(40.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                RoundButton(onClick = { run { AuthRepo.guest() } }) { Ico("person", Modifier.size(30.dp)) }
            }
            Spacer(Modifier.height(36.dp))
            Text("By continuing, you agree to our", color = Hint, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Row {
                Text("Terms of Service", color = Deep, fontSize = 15.sp, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { })
                Text(" and ", color = Hint, fontSize = 15.sp)
                Text("Privacy Policy.", color = Deep, fontSize = 15.sp, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { })
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
