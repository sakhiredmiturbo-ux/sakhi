package com.example.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.model.DynamicArtworkPalette
import com.example.model.TimeOfDayMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DynamicPaletteExtractor {
    suspend fun extractFromArtwork(
        context: Context,
        artworkUrl: String?,
        timeMood: TimeOfDayMood = TimeOfDayMood.current()
    ): DynamicArtworkPalette = withContext(Dispatchers.IO) {
        if (artworkUrl.isNullOrBlank()) {
            return@withContext defaultForMood(timeMood)
        }
        return@withContext runCatching {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .size(160)
                .build()
            val result = loader.execute(request) as? SuccessResult
            val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap
                ?: return@runCatching defaultForMood(timeMood)

            val palette = Palette.from(bitmap).generate()
            val vibrantInt = palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getDominantColor(0xFFE6B85C.toInt())
                )
            )
            val mutedInt = palette.getDarkVibrantColor(
                palette.getDarkMutedColor(0xFF281E12.toInt())
            )

            var primary = Color(vibrantInt)
            // Ensure high readability & jewel-like saturation on dark obsidian background
            if (primary.luminance() < 0.30f) {
                primary = lerp(primary, IvoryGold, 0.42f)
            }
            val secondary = lerp(primary, ChampagneGold, 0.35f)
            val ambientGlow = lerp(Color(mutedInt), timeMood.tintColor, 0.38f)

            DynamicArtworkPalette(
                primary = primary,
                secondary = secondary,
                ambientGlow = ambientGlow,
                timeMood = timeMood,
                isFromArtwork = true
            )
        }.getOrElse {
            defaultForMood(timeMood)
        }
    }

    fun defaultForMood(mood: TimeOfDayMood = TimeOfDayMood.current()): DynamicArtworkPalette {
        val primary = when (mood) {
            TimeOfDayMood.DAWN -> ChampagneGold
            TimeOfDayMood.AFTERNOON -> Color(0xFFF0C674)
            TimeOfDayMood.EVENING -> Color(0xFFE89F65)
            TimeOfDayMood.MIDNIGHT -> ChampagneGold
        }
        return DynamicArtworkPalette(
            primary = primary,
            secondary = BurnishedAmber,
            ambientGlow = mood.tintColor,
            timeMood = mood,
            isFromArtwork = false
        )
    }
}
