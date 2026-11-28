package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SpatialMode
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.SpatialViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SpatialModeSelector(
    selectedMode: SpatialMode,
    onSelectMode: (SpatialMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDynamicPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianCard.copy(alpha = 0.72f))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SurroundSound,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "SPATIAL AUDIO ENGINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = selectedMode.title,
                style = MaterialTheme.typography.labelSmall,
                color = when (selectedMode) {
                    SpatialMode.OFF -> TextSecondary
                    SpatialMode.SPATIAL_3D -> palette.primary
                    SpatialMode.SPATIAL_8D -> SpatialCyan
                    SpatialMode.SPATIAL_16D -> SpatialViolet
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpatialMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                val targetAccent = when (mode) {
                    SpatialMode.OFF -> TextPrimary
                    SpatialMode.SPATIAL_3D -> palette.primary
                    SpatialMode.SPATIAL_8D -> SpatialCyan
                    SpatialMode.SPATIAL_16D -> SpatialViolet
                }
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) targetAccent else Color(0x16FFFFFF),
                    animationSpec = tween(250),
                    label = "spatialBg"
                )
                val txtColor by animateColorAsState(
                    targetValue = if (isSelected) ObsidianVoid else TextSecondary,
                    animationSpec = tween(250),
                    label = "spatialTxt"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) targetAccent else Color(0x1EFFFFFF),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(vertical = 10.dp)
                        .testTag("spatial_toggle_${mode.shortLabel.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = txtColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = selectedMode.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
