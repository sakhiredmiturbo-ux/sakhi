package com.example.data.repository

import android.content.Context
import com.example.data.local.QueueItemEntity
import com.example.data.local.TrackDao
import com.example.data.local.TrackEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.MusicCatalogService
import com.example.model.ArtistHub
import com.example.model.AudioQuality
import com.example.model.AudioSourceType
import com.example.model.DownloadProgress
import com.example.model.GenreCategory
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class MusicRepository(
    private val context: Context,
    private val trackDao: TrackDao,
    private val catalogService: MusicCatalogService,
    val preferences: UserPreferences
) {
    private val offlineDir: File by lazy {
        File(context.filesDir, "offline_audio").apply { mkdirs() }
    }

    private val _activeDownloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = _activeDownloads.asStateFlow()

    val favoritesFlow: Flow<List<Track>> = trackDao.observeFavorites()
        .map { list -> list.map { it.toDomain() } }

    val downloadsFlow: Flow<List<Track>> = trackDao.observeDownloads()
        .map { list -> list.map { it.toDomain() } }

    val recentPlaysFlow: Flow<List<Track>> = trackDao.observeRecentPlays()
        .map { list -> list.map { it.toDomain() } }

    val cachedTracksFlow: Flow<List<Track>> = trackDao.observeAllCachedTracks()
        .map { list -> list.map { it.toDomain() } }

    fun observeArtistHubTracks(hubKey: String): Flow<List<Track>> =
        trackDao.observeArtistHubTracks(hubKey).map { list -> list.map { it.toDomain() } }

    val featuredArtists: List<ArtistHub> = listOf(
        ArtistHub(
            key = "emraan_hashmi",
            name = "Emraan Hashmi",
            subtitle = "Cinema's King of Melodies",
            eraBadge = "GOLDEN ERA HITS",
            bio = "Iconic Bollywood romantic & haunting anthems spanning Jannat, Murder, Tum Mile, Raaz, Aashiqui, and Hamari Adhuri Kahani.",
            queries = listOf(
                "Emraan Hashmi",
                "Jannat Emraan Hashmi",
                "Murder Emraan Hashmi",
                "Tum Mile Emraan Hashmi"
            ),
            accentHex = 0xFFE6B85C
        ),
        ArtistHub(
            key = "kk",
            name = "KK",
            subtitle = "Krishnakumar Kunnath • Eternal",
            eraBadge = "TIMELESS VOICE",
            bio = "Complete discography of India's most beloved playback legend — Zara Sa, Dil Ibaadat, Labon Ko, Khuda Jaane, Pal, and Tu Hi Meri Shab Hai.",
            queries = listOf(
                "KK hit songs",
                "KK Pritam",
                "KK Emraan Hashmi"
            ),
            accentHex = 0xFF5CE1E6
        ),
        ArtistHub(
            key = "mustafa_zahid",
            name = "Mustafa Zahid",
            subtitle = "Sufi-Rock & Soul Anthems",
            eraBadge = "SUFI ROCK",
            bio = "Intense vocal depth across Toh Phir Aao, Tera Mera Rishta, Hum Jee Lenge, Bhula Dena, Zaroorat, and Jo Tere Sang.",
            queries = listOf(
                "Mustafa Zahid",
                "Toh Phir Aao Mustafa Zahid",
                "Tera Mera Rishta"
            ),
            accentHex = 0xFFE15B64
        ),
        ArtistHub(
            key = "ankit_tiwari",
            name = "Ankit Tiwari",
            subtitle = "Maestro of Intense Melodies",
            eraBadge = "MODERN CLASSICS",
            bio = "Chart-topping compositions and soulful vocals including Sun Raha Hai, Galliyan, Tu Hai Ki Nahi, Katra Katra, and Boond Boond.",
            queries = listOf(
                "Ankit Tiwari",
                "Ankit Tiwari Galliyan",
                "Ankit Tiwari Sun Raha Hai"
            ),
            accentHex = 0xFFA78BFA
        )
    )

    val genreCategories: List<GenreCategory> = listOf(
        GenreCategory("all", "Trending", "Bollywood Top Hits", usesAudiusGlobal = true),
        GenreCategory("bollywood", "Bollywood", "Bollywood Romantic Hits"),
        GenreCategory("punjabi", "Punjabi", "Punjabi Top Hits"),
        GenreCategory("sufi", "Sufi", "Sufi Soulful Songs"),
        GenreCategory("pop", "Pop", "Global Pop Hits", usesAudiusGlobal = true),
        GenreCategory("indie", "Indie", "Indie Acoustic Hindi", usesAudiusGlobal = true)
    )

    suspend fun loadGlobalTrending(offlineOnly: Boolean): List<Track> = withContext(Dispatchers.IO) {
        if (offlineOnly) {
            return@withContext emptyList()
        }
        val remote = catalogService.fetchGlobalTrendingCharts(limit = 26)
        mergeAndCacheTracks(remote)
    }

    suspend fun loadGenreTracks(genre: GenreCategory, offlineOnly: Boolean): List<Track> =
        withContext(Dispatchers.IO) {
            if (offlineOnly) return@withContext emptyList()
            val results = mutableListOf<Track>()
            if (genre.id == "all") {
                return@withContext loadGlobalTrending(offlineOnly = false)
            }
            results += catalogService.searchFullLengthSongs(
                query = genre.query,
                limit = 22,
                genreTag = genre.label
            )
            if (genre.usesAudiusGlobal) {
                results += catalogService.fetchAudiusSearch(
                    query = genre.label,
                    limit = 10,
                    genreTag = genre.label
                )
            }
            mergeAndCacheTracks(results.distinctBy { it.id })
        }

    suspend fun loadArtistHubDiscography(hub: ArtistHub, offlineOnly: Boolean): List<Track> =
        withContext(Dispatchers.IO) {
            if (offlineOnly) return@withContext emptyList()
            val combined = mutableListOf<Track>()
            for (query in hub.queries) {
                val batch = catalogService.searchFullLengthSongs(
                    query = query,
                    limit = 16,
                    artistHubKey = hub.key,
                    genreTag = hub.eraBadge
                )
                combined += batch
            }
            val unique = combined.distinctBy { "${it.title.lowercase()}_${it.artists.lowercase()}" }
            mergeAndCacheTracks(unique, forceHubKey = hub.key)
        }

    suspend fun searchWorldwideCatalog(
        query: String,
        includeAudius: Boolean = true,
        offlineOnly: Boolean = false
    ): List<Track> = withContext(Dispatchers.IO) {
        if (offlineOnly) return@withContext emptyList()
        val saavnResults = catalogService.searchFullLengthSongs(
            query = query,
            limit = 24,
            genreTag = "Search"
        )
        val audiusResults = if (includeAudius) {
            catalogService.fetchAudiusSearch(
                query = query,
                limit = 12,
                genreTag = "Global Indie"
            )
        } else {
            emptyList()
        }
        val combined = (saavnResults + audiusResults).distinctBy { it.id }
        mergeAndCacheTracks(combined)
    }

    suspend fun toggleFavorite(track: Track): Track = withContext(Dispatchers.IO) {
        val existing = trackDao.getTrackById(track.id)
        val nextFavorite = !(existing?.isFavorite ?: track.isFavorite)
        if (existing == null) {
            trackDao.upsertTrack(TrackEntity.fromDomain(track.copy(isFavorite = nextFavorite)))
        } else {
            trackDao.setFavorite(track.id, nextFavorite)
        }
        track.copy(isFavorite = nextFavorite)
    }

    suspend fun markTrackPlayed(track: Track) = withContext(Dispatchers.IO) {
        val existing = trackDao.getTrackById(track.id)
        if (existing == null) {
            trackDao.upsertTrack(
                TrackEntity.fromDomain(track.copy(lastPlayedAt = System.currentTimeMillis()))
            )
        } else {
            trackDao.markPlayed(track.id)
        }
        preferences.setLastTrackId(track.id)
    }

    suspend fun downloadTrackForOffline(
        track: Track,
        preferredQuality: AudioQuality
    ): Result<Track> = withContext(Dispatchers.IO) {
        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val ext = if (track.sourceType == AudioSourceType.AUDIUS) "mp3" else "m4a"
        val destFile = File(offlineDir, "$safeName.$ext")

        _activeDownloads.value = _activeDownloads.value + (
            track.id to DownloadProgress(track.id, 0.02f)
        )

        val result = catalogService.downloadTrackAudio(
            track = track,
            quality = preferredQuality,
            destinationFile = destFile,
            onProgress = { progress ->
                _activeDownloads.value = _activeDownloads.value + (
                    track.id to DownloadProgress(track.id, progress)
                )
            }
        )

        _activeDownloads.value = _activeDownloads.value - track.id

        result.map { sizeBytes ->
            val updated = track.copy(
                isDownloaded = true,
                localAudioPath = destFile.absolutePath,
                fileSizeBytes = sizeBytes
            )
            if (trackDao.getTrackById(track.id) == null) {
                trackDao.upsertTrack(TrackEntity.fromDomain(updated))
            } else {
                trackDao.setDownloadState(
                    trackId = track.id,
                    downloaded = true,
                    localPath = destFile.absolutePath,
                    sizeBytes = sizeBytes
                )
            }
            updated
        }
    }

    suspend fun removeOfflineDownload(track: Track): Track = withContext(Dispatchers.IO) {
        track.localAudioPath?.let { path ->
            runCatching { File(path).delete() }
        }
        trackDao.setDownloadState(
            trackId = track.id,
            downloaded = false,
            localPath = null,
            sizeBytes = 0L
        )
        track.copy(isDownloaded = false, localAudioPath = null, fileSizeBytes = 0L)
    }

    suspend fun saveQueue(tracks: List<Track>) = withContext(Dispatchers.IO) {
        trackDao.upsertTracks(tracks.map { TrackEntity.fromDomain(it) })
        trackDao.clearQueue()
        val items = tracks.mapIndexed { index, track ->
            QueueItemEntity(position = index, trackId = track.id)
        }
        if (items.isNotEmpty()) {
            trackDao.insertQueueItems(items)
        }
    }

    suspend fun restoreSavedQueue(): List<Track> = withContext(Dispatchers.IO) {
        val queueItems = trackDao.getQueueItems()
        if (queueItems.isEmpty()) return@withContext emptyList()
        val tracksMap = trackDao.getTracksByIds(queueItems.map { it.trackId })
            .associateBy { it.id }
        queueItems.mapNotNull { item -> tracksMap[item.trackId]?.toDomain() }
    }

    private suspend fun mergeAndCacheTracks(
        tracks: List<Track>,
        forceHubKey: String? = null
    ): List<Track> {
        if (tracks.isEmpty()) return emptyList()
        val existingMap = trackDao.getTracksByIds(tracks.map { it.id }).associateBy { it.id }
        val merged = tracks.map { incoming ->
            val existing = existingMap[incoming.id]
            val localFileValid = existing?.isDownloaded == true &&
                !existing.localAudioPath.isNullOrBlank() &&
                File(existing.localAudioPath).exists()
            incoming.copy(
                artistHubKey = forceHubKey ?: existing?.artistHubKey ?: incoming.artistHubKey,
                isFavorite = existing?.isFavorite ?: incoming.isFavorite,
                isDownloaded = localFileValid,
                localAudioPath = if (localFileValid) existing?.localAudioPath else null,
                fileSizeBytes = if (localFileValid) (existing?.fileSizeBytes ?: 0L) else 0L,
                lastPlayedAt = existing?.lastPlayedAt ?: incoming.lastPlayedAt
            )
        }
        trackDao.upsertTracks(merged.map { TrackEntity.fromDomain(it) })
        return merged
    }
}
