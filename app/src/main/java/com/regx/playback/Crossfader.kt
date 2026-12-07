@file:OptIn(UnstableApi::class)

package com.regx.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crossfade: in the last [seconds] of a song, a second, hidden player starts the next song from
 * the beginning and the two fade into each other (equal-power curve). When the main player
 * reaches the next song it jumps to where the helper is, waits until it is actually playing, then
 * takes over and the helper stops. The helper reads the same caches, so the next song (already
 * prefetched) costs no extra download.
 *
 * Cancelled by anything the user does (skip, seek, pause, queue change), restoring full volume.
 * Off for repeat-one, the last song, and songs shorter than three fades.
 */
class Crossfader(
    context: Context,
    private val main: ExoPlayer,
    mediaSources: MediaSource.Factory,
) : Player.Listener {
    @Volatile var seconds: Int = 0
        private set

    private val helper: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSources)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), /* handleAudioFocus = */ false)
        .build()
    private val handler = Handler(Looper.getMainLooper())

    private enum class Phase { IDLE, FADING, HANDOVER }
    private var phase = Phase.IDLE
    /** Media id of the song that is fading out (to tell our own transition from a user's skip). */
    private var fadingFrom: String? = null
    private var nextIndex = C.INDEX_UNSET

    private var handoverAt = 0L

    /**
     * Runs only while it can matter: every 50 ms during a fade or hand-over, otherwise every
     * 500 ms while playing with crossfade on; stops entirely when paused or crossfade is off.
     */
    private val tick = object : Runnable {
        override fun run() {
            step()
            val busy = phase != Phase.IDLE
            if (busy || (seconds > 0 && main.isPlaying)) handler.postDelayed(this, if (busy) 50 else 500)
        }
    }

    private fun wake() {
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    init {
        main.addListener(this)
    }

    /** Seconds of overlap (0 = off). */
    fun setSeconds(value: Int) {
        seconds = value
        if (value <= 0) cancel() else wake()
    }

    private fun fadeMs() = seconds * 1000L

    private fun step() {
        when (phase) {
            Phase.IDLE -> maybeStart()
            Phase.FADING -> {
                val dur = main.duration
                if (dur == C.TIME_UNSET) return
                val left = (dur - main.currentPosition).coerceAtLeast(0)
                val p = (1f - left.toFloat() / fadeMs()).coerceIn(0f, 1f)
                main.volume = cos(p * PI / 2).toFloat()
                helper.volume = sin(p * PI / 2).toFloat()
            }
            // The main player never caught up (network trouble): give the sound back to it.
            Phase.HANDOVER -> if (android.os.SystemClock.elapsedRealtime() - handoverAt > 4_000) cancel()
        }
    }

    private fun maybeStart() {
        if (seconds <= 0 || !main.isPlaying || main.repeatMode == Player.REPEAT_MODE_ONE) return
        val dur = main.duration
        if (dur == C.TIME_UNSET || dur < 3 * fadeMs()) return
        val left = dur - main.currentPosition
        if (left > fadeMs() || left < 500) return
        val next = main.nextMediaItemIndex
        if (next == C.INDEX_UNSET) return
        val item: MediaItem = main.getMediaItemAt(next)
        if (item.localConfiguration == null) return
        nextIndex = next
        fadingFrom = main.currentMediaItem?.mediaId
        // Same audio session, so the equalizer and boosts apply to the incoming song too.
        if (main.audioSessionId != C.AUDIO_SESSION_ID_UNSET && helper.audioSessionId != main.audioSessionId) helper.audioSessionId = main.audioSessionId
        helper.setMediaItem(item)
        helper.volume = 0f
        helper.prepare()
        helper.play()
        phase = Phase.FADING
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (phase != Phase.FADING) return
        val ours = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && main.currentMediaItemIndex == nextIndex
        if (!ours || !helper.isPlaying) { cancel(); return }
        // Main is now on the next song: catch up with the helper silently, then swap.
        phase = Phase.HANDOVER
        handoverAt = android.os.SystemClock.elapsedRealtime()
        main.volume = 0f
        main.seekTo(helper.currentPosition + 150)
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        // Paused by the user, a call, unplugged headphones…: the helper must go quiet too.
        if (!playWhenReady && phase != Phase.IDLE) cancel()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) wake()
        when {
            phase == Phase.HANDOVER && isPlaying -> finish()
            phase == Phase.FADING && !isPlaying && main.playbackState != Player.STATE_ENDED && main.playbackState != Player.STATE_BUFFERING -> cancel()
        }
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        // A seek by the user during the fade (our own handover seek is expected).
        if (phase == Phase.FADING && reason == Player.DISCONTINUITY_REASON_SEEK) cancel()
    }

    override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
        if (phase == Phase.FADING && reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED && main.nextMediaItemIndex != nextIndex) cancel()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        // The helper never catches up if main stalls; don't leave it silent forever.
        if (phase == Phase.HANDOVER && playbackState == Player.STATE_IDLE) cancel()
    }

    private fun finish() {
        main.volume = 1f
        stopHelper()
        phase = Phase.IDLE
    }

    private fun cancel() {
        if (phase == Phase.IDLE) return
        main.volume = 1f
        stopHelper()
        phase = Phase.IDLE
    }

    private fun stopHelper() {
        helper.stop()
        helper.clearMediaItems()
        fadingFrom = null
        nextIndex = C.INDEX_UNSET
    }

    fun release() {
        handler.removeCallbacks(tick)
        main.removeListener(this)
        helper.release()
    }
}
