package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.AudioQuality
import com.example.model.RepeatMode
import com.example.model.SpatialMode
import com.example.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val spatialMode: SpatialMode = SpatialMode.OFF,
    val errorMessage: String? = null
)

class PlayerController(
    private val context: Context,
    private val onTrackChanged: (Track) -> Unit,
    private val onQueueChanged: (List<Track>) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var preferredQuality: AudioQuality = AudioQuality.ULTRA_320
    private var pendingStartTrack: Pair<List<Track>, Int>? = null

    val spectrumFlow: StateFlow<FloatArray> = AudioEngineBridge.spatialProcessor.spectrumFlow
    val bassPulseFlow: StateFlow<Float> = AudioEngineBridge.spatialProcessor.bassPulseFlow

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    attachPlayerListener(mc)
                    applyModePreferencesToPlayer(mc)
                    pendingStartTrack?.let { (tracks, index) ->
                        pendingStartTrack = null
                        playQueueInternal(mc, tracks, index, autoPlay = true)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun release() {
        progressJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    fun updatePreferredQuality(quality: AudioQuality) {
        preferredQuality = quality
    }

    fun setSpatialMode(mode: SpatialMode) {
        AudioEngineBridge.setSpatialMode(mode)
        _state.value = _state.value.copy(spatialMode = mode)
    }

    fun restoreQueueWithoutAutoPlay(tracks: List<Track>, initialIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = initialIndex.coerceIn(0, tracks.lastIndex)
        _state.value = _state.value.copy(
            queue = tracks,
            currentIndex = safeIndex,
            currentTrack = tracks[safeIndex]
        )
    }

    fun playTrackFromList(track: Track, list: List<Track>) {
        val queueList = if (list.any { it.id == track.id }) list else listOf(track) + list
        val index = queueList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val mc = controller
        if (mc == null) {
            pendingStartTrack = queueList to index
            connect()
            _state.value = _state.value.copy(
                queue = queueList,
                currentIndex = index,
                currentTrack = queueList[index],
                isBuffering = true,
                errorMessage = null
            )
            return
        }
        playQueueInternal(mc, queueList, index, autoPlay = true)
    }

    fun addToQueue(track: Track) {
        val currentQueue = _state.value.queue.toMutableList()
        if (currentQueue.isEmpty()) {
            playTrackFromList(track, listOf(track))
            return
        }
        if (currentQueue.none { it.id == track.id }) {
            currentQueue.add(track)
            controller?.addMediaItem(track.toMediaItem())
            _state.value = _state.value.copy(queue = currentQueue)
            onQueueChanged(currentQueue)
        }
    }

    fun playNext(track: Track) {
        val currentQueue = _state.value.queue.toMutableList()
        if (currentQueue.isEmpty()) {
            playTrackFromList(track, listOf(track))
            return
        }
        val currentIdx = _state.value.currentIndex.coerceAtLeast(0)
        val existingIdx = currentQueue.indexOfFirst { it.id == track.id }
        if (existingIdx == currentIdx) return
        if (existingIdx != -1) {
            currentQueue.removeAt(existingIdx)
            controller?.removeMediaItem(existingIdx)
        }
        val insertIdx = (if (existingIdx in 0 until currentIdx) currentIdx else currentIdx + 1)
            .coerceIn(0, currentQueue.size)
        currentQueue.add(insertIdx, track)
        controller?.addMediaItem(insertIdx, track.toMediaItem())
        _state.value = _state.value.copy(
            queue = currentQueue,
            currentIndex = currentQueue.indexOfFirst { it.id == _state.value.currentTrack?.id }
        )
        onQueueChanged(currentQueue)
    }

    fun removeFromQueue(index: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        val wasCurrent = index == _state.value.currentIndex
        currentQueue.removeAt(index)
        controller?.removeMediaItem(index)
        val newIndex = when {
            currentQueue.isEmpty() -> -1
            wasCurrent -> index.coerceIn(0, currentQueue.lastIndex)
            index < _state.value.currentIndex -> _state.value.currentIndex - 1
            else -> _state.value.currentIndex
        }
        _state.value = _state.value.copy(
            queue = currentQueue,
            currentIndex = newIndex,
            currentTrack = currentQueue.getOrNull(newIndex)
        )
        onQueueChanged(currentQueue)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices) return
        val activeId = _state.value.currentTrack?.id
        val item = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, item)
        controller?.moveMediaItem(fromIndex, toIndex)
        _state.value = _state.value.copy(
            queue = currentQueue,
            currentIndex = currentQueue.indexOfFirst { it.id == activeId }
        )
        onQueueChanged(currentQueue)
    }

    fun jumpToQueueIndex(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        val mc = controller ?: return
        mc.seekTo(index, 0L)
        mc.playWhenReady = true
        mc.play()
    }

    fun togglePlayPause() {
        val mc = controller
        if (mc == null) {
            _state.value.currentTrack?.let { current ->
                playTrackFromList(current, _state.value.queue.ifEmpty { listOf(current) })
            }
            return
        }
        if (mc.mediaItemCount == 0 && _state.value.queue.isNotEmpty()) {
            val idx = _state.value.currentIndex.coerceIn(0, _state.value.queue.lastIndex)
            playQueueInternal(mc, _state.value.queue, idx, autoPlay = true)
            return
        }
        if (mc.isPlaying) {
            mc.pause()
        } else {
            mc.play()
        }
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
            mc.play()
        }
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 4000L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
            mc.play()
        } else {
            mc.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        controller?.shuffleModeEnabled = next
        _state.value = _state.value.copy(shuffleEnabled = next)
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller?.let { mc ->
            mc.repeatMode = when (next) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun syncUpdatedTrack(updated: Track) {
        val currentQueue = _state.value.queue.map {
            if (it.id == updated.id) updated else it
        }
        val active = if (_state.value.currentTrack?.id == updated.id) updated else _state.value.currentTrack
        _state.value = _state.value.copy(
            queue = currentQueue,
            currentTrack = active
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun playQueueInternal(
        mc: MediaController,
        tracks: List<Track>,
        startIndex: Int,
        autoPlay: Boolean
    ) {
        val mediaItems = tracks.map { it.toMediaItem() }
        val safeIdx = startIndex.coerceIn(0, mediaItems.lastIndex)
        mc.setMediaItems(mediaItems, safeIdx, 0L)
        mc.prepare()
        if (autoPlay) {
            mc.play()
        }
        val selectedTrack = tracks[safeIdx]
        _state.value = _state.value.copy(
            queue = tracks,
            currentIndex = safeIdx,
            currentTrack = selectedTrack,
            isBuffering = true,
            errorMessage = null
        )
        onQueueChanged(tracks)
        onTrackChanged(selectedTrack)
    }

    private fun applyModePreferencesToPlayer(mc: MediaController) {
        mc.shuffleModeEnabled = _state.value.shuffleEnabled
        mc.repeatMode = when (_state.value.repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    private fun attachPlayerListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) {
                    startProgressPolling(mc)
                } else {
                    progressJob?.cancel()
                    AudioEngineBridge.resetVisualizer()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val duration = mc.duration.takeIf { it > 0L }
                    ?: ((_state.value.currentTrack?.durationSec ?: 0) * 1000L)
                _state.value = _state.value.copy(
                    isBuffering = buffering,
                    durationMs = duration
                )
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = mc.currentMediaItemIndex
                val track = _state.value.queue.getOrNull(idx)
                val duration = mc.duration.takeIf { it > 0L }
                    ?: ((track?.durationSec ?: 0) * 1000L)
                _state.value = _state.value.copy(
                    currentIndex = idx,
                    currentTrack = track,
                    positionMs = 0L,
                    durationMs = duration,
                    errorMessage = null
                )
                track?.let { onTrackChanged(it) }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Stream interrupted: ${error.localizedMessage ?: "Check network or offline vault"}"
                )
                AudioEngineBridge.resetVisualizer()
            }
        })
    }

    private fun startProgressPolling(mc: MediaController) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val duration = mc.duration.takeIf { it > 0L }
                    ?: ((_state.value.currentTrack?.durationSec ?: 0) * 1000L)
                _state.value = _state.value.copy(
                    positionMs = mc.currentPosition.coerceAtLeast(0L),
                    durationMs = duration
                )
                delay(250L)
            }
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val uriString = bestPlaybackUri(preferredQuality)
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artists)
            .setAlbumTitle(album)
            .setArtworkUri(if (artworkUrl.isNotBlank()) Uri.parse(artworkUrl) else null)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uriString)
            .setMediaMetadata(metadata)
            .build()
    }
}
