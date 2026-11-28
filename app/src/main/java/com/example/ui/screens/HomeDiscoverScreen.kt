package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PlaybackUiState
import com.example.model.DownloadProgress
import com.example.model.GenreCategory
import com.example.model.Track
import com.example.ui.components.ArtistHubCard
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IvoryGold
import com.example.ui.theme.LocalDynamicPalette
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.HomeUiState

@Composable
fun HomeDiscoverScreen(
    homeState: HomeUiState,
    genres: List<GenreCategory>,
    playbackState: PlaybackUiState,
    offlineOnlyMode: Boolean,
    activeDownloads: Map<String, DownloadProgress>,
    onSelectGenre: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenArtistHub: (String) -> Unit,
    onOpenArtistsTab: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayIn8D: (List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onRetryLoad: () -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalDynamicPalette.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // S-King Brand Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_sking_emblem),
                        contentDescription = "S-King Brand Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.dp, palette.primary.copy(alpha = 0.7f), CircleShape)
                    )
                    Column {
                        Text(
                            text = "Sakhi Era Songs",
                            style = MaterialTheme.typography.headlineLarge,
                            color = IvoryGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${palette.timeMood.greeting} • S-King Audio",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (offlineOnlyMode) EmeraldOnline.copy(alpha = 0.16f)
                            else ObsidianCard.copy(alpha = 0.85f)
                        )
                        .border(
                            0.8.dp,
                            if (offlineOnlyMode) EmeraldOnline.copy(alpha = 0.5f)
                            else palette.primary.copy(alpha = 0.35f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (offlineOnlyMode) Icons.Filled.CloudOff else Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = if (offlineOnlyMode) EmeraldOnline else palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (offlineOnlyMode) "VAULT" else "HI-RES",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (offlineOnlyMode) EmeraldOnline else palette.primary
                        )
                    }
                }
            }
        }

        // Quick Search Bar Trigger
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard.copy(alpha = 0.88f))
                    .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .testTag("home_search_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search global catalog",
                    tint = palette.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Search Bollywood, Punjabi, Sufi, KK, Indie...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Editorial S-King Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(178.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.primary.copy(alpha = 0.6f), Color(0x1AFFFFFF))
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_stage),
                    contentDescription = "S-King Acoustic Stage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ObsidianVoid.copy(alpha = 0.92f),
                                    ObsidianVoid.copy(alpha = 0.65f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "100% FULL-LENGTH STREAMING",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "S-King Spatial\nEra Collection",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (homeState.trendingTracks.isNotEmpty()) {
                                    onPlayIn8D(homeState.trendingTracks)
                                }
                            },
                            enabled = homeState.trendingTracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_play_8d_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SurroundSound,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Launch in 8D",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                homeState.trendingTracks.firstOrNull()?.let { first ->
                                    onPlayTrack(first, homeState.trendingTracks)
                                }
                            },
                            enabled = homeState.trendingTracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ObsidianCard.copy(alpha = 0.9f),
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_play_stereo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play Top", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Featured Artist Hubs Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Featured Artist Hubs",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Emraan Hashmi • KK • Mustafa Zahid • Ankit Tiwari",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                Text(
                    text = "See All",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenArtistsTab)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(homeState.artistHubs, key = { it.key }) { hub ->
                    ArtistHubCard(
                        hub = hub,
                        onClick = { onOpenArtistHub(hub.key) }
                    )
                }
            }
        }

        // Genre Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Global Charts & Genres",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(genres, key = { it.id }) { genre ->
                        val selected = genre.id == homeState.selectedGenreId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) palette.primary else ObsidianCard.copy(alpha = 0.85f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.primary else Color(0x20FFFFFF),
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable { onSelectGenre(genre.id) }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                                .testTag("genre_chip_${genre.id}")
                        ) {
                            Text(
                                text = genre.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ObsidianVoid else TextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Trending / Genre Tracks List
        if (homeState.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.primary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Fetching full-length master streams...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else if (homeState.trendingTracks.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianCard)
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = homeState.errorMessage ?: "No tracks cached for offline mode yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRetryLoad,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh Catalog")
                    }
                }
            }
        } else {
            items(homeState.trendingTracks, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    downloadProgress = activeDownloads[track.id],
                    onPlay = { onPlayTrack(track, homeState.trendingTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onToggleDownload = { onToggleDownload(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}
