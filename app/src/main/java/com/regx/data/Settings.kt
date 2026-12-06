package com.regx.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { DARK, LIGHT, SYSTEM }

/** YouTube audio: best available bitrate, or the smallest stream to save data. */
enum class AudioQuality { BEST, DATA_SAVER }

data class Settings(
    val theme: ThemeMode = ThemeMode.DARK,
    val audioQuality: AudioQuality = AudioQuality.BEST,
    val lyricsFirst: Boolean = true,
    val autoplay: Boolean = true,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kQuality = stringPreferencesKey("quality")
    private val kLyrics = booleanPreferencesKey("lyrics_first")
    private val kAutoplay = booleanPreferencesKey("autoplay")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            theme = p[kTheme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            audioQuality = p[kQuality]?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() } ?: AudioQuality.BEST,
            lyricsFirst = p[kLyrics] ?: true,
            autoplay = p[kAutoplay] ?: true,
        )
    }

    suspend fun setTheme(t: ThemeMode) = context.dataStore.edit { it[kTheme] = t.name }
    suspend fun setAudioQuality(q: AudioQuality) = context.dataStore.edit { it[kQuality] = q.name }
    suspend fun setLyricsFirst(v: Boolean) = context.dataStore.edit { it[kLyrics] = v }
    suspend fun setAutoplay(v: Boolean) = context.dataStore.edit { it[kAutoplay] = v }
}
