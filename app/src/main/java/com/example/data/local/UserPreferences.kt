package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioQuality
import com.example.model.RepeatMode
import com.example.model.SpatialMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sakhi_era_prefs"
)

data class PlayerPreferencesState(
    val spatialMode: SpatialMode = SpatialMode.OFF,
    val audioQuality: AudioQuality = AudioQuality.ULTRA_320,
    val offlineOnlyMode: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val lastTrackId: String? = null
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val SPATIAL_MODE = stringPreferencesKey("spatial_mode")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
    }

    val preferencesFlow: Flow<PlayerPreferencesState> = context.userPrefsDataStore.data.map { prefs ->
        PlayerPreferencesState(
            spatialMode = prefs[Keys.SPATIAL_MODE]?.let {
                runCatching { SpatialMode.valueOf(it) }.getOrNull()
            } ?: SpatialMode.OFF,
            audioQuality = prefs[Keys.AUDIO_QUALITY]?.let {
                runCatching { AudioQuality.valueOf(it) }.getOrNull()
            } ?: AudioQuality.ULTRA_320,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY] ?: false,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]?.let {
                runCatching { RepeatMode.valueOf(it) }.getOrNull()
            } ?: RepeatMode.OFF,
            lastTrackId = prefs[Keys.LAST_TRACK_ID]
        )
    }

    suspend fun setSpatialMode(mode: SpatialMode) {
        context.userPrefsDataStore.edit { it[Keys.SPATIAL_MODE] = mode.name }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.userPrefsDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setOfflineOnly(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.OFFLINE_ONLY] = enabled }
    }

    suspend fun setShuffle(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.userPrefsDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setLastTrackId(trackId: String) {
        context.userPrefsDataStore.edit { it[Keys.LAST_TRACK_ID] = trackId }
    }
}
