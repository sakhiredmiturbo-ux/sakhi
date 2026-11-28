package com.example.data.remote

import com.example.model.AudioQuality
import com.example.model.AudioSourceType
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MusicCatalogService {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val openMirrorHosts = listOf(
        "https://saavn.sumit.co/api",
        "https://jiosaavn-api-privatecvc2.vercel.app/api"
    )

    suspend fun searchFullLengthSongs(
        query: String,
        limit: Int = 25,
        artistHubKey: String? = null,
        genreTag: String = "Global"
    ): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        // 1. Try direct public JSON catalog first (fast, zero third-party rate limits)
        val directTracks = fetchDirectCatalogSearch(trimmed, limit, artistHubKey, genreTag)
        if (directTracks.isNotEmpty()) return@withContext directTracks

        // 2. Try open-source community Saavn API mirrors
        for (base in openMirrorHosts) {
            val mirrorTracks = fetchFromOpenMirror(base, trimmed, limit, artistHubKey, genreTag)
            if (mirrorTracks.isNotEmpty()) return@withContext mirrorTracks
        }

        // 3. Try Audius Open Decentralized Streaming Protocol as resilient fallback
        fetchAudiusSearch(trimmed, limit, artistHubKey, genreTag)
    }

    suspend fun fetchGlobalTrendingCharts(limit: Int = 25): List<Track> = withContext(Dispatchers.IO) {
        val combined = mutableListOf<Track>()
        val bollywoodTrending = fetchDirectCatalogSearch(
            query = "Bollywood Top Hits 2024 2025",
            limit = 16,
            artistHubKey = null,
            genreTag = "Bollywood"
        )
        combined += bollywoodTrending

        val audiusTrending = fetchAudiusTrending(limit = (limit - combined.size).coerceAtLeast(10))
        combined += audiusTrending

        if (combined.isEmpty()) {
            // Secondary open query if direct chart query was empty
            combined += searchFullLengthSongs("Arijit Singh Pritam Emraan Hashmi", limit = limit, genreTag = "Bollywood")
        }
        combined.distinctBy { it.id }
    }

    suspend fun fetchAudiusTrending(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val url = "https://api.audius.co/v1/tracks/trending?app_name=SakhiEraSongs&limit=$limit"
        fetchAudiusList(url, artistHubKey = null, fallbackGenre = "Global Pop")
    }

    suspend fun fetchAudiusSearch(
        query: String,
        limit: Int = 20,
        artistHubKey: String? = null,
        genreTag: String = "Indie"
    ): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.audius.co/v1/tracks/search?query=$encoded&app_name=SakhiEraSongs&limit=$limit"
        fetchAudiusList(url, artistHubKey = artistHubKey, fallbackGenre = genreTag)
    }

    suspend fun downloadTrackAudio(
        track: Track,
        quality: AudioQuality,
        destinationFile: File,
        onProgress: (Float) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val url = track.bestPlaybackUri(quality)
            require(url.startsWith("http")) { "No valid remote audio URL for ${track.title}" }
            destinationFile.parentFile?.mkdirs()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download HTTP ${response.code}")
                }
                val body = response.body ?: error("Empty download response")
                val totalBytes = body.contentLength()
                val tempFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
                var bytesCopied = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesCopied += read
                            if (totalBytes > 0L) {
                                onProgress((bytesCopied.toFloat() / totalBytes).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
                if (bytesCopied < 16_384L) {
                    tempFile.delete()
                    error("Downloaded file unexpectedly small ($bytesCopied bytes)")
                }
                if (destinationFile.exists()) destinationFile.delete()
                if (!tempFile.renameTo(destinationFile)) {
                    tempFile.copyTo(destinationFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(1f)
                destinationFile.length()
            }
        }
    }

    private fun fetchDirectCatalogSearch(
        query: String,
        limit: Int,
        artistHubKey: String?,
        genreTag: String
    ): List<Track> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url =
                "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&cc=in&includeMetaTags=1&q=$encoded&n=$limit&p=1"
            val body = executeGet(url) ?: return emptyList()
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: return emptyList()
            parseDirectCatalogArray(results, artistHubKey, genreTag)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDirectCatalogArray(
        results: JSONArray,
        artistHubKey: String?,
        genreTag: String
    ): List<Track> {
        val tracks = mutableListOf<Track>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val moreInfo = obj.optJSONObject("more_info")

            val id = obj.optString("id").trim()
            val title = SaavnCrypto.cleanHtmlEntities(
                obj.optString("song").ifBlank { obj.optString("title") }
            )
            if (id.isBlank() || title.isBlank()) continue

            val durationSec = obj.optString("duration").toIntOrNull()
                ?: moreInfo?.optString("duration")?.toIntOrNull()
                ?: 0
            // Strictly enforce full-length tracks only (>= 60 seconds; reject 30s previews)
            if (durationSec < 60) continue

            val encryptedUrl = obj.optString("encrypted_media_url")
                .ifBlank { moreInfo?.optString("encrypted_media_url").orEmpty() }
            val has320 = obj.optString("320kbps").equals("true", ignoreCase = true) ||
                moreInfo?.optString("320kbps")?.equals("true", ignoreCase = true) == true
            val (url320, url160, url96) = SaavnCrypto.decryptMediaUrls(encryptedUrl, has320)
            if (url320.isBlank()) continue

            val rawSingers = obj.optString("primary_artists")
                .ifBlank { obj.optString("singers") }
                .ifBlank { moreInfo?.optString("singers").orEmpty() }
                .ifBlank { obj.optString("subtitle") }
            val artists = SaavnCrypto.cleanHtmlEntities(rawSingers).ifBlank { "Featured Artist" }
            val album = SaavnCrypto.cleanHtmlEntities(
                obj.optString("album").ifBlank { moreInfo?.optString("album").orEmpty() }
            ).ifBlank { "Single Release" }
            val year = obj.optString("year").ifBlank { "Classic" }
            val language = obj.optString("language").replaceFirstChar { it.uppercase() }
            val resolvedGenre = if (genreTag != "Global") genreTag else language.ifBlank { "Bollywood" }
            val artwork = SaavnCrypto.upgradeArtworkUrl(obj.optString("image"))

            tracks += Track(
                id = "saavn_$id",
                title = title,
                artists = artists,
                album = album,
                genre = resolvedGenre,
                year = year,
                durationSec = durationSec,
                artworkUrl = artwork,
                streamUrl320 = url320,
                streamUrl160 = url160,
                streamUrl96 = url96,
                sourceType = AudioSourceType.OPEN_SAAVN,
                artistHubKey = artistHubKey
            )
        }
        return tracks
    }

    private fun fetchFromOpenMirror(
        baseUrl: String,
        query: String,
        limit: Int,
        artistHubKey: String?,
        genreTag: String
    ): List<Track> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "$baseUrl/search/songs?query=$encoded&limit=$limit"
            val body = executeGet(url) ?: return emptyList()
            val root = JSONObject(body)
            val dataObj = root.optJSONObject("data") ?: return emptyList()
            val results = dataObj.optJSONArray("results") ?: return emptyList()

            val tracks = mutableListOf<Track>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = SaavnCrypto.cleanHtmlEntities(obj.optString("name"))
                val durationSec = obj.optInt("duration", 0)
                if (id.isBlank() || title.isBlank() || durationSec < 60) continue

                val downloadArr = obj.optJSONArray("downloadUrl") ?: continue
                var u320 = ""
                var u160 = ""
                var u96 = ""
                for (j in 0 until downloadArr.length()) {
                    val d = downloadArr.optJSONObject(j) ?: continue
                    val q = d.optString("quality")
                    val link = d.optString("url").replace("http://", "https://")
                    when {
                        q.contains("320") -> u320 = link
                        q.contains("160") -> u160 = link
                        q.contains("96") -> u96 = link
                    }
                }
                val best = u320.ifBlank { u160.ifBlank { u96 } }
                if (best.isBlank()) continue

                val imageArr = obj.optJSONArray("image")
                var bestArtwork = ""
                if (imageArr != null && imageArr.length() > 0) {
                    bestArtwork = imageArr.optJSONObject(imageArr.length() - 1)
                        ?.optString("url")
                        ?.replace("http://", "https://")
                        .orEmpty()
                }

                val artistsObj = obj.optJSONObject("artists")
                val primaryArr = artistsObj?.optJSONArray("primary")
                val artistNames = buildList {
                    if (primaryArr != null) {
                        for (k in 0 until primaryArr.length()) {
                            val name = primaryArr.optJSONObject(k)?.optString("name").orEmpty()
                            if (name.isNotBlank()) add(SaavnCrypto.cleanHtmlEntities(name))
                        }
                    }
                }.joinToString(", ").ifBlank { "Featured Artist" }

                val albumName = SaavnCrypto.cleanHtmlEntities(
                    obj.optJSONObject("album")?.optString("name").orEmpty()
                ).ifBlank { "Single" }
                val year = obj.optString("year").ifBlank { "Classic" }

                tracks += Track(
                    id = "saavn_$id",
                    title = title,
                    artists = artistNames,
                    album = albumName,
                    genre = genreTag,
                    year = year,
                    durationSec = durationSec,
                    artworkUrl = bestArtwork,
                    streamUrl320 = best,
                    streamUrl160 = u160.ifBlank { best },
                    streamUrl96 = u96.ifBlank { u160.ifBlank { best } },
                    sourceType = AudioSourceType.OPEN_SAAVN,
                    artistHubKey = artistHubKey
                )
            }
            tracks
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchAudiusList(
        url: String,
        artistHubKey: String?,
        fallbackGenre: String
    ): List<Track> {
        return try {
            val body = executeGet(url) ?: return emptyList()
            val root = JSONObject(body)
            val data = root.optJSONArray("data") ?: return emptyList()
            val tracks = mutableListOf<Track>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                val duration = obj.optInt("duration", 0)
                if (id.isBlank() || title.isBlank() || duration < 60) continue

                val user = obj.optJSONObject("user")
                val artist = user?.optString("name")?.ifBlank { user.optString("handle") } ?: "Indie Artist"
                val artworkObj = obj.optJSONObject("artwork")
                val artworkUrl = artworkObj?.optString("1000x1000")
                    ?.ifBlank { artworkObj.optString("480x480") }
                    ?.ifBlank { artworkObj.optString("150x150") }
                    .orEmpty()
                val streamUrl = "https://api.audius.co/v1/tracks/$id/stream?app_name=SakhiEraSongs"
                val genre = obj.optString("genre").ifBlank { fallbackGenre }
                val releaseDate = obj.optString("release_date").take(4).ifBlank { "2024" }

                tracks += Track(
                    id = "audius_$id",
                    title = title,
                    artists = artist,
                    album = obj.optString("mood").ifBlank { "Audius Global" },
                    genre = genre,
                    year = releaseDate,
                    durationSec = duration,
                    artworkUrl = artworkUrl,
                    streamUrl320 = streamUrl,
                    streamUrl160 = streamUrl,
                    streamUrl96 = streamUrl,
                    sourceType = AudioSourceType.AUDIUS,
                    artistHubKey = artistHubKey
                )
            }
            tracks
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
