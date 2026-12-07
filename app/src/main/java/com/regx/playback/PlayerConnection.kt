package com.regx.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.regx.data.LibraryRepository
import com.regx.data.SettingsRepository
import com.regx.model.RepeatMode
import com.regx.model.Track
import com.regx.source.youtube.YouTubeMusic
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerState(
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    /** SystemClock.elapsedRealtime() when [positionMs] was sampled (for smooth interpolation). */
    val positionAt: Long = 0,
    val speed: Float = 1f,
    val durationMs: Long = 0,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val sleepAtMs: Long? = null,
    val radioLoading: Boolean = false,
    val error: String? = null,
) {
    /** Position now, extrapolated from the last sample while playing. */
    fun livePosition(nowElapsed: Long = SystemClock.elapsedRealtime()): Long {
        val p = if (isPlaying) positionMs + ((nowElapsed - positionAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

/**
 * The app's handle on [PlaybackService]: a MediaController, exposed as one StateFlow.
 *
 * Responsiveness: the tapped track is shown immediately (before the service confirms), the queue
 * list is rebuilt only when the timeline changes, and the queue is saved/restored across launches.
 * When the queue runs out, autoplay continues with the song's YouTube Music radio.
 */
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
    private val library: LibraryRepository,
    private val youtube: () -> YouTubeMusic,
    settings: SettingsRepository,
    private val queueStore: QueueStore,
    /** Downloaded songs need no stream URL. */
    private val isDownloaded: (Track) -> Boolean = { false },
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val ready = CompletableDeferred<MediaController>()
    private var sleepJob: Job? = null
    private var lastRecordedId: String? = null
    private var queueCache: List<Track> = emptyList()
    private var extendedFor: String? = null
    @Volatile private var autoplay = true
    private var lastSavedAt = 0L

    init {
        scope.launch { settings.settings.collect { autoplay = it.autoplay } }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val timelineChanged = events.contains(Player.EVENT_TIMELINE_CHANGED)
            sync(player, rebuildQueue = timelineChanged)
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) || timelineChanged) maybeExtend(player)
            if (timelineChanged || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) || events.contains(Player.EVENT_IS_PLAYING_CHANGED)) persist(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val t = mediaItem?.toTrack() ?: return
            if (t.id != lastRecordedId) {
                lastRecordedId = t.id
                scope.launch { runCatching { library.recordPlay(t) } }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update { it.copy(error = error.errorCodeName) }
        }
    }

    fun connect() {
        if (ready.isCompleted) return
        scope.launch {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val c = MediaController.Builder(context, token).buildAsync().await()
            c.addListener(listener)
            if (c.mediaItemCount == 0) restore(c)
            ready.complete(c)
            sync(c, rebuildQueue = true)
            // Position ticker: fine-grained so word-by-word lyrics stay in step; the UI interpolates between ticks.
            while (isActive) {
                if (c.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0),
                            positionAt = SystemClock.elapsedRealtime(),
                            durationMs = c.duration.takeIf { d -> d != C.TIME_UNSET } ?: it.durationMs,
                        )
                    }
                    if (SystemClock.elapsedRealtime() - lastSavedAt > 10_000) persist(c)
                }
                delay(if (c.isPlaying) 100 else 500)
            }
        }
    }

    private suspend fun restore(c: MediaController) {
        val snap = withContext(Dispatchers.IO) { queueStore.load() } ?: return
        c.setMediaItems(snap.tracks.map { it.toMediaItem() }, snap.index, snap.positionMs)
        c.playWhenReady = false
        queueCache = snap.tracks
        // Have the restored song's stream ready before Play is pressed (also warms up YouTube).
        snap.tracks.getOrNull(snap.index)?.let(::resolveAhead)
    }

    private fun persist(p: Player) {
        val tracks = queueCache
        if (tracks.isEmpty()) return
        val snap = QueueSnapshot(tracks, p.currentMediaItemIndex.coerceAtLeast(0), p.currentPosition.coerceAtLeast(0))
        lastSavedAt = SystemClock.elapsedRealtime()
        scope.launch(Dispatchers.IO) { runCatching { queueStore.save(snap) } }
    }

    private fun sync(p: Player, rebuildQueue: Boolean) {
        if (rebuildQueue || queueCache.size != p.mediaItemCount) {
            queueCache = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).toTrack() }
        }
        val current = p.currentMediaItem?.toTrack()
        _state.update {
            it.copy(
                current = current ?: it.current.takeIf { _ -> p.mediaItemCount > 0 },
                isPlaying = p.isPlaying,
                buffering = p.playbackState == Player.STATE_BUFFERING || (p.playWhenReady && p.playbackState == Player.STATE_IDLE && p.mediaItemCount > 0 && it.buffering),
                positionMs = p.currentPosition.coerceAtLeast(0),
                positionAt = SystemClock.elapsedRealtime(),
                speed = p.playbackParameters.speed,
                durationMs = p.duration.takeIf { d -> d != C.TIME_UNSET } ?: (current?.durationMs ?: 0),
                queue = queueCache,
                index = p.currentMediaItemIndex,
                shuffle = p.shuffleModeEnabled,
                repeat = when (p.repeatMode) { Player.REPEAT_MODE_ALL -> RepeatMode.ALL; Player.REPEAT_MODE_ONE -> RepeatMode.ONE; else -> RepeatMode.OFF },
                error = if (p.playerError == null) null else it.error,
            )
        }
    }

    /** Autoplay: when the last queue item starts, append its YouTube Music radio. */
    private fun maybeExtend(p: Player) {
        if (!autoplay || p.repeatMode != Player.REPEAT_MODE_OFF || p.mediaItemCount == 0) return
        if (p.currentMediaItemIndex != p.mediaItemCount - 1) return
        val id = p.currentMediaItem?.let { YouTubeParsing.videoId(it.mediaId) } ?: return
        if (extendedFor == id) return
        extendedFor = id
        appendRadio(id, exclude = queueCache.map { it.id }.toSet())
    }

    private fun appendRadio(videoId: String, exclude: Set<String>) {
        scope.launch {
            _state.update { it.copy(radioLoading = true) }
            val more = runCatching { youtube().mix(videoId, max = 40) }.getOrNull().orEmpty()
                .filter { it.id !in exclude }.take(25)
            if (more.isNotEmpty()) ready.await().addMediaItems(more.map { it.toMediaItem() })
            _state.update { it.copy(radioLoading = false) }
        }
    }

    private fun resolveAhead(t: Track) {
        if (t.source != com.regx.model.Source.YOUTUBE || isDownloaded(t)) return
        YouTubeParsing.videoId(t.streamUri)?.let { youtube().resolveAhead(it) }
    }

    private fun with(block: (MediaController) -> Unit) {
        scope.launch { block(ready.await()) }
    }

    fun play(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val start = if (shuffle && startIndex == 0) tracks.indices.random() else startIndex.coerceIn(tracks.indices)
        PlaybackTimer.request("tap")
        // Start finding the stream now, in parallel with handing the queue to the service.
        resolveAhead(tracks[start])
        // Show it right away; the service catches up.
        queueCache = tracks
        extendedFor = null
        _state.update {
            it.copy(current = tracks[start], queue = tracks, index = start, isPlaying = false, buffering = true,
                positionMs = 0, positionAt = SystemClock.elapsedRealtime(), durationMs = tracks[start].durationMs, error = null)
        }
        with { c ->
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(tracks.map { it.toMediaItem() }, start, 0)
            c.prepare()
            c.play()
        }
    }

    /** Plays [track] now and fills the queue with its YouTube Music radio. */
    fun startRadio(track: Track) {
        play(listOf(track))
        val id = YouTubeParsing.videoId(track.streamUri) ?: YouTubeParsing.videoId(track.id) ?: return
        extendedFor = id
        appendRadio(id, exclude = setOf(track.id))
    }

    fun playNext(track: Track) = with { c ->
        if (c.mediaItemCount == 0) { play(listOf(track)); return@with }
        c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
    }

    fun addToQueue(track: Track) = with { c ->
        if (c.mediaItemCount == 0) play(listOf(track)) else c.addMediaItem(track.toMediaItem())
    }

    fun toggle() = with { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) { PlaybackTimer.request("tap"); c.prepare() }
            c.play()
        }
    }
    fun next() {
        PlaybackTimer.request("skip")
        val s = _state.value
        if (!s.shuffle) s.queue.getOrNull(s.index + 1)?.let(::resolveAhead)
        with { it.seekToNextMediaItem() }
    }
    fun previous() { PlaybackTimer.request("skip"); with { it.seekToPrevious() } }
    fun seekTo(ms: Long) = with { c -> c.seekTo(ms); _state.update { s -> s.copy(positionMs = ms, positionAt = SystemClock.elapsedRealtime()) } }
    fun skipTo(index: Int) {
        PlaybackTimer.request("skip")
        _state.value.queue.getOrNull(index)?.let(::resolveAhead)
        with { c -> if (index in 0 until c.mediaItemCount) { c.seekToDefaultPosition(index); c.play() } }
    }
    fun removeAt(index: Int) = with { c -> if (index in 0 until c.mediaItemCount) c.removeMediaItem(index) }
    fun move(from: Int, to: Int) = with { c -> if (from != to && from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) c.moveMediaItem(from, to) }
    fun toggleShuffle() = with { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = with { c ->
        c.repeatMode = when (c.repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
    }

    /** Pauses after [minutes]; null cancels. */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        if (minutes == null) { _state.update { it.copy(sleepAtMs = null) }; return }
        val at = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepAtMs = at) }
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            ready.await().pause()
            _state.update { it.copy(sleepAtMs = null) }
        }
    }
}
