package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianVoid
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DynamicAmbientBackground(
    bassPulse: Float = 0f,
    intensity: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = LocalDynamicPalette.current
    val infinite = rememberInfiniteTransition(label = "ambientAura")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianVoid)

        val pulseBoost = (1f + bassPulse * 0.25f) * intensity
        val primaryCenter = Offset(
            x = size.width * (0.28f + 0.14f * cos(drift)),
            y = size.height * (0.16f + 0.08f * sin(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.primary.copy(alpha = (0.18f * pulseBoost).coerceIn(0f, 0.35f)),
                    palette.ambientGlow.copy(alpha = (0.26f * intensity).coerceIn(0f, 0.40f)),
                    Color.Transparent
                ),
                center = primaryCenter,
                radius = size.maxDimension * 0.65f
            ),
            radius = size.maxDimension * 0.65f,
            center = primaryCenter
        )

        val secondaryCenter = Offset(
            x = size.width * (0.78f - 0.12f * sin(drift)),
            y = size.height * (0.62f + 0.10f * cos(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.secondary.copy(alpha = (0.12f * pulseBoost).coerceIn(0f, 0.28f)),
                    palette.timeMood.tintColor.copy(alpha = 0.24f * intensity),
                    Color.Transparent
                ),
                center = secondaryCenter,
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = secondaryCenter
        )
    }
}
