package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.PlaybackUiState
import com.example.audio.PlayerController
import com.example.data.local.AppDatabase
import com.example.data.local.PlayerPreferencesState
import com.example.data.local.UserPreferences
import com.example.data.remote.MusicCatalogService
import com.example.data.repository.MusicRepository
import com.example.model.ArtistHub
import com.example.model.AudioQuality
import com.example.model.AudioSourceType
import com.example.model.DownloadProgress
import com.example.model.DynamicArtworkPalette
import com.example.model.GenreCategory
import com.example.model.SpatialMode
import com.example.model.TimeOfDayMood
import com.example.model.Track
import com.example.ui.theme.DynamicPaletteExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SearchSourceFilter(val label: String) {
    ALL("All Catalog"),
    BOLLYWOOD_DESI("Bollywood & Desi"),
    GLOBAL_INDIE("Global Indie")
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val selectedGenreId: String = "all",
    val trendingTracks: List<Track> = emptyList(),
    val artistHubs: List<ArtistHub> = emptyList(),
    val errorMessage: String? = null
)

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val sourceFilter: SearchSourceFilter = SearchSourceFilter.ALL,
    val results: List<Track> = emptyList(),
    val hasSearched: Boolean = false
)

data class ArtistDetailUiState(
    val hub: ArtistHub? = null,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val preferences = UserPreferences(application)
    private val catalogService = MusicCatalogService()
    private val repository = MusicRepository(
        context = application,
        trackDao = database.trackDao(),
        catalogService = catalogService,
        preferences = preferences
    )

    val playerController = PlayerController(
        context = application,
        onTrackChanged = { track ->
            viewModelScope.launch {
                repository.markTrackPlayed(track)
                refreshDynamicPalette(track)
            }
        },
        onQueueChanged = { queue ->
            viewModelScope.launch {
                repository.saveQueue(queue)
            }
        }
    )

    val playbackState: StateFlow<PlaybackUiState> = playerController.state
    val spectrumFlow: StateFlow<FloatArray> = playerController.spectrumFlow
    val bassPulseFlow: StateFlow<Float> = playerController.bassPulseFlow

    val preferencesState: StateFlow<PlayerPreferencesState> = preferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerPreferencesState())

    val favoritesFlow: StateFlow<List<Track>> = repository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadsFlow: StateFlow<List<Track>> = repository.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPlaysFlow: StateFlow<List<Track>> = repository.recentPlaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = repository.activeDownloads

    private val _dynamicPalette = MutableStateFlow(DynamicPaletteExtractor.defaultForMood())
    val dynamicPalette: StateFlow<DynamicArtworkPalette> = _dynamicPalette.asStateFlow()

    private val _homeState = MutableStateFlow(
        HomeUiState(artistHubs = repository.featuredArtists)
    )
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _artistDetailState = MutableStateFlow(ArtistDetailUiState())
    val artistDetailState: StateFlow<ArtistDetailUiState> = _artistDetailState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val genres: List<GenreCategory> = repository.genreCategories

    private var searchJob: Job? = null
    private var artistDetailJob: Job? = null

    init {
        playerController.connect()
        observePreferences()
        restoreSessionAndLoadInitial()
        observeDownloadsSync()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.preferencesFlow.collect { prefs ->
                playerController.updatePreferredQuality(prefs.audioQuality)
                playerController.setSpatialMode(prefs.spatialMode)
            }
        }
    }

    private fun observeDownloadsSync() {
        viewModelScope.launch {
            combine(favoritesFlow, downloadsFlow) { favs, dls ->
                val favIds = favs.map { it.id }.toSet()
                val dlMap = dls.associateBy { it.id }
                favIds to dlMap
            }.collect { (favIds, dlMap) ->
                fun List<Track>.patched(): List<Track> = map { t ->
                    val dl = dlMap[t.id]
                    t.copy(
                        isFavorite = t.id in favIds,
                        isDownloaded = dl != null,
                        localAudioPath = dl?.localAudioPath,
                        fileSizeBytes = dl?.fileSizeBytes ?: 0L
                    )
                }
                _homeState.value = _homeState.value.copy(
                    trendingTracks = _homeState.value.trendingTracks.patched()
                )
                _searchState.value = _searchState.value.copy(
                    results = _searchState.value.results.patched()
                )
                _artistDetailState.value = _artistDetailState.value.copy(
                    tracks = _artistDetailState.value.tracks.patched()
                )
                playerController.state.value.currentTrack?.let { current ->
                    val dl = dlMap[current.id]
                    playerController.syncUpdatedTrack(
                        current.copy(
                            isFavorite = current.id in favIds,
                            isDownloaded = dl != null,
                            localAudioPath = dl?.localAudioPath,
                            fileSizeBytes = dl?.fileSizeBytes ?: 0L
                        )
                    )
                }
            }
        }
    }

    private fun restoreSessionAndLoadInitial() {
        viewModelScope.launch {
            val savedQueue = repository.restoreSavedQueue()
            val lastId = preferencesState.value.lastTrackId
            if (savedQueue.isNotEmpty()) {
                val idx = savedQueue.indexOfFirst { it.id == lastId }.coerceAtLeast(0)
                playerController.restoreQueueWithoutAutoPlay(savedQueue, idx)
                refreshDynamicPalette(savedQueue[idx])
            }
            loadHomeDiscovery()
            preloadArtistPosters()
        }
    }

    fun loadHomeDiscovery(genreId: String = _homeState.value.selectedGenreId) {
        viewModelScope.launch {
            val offlineOnly = preferencesState.value.offlineOnlyMode
            _homeState.value = _homeState.value.copy(
                isLoading = true,
                selectedGenreId = genreId,
                errorMessage = null
            )

            val genre = genres.firstOrNull { it.id == genreId } ?: genres.first()
            val tracks = if (offlineOnly) {
                downloadsFlow.value
            } else {
                val fetched = repository.loadGenreTracks(genre, offlineOnly = false)
                if (fetched.isEmpty()) {
                    downloadsFlow.value
                } else {
                    fetched
                }
            }

            _homeState.value = _homeState.value.copy(
                isLoading = false,
                trendingTracks = tracks,
                errorMessage = if (tracks.isEmpty() && !offlineOnly) {
                    "Unable to reach music catalog. Check connection or play from Offline Vault."
                } else null
            )
        }
    }

    private fun preloadArtistPosters() {
        viewModelScope.launch {
            if (preferencesState.value.offlineOnlyMode) return@launch
            val updatedHubs = repository.featuredArtists.map { hub ->
                val sample = repository.searchWorldwideCatalog(
                    query = hub.queries.first(),
                    includeAudius = false,
                    offlineOnly = false
                ).firstOrNull { it.artworkUrl.isNotBlank() }
                if (sample != null) hub.copy(posterUrl = sample.artworkUrl) else hub
            }
            _homeState.value = _homeState.value.copy(artistHubs = updatedHubs)
        }
    }

    fun openArtistHub(hubKey: String) {
        val hub = _homeState.value.artistHubs.firstOrNull { it.key == hubKey }
            ?: repository.featuredArtists.firstOrNull { it.key == hubKey }
            ?: return

        artistDetailJob?.cancel()
        _artistDetailState.value = ArtistDetailUiState(
            hub = hub,
            tracks = emptyList(),
            isLoading = true
        )

        artistDetailJob = viewModelScope.launch {
            // Emit cached hub tracks immediately if present
            launch {
                repository.observeArtistHubTracks(hub.key).collect { cached ->
                    if (cached.isNotEmpty() && _artistDetailState.value.tracks.isEmpty()) {
                        _artistDetailState.value = _artistDetailState.value.copy(tracks = cached)
                    }
                }
            }

            val offlineOnly = preferencesState.value.offlineOnlyMode
            val loaded = if (offlineOnly) {
                downloadsFlow.value.filter {
                    it.artistHubKey == hub.key ||
                        it.artists.contains(hub.name, ignoreCase = true) ||
                        it.title.contains(hub.name, ignoreCase = true)
                }
            } else {
                repository.loadArtistHubDiscography(hub, offlineOnly = false)
            }

            val updatedPoster = loaded.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
            val finalHub = if (!updatedPoster.isNullOrBlank()) hub.copy(posterUrl = updatedPoster) else hub
            _artistDetailState.value = ArtistDetailUiState(
                hub = finalHub,
                tracks = loaded.ifEmpty { _artistDetailState.value.tracks },
                isLoading = false
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _searchState.value = _searchState.value.copy(query = query)
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = _searchState.value.copy(
                results = emptyList(),
                isSearching = false,
                hasSearched = false
            )
            return
        }
        searchJob = viewModelScope.launch {
            delay(380L)
            executeSearch(query)
        }
    }

    fun triggerImmediateSearch(query: String) {
        searchJob?.cancel()
        _searchState.value = _searchState.value.copy(query = query)
        viewModelScope.launch {
            executeSearch(query)
        }
    }

    fun setSearchSourceFilter(filter: SearchSourceFilter) {
        _searchState.value = _searchState.value.copy(sourceFilter = filter)
    }

    fun filteredSearchResults(): List<Track> {
        val state = _searchState.value
        return when (state.sourceFilter) {
            SearchSourceFilter.ALL -> state.results
            SearchSourceFilter.BOLLYWOOD_DESI -> state.results.filter {
                it.sourceType == AudioSourceType.OPEN_SAAVN
            }
            SearchSourceFilter.GLOBAL_INDIE -> state.results.filter {
                it.sourceType == AudioSourceType.AUDIUS
            }
        }
    }

    private suspend fun executeSearch(query: String) {
        val offlineOnly = preferencesState.value.offlineOnlyMode
        _searchState.value = _searchState.value.copy(isSearching = true, hasSearched = true)
        val results = if (offlineOnly) {
            downloadsFlow.value.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artists.contains(query, ignoreCase = true) ||
                    it.album.contains(query, ignoreCase = true)
            }
        } else {
            repository.searchWorldwideCatalog(query = query, includeAudius = true, offlineOnly = false)
        }
        _searchState.value = _searchState.value.copy(
            results = results,
            isSearching = false,
            hasSearched = true
        )
    }

    fun playTrack(track: Track, contextList: List<Track>) {
        playerController.playTrackFromList(track, contextList)
    }

    fun playAllInSpatial8D(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        setSpatialMode(SpatialMode.SPATIAL_8D)
        playerController.playTrackFromList(tracks.first(), tracks)
        showStatus("Playing in 8D Orbital Surround")
    }

    fun addToQueue(track: Track) {
        playerController.addToQueue(track)
        showStatus("Added \"${track.title}\" to queue")
    }

    fun playNext(track: Track) {
        playerController.playNext(track)
        showStatus("\"${track.title}\" will play next")
    }

    fun setSpatialMode(mode: SpatialMode) {
        playerController.setSpatialMode(mode)
        viewModelScope.launch {
            preferences.setSpatialMode(mode)
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        playerController.updatePreferredQuality(quality)
        viewModelScope.launch {
            preferences.setAudioQuality(quality)
        }
        showStatus("Streaming quality set to ${quality.label}")
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setOfflineOnly(enabled)
            showStatus(if (enabled) "Offline Vault Mode enabled" else "Online Streaming enabled")
            loadHomeDiscovery()
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            val updated = repository.toggleFavorite(track)
            playerController.syncUpdatedTrack(updated)
            showStatus(if (updated.isFavorite) "Saved to Favorites" else "Removed from Favorites")
        }
    }

    fun toggleOfflineDownload(track: Track) {
        viewModelScope.launch {
            if (track.isDownloaded) {
                val updated = repository.removeOfflineDownload(track)
                playerController.syncUpdatedTrack(updated)
                showStatus("Removed \"${track.title}\" from Offline Vault")
            } else {
                showStatus("Caching \"${track.title}\" for offline playback...")
                val result = repository.downloadTrackForOffline(track, preferencesState.value.audioQuality)
                result.onSuccess { updated ->
                    playerController.syncUpdatedTrack(updated)
                    showStatus("\"${track.title}\" cached offline")
                }.onFailure { err ->
                    showStatus("Offline cache failed: ${err.localizedMessage ?: "Network error"}")
                }
            }
        }
    }

    private fun refreshDynamicPalette(track: Track) {
        viewModelScope.launch {
            val palette = DynamicPaletteExtractor.extractFromArtwork(
                context = getApplication(),
                artworkUrl = track.artworkUrl,
                timeMood = TimeOfDayMood.current()
            )
            _dynamicPalette.value = palette
        }
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun dismissStatus() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }
}
