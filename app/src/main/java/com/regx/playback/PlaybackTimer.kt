package com.regx.playback

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Measures every play: from the user's tap/skip (or an automatic transition) through stream
 * resolving and the first network byte to the player being ready and actually playing.
 * Results are logged under "ReGxPerf" and shown in Settings › Playback diagnostics.
 *
 * Keys are YouTube video ids. Everything runs in the app process (the playback service lives
 * there too), so the UI's request time and the service's events share one clock.
 */
object PlaybackTimer {
    data class Record(
        val key: String,
        val title: String,
        /** "tap", "skip" or "auto". */
        val cause: String,
        val requestedAt: Long,
        val resolveMs: Long? = null,
        val resolveHow: String? = null,
        val bitrate: Int = 0,
        val mime: String? = null,
        val firstByteAt: Long? = null,
        val readyAt: Long? = null,
        val playingAt: Long? = null,
    ) {
        val firstByteMs: Long? get() = firstByteAt?.minus(requestedAt)
        val readyMs: Long? get() = readyAt?.minus(requestedAt)
        val totalMs: Long? get() = playingAt?.minus(requestedAt)
    }

    private const val MAX = 30
    private val lock = Any()
    private var pendingCause: String? = null
    private var pendingAt: Long = 0
    private val _records = MutableStateFlow<List<Record>>(emptyList())
    val records: StateFlow<List<Record>> = _records.asStateFlow()

    private fun now() = System.nanoTime() / 1_000_000

    /** The user asked for playback (tap, skip). The next track that starts is attributed to this. */
    fun request(cause: String) = synchronized(lock) { pendingCause = cause; pendingAt = now() }

    /** A track became current. */
    fun started(key: String, title: String): Unit = synchronized(lock) {
        val last = _records.value.lastOrNull()
        if (last != null && last.key == key && last.playingAt == null) {
            update(key) { it.copy(title = title) }
            return@synchronized
        }
        val fresh = pendingCause != null && now() - pendingAt < 15_000
        val r = Record(key, title, if (fresh) pendingCause!! else "auto", if (fresh) pendingAt else now())
        pendingCause = null
        _records.value = (_records.value + r).takeLast(MAX)
    }

    fun resolved(key: String, ms: Long, how: String, bitrate: Int, mime: String) = synchronized(lock) {
        ensure(key)
        update(key) { if (it.resolveMs == null) it.copy(resolveMs = ms, resolveHow = how, bitrate = bitrate, mime = mime) else it }
    }

    fun firstByte(key: String) = synchronized(lock) { update(key) { if (it.firstByteAt == null) it.copy(firstByteAt = now()) else it } }

    fun ready(key: String) = synchronized(lock) { update(key) { if (it.readyAt == null) it.copy(readyAt = now()) else it } }

    fun playing(key: String) = synchronized(lock) {
        var done: Record? = null
        update(key) { if (it.playingAt == null) it.copy(playingAt = now()).also { r -> done = r } else it }
        done?.let { r ->
            Log.i(
                "ReGxPerf",
                "${r.cause} → playing in ${r.totalMs} ms (resolve ${r.resolveMs} ms via ${r.resolveHow}, " +
                    "first byte ${r.firstByteMs ?: "cache"} ms, ready ${r.readyMs} ms, ${r.bitrate / 1000} kbps ${r.mime}) — ${r.title}",
            )
        }
    }

    fun clear() = synchronized(lock) { _records.value = emptyList() }

    /** Median of the non-null values (for the diagnostics summary). */
    fun median(values: List<Long?>): Long? {
        val v = values.filterNotNull().sorted()
        return if (v.isEmpty()) null else v[v.size / 2]
    }

    private fun ensure(key: String) {
        if (_records.value.none { it.key == key && it.playingAt == null }) started(key, "")
    }

    private inline fun update(key: String, f: (Record) -> Record) {
        val list = _records.value
        val i = list.indexOfLast { it.key == key }
        if (i < 0) return
        _records.value = list.toMutableList().also { it[i] = f(it[i]) }
    }
}
