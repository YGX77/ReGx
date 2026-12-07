@file:OptIn(UnstableApi::class)

package com.regx.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.regx.data.Settings

/**
 * The phone's own audio effects on ReGx's audio session: an equalizer preset, bass boost and a
 * loudness boost (Settings › Sound). Re-attached whenever the player's audio session changes.
 * Effects a phone doesn't offer are skipped quietly.
 */
class AudioEffects(private val player: ExoPlayer) : Player.Listener {
    private var session = C.AUDIO_SESSION_ID_UNSET
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var loud: LoudnessEnhancer? = null
    private var current = Settings()

    init {
        player.addListener(this)
        attach(player.audioSessionId)
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) = attach(audioSessionId)

    fun apply(s: Settings) {
        current = s
        val wanted = s.eqEnabled || s.bassBoost > 0 || s.loudnessBoost > 0
        if (wanted && eq == null && bass == null && loud == null) attach(player.audioSessionId)
        runCatching {
            eq?.let { e ->
                e.enabled = s.eqEnabled
                if (s.eqEnabled) (0 until e.numberOfPresets).firstOrNull { e.getPresetName(it.toShort()) == s.eqPreset }?.let { e.usePreset(it.toShort()) }
            }
        }
        runCatching { bass?.let { b -> b.enabled = s.bassBoost > 0; if (b.strengthSupported) b.setStrength(s.bassBoost.toShort()) } }
        runCatching { loud?.let { l -> l.enabled = s.loudnessBoost > 0; l.setTargetGain(s.loudnessBoost) } }
    }

    private fun attach(id: Int) {
        if (id == C.AUDIO_SESSION_ID_UNSET || id == 0) return
        val wanted = current.eqEnabled || current.bassBoost > 0 || current.loudnessBoost > 0
        if (id == session && (eq != null || bass != null || loud != null || !wanted)) return
        releaseEffects()
        session = id
        if (!wanted) return
        eq = runCatching { Equalizer(0, id) }.onFailure { Log.d("ReGx", "no equalizer: ${it.message}") }.getOrNull()
        bass = runCatching { BassBoost(0, id) }.getOrNull()
        loud = runCatching { LoudnessEnhancer(id) }.getOrNull()
        apply(current)
    }

    private fun releaseEffects() {
        runCatching { eq?.release() }; runCatching { bass?.release() }; runCatching { loud?.release() }
        eq = null; bass = null; loud = null
    }

    fun release() {
        player.removeListener(this)
        releaseEffects()
    }

    companion object {
        /** The phone's equalizer presets ("Normal", "Rock", "Jazz"…), or empty if it has none. */
        fun presetNames(): List<String> = runCatching {
            val e = Equalizer(0, 0)
            try { (0 until e.numberOfPresets).map { e.getPresetName(it.toShort()) } } finally { e.release() }
        }.getOrDefault(emptyList())
    }
}
