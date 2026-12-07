package com.regx.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.regx.model.Track
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Shares a lyric line as a 1080×1350 card: the song's colours, the cover, the line in big type,
 * title and artist, and a small ReGx mark. Sent through the system share sheet as a PNG.
 */
object LyricShare {
    suspend fun share(context: Context, track: Track, line: String, deep: Int, vivid: Int) {
        val art = runCatching {
            SingletonImageLoader.get(context).execute(
                ImageRequest.Builder(context).data(YouTubeParsing.sized(track.artworkUri, 544)).size(320).allowHardware(false).build()
            ).image?.toBitmap()
        }.getOrNull()
        val file = withContext(Dispatchers.Default) {
            val bmp = render(track, line, deep, vivid, art)
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            File(dir, "regx-lyric.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share lyric").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun render(track: Track, line: String, deep: Int, vivid: Int, art: Bitmap?): Bitmap {
        val w = 1080; val h = 1350; val pad = 96f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, w * 0.4f, h.toFloat(), intArrayOf(vivid, deep, 0xFF07070B.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        // Cover + title/artist.
        val artSize = 168f
        val top = pad
        if (art != null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(Bitmap.createScaledBitmap(art, artSize.toInt(), artSize.toInt(), true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    .apply { setLocalMatrix(android.graphics.Matrix().apply { setTranslate(pad, top) }) }
            }
            c.drawRoundRect(RectF(pad, top, pad + artSize, top + artSize), 24f, 24f, p)
        }
        val textX = if (art != null) pad + artSize + 36f else pad
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 46f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = 38f }
        val maxText = w - textX - pad
        c.drawText(ellipsize(track.title, titlePaint, maxText), textX, top + 72f, titlePaint)
        c.drawText(ellipsize(track.artist, artistPaint, maxText), textX, top + 126f, artistPaint)

        // The line, as large as fits.
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val boxTop = top + artSize + 96f
        val boxH = h - boxTop - 200f
        var size = 96f
        var layout: StaticLayout
        do {
            lyricPaint.textSize = size
            layout = StaticLayout.Builder.obtain(line, 0, line.length, lyricPaint, (w - 2 * pad).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.12f).build()
            size -= 6f
        } while (layout.height > boxH && size > 40f)
        c.save()
        c.translate(pad, boxTop + (boxH - layout.height) / 2f)
        layout.draw(c)
        c.restore()

        val mark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt(); textSize = 34f; typeface = Typeface.MONOSPACE; letterSpacing = 0.1f }
        c.drawText("ReGx", pad, h - pad, mark)
        return bmp
    }

    private fun ellipsize(text: String, paint: TextPaint, width: Float): String =
        android.text.TextUtils.ellipsize(text, paint, width, android.text.TextUtils.TruncateAt.END).toString()
}
