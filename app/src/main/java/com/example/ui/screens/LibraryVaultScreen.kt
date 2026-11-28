package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackUiState
import com.example.data.local.PlayerPreferencesState
import com.example.model.AudioQuality
import com.example.model.DownloadProgress
import com.example.model.Track
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IvoryGold
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LibraryVaultScreen(
    downloads: List<Track>,
    favorites: List<Track>,
    recentPlays: List<Track>,
    preferences: PlayerPreferencesState,
    playbackState: PlaybackUiState,
    activeDownloads: Map<String, DownloadProgress>,
    onSelectQuality: (AudioQuality) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalDynamicPalette.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val totalMb = remember(downloads) {
        val bytes = downloads.sumOf { it.fileSizeBytes }
        "%.1f MB".format(bytes / (1024.0 * 1024.0))
    }

    val activeList = when (selectedTab) {
        0 -> downloads
        1 -> favorites
        else -> recentPlays
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Personal Audio Vault",
                    style = MaterialTheme.typography.headlineLarge,
                    color = IvoryGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${downloads.size} offline tracks ($totalMb) • ${favorites.size} favorites",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Bitrate & Offline Mode Controls Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OfflinePin,
                            contentDescription = null,
                            tint = if (preferences.offlineOnlyMode) EmeraldOnline else palette.primary
                        )
                        Column {
                            Text(
                                text = "Private Offline Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Play exclusively from your cached local vault",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = preferences.offlineOnlyMode,
                        onCheckedChange = onToggleOfflineOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = EmeraldOnline
                        ),
                        modifier = Modifier.testTag("offline_only_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HighQuality,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Streaming & Caching Bitrate",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioQuality.entries.forEach { quality ->
                            val selected = quality == preferences.audioQuality
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.primary else Color(0x16FFFFFF))
                                    .clickable { onSelectQuality(quality) }
                                    .padding(vertical = 9.dp)
                                    .testTag("quality_${quality.kbps}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${quality.kbps} kbps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ObsidianVoid else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Vault Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(0, "Offline (${downloads.size})", Icons.Filled.CloudDone),
                    Triple(1, "Favorites (${favorites.size})", Icons.Filled.Favorite),
                    Triple(2, "History", Icons.Filled.History)
                ).forEach { (idx, label, icon) ->
                    val selected = selectedTab == idx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.primary else ObsidianCard)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .testTag("vault_tab_$idx"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) ObsidianVoid else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ObsidianVoid else TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (activeList.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 42.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianCard.copy(alpha = 0.6f))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Your Offline Vault is empty.\nTap the download icon on any track to cache full-length audio locally."
                            1 -> "No saved favorites yet.\nTap the heart on any song to build your private collection."
                            else -> "Your listening history will appear here once you play a track."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextMuted
                    )
                }
            }
        } else {
            items(activeList, key = { "${selectedTab}_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    downloadProgress = activeDownloads[track.id],
                    onPlay = { onPlayTrack(track, activeList) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onToggleDownload = { onToggleDownload(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) }
                )
            }
        }
    }
}
