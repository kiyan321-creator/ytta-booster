package com.yttaa.booster.ui.screens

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.R
import com.yttaa.booster.ui.theme.YttaBgDark
import com.yttaa.booster.ui.theme.YttaElectricViolet
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

private data class WelcomeParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val speed: Float,
    val isBlue: Boolean,
    val phase: Float
)

@Composable
fun WelcomeScreen(onFinished: () -> Unit) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.8f) }
    val progressAnim = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val particles = remember {
        val rnd = Random(42)
        List(24) {
            WelcomeParticle(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                radius = 3f + rnd.nextFloat() * 7f,
                speed = 0.08f + rnd.nextFloat() * 0.14f,
                isBlue = it % 2 == 0,
                phase = rnd.nextFloat() * 6.28f
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "welcome_fx")
    val bgZoom by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(4500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bg_zoom"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow_pulse"
    )
    val particleClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "particle_clock"
    )

    val statusText = when {
        progressAnim.value < 0.35f -> "Menyiapkan YTTA Engine..."
        progressAnim.value < 0.75f -> "Memeriksa Akses Sistem..."
        else -> "Siap Tempur!"
    }

    LaunchedEffect(Unit) {
        launch { alphaAnim.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        launch { scaleAnim.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        progressAnim.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
        delay(180)
        exitAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ytta_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bgZoom
                    scaleY = bgZoom
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xA6070412),
                            Color(0xCC0B061F),
                            YttaBgDark
                        )
                    )
                )
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            particles.forEach { p ->
                val driftY = (p.y - particleClock * p.speed + 1f) % 1f
                val swayX = (p.x + sin((particleClock * 6.28f + p.phase).toDouble()).toFloat() * 0.025f)
                    .coerceIn(0f, 1f)
                val center = Offset(size.width * swayX, size.height * driftY)
                val color = if (p.isBlue) YttaNeonBlue else YttaElectricViolet
                drawCircle(color = color.copy(alpha = 0.18f), radius = p.radius * 2.6f, center = center)
                drawCircle(color = color.copy(alpha = 0.65f), radius = p.radius, center = center)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp)
                .alpha(alphaAnim.value)
                .scale(scaleAnim.value),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size((126f + glowPulse * 12f).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    YttaNeonBlue.copy(alpha = 0.35f * glowPulse),
                                    YttaElectricViolet.copy(alpha = 0.15f * glowPulse),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .border(
                            width = 3.dp,
                            brush = Brush.linearGradient(listOf(YttaNeonBlue, YttaElectricViolet)),
                            shape = CircleShape
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ytta_bg),
                        contentDescription = "Logo YTTA BOOSTER",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "WELCOME TO",
                color = YttaNeonBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "YTTAA BOOSTER",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = statusText,
                color = YttaTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x44FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(YttaNeonBlue, YttaElectricViolet, YttaNeonBlue)
                            )
                        )
                )
            }
        }
    }
}
