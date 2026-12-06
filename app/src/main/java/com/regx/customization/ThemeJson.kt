package com.regx.customization

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A theme the user saved (or imported) under a name. */
@Serializable
data class SavedTheme(val id: String, val name: String, val config: ThemeConfig, val savedAt: Long = 0)

/** The eight Studio categories, each with its own reset. */
enum class StudioSection(val label: String) {
    APPEARANCE("Appearance"), GLASS("Glass & Blur"), HOME("Home screen"), MINI_PLAYER("Mini-player"),
    NOW_PLAYING("Now Playing"), NAVIGATION("Navigation"), ANIMATIONS("Animations"), TYPOGRAPHY("Typography");

    /** [config] with only this section back at its defaults. */
    fun reset(config: ThemeConfig): ThemeConfig = when (this) {
        APPEARANCE -> config.copy(appearance = Appearance())
        GLASS -> config.copy(glass = Glass())
        HOME -> config.copy(home = HomeConfig())
        MINI_PLAYER -> config.copy(miniPlayer = MiniPlayerConfig())
        NOW_PLAYING -> config.copy(nowPlaying = NowPlayingConfig())
        NAVIGATION -> config.copy(navigation = NavigationConfig())
        ANIMATIONS -> config.copy(animations = AnimationConfig())
        TYPOGRAPHY -> config.copy(typography = TypographyConfig())
    }
}

/**
 * JSON for themes: storage and the export/import format. Lenient on the way in (unknown keys
 * ignored, bad enum values and nulls fall back to defaults), complete on the way out.
 */
object ThemeJson {
    const val FORMAT = "regx-theme"

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }
    private val pretty = Json(from = json) { prettyPrint = true }

    @Serializable
    data class ThemeFile(val format: String = FORMAT, val name: String = "Imported theme", val theme: ThemeConfig)

    fun encode(config: ThemeConfig): String = json.encodeToString(ThemeConfig.serializer(), config)

    fun decode(text: String): ThemeConfig = json.decodeFromString(ThemeConfig.serializer(), text).sanitized()

    fun encodeSaved(list: List<SavedTheme>): String = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SavedTheme.serializer()), list)

    fun decodeSaved(text: String): List<SavedTheme> =
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SavedTheme.serializer()), text).map { it.copy(config = it.config.sanitized()) }

    /** A shareable theme file (pretty JSON). */
    fun export(name: String, config: ThemeConfig): String = pretty.encodeToString(ThemeFile.serializer(), ThemeFile(name = name, theme = config))

    /**
     * Reads a theme file or a bare config. Returns the name (if the file has one) and the
     * sanitized config; throws [IllegalArgumentException] with a readable message otherwise.
     */
    fun import(text: String): Pair<String?, ThemeConfig> {
        val root = try {
            json.parseToJsonElement(text.trim()).jsonObject
        } catch (e: Exception) {
            throw IllegalArgumentException("That isn't a ReGx theme (not valid JSON).")
        }
        return try {
            if (root["theme"] is JsonObject) {
                val file = json.decodeFromJsonElement(ThemeFile.serializer(), root)
                file.name to file.theme.sanitized()
            } else {
                val known = setOf("appearance", "glass", "home", "miniPlayer", "nowPlaying", "navigation", "animations", "typography")
                require(root.keys.any { it in known }) { "That JSON doesn't contain any ReGx theme settings." }
                (root["name"]?.jsonPrimitive?.content) to json.decodeFromJsonElement(ThemeConfig.serializer(), root).sanitized()
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("Couldn't read that theme: ${e.message}")
        }
    }
}
