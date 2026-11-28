package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.audio.SpatialAudioProcessor
import com.example.data.remote.SaavnCrypto
import com.example.model.AudioQuality
import com.example.model.SpatialMode
import com.example.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

class SpatialAndCryptoTest {

    @Test
    fun `saavn crypto upgrades artwork resolution and cleans html entities`() {
        assertEquals(
            "https://c.saavncdn.com/123/cover_500x500.jpg",
            SaavnCrypto.upgradeArtworkUrl("http://c.saavncdn.com/123/cover_150x150.jpg")
        )
        assertEquals(
            "Tum Mile & Dil Ibaadat 'Classic'",
            SaavnCrypto.cleanHtmlEntities("Tum Mile &amp; Dil Ibaadat &#039;Classic&#039;")
        )
    }

    @Test
    fun `track resolves offline uri over remote streams when downloaded`() {
        val onlineTrack = Track(
            id = "t1",
            title = "Zara Sa",
            artists = "KK, Pritam",
            album = "Jannat",
            genre = "Bollywood",
            year = "2008",
            durationSec = 304,
            artworkUrl = "https://c.saavncdn.com/123/cover_500x500.jpg",
            streamUrl320 = "https://aac.saavncdn.com/123/zara_sa_320.mp4",
            streamUrl160 = "https://aac.saavncdn.com/123/zara_sa_160.mp4",
            streamUrl96 = "https://aac.saavncdn.com/123/zara_sa_96.mp4"
        )
        assertEquals(
            "https://aac.saavncdn.com/123/zara_sa_320.mp4",
            onlineTrack.bestPlaybackUri(AudioQuality.ULTRA_320)
        )
        assertEquals("5:04", onlineTrack.formattedDuration())

        val offlineTrack = onlineTrack.copy(
            isDownloaded = true,
            localAudioPath = "/data/user/0/com.aistudio.sakhiera.qvmxzk/files/offline_audio/t1.m4a"
        )
        assertEquals(
            "file:///data/user/0/com.aistudio.sakhiera.qvmxzk/files/offline_audio/t1.m4a",
            offlineTrack.bestPlaybackUri(AudioQuality.ULTRA_320)
        )
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `spatial audio processor processes off 3d 8d 16d pcm frames and produces spectrum`() {
        val processor = SpatialAudioProcessor()
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        for (mode in SpatialMode.entries) {
            processor.spatialMode = mode
            val frameCount = 2048
            val input = ByteBuffer.allocateDirect(frameCount * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until frameCount) {
                val sample = (sin(i * 0.08) * 16000.0).toInt().toShort()
                input.putShort(sample)
                input.putShort(sample)
            }
            input.flip()

            processor.queueInput(input)
            val output = processor.getOutput()
            assertEquals(frameCount * 4, output.remaining())
            assertEquals(SpatialAudioProcessor.SPECTRUM_BANDS, processor.spectrumFlow.value.size)
            assertTrue(processor.spectrumFlow.value.any { it > 0f })
        }
    }
}
