package com.example.features.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        delay(650)
        onSplashFinished()
    }

    ClearLoadingScreen(
        statusLabel = null,
        useStudioDarkBackdrop = true,
        modifier = modifier.testTag("splash_loading_root")
    )
}

@Composable
fun ClearLoadingScreen(
    statusLabel: String? = null,
    useStudioDarkBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val primary = if (useStudioDarkBackdrop) Color(0xFF3B82F6) else MaterialTheme.colorScheme.primary
    val cyan = if (useStudioDarkBackdrop) Color(0xFF38BDF8) else semantic.infoCyan
    val bgTop = if (useStudioDarkBackdrop) Color(0xFF070C18) else MaterialTheme.colorScheme.background
    val bgMid = if (useStudioDarkBackdrop) Color(0xFF0D1730) else MaterialTheme.colorScheme.surface
    val bgBottom = if (useStudioDarkBackdrop) Color(0xFF060A14) else MaterialTheme.colorScheme.background
    val textColor = if (useStudioDarkBackdrop) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onBackground

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
    }

    val entryScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 280f),
        label = "clear_loading_scale"
    )
    val entryAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "clear_loading_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "clear_loading_orbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )
    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(bgTop, bgMid, bgBottom))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.24f else 0.14f),
                        cyan.copy(alpha = if (useStudioDarkBackdrop || semantic.isDark) 0.10f else 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = size.minDimension * 0.44f * haloBreath
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = size.minDimension * 0.44f * haloBreath
            )
        }

        Column(
            modifier = Modifier
                .scale(entryScale)
                .alpha(entryAlpha)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primary.copy(alpha = 0.18f),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    rotate(degrees = orbitAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.55f to primary.copy(alpha = 0.28f),
                                0.85f to cyan,
                                1.0f to primary
                            ),
                            startAngle = 0f,
                            sweepAngle = 210f,
                            useCenter = false,
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(84.dp)
                        .border(
                            1.5.dp,
                            cyan.copy(alpha = 0.45f),
                            RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 10.dp,
                    color = Color(0xFF0B1222)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_icon),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                    )
                }
            }

            if (!statusLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor.copy(alpha = 0.88f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (idx in 0 until 3) {
                            val dist = kotlin.math.abs(dotPhase - idx)
                            val dotAlpha = (1f - dist.coerceAtMost(1f)).coerceIn(0.28f, 1f)
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(cyan.copy(alpha = dotAlpha))
                            )
                        }
                    }
                }
            }
        }
    }
}
