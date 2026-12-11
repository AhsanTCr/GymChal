package com.example.features.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay
import kotlin.math.sin

private data class RainStreakSpec(
    val xFraction: Float,
    val ySeed: Float,
    val speedFactor: Float,
    val lengthDp: Float,
    val thicknessDp: Float,
    val alpha: Float,
    val isCyanTint: Boolean
)

private data class SnowFlakeSpec(
    val xFraction: Float,
    val ySeed: Float,
    val speedFactor: Float,
    val radiusDp: Float,
    val swayAmplitudeDp: Float,
    val swayFreq: Float,
    val phaseOffset: Float,
    val alpha: Float
)

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onNavigateToRegister: () -> Unit = {},
    onContinueWithoutSignIn: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.loginState.collectAsStateWithLifecycle()
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current
    val density = LocalDensity.current

    // 5-scene choreographed VIP sequence:
    // 1 -> Logo crest opens in the middle of the screen
    // 2 -> "GymChal" slides out from behind logo in luminous gradient colour
    // 3 -> Rain + snow surge; hero glides off top while Create Account moves into the middle
    // 4 -> Create Account glides off top while Sign In moves into the middle with rain/snow
    // 5 -> All elements sweep cleanly onto the final screen with deep lens focus behind
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        phase = 1
        delay(480)
        phase = 2
        delay(720)
        phase = 3
        delay(960)
        phase = 4
        delay(920)
        phase = 5
    }

    LaunchedEffect(state.isSigningIn, state.errorMessage, state.infoMessage) {
        if (state.isSigningIn || !state.errorMessage.isNullOrBlank() || !state.infoMessage.isNullOrBlank()) {
            phase = 5
        }
    }

    val ringSweep by animateFloatAsState(
        targetValue = if (phase >= 1) 360f else 0f,
        animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        label = "vip_ring_sweep"
    )

    val stormIntensity by animateFloatAsState(
        targetValue = if (phase >= 3) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "vip_storm_intensity"
    )
    val focusPull by animateFloatAsState(
        targetValue = if (phase >= 5) 1f else 0f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "vip_focus_pull"
    )

    // Hero actor: Middle (1-2) -> Off top (3-4) -> Upper-middle final (5)
    val heroTargetY = when (phase) {
        0, 1, 2 -> 0.dp
        3, 4 -> (-440).dp
        else -> (-108).dp
    }
    val heroY by animateDpAsState(
        targetValue = heroTargetY,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 200f),
        label = "hero_y"
    )
    val heroAlpha by animateFloatAsState(
        targetValue = if (phase == 1 || phase == 2 || phase >= 5) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "hero_alpha"
    )
    val heroScale by animateFloatAsState(
        targetValue = when (phase) {
            0 -> 0.42f
            1, 2 -> 1.02f
            3, 4 -> 0.86f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "hero_scale"
    )

    // Create Account actor: Off bottom (0-2) -> Middle (3) -> Off top (4) -> Final stack (5)
    val createTargetY = when {
        phase < 3 -> 380.dp
        phase == 3 -> 0.dp
        phase == 4 -> (-440).dp
        else -> 58.dp
    }
    val createY by animateDpAsState(
        targetValue = createTargetY,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 210f),
        label = "create_y"
    )
    val createAlpha by animateFloatAsState(
        targetValue = if (phase == 3 || phase >= 5) 1f else 0f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "create_alpha"
    )
    val createScale by animateFloatAsState(
        targetValue = if (phase == 3 || phase >= 5) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 220f),
        label = "create_scale"
    )

    // Sign In actor: Off bottom (0-3) -> Middle (4) -> Final stack (5)
    val signInTargetY = when {
        phase < 4 -> 400.dp
        phase == 4 -> 0.dp
        else -> 134.dp
    }
    val signInY by animateDpAsState(
        targetValue = signInTargetY,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 210f),
        label = "signin_y"
    )
    val signInAlpha by animateFloatAsState(
        targetValue = if (phase >= 4) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "signin_alpha"
    )
    val signInScale by animateFloatAsState(
        targetValue = if (phase >= 4) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "signin_scale"
    )

    // Continuous 60fps clock for fast rain + swirling snow
    var particleClockSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(phase >= 3) {
        if (phase >= 3) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        particleClockSec += dt
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    val rainStreaks = remember {
        List(38) { idx ->
            val h1 = ((idx * 73 + 19) % 100) / 100f
            val h2 = ((idx * 41 + 7) % 100) / 100f
            val h3 = ((idx * 29 + 11) % 10) / 10f
            RainStreakSpec(
                xFraction = 0.03f + h1 * 0.94f,
                ySeed = h2,
                speedFactor = 0.85f + h3 * 1.15f,
                lengthDp = 40f + h3 * 68f,
                thicknessDp = if (idx % 4 == 0) 2.0f else 1.25f,
                alpha = 0.24f + h3 * 0.36f,
                isCyanTint = idx % 2 == 0
            )
        }
    }

    val snowFlakes = remember {
        List(30) { idx ->
            val h1 = ((idx * 59 + 13) % 100) / 100f
            val h2 = ((idx * 83 + 31) % 100) / 100f
            val h3 = ((idx * 37 + 5) % 10) / 10f
            SnowFlakeSpec(
                xFraction = 0.04f + h1 * 0.92f,
                ySeed = h2,
                speedFactor = 0.75f + h3 * 0.85f,
                radiusDp = 1.6f + (idx % 4) * 0.85f,
                swayAmplitudeDp = 8f + (idx % 3) * 6f,
                swayFreq = 1.4f + h3 * 1.6f,
                phaseOffset = idx * 0.7f,
                alpha = 0.38f + h3 * 0.45f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "vip_shimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -340f,
        targetValue = 980f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vip_btn_shimmer"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vip_glow_pulse"
    )

    // Dedicated high-contrast VIP sapphire studio palette (crisp in every system theme)
    val studioBgTop = Color(0xFF060B17)
    val studioBgMid = Color(0xFF0E1B3B)
    val studioBgBottom = Color(0xFF050912)
    val royalAccent = Color(0xFF3B82F6)
    val cyanAccent = Color(0xFF38BDF8)
    val violetAccent = Color(0xFF818CF8)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(studioBgTop, studioBgMid, studioBgBottom)
                )
            )
    ) {
        // Depth Layer 0: Fast rain + luminous snow + soft focus aura behind
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
        ) {
            val w = size.width
            val h = size.height
            val focalY = h * 0.44f

            // Clean sapphire/cyan depth glow centered behind the hero
            val auraAlpha = (0.24f + focusPull * 0.16f) * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        royalAccent.copy(alpha = auraAlpha),
                        cyanAccent.copy(alpha = auraAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, focalY),
                    radius = size.minDimension * (0.50f + focusPull * 0.18f)
                ),
                center = Offset(w * 0.5f, focalY),
                radius = size.minDimension * (0.50f + focusPull * 0.18f)
            )

            // Phase 3+: Fast Rain + Drifting Snow
            if (stormIntensity > 0.01f) {
                val baseRainSpeed = 1040.dp.toPx() * 0.44f
                val baseSnowSpeed = 320.dp.toPx() * 0.55f
                val particleFade = stormIntensity * (1f - focusPull * 0.22f)

                rainStreaks.forEach { streak ->
                    val lenPx = streak.lengthDp.dp.toPx()
                    val travelSpan = h + lenPx * 2f
                    val speed = baseRainSpeed * streak.speedFactor
                    val endY = ((streak.ySeed * travelSpan + particleClockSec * speed) % travelSpan) - lenPx * 0.35f
                    val startY = endY - lenPx
                    val x = streak.xFraction * w
                    val driftX = -lenPx * 0.09f
                    val streakColor = if (streak.isCyanTint) cyanAccent else royalAccent
                    val a = streak.alpha * particleFade

                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                streakColor.copy(alpha = a * 0.45f),
                                streakColor.copy(alpha = a)
                            ),
                            start = Offset(x - driftX, startY),
                            end = Offset(x, endY)
                        ),
                        start = Offset(x - driftX, startY),
                        end = Offset(x, endY),
                        strokeWidth = streak.thicknessDp.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                snowFlakes.forEach { flake ->
                    val rPx = flake.radiusDp.dp.toPx()
                    val travelSpan = h + rPx * 6f
                    val speed = baseSnowSpeed * flake.speedFactor
                    val y = ((flake.ySeed * travelSpan + particleClockSec * speed) % travelSpan) - rPx * 3f
                    val sway = sin(particleClockSec * flake.swayFreq + flake.phaseOffset) *
                        flake.swayAmplitudeDp.dp.toPx()
                    val x = (flake.xFraction * w + sway).coerceIn(0f, w)
                    val a = flake.alpha * particleFade

                    // Soft snow glow halo + bright core
                    drawCircle(
                        color = cyanAccent.copy(alpha = a * 0.28f),
                        radius = rPx * 2.4f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = a),
                        radius = rPx,
                        center = Offset(x, y)
                    )
                }
            }

            // Phase 5: Peripheral optical focus vignette (center stays completely clear & bright!)
            if (focusPull > 0.01f) {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1.0f to Color(0xFF02040A).copy(alpha = 0.62f * focusPull),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = size.maxDimension * 0.68f
                    )
                )
            }
        }

        // Foreground Stage (Safe Insets)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 26.dp)
                .zIndex(1f),
            contentAlignment = Alignment.Center
        ) {
            // Actor 1: Middle Logo + Luminous Gradient Name emerging from behind logo
            val heroYpx = with(density) { heroY.toPx() }
            Row(
                modifier = Modifier
                    .zIndex(3f)
                    .graphicsLayer {
                        translationY = heroYpx
                        alpha = heroAlpha
                        scaleX = heroScale
                        scaleY = heroScale
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Logo Crest (Foreground zIndex)
                Box(
                    modifier = Modifier
                        .zIndex(2f)
                        .size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(royalAccent, cyanAccent, violetAccent, royalAccent)
                            ),
                            startAngle = -90f,
                            sweepAngle = ringSweep,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(74.dp)
                            .border(
                                1.5.dp,
                                cyanAccent.copy(alpha = 0.55f),
                                RoundedCornerShape(22.dp)
                            ),
                        shape = RoundedCornerShape(22.dp),
                        shadowElevation = 14.dp,
                        color = Color(0xFF0B1325)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_app_icon),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                        )
                    }
                }

                // Colorful "GymChal" brand title emerging from behind logo crest
                AnimatedVisibility(
                    visible = phase >= 2,
                    modifier = Modifier.zIndex(1f),
                    enter = expandHorizontally(
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 210f),
                        expandFrom = Alignment.Start
                    ) + slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 200f),
                        initialOffsetX = { -it }
                    ) + fadeIn(animationSpec = tween(360))
                ) {
                    Text(
                        text = "GymChal",
                        style = MaterialTheme.typography.displayMedium.merge(
                            TextStyle(
                                fontWeight = FontWeight.ExtraBold,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF7DD3FC),
                                        Color(0xFFFFFFFF),
                                        Color(0xFFA5B4FC)
                                    )
                                )
                            )
                        ),
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }

            // Error / Info pill above final button stack (when present)
            AnimatedVisibility(
                visible = !state.errorMessage.isNullOrBlank() || !state.infoMessage.isNullOrBlank(),
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 440.dp)
                    .graphicsLayer {
                        translationY = with(density) { (-14).dp.toPx() }
                    }
                    .zIndex(4f)
            ) {
                val isError = !state.errorMessage.isNullOrBlank()
                val msg = if (isError) state.errorMessage.orEmpty() else state.infoMessage.orEmpty()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isError) Color(0xFF3A1219).copy(alpha = 0.94f) else Color(0xFF0F2942).copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        (if (isError) semantic.alertCoral else cyanAccent).copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isError) Color(0xFFFCA5A5) else Color(0xFFBAE6FD),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (state.isSigningIn) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .height(58.dp)
                        .graphicsLayer {
                            translationY = with(density) { 84.dp.toPx() }
                        }
                        .zIndex(4f),
                    shape = CircleShape,
                    shadowElevation = 10.dp,
                    color = Color(0xFF101C36).copy(alpha = 0.94f),
                    border = BorderStroke(1.25.dp, cyanAccent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.4.dp,
                            color = cyanAccent
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Text(
                            text = "Connecting...",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            } else {
                // Actor 2: Create Account (Rides into middle on Beat 3, exits top on Beat 4, settles cleanly on Beat 5)
                val createYpx = with(density) { createY.toPx() }
                Surface(
                    modifier = Modifier
                        .zIndex(2f)
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .height(58.dp)
                        .graphicsLayer {
                            translationY = createYpx
                            alpha = createAlpha
                            scaleX = createScale
                            scaleY = createScale
                        }
                        .testTag("login_create_account_button"),
                    shape = CircleShape,
                    shadowElevation = 14.dp,
                    enabled = createAlpha > 0.5f,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    onClick = { viewModel.signInWithGoogle(context) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF2563EB),
                                        Color(0xFF0EA5E9),
                                        Color(0xFF4F46E5)
                                    )
                                )
                            )
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.18f),
                                        Color.Transparent
                                    ),
                                    start = Offset(shimmerOffset - 220f, 0f),
                                    end = Offset(shimmerOffset + 220f, 160f)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Create Account",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Actor 3: Sign In + below snow/rain shimmer (Middle on Beat 4, settles cleanly below Create Account on Beat 5)
                val signInYpx = with(density) { signInY.toPx() }
                Column(
                    modifier = Modifier
                        .zIndex(2f)
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .graphicsLayer {
                            translationY = signInYpx
                            alpha = signInAlpha
                            scaleX = signInScale
                            scaleY = signInScale
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        onClick = { viewModel.signInWithGoogle(context) },
                        enabled = signInAlpha > 0.5f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_signin_button"),
                        shape = CircleShape,
                        shadowElevation = 8.dp,
                        color = Color(0xFF101D38).copy(alpha = 0.88f),
                        border = BorderStroke(
                            1.25.dp,
                            Brush.linearGradient(
                                listOf(
                                    cyanAccent.copy(alpha = 0.65f),
                                    violetAccent.copy(alpha = 0.65f)
                                )
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = null,
                                tint = cyanAccent,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    // Rain + snow cascade directly below Sign In
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        val laneCount = 14
                        val baseSpeed = 460.dp.toPx()
                        for (i in 0 until laneCount) {
                            val xPos = size.width * (0.08f + (i / (laneCount - 1f)) * 0.84f)
                            val speed = baseSpeed * (0.82f + ((i * 37) % 10) / 14f)
                            val len = 10.dp.toPx() + ((i % 3) * 4).dp.toPx()
                            val y = ((i * 0.21f * size.height) + particleClockSec * speed) % (size.height + len)
                            val dropColor = if (i % 2 == 0) cyanAccent else royalAccent
                            drawLine(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        dropColor.copy(alpha = 0.62f),
                                        Color.Transparent
                                    ),
                                    startY = y - len,
                                    endY = y
                                ),
                                start = Offset(xPos, y - len),
                                end = Offset(xPos - 2.dp.toPx(), y),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            if (i % 3 == 0) {
                                val snowY = ((i * 0.33f * size.height) + particleClockSec * (speed * 0.42f)) % size.height
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.65f),
                                    radius = 1.6.dp.toPx(),
                                    center = Offset(xPos + 6.dp.toPx(), snowY)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
