package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.example.model.SpatialMode

@OptIn(UnstableApi::class)
object AudioEngineBridge {
    val spatialProcessor: SpatialAudioProcessor = SpatialAudioProcessor()

    fun setSpatialMode(mode: SpatialMode) {
        spatialProcessor.spatialMode = mode
    }

    fun resetVisualizer() {
        spatialProcessor.resetVisualizer()
    }
}
