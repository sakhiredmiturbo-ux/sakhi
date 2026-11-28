package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.PlaybackUiState
import com.example.model.DownloadProgress
import com.example.model.RepeatMode
import com.example.model.SpatialMode
import com.example.model.Track
import com.example.ui.components.DynamicAmbientBackground
import com.example.ui.components.OrbitalHaloVisualizer
import com.example.ui.components.SpatialModeSelector
import com.example.ui.components.StudioSpectrumVisualizer
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IvoryGold
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    spectrum: FloatArray,
    bassPulse: Float,
    downloadProgress: DownloadProgress?,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectSpatialMode: (SpatialMode) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onOpenQueue: () -> Unit
) {
    BackHandler(onBack = onCollapse)

    val track = playbackState.currentTrack ?: return
    val palette = LocalDynamicPalette.current

    val durationMs = playbackState.durationMs.coerceAtLeast(1000L)
    val currentPosMs = playbackState.positionMs.coerceIn(0L, durationMs)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val sliderValue = if (isDragging) dragFraction else (currentPosMs.toFloat() / durationMs.toFloat())
    val displayedPosMs = if (isDragging) (dragFraction * durationMs).toLong() else currentPosMs

    val posterPulseScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1f + bassPulse * 0.045f else 0.96f,
        animationSpec = tween(140),
        label = "posterPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_screen")
    ) {
        DynamicAmbientBackground(
            bassPulse = bassPulse,
            intensity = 1.25f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Collapse player",
                            tint = TextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "S-KING MASTER STREAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                        Text(
                            text = if (track.isDownloaded) "OFFLINE VAULT" else track.sourceType.badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_queue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QueueMusic,
                            contentDescription = "Open smart queue",
                            tint = TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Orbital Visualizer + High-Res Poster
                Box(
                    modifier = Modifier.size(310.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OrbitalHaloVisualizer(
                        spectrum = spectrum,
                        bassPulse = bassPulse,
                        isPlaying = playbackState.isPlaying,
                        spatialMode = playbackState.spatialMode,
                        modifier = Modifier.fillMaxSize()
                    )

                    AsyncImage(
                        model = track.artworkUrl.ifBlank { R.drawable.img_vinyl_fallback },
                        contentDescription = "${track.title} high resolution poster",
                        placeholder = painterResource(id = R.drawable.img_vinyl_fallback),
                        error = painterResource(id = R.drawable.img_vinyl_fallback),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(226.dp)
                            .scale(posterPulseScale)
                            .clip(CircleShape)
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    listOf(IvoryGold, palette.primary, palette.secondary)
                                ),
                                shape = CircleShape
                            )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title & Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${track.artists} • ${track.album}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (downloadProgress != null) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { downloadProgress.progress },
                                modifier = Modifier.size(24.dp),
                                color = palette.primary,
                                strokeWidth = 2.5.dp
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { onToggleDownload(track) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("now_playing_download")
                        ) {
                            Icon(
                                imageVector = if (track.isDownloaded) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                contentDescription = "Cache track offline",
                                tint = if (track.isDownloaded) EmeraldOnline else TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { onToggleFavorite(track) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_favorite")
                    ) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite track",
                            tint = if (track.isFavorite) RoseHighlight else TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Real-Time Studio Spectrum Visualizer
                StudioSpectrumVisualizer(
                    spectrum = spectrum,
                    isPlaying = playbackState.isPlaying,
                    spatialMode = playbackState.spatialMode
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Full-Length Seekbar & Timestamps
                Slider(
                    value = sliderValue.coerceIn(0f, 1f),
                    onValueChange = { fraction ->
                        isDragging = true
                        dragFraction = fraction
                    },
                    onValueChangeFinished = {
                        onSeekTo((dragFraction * durationMs).toLong())
                        isDragging = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = IvoryGold,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = Color(0x30FFFFFF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("now_playing_seekbar")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMs(displayedPosMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = formatMs(durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_shuffle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playbackState.shuffleEnabled) palette.primary else TextMuted
                        )
                    }

                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("now_playing_previous")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = TextPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(IvoryGold, palette.primary, palette.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (playbackState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = ObsidianVoid,
                                strokeWidth = 3.dp
                            )
                        } else {
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("now_playing_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = ObsidianVoid,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("now_playing_next")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Next track",
                            tint = TextPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_repeat")
                    ) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                            contentDescription = "Repeat mode",
                            tint = if (playbackState.repeatMode != RepeatMode.OFF) palette.primary else TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Real-Time Spatial Audio Converter (OFF / 3D / 8D / 16D)
                SpatialModeSelector(
                    selectedMode = playbackState.spatialMode,
                    onSelectMode = onSelectSpatialMode
                )

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
