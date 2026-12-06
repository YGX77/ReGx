package com.regx.ui.color

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Colours taken from a cover. All are opaque; use [deep] for large dark backgrounds. */
@Immutable
data class ArtworkPalette(
    val dominant: Color,
    val vibrant: Color,
    val muted: Color,
    /** Dark version of the dominant colour, for backgrounds behind white text. */
    val deep: Color,
    /** Slightly lighter companion of [deep], for gradients and mini player fills. */
    val surface: Color,
)

/**
 * Extracts and caches artwork palettes. The image is fetched at 64 px through the shared Coil
 * loader (so it usually comes from cache) and analysed off the main thread.
 */
object ArtworkColors {
    private val cache = LruCache<String, ArtworkPalette>(160)

    fun cached(url: String?): ArtworkPalette? = url?.let { cache.get(it) }

    suspend fun palette(context: Context, url: String?): ArtworkPalette? {
        if (url == null) return null
        cache.get(url)?.let { return it }
        return withContext(Dispatchers.Default) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(YouTubeParsing.sized(url, 96) ?: url)
                    .size(64)
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = result.image.toBitmap()
                val p = Palette.from(bitmap).maximumColorCount(16).generate()
                fromPalette(p)?.also { cache.put(url, it) }
            }.getOrNull()
        }
    }

    private fun fromPalette(p: Palette): ArtworkPalette? {
        val dominantRgb = p.dominantSwatch?.rgb ?: p.mutedSwatch?.rgb ?: return null
        val dominant = Color(dominantRgb)
        val vibrant = Color(p.vibrantSwatch?.rgb ?: p.lightVibrantSwatch?.rgb ?: p.darkVibrantSwatch?.rgb ?: dominantRgb)
        val muted = Color(p.mutedSwatch?.rgb ?: p.darkMutedSwatch?.rgb ?: dominantRgb)
        val deepBase = Color(p.darkMutedSwatch?.rgb ?: p.darkVibrantSwatch?.rgb ?: dominantRgb)
        val deep = darkenTo(deepBase, 0.05f)
        val surface = darkenTo(lerp(deepBase, dominant, 0.4f), 0.09f)
        return ArtworkPalette(dominant, vibrant, muted, deep, surface)
    }

    /** Darkens [c] until its luminance is at most [target], keeping the hue. */
    fun darkenTo(c: Color, target: Float): Color {
        var x = c
        var guard = 0
        while (x.luminance() > target && guard++ < 20) x = lerp(x, Color.Black, 0.15f)
        return x
    }
}

/** The palette of [url], computed once and cached; null until ready (or without artwork). */
@Composable
fun rememberArtworkPalette(url: String?): ArtworkPalette? {
    val context = LocalContext.current
    val state by produceState(ArtworkColors.cached(url), url) { value = ArtworkColors.palette(context, url) }
    return state
}
