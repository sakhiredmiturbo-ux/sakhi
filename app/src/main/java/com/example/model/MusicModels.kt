package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.BurnishedAmber
import com.example.ui.theme.ChampagneGold
import java.util.Calendar

enum class SpatialMode(
    val shortLabel: String,
    val title: String,
    val subtitle: String
) {
    OFF("OFF", "Studio Stereo", "Pure bit-perfect master"),
    SPATIAL_3D("3D", "3D Acoustic Stage", "Mid/side expansion & Haas depth"),
    SPATIAL_8D("8D", "8D Orbital Surround", "360° moving binaural soundfield"),
    SPATIAL_16D("16D", "16D Hyper-Sphere", "Multi-axis arena reflections & orbit")
}

enum class AudioQuality(val kbps: Int, val label: String) {
    ULTRA_320(320, "320 kbps Ultra"),
    HIGH_160(160, "160 kbps High"),
    SAVER_96(96, "96 kbps Saver")
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class AudioSourceType(val badge: String) {
    OPEN_SAAVN("HI-RES AAC"),
    AUDIUS("AUDIUS OPEN"),
    OFFLINE_VAULT("OFFLINE VAULT")
}

enum class TimeOfDayMood(
    val greeting: String,
    val subtitle: String,
    val tintColor: Color
) {
    DAWN("Golden Dawn", "Fresh acoustic morning sessions", Color(0xFF2D2114)),
    AFTERNOON("Sunlit Studio", "Crisp high-bitrate listening", Color(0xFF261D15)),
    EVENING("Twilight Velvet", "Warm sunset cinema & Sufi vibes", Color(0xFF2B161E)),
    MIDNIGHT("Midnight Obsidian", "Deep after-hours 8D immersion", Color(0xFF14182B));

    companion object {
        fun current(): TimeOfDayMood {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            return when (hour) {
                in 5..11 -> DAWN
                in 12..16 -> AFTERNOON
                in 17..20 -> EVENING
                else -> MIDNIGHT
            }
        }
    }
}

@Immutable
data class DynamicArtworkPalette(
    val primary: Color = ChampagneGold,
    val secondary: Color = BurnishedAmber,
    val ambientGlow: Color = Color(0xFF281E12),
    val timeMood: TimeOfDayMood = TimeOfDayMood.current(),
    val isFromArtwork: Boolean = false
)

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artists: String,
    val album: String,
    val genre: String,
    val year: String,
    val durationSec: Int,
    val artworkUrl: String,
    val streamUrl320: String,
    val streamUrl160: String = streamUrl320,
    val streamUrl96: String = streamUrl160,
    val sourceType: AudioSourceType = AudioSourceType.OPEN_SAAVN,
    val artistHubKey: String? = null,
    val isFavorite: Boolean = false,
    val isDownloaded: Boolean = false,
    val localAudioPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val lastPlayedAt: Long = 0L
) {
    fun bestPlaybackUri(preferredQuality: AudioQuality): String {
        if (isDownloaded && !localAudioPath.isNullOrBlank()) {
            return "file://$localAudioPath"
        }
        return when (preferredQuality) {
            AudioQuality.ULTRA_320 -> streamUrl320.ifBlank { streamUrl160.ifBlank { streamUrl96 } }
            AudioQuality.HIGH_160 -> streamUrl160.ifBlank { streamUrl320.ifBlank { streamUrl96 } }
            AudioQuality.SAVER_96 -> streamUrl96.ifBlank { streamUrl160.ifBlank { streamUrl320 } }
        }
    }

    fun formattedDuration(): String {
        val safeSec = durationSec.coerceAtLeast(0)
        val mins = safeSec / 60
        val secs = safeSec % 60
        return "%d:%02d".format(mins, secs)
    }
}

@Immutable
data class ArtistHub(
    val key: String,
    val name: String,
    val subtitle: String,
    val eraBadge: String,
    val bio: String,
    val queries: List<String>,
    val accentHex: Long,
    val posterUrl: String = ""
)

@Immutable
data class GenreCategory(
    val id: String,
    val label: String,
    val query: String,
    val usesAudiusGlobal: Boolean = false
)

@Immutable
data class DownloadProgress(
    val trackId: String,
    val progress: Float
)
