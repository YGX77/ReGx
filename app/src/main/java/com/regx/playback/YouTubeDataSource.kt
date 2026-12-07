package com.regx.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.regx.source.youtube.NewPipeDownloader
import com.regx.source.youtube.YouTubeMusic
import com.regx.source.youtube.YouTubeParsing
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.InputStream

/**
 * Fetches googlevideo audio the way NewPipe's player does: POST with a tiny body, "rn" and
 * "range" query parameters instead of a Range header, and the User-Agent matching the client the
 * URL was issued for. On 403 (expired URL) it re-resolves the video once and retries.
 *
 * Takes "ytm://<id>" and resolves the real URL itself, only when bytes are actually needed: sits
 * behind the media cache and the downloads, so songs played before, prefetched or downloaded start
 * without any YouTube request (and work offline). The cache key ("yt:<id>" or "yt:<id>:low", see
 * [YouTubeParsing.cacheKey]) says which quality to fetch.
 */
@OptIn(UnstableApi::class)
class YouTubeDataSource(
    private val client: OkHttpClient,
    private val youtube: () -> YouTubeMusic,
    /** False for prefetching, so background downloads don't show up as playback timings. */
    private val reportTimings: Boolean = true,
) : BaseDataSource(true) {
    private var response: Response? = null
    private var stream: InputStream? = null
    private var uri: Uri? = null
    private var bytesRemaining = C.LENGTH_UNSET.toLong()
    private var requestNumber = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val id = if (dataSpec.uri.scheme == YouTubeParsing.SCHEME) dataSpec.uri.host else YouTubeParsing.idFromCacheKey(dataSpec.key)
        val smallest = dataSpec.key?.endsWith(":low") ?: youtube().preferSmallest
        val url = if (dataSpec.uri.scheme == YouTubeParsing.SCHEME) {
            if (id == null) throw java.io.IOException("Bad YouTube id")
            val r = youtube().resolve(id, smallest = smallest)
            if (reportTimings) PlaybackTimer.resolved(id, r.millis, r.how.name.lowercase(), r.bitrate, r.mime)
            r.url
        } else dataSpec.uri.toString()
        var resp = request(url, dataSpec)
        if (resp.code == 403 && id != null) {
            resp.close()
            youtube().invalidate(id)
            resp = request(youtube().resolveAudioUrl(id, forceRefresh = true, smallest = smallest), dataSpec)
        }
        if (!resp.isSuccessful) {
            val code = resp.code
            val headers = resp.headers.toMultimap()
            val message = resp.message
            resp.close()
            throw HttpDataSource.InvalidResponseCodeException(code, message, null, headers, dataSpec, ByteArray(0))
        }
        response = resp
        if (reportTimings && id != null) PlaybackTimer.firstByte(id)
        stream = resp.body.byteStream()
        val contentLength = resp.body.contentLength()
        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            contentLength >= 0 -> contentLength
            else -> C.LENGTH_UNSET.toLong()
        }
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    private fun request(baseUrl: String, spec: DataSpec): Response {
        var url = baseUrl
        if (Uri.parse(url).path?.startsWith("/videoplayback") == true) {
            url += "&rn=${requestNumber++}"
            if (spec.position != 0L || spec.length != C.LENGTH_UNSET.toLong()) {
                url += "&range=${spec.position}-" + if (spec.length != C.LENGTH_UNSET.toLong()) (spec.position + spec.length - 1).toString() else ""
            }
        }
        val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else NewPipeDownloader.USER_AGENT
        val b = Request.Builder().url(url)
            .post(POST_BODY.toRequestBody())
            .header("User-Agent", ua)
            .header("Accept-Encoding", "identity")
            .header("TE", "trailers")
        if (YoutubeParsingHelper.isWebStreamingUrl(url)) {
            b.header("Origin", "https://www.youtube.com").header("Referer", "https://www.youtube.com")
                .header("Sec-Fetch-Dest", "empty").header("Sec-Fetch-Mode", "cors").header("Sec-Fetch-Site", "cross-site")
        }
        return client.newCall(b.build()).execute()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val toRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) length else minOf(length.toLong(), bytesRemaining).toInt()
        val n = stream?.read(buffer, offset, toRead) ?: return C.RESULT_END_OF_INPUT
        if (n == -1) return C.RESULT_END_OF_INPUT
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        try { response?.close() } finally {
            response = null; stream = null; uri = null
            if (opened) { opened = false; transferEnded() }
        }
    }

    class Factory(private val client: OkHttpClient, private val youtube: () -> YouTubeMusic, private val reportTimings: Boolean = true) : DataSource.Factory {
        override fun createDataSource(): DataSource = YouTubeDataSource(client, youtube, reportTimings)
    }

    companion object {
        private val POST_BODY = byteArrayOf(0x78, 0)
    }
}
