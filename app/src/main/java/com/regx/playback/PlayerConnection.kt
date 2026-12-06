package com.regx.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.regx.data.LibraryRepository
import com.regx.model.RepeatMode
import com.regx.model.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerState(
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val sleepAtMs: Long? = null,
    val error: String? = null,
)

/** The app's handle on [PlaybackService]: a MediaController, exposed as one StateFlow. */
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
    private val library: LibraryRepository,
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val ready = CompletableDeferred<MediaController>()
    private var sleepJob: Job? = null
    private var lastRecordedId: String? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)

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
            ready.complete(c)
            sync(c)
            // Position ticker: fine-grained so word-by-word lyrics stay in step.
            while (isActive) {
                if (c.isPlaying) _state.update { it.copy(positionMs = c.currentPosition.coerceAtLeast(0), durationMs = c.duration.takeIf { d -> d != C.TIME_UNSET } ?: it.durationMs) }
                delay(if (c.isPlaying) 100 else 500)
            }
        }
    }

    private fun sync(p: Player) {
        val queue = (0 until p.mediaItemCount).map { p.getMediaItemAt(it).toTrack() }
        val current = p.currentMediaItem?.toTrack()
        _state.update {
            it.copy(
                current = current,
                isPlaying = p.isPlaying,
                buffering = p.playbackState == Player.STATE_BUFFERING,
                positionMs = p.currentPosition.coerceAtLeast(0),
                durationMs = p.duration.takeIf { d -> d != C.TIME_UNSET } ?: (current?.durationMs ?: 0),
                queue = queue,
                index = p.currentMediaItemIndex,
                shuffle = p.shuffleModeEnabled,
                repeat = when (p.repeatMode) { Player.REPEAT_MODE_ALL -> RepeatMode.ALL; Player.REPEAT_MODE_ONE -> RepeatMode.ONE; else -> RepeatMode.OFF },
                error = if (p.playerError == null) null else it.error,
            )
        }
    }

    private fun with(block: (MediaController) -> Unit) {
        scope.launch { block(ready.await()) }
    }

    fun play(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) = with { c ->
        if (tracks.isEmpty()) return@with
        c.shuffleModeEnabled = shuffle
        val start = if (shuffle && startIndex == 0) tracks.indices.random() else startIndex.coerceIn(tracks.indices)
        c.setMediaItems(tracks.map { it.toMediaItem() }, start, 0)
        c.prepare()
        c.play()
    }

    fun playNext(track: Track) = with { c ->
        if (c.mediaItemCount == 0) { play(listOf(track)); return@with }
        c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
    }

    fun addToQueue(track: Track) = with { c ->
        if (c.mediaItemCount == 0) play(listOf(track)) else c.addMediaItem(track.toMediaItem())
    }

    fun toggle() = with { c -> if (c.isPlaying) c.pause() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() } }
    fun next() = with { it.seekToNextMediaItem() }
    fun previous() = with { it.seekToPrevious() }
    fun seekTo(ms: Long) = with { c -> c.seekTo(ms); _state.update { s -> s.copy(positionMs = ms) } }
    fun skipTo(index: Int) = with { c -> if (index in 0 until c.mediaItemCount) { c.seekToDefaultPosition(index); c.play() } }
    fun removeAt(index: Int) = with { c -> if (index in 0 until c.mediaItemCount) c.removeMediaItem(index) }
    fun move(from: Int, to: Int) = with { c -> c.moveMediaItem(from, to) }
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
