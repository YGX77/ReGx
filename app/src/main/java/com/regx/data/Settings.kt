package com.regx.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** YouTube audio: best available bitrate, or the smallest stream to save data. */
enum class AudioQuality { BEST, DATA_SAVER }

data class Settings(
    val audioQuality: AudioQuality = AudioQuality.BEST,
    val lyricsFirst: Boolean = true,
    val autoplay: Boolean = true,
    /** Seconds songs overlap and fade into each other (0 = off). */
    val crossfadeSec: Int = 0,
    /** Downloads wait for Wi-Fi (or another unmetered network). */
    val wifiOnlyDownloads: Boolean = false,
    /** Equalizer on, with the phone's preset of this name ("" = flat / none). */
    val eqEnabled: Boolean = false,
    val eqPreset: String = "",
    /** 0..1000 (Android BassBoost strength). */
    val bassBoost: Int = 0,
    /** Extra loudness in millibels, 0..1000. */
    val loudnessBoost: Int = 0,
    /** The first-run setup has been finished or skipped. */
    val setupDone: Boolean = false,
    /** The 0.9 Cinema look has been applied once to this install. */
    val cinemaApplied: Boolean = false,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private val kQuality = stringPreferencesKey("quality")
    private val kLyrics = booleanPreferencesKey("lyrics_first")
    private val kAutoplay = booleanPreferencesKey("autoplay")
    private val kCrossfade = intPreferencesKey("crossfade_sec")
    private val kWifiOnly = booleanPreferencesKey("wifi_only_downloads")
    private val kEqOn = booleanPreferencesKey("eq_enabled")
    private val kEqPreset = stringPreferencesKey("eq_preset")
    private val kBass = intPreferencesKey("bass_boost")
    private val kLoud = intPreferencesKey("loudness_boost")
    private val kSetup = booleanPreferencesKey("setup_done")
    private val kCinema = booleanPreferencesKey("cinema_applied")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            audioQuality = p[kQuality]?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() } ?: AudioQuality.BEST,
            lyricsFirst = p[kLyrics] ?: true,
            autoplay = p[kAutoplay] ?: true,
            crossfadeSec = (p[kCrossfade] ?: 0).coerceIn(0, 12),
            wifiOnlyDownloads = p[kWifiOnly] ?: false,
            eqEnabled = p[kEqOn] ?: false,
            eqPreset = p[kEqPreset] ?: "",
            bassBoost = (p[kBass] ?: 0).coerceIn(0, 1000),
            loudnessBoost = (p[kLoud] ?: 0).coerceIn(0, 1000),
            setupDone = p[kSetup] ?: false,
            cinemaApplied = p[kCinema] ?: false,
        )
    }

    suspend fun setAudioQuality(q: AudioQuality) = context.dataStore.edit { it[kQuality] = q.name }
    suspend fun setLyricsFirst(v: Boolean) = context.dataStore.edit { it[kLyrics] = v }
    suspend fun setAutoplay(v: Boolean) = context.dataStore.edit { it[kAutoplay] = v }
    suspend fun setCrossfade(sec: Int) = context.dataStore.edit { it[kCrossfade] = sec.coerceIn(0, 12) }
    suspend fun setWifiOnlyDownloads(v: Boolean) = context.dataStore.edit { it[kWifiOnly] = v }
    suspend fun setEqEnabled(v: Boolean) = context.dataStore.edit { it[kEqOn] = v }
    suspend fun setEqPreset(name: String) = context.dataStore.edit { it[kEqPreset] = name }
    suspend fun setBassBoost(v: Int) = context.dataStore.edit { it[kBass] = v.coerceIn(0, 1000) }
    suspend fun setCinemaApplied(v: Boolean) = context.dataStore.edit { it[kCinema] = v }
    suspend fun setSetupDone(v: Boolean) = context.dataStore.edit { it[kSetup] = v }
    suspend fun setLoudnessBoost(v: Int) = context.dataStore.edit { it[kLoud] = v.coerceIn(0, 1000) }
}
