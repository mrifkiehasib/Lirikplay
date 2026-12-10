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
import com.example.ui.theme.DefaultCoral
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AlbumArtHelper {

    private val bitmapCache = object : LruCache<String, Bitmap>(32) {}

    suspend fun loadAlbumArtBitmap(context: Context, track: Track): Bitmap? =
        withContext(Dispatchers.IO) {
            bitmapCache.get(track.trackKey)?.let { return@withContext it }

            var decoded: Bitmap? = null

            // 1. Try MediaStore albumArtUri first
            if (track.albumArtUri != null) {
                decoded = try {
                    context.contentResolver.openInputStream(track.albumArtUri)?.use { stream ->
                        decodeSampledBitmap(stream.readBytes(), 512)
                    }
                } catch (_: Exception) {
                    null
                }
            }

            // 2. Fallback to embedded picture inside audio file (works for SAF & MediaStore)
            if (decoded == null) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, track.uri)
                    val artBytes = retriever.embeddedPicture
                    if (artBytes != null && artBytes.isNotEmpty()) {
                        decoded = decodeSampledBitmap(artBytes, 512)
                    }
                } catch (_: Exception) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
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

            val safeAccent = ensureDarkSurfaceContrast(primaryRgb, DefaultCoral)
            val safeSecondary = ensureDarkSurfaceContrast(secondaryRgb, DefaultAmber)
            val ambientTop = if (darkRgb != null) {
                val darkened = ColorUtils.blendARGB(darkRgb, android.graphics.Color.BLACK, 0.58f)
                Color(darkened)
            } else {
                Color(ColorUtils.blendARGB(primaryRgb, android.graphics.Color.BLACK, 0.72f))
            }

            AdaptivePalette(
                accent = safeAccent,
                secondaryAccent = safeSecondary,
                ambientTop = ambientTop,
                ambientBottom = ObsidianBg,
            )
        }

    private fun ensureDarkSurfaceContrast(rgb: Int, fallback: Color): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rgb, hsl)
        // Boost saturation slightly if muted and lift lightness for crisp readability on #0B0D12
        if (hsl[1] < 0.25f) return fallback
        hsl[2] = hsl[2].coerceIn(0.58f, 0.78f)
        val adjusted = ColorUtils.HSLToColor(hsl)
        return Color(adjusted)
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
