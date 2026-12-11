package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.example.model.Track
import com.example.ui.theme.AdaptivePalette
import com.example.ui.theme.DefaultAmber
import com.example.ui.theme.DefaultAmberLightTheme
import com.example.ui.theme.DefaultCoral
import com.example.ui.theme.DefaultCoralLightTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AlbumArtHelper {

    private val bitmapCache = object : LruCache<String, Bitmap>(48) {}

    suspend fun loadAlbumArtBitmap(context: Context, track: Track): Bitmap? =
        withContext(Dispatchers.IO) {
            bitmapCache.get(track.trackKey)?.let { return@withContext it }

            var decoded: Bitmap? = null

            // 1. Prefer song-level embedded picture first ("gambar lagu kalau ada")
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, track.uri)
                val artBytes = retriever.embeddedPicture
                if (artBytes != null && artBytes.isNotEmpty()) {
                    decoded = decodeSampledBitmap(artBytes, 440)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            // 2. Fallback to MediaStore album cover URI ("atau album")
            if (decoded == null && track.albumArtUri != null) {
                decoded = try {
                    context.contentResolver.openInputStream(track.albumArtUri)?.use { stream ->
                        decodeSampledBitmap(stream.readBytes(), 440)
                    }
                } catch (_: Exception) {
                    null
                }
            }

            if (decoded != null) {
                bitmapCache.put(track.trackKey, decoded)
            }
            decoded
        }

    suspend fun extractAdaptivePalette(context: Context, track: Track): AdaptivePalette =
        withContext(Dispatchers.Default) {
            val bitmap = loadAlbumArtBitmap(context, track) ?: return@withContext AdaptivePalette()
            val palette = Palette.from(bitmap).maximumColorCount(16).generate()

            val primaryRgb = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: DefaultCoral.hashCode()

            val secondaryRgb = palette.mutedSwatch?.rgb
                ?: palette.lightMutedSwatch?.rgb
                ?: DefaultAmber.hashCode()

            val darkRgb = palette.darkVibrantSwatch?.rgb
                ?: palette.darkMutedSwatch?.rgb
                ?: palette.dominantSwatch?.rgb

            val lightRgb = palette.lightVibrantSwatch?.rgb
                ?: palette.lightMutedSwatch?.rgb
                ?: palette.vibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb

            // Dark mode tokens
            val darkAccent = ensureContrastColor(primaryRgb, DefaultCoral, minL = 0.58f, maxL = 0.78f)
            val darkSecondary = ensureContrastColor(secondaryRgb, DefaultAmber, minL = 0.58f, maxL = 0.78f)
            val darkAmbientTop = if (darkRgb != null) {
                Color(ColorUtils.blendARGB(darkRgb, android.graphics.Color.BLACK, 0.56f))
            } else {
                Color(ColorUtils.blendARGB(primaryRgb, android.graphics.Color.BLACK, 0.70f))
            }

            // Light mode tokens (soft pastel top wash + deeper saturated accent for WCAG contrast on white)
            val lightAccent = ensureContrastColor(primaryRgb, DefaultCoralLightTheme, minL = 0.34f, maxL = 0.48f)
            val lightSecondary = ensureContrastColor(secondaryRgb, DefaultAmberLightTheme, minL = 0.34f, maxL = 0.48f)
            val lightBase = lightRgb ?: primaryRgb
            val lightAmbientTop = Color(
                ColorUtils.blendARGB(lightBase, android.graphics.Color.parseColor("#F5F6FA"), 0.74f),
            )

            AdaptivePalette(
                darkAccent = darkAccent,
                darkSecondaryAccent = darkSecondary,
                darkAmbientTop = darkAmbientTop,
                lightAccent = lightAccent,
                lightSecondaryAccent = lightSecondary,
                lightAmbientTop = lightAmbientTop,
            )
        }

    private fun ensureContrastColor(
        rgb: Int,
        fallback: Color,
        minL: Float,
        maxL: Float,
    ): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        if (hsl[1] < 0.22f) return fallback
        hsl[2] = hsl[2].coerceIn(minL, maxL)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
