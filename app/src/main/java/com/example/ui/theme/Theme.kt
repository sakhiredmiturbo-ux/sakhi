package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.DynamicArtworkPalette
import com.example.model.TimeOfDayMood

val LocalDynamicPalette = staticCompositionLocalOf {
    DynamicArtworkPalette(
        primary = ChampagneGold,
        secondary = BurnishedAmber,
        ambientGlow = Color(0xFF281E12),
        timeMood = TimeOfDayMood.current(),
        isFromArtwork = false
    )
}

@Composable
fun SakhiEraTheme(
    dynamicPalette: DynamicArtworkPalette = LocalDynamicPalette.current,
    content: @Composable () -> Unit
) {
    val animatedPrimary by animateColorAsState(
        targetValue = dynamicPalette.primary,
        animationSpec = tween(durationMillis = 800),
        label = "primaryAccent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = dynamicPalette.secondary,
        animationSpec = tween(durationMillis = 800),
        label = "secondaryAccent"
    )
    val animatedGlow by animateColorAsState(
        targetValue = dynamicPalette.ambientGlow,
        animationSpec = tween(durationMillis = 900),
        label = "ambientGlow"
    )

    val colorScheme = darkColorScheme(
        primary = animatedPrimary,
        onPrimary = ObsidianVoid,
        primaryContainer = animatedGlow,
        onPrimaryContainer = IvoryGold,
        secondary = animatedSecondary,
        onSecondary = ObsidianVoid,
        secondaryContainer = ObsidianElevated,
        onSecondaryContainer = TextPrimary,
        tertiary = SpatialCyan,
        onTertiary = ObsidianVoid,
        background = ObsidianVoid,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianCard,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = ObsidianVoid,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianCard,
        surfaceContainerHigh = ObsidianElevated,
        outline = ObsidianGlassBorder,
        outlineVariant = Color(0x1FFFFFFF),
        error = RoseHighlight,
        onError = ObsidianVoid
    )

    val resolvedPalette = dynamicPalette.copy(
        primary = animatedPrimary,
        secondary = animatedSecondary,
        ambientGlow = animatedGlow
    )

    CompositionLocalProvider(LocalDynamicPalette provides resolvedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SakhiTypography,
            content = content
        )
    }
}
