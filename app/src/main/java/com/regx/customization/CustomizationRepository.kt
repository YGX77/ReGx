package com.regx.customization

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID

private val Context.customizationStore by preferencesDataStore("customization")

/**
 * The active theme and the user's saved themes.
 *
 * Edits go to an in-memory StateFlow first, so every change previews live across the app
 * instantly; writes to disk are debounced (300 ms) so dragging a slider doesn't hammer storage.
 */
class CustomizationRepository(private val context: Context, private val scope: CoroutineScope) {
    private val kActive = stringPreferencesKey("active")
    private val kSaved = stringPreferencesKey("saved")

    private val _config = MutableStateFlow(ThemeConfig())
    val config: StateFlow<ThemeConfig> = _config.asStateFlow()

    private val _saved = MutableStateFlow<List<SavedTheme>>(emptyList())
    val saved: StateFlow<List<SavedTheme>> = _saved.asStateFlow()

    private var saveJob: Job? = null

    /** Reads the stored theme before the first frame (a tiny file), so the app never flashes the default look. */
    fun loadBlocking() = runBlocking(Dispatchers.IO) {
        val prefs = runCatching { context.customizationStore.data.first() }.getOrNull() ?: return@runBlocking
        prefs[kActive]?.let { text -> runCatching { ThemeJson.decode(text) }.getOrNull() }?.let { _config.value = it }
        prefs[kSaved]?.let { text -> runCatching { ThemeJson.decodeSaved(text) }.getOrNull() }?.let { _saved.value = it }
    }

    /** Changes the active theme (live) and saves it shortly after. */
    fun update(transform: (ThemeConfig) -> ThemeConfig) {
        _config.value = transform(_config.value).sanitized()
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(300)
            context.customizationStore.edit { it[kActive] = ThemeJson.encode(_config.value) }
        }
    }

    fun apply(config: ThemeConfig) = update { config }

    fun resetSection(section: StudioSection) = update { section.reset(it) }

    fun resetAll() = apply(ThemeConfig())

    // ---- Saved themes ------------------------------------------------------------------------

    fun saveAs(name: String, config: ThemeConfig = _config.value): SavedTheme {
        val theme = SavedTheme(UUID.randomUUID().toString(), name.trim().ifEmpty { "My theme" }, config.sanitized(), System.currentTimeMillis())
        setSaved(listOf(theme) + _saved.value)
        return theme
    }

    fun overwrite(id: String) = setSaved(_saved.value.map { if (it.id == id) it.copy(config = _config.value, savedAt = System.currentTimeMillis()) else it })

    fun rename(id: String, name: String) = setSaved(_saved.value.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it })

    fun duplicate(id: String) {
        val t = _saved.value.firstOrNull { it.id == id } ?: return
        saveAs("${t.name} copy", t.config)
    }

    fun delete(id: String) = setSaved(_saved.value.filterNot { it.id == id })

    fun export(name: String, config: ThemeConfig = _config.value): String = ThemeJson.export(name, config)

    /** Adds a theme from a file or pasted text; returns it, or a readable error. */
    fun import(text: String, applyNow: Boolean): Result<SavedTheme> = runCatching {
        val (name, config) = ThemeJson.import(text)
        val theme = saveAs(name ?: "Imported theme", config)
        if (applyNow) apply(config)
        theme
    }

    private fun setSaved(list: List<SavedTheme>) {
        _saved.value = list
        scope.launch(Dispatchers.IO) { context.customizationStore.edit { it[kSaved] = ThemeJson.encodeSaved(list) } }
    }
}
