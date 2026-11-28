package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BurnishedAmber
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SplashIntroOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val emblemScale = remember { Animatable(0.76f) }
    val emblemAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splashRings")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRotation"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        launch {
            emblemAlpha.animateTo(1f, tween(550))
        }
        launch {
            emblemScale.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
        delay(260L)
        launch {
            titleAlpha.animateTo(1f, tween(600))
        }
        delay(240L)
        launch {
            subtitleAlpha.animateTo(1f, tween(550))
        }
        delay(1500L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(550))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF281E10),
                            Color(0xFF121016),
                            ObsidianVoid
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                )
                .testTag("splash_intro_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(210.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension * 0.48f
                        val innerR = size.minDimension * 0.39f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ChampagneGold.copy(alpha = 0.24f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = outerR
                            ),
                            radius = outerR,
                            center = center
                        )

                        rotate(ringRotation, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(
                                        Color.Transparent,
                                        ChampagneGold.copy(alpha = 0.85f),
                                        IvoryGold,
                                        Color.Transparent
                                    )
                                ),
                                startAngle = 0f,
                                sweepAngle = 220f,
                                useCenter = false,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        rotate(-ringRotation * 1.4f, pivot = center) {
                            drawCircle(
                                color = BurnishedAmber.copy(alpha = 0.35f),
                                radius = innerR,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.img_sking_emblem),
                        contentDescription = "S-King Royal Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(134.dp)
                            .scale(emblemScale.value)
                            .alpha(emblemAlpha.value)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(listOf(IvoryGold, BurnishedAmber)),
                                shape = CircleShape
                            )
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "S-KING  •  PRIVATE AUDIOPHILE EDITION",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChampagneGold,
                    letterSpacing = 2.4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(subtitleAlpha.value)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Sakhi Era Songs",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = IvoryGold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(titleAlpha.value)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Full-Length Open Audio • 3D / 8D / 16D Spatial",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(subtitleAlpha.value)
                )

                Spacer(modifier = Modifier.height(34.dp))

                // Subtle animated golden equalizer bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(26.dp)
                        .alpha(subtitleAlpha.value)
                ) {
                    repeat(9) { idx ->
                        val norm = (sin(wavePhase + idx * 0.65f) + 1f) * 0.5f
                        val barH = (6f + norm * 18f).dp
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barH)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(IvoryGold, BurnishedAmber))
                                )
                        )
                    }
                }
            }
        }
    }
}
