package com.regx.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private val kQuality = stringPreferencesKey("quality")
    private val kLyrics = booleanPreferencesKey("lyrics_first")
    private val kAutoplay = booleanPreferencesKey("autoplay")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            audioQuality = p[kQuality]?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() } ?: AudioQuality.BEST,
            lyricsFirst = p[kLyrics] ?: true,
            autoplay = p[kAutoplay] ?: true,
        )
    }

    suspend fun setAudioQuality(q: AudioQuality) = context.dataStore.edit { it[kQuality] = q.name }
    suspend fun setLyricsFirst(v: Boolean) = context.dataStore.edit { it[kLyrics] = v }
    suspend fun setAutoplay(v: Boolean) = context.dataStore.edit { it[kAutoplay] = v }
}
