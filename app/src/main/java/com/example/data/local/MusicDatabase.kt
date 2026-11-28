package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.AudioSourceType
import com.example.model.Track
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artists: String,
    val album: String,
    val genre: String,
    val year: String,
    val durationSec: Int,
    val artworkUrl: String,
    val streamUrl320: String,
    val streamUrl160: String,
    val streamUrl96: String,
    val sourceType: String,
    val artistHubKey: String?,
    val isFavorite: Boolean,
    val isDownloaded: Boolean,
    val localAudioPath: String?,
    val fileSizeBytes: Long,
    val lastPlayedAt: Long,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artists = artists,
        album = album,
        genre = genre,
        year = year,
        durationSec = durationSec,
        artworkUrl = artworkUrl,
        streamUrl320 = streamUrl320,
        streamUrl160 = streamUrl160,
        streamUrl96 = streamUrl96,
        sourceType = runCatching { AudioSourceType.valueOf(sourceType) }
            .getOrDefault(AudioSourceType.OPEN_SAAVN),
        artistHubKey = artistHubKey,
        isFavorite = isFavorite,
        isDownloaded = isDownloaded,
        localAudioPath = localAudioPath,
        fileSizeBytes = fileSizeBytes,
        lastPlayedAt = lastPlayedAt
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artists = track.artists,
            album = track.album,
            genre = track.genre,
            year = track.year,
            durationSec = track.durationSec,
            artworkUrl = track.artworkUrl,
            streamUrl320 = track.streamUrl320,
            streamUrl160 = track.streamUrl160,
            streamUrl96 = track.streamUrl96,
            sourceType = track.sourceType.name,
            artistHubKey = track.artistHubKey,
            isFavorite = track.isFavorite,
            isDownloaded = track.isDownloaded,
            localAudioPath = track.localAudioPath,
            fileSizeBytes = track.fileSizeBytes,
            lastPlayedAt = track.lastPlayedAt
        )
    }
}

@Entity(tableName = "queue_items")
data class QueueItemEntity(
    @PrimaryKey val position: Int,
    val trackId: String
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isDownloaded = 1 ORDER BY updatedAt DESC")
    fun observeDownloads(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeRecentPlays(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE artistHubKey = :hubKey ORDER BY updatedAt DESC")
    fun observeArtistHubTracks(hubKey: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY updatedAt DESC LIMIT 100")
    fun observeAllCachedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getTracksByIds(ids: List<String>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :favorite, updatedAt = :now WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean, now: Long = System.currentTimeMillis())

    @Query(
        "UPDATE tracks SET isDownloaded = :downloaded, localAudioPath = :localPath, fileSizeBytes = :sizeBytes, updatedAt = :now WHERE id = :trackId"
    )
    suspend fun setDownloadState(
        trackId: String,
        downloaded: Boolean,
        localPath: String?,
        sizeBytes: Long,
        now: Long = System.currentTimeMillis()
    )

    @Query("UPDATE tracks SET lastPlayedAt = :playedAt WHERE id = :trackId")
    suspend fun markPlayed(trackId: String, playedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM queue_items ORDER BY position ASC")
    suspend fun getQueueItems(): List<QueueItemEntity>

    @Query("DELETE FROM queue_items")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<QueueItemEntity>)
}

@Database(
    entities = [TrackEntity::class, QueueItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sakhi_era_songs.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
