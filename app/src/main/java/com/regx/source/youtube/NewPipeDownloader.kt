package com.regx.source.youtube

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

/**
 * HTTP for NewPipe Extractor, modelled on NewPipe's own DownloaderImpl. Uses its own client
 * (no ReGx User-Agent): the extractor sets the headers YouTube expects.
 *
 * **Audio-only mode** ([audioOnly]): while ReGx is only after a song's audio streams, the two
 * metadata calls NewPipe makes on top of the player request are answered locally with `{}`:
 * `/youtubei/v1/next` (related videos, description, ~0.7–0.8 s) and the web client's
 * `/youtubei/v1/player` on www.youtube.com (thumbnails/metadata, ~0.2 s). The extractor tolerates
 * both being empty (nanojson lookups are null-safe and the web-metadata step catches its own
 * errors). Measured from the PC: resolve time drops from ~1.3 s to the player call alone.
 * Callers fall back to a full extraction if the audio-only attempt fails.
 *
 * Visitor IDs are reused for an hour (see [visitorCache]).
 */
class NewPipeDownloader(private val client: OkHttpClient) : Downloader() {

    override fun execute(request: Request): Response {
        val url = request.url()
        if (audioOnly.get() == true && isSkippableInAudioOnly(url)) {
            return Response(200, "OK (skipped by ReGx)", mapOf("Content-Type" to listOf("application/json")), STUB_JSON, url)
        }
        val data = request.dataToSend()
        val visitorKey = if (isVisitorIdCall(url)) url + "\n" + (data?.let { String(it) } ?: "") else null
        if (visitorKey != null) visitorCache[visitorKey]?.takeIf { System.currentTimeMillis() - it.at < VISITOR_TTL_MS }?.let { return it.response }
        val body = data?.toRequestBody()
        val builder = okhttp3.Request.Builder()
            .method(request.httpMethod(), body)
            .url(url)
            .addHeader("User-Agent", USER_AGENT)
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        client.newCall(builder.build()).execute().use { resp ->
            if (resp.code == 429) throw ReCaptchaException("YouTube asked for a captcha", url)
            val text = resp.body.string()
            val out = Response(resp.code, resp.message, resp.headers.toMultimap(), text, resp.request.url.toString())
            if (visitorKey != null && resp.isSuccessful) visitorCache[visitorKey] = Timed(out, System.currentTimeMillis())
            return out
        }
    }

    private class Timed(val response: Response, val at: Long)

    companion object {
        /**
         * NewPipe asks YouTube for a fresh visitor ID twice per song (~55 ms each, before the
         * player call). Apps reuse one for a whole session, so ReGx answers repeats of the same
         * request from memory for [VISITOR_TTL_MS]; [warmUp] fetches one at launch.
         */
        private val visitorCache = java.util.concurrent.ConcurrentHashMap<String, Timed>()
        private const val VISITOR_TTL_MS = 60 * 60_000L

        fun isVisitorIdCall(url: String): Boolean =
            url.substringAfter("://").substringAfter('/', "").substringBefore('?') == "youtubei/v1/visitor_id"

        /** Same desktop UA as NewPipe. */
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:153.0) Gecko/20100101 Firefox/153.0"

        /** An empty-but-valid InnerTube answer (NewPipe rejects bodies shorter than ~50 characters). */
        private const val STUB_JSON = """{"responseContext":{"serviceTrackingParams":[]},"contents":{},"regxNote":"metadata skipped in audio-only mode"}"""

        /** Set while resolving audio only; see the class comment. */
        val audioOnly: ThreadLocal<Boolean> = ThreadLocal()

        /**
         * Metadata endpoints that are not needed for audio: `next` on any host, and the web
         * client's `player` on www.youtube.com. The visionOS/mobile `player` call that carries the
         * audio streams goes to youtubei.googleapis.com and is never skipped.
         */
        fun isSkippableInAudioOnly(url: String): Boolean {
            val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?')
            val host = url.substringAfter("://").substringBefore('/')
            return path == "youtubei/v1/next" || (host == "www.youtube.com" && path == "youtubei/v1/player")
        }
    }
}
