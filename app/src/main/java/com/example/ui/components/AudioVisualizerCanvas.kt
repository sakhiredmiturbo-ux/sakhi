package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.SpatialMode
import com.example.ui.theme.IvoryGold
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.SpatialViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OrbitalHaloVisualizer(
    spectrum: FloatArray,
    bassPulse: Float,
    isPlaying: Boolean,
    spatialMode: SpatialMode,
    modifier: Modifier = Modifier
) {
    val palette = LocalDynamicPalette.current
    val infinite = rememberInfiniteTransition(label = "orbitalHalo")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (spatialMode) {
                    SpatialMode.SPATIAL_16D -> 4200
                    SpatialMode.SPATIAL_8D -> 6400
                    SpatialMode.SPATIAL_3D -> 11000
                    SpatialMode.OFF -> 18000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val ringColor = when (spatialMode) {
        SpatialMode.OFF -> palette.primary
        SpatialMode.SPATIAL_3D -> palette.primary
        SpatialMode.SPATIAL_8D -> SpatialCyan
        SpatialMode.SPATIAL_16D -> SpatialViolet
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.405f

        // Subtle aura glow behind poster
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ringColor.copy(alpha = if (isPlaying) 0.24f + bassPulse * 0.22f else 0.10f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension * 0.50f
            ),
            radius = size.minDimension * 0.50f,
            center = center
        )

        // Spatial orbit arc when 3D / 8D / 16D active
        if (spatialMode != SpatialMode.OFF) {
            rotate(orbitAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            ringColor.copy(alpha = 0.85f),
                            IvoryGold.copy(alpha = 0.9f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 0f,
                    sweepAngle = if (spatialMode == SpatialMode.SPATIAL_16D) 240f else 150f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Circular spectrum rays around poster
        val barCount = 56
        val bands = spectrum.size.coerceAtLeast(1)
        for (i in 0 until barCount) {
            val angleRad = (i.toFloat() / barCount) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
            val bandIdx = (i * bands) / barCount
            val amp = if (isPlaying) spectrum[bandIdx].coerceIn(0.05f, 1f) else 0.04f
            val barLength = 3.dp.toPx() + amp * 22.dp.toPx()

            val startX = center.x + cos(angleRad) * baseRadius
            val startY = center.y + sin(angleRad) * baseRadius
            val endX = center.x + cos(angleRad) * (baseRadius + barLength)
            val endY = center.y + sin(angleRad) * (baseRadius + barLength)

            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.45f),
                        IvoryGold.copy(alpha = 0.92f)
                    ),
                    start = Offset(startX, startY),
                    end = Offset(endX, endY)
                ),
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun StudioSpectrumVisualizer(
    spectrum: FloatArray,
    isPlaying: Boolean,
    spatialMode: SpatialMode,
    modifier: Modifier = Modifier
) {
    val palette = LocalDynamicPalette.current
    val accent = when (spatialMode) {
        SpatialMode.OFF -> palette.primary
        SpatialMode.SPATIAL_3D -> palette.primary
        SpatialMode.SPATIAL_8D -> SpatialCyan
        SpatialMode.SPATIAL_16D -> SpatialViolet
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val count = spectrum.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.58f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val amp = if (isPlaying) spectrum[i].coerceIn(0.08f, 1f) else 0.08f
            val barHeight = (size.height * 0.90f * amp).coerceAtLeast(4.dp.toPx())
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val topY = centerY - barHeight / 2f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        IvoryGold.copy(alpha = 0.92f),
                        accent.copy(alpha = 0.85f),
                        accent.copy(alpha = 0.45f)
                    ),
                    startY = topY,
                    endY = topY + barHeight
                ),
                topLeft = Offset(x, topY),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
