package com.regx.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.regx.source.archive.ArchiveParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { DARK, LIGHT, SYSTEM }

data class Settings(
    val theme: ThemeMode = ThemeMode.DARK,
    val quality: ArchiveParser.Quality = ArchiveParser.Quality.MP3,
    val lyricsFirst: Boolean = true,
    val youtube: Boolean = true,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kQuality = stringPreferencesKey("quality")
    private val kLyrics = booleanPreferencesKey("lyrics_first")
    private val kYouTube = booleanPreferencesKey("youtube")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            theme = p[kTheme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            quality = p[kQuality]?.let { runCatching { ArchiveParser.Quality.valueOf(it) }.getOrNull() } ?: ArchiveParser.Quality.MP3,
            lyricsFirst = p[kLyrics] ?: true,
            youtube = p[kYouTube] ?: true,
        )
    }

    suspend fun setTheme(t: ThemeMode) = context.dataStore.edit { it[kTheme] = t.name }
    suspend fun setQuality(q: ArchiveParser.Quality) = context.dataStore.edit { it[kQuality] = q.name }
    suspend fun setLyricsFirst(v: Boolean) = context.dataStore.edit { it[kLyrics] = v }
    suspend fun setYouTube(v: Boolean) = context.dataStore.edit { it[kYouTube] = v }
}
