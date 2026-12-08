package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.regx.BuildConfig
import com.regx.data.Settings
import com.regx.data.AudioQuality
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.TagRow
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.regx.ui.components.tappable

@Composable
fun SettingsScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val repo = env.container.settings
    val s by repo.settings.collectAsState(Settings())
    val sleepAt = env.player.sleepAtMs

    // A short list of categories; each opens its own page (less to take in at once).
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }
    val account by env.container.account.state.collectAsState()
    val done = env.downloads.values.filter { it.status == com.regx.playback.Downloads.Status.DONE }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(env.contentPadding)) {
        when (page) {
            null -> SettingsHome(
                accountSummary = if (account.signedIn) "Connected · ${account.profile?.name ?: "signed in"}" else "Not signed in",
                playbackSummary = listOf(
                    if (s.audioQuality == AudioQuality.BEST) "Best quality" else "Data saver",
                    if (s.crossfadeSec > 0) "Crossfade ${s.crossfadeSec} s" else "No crossfade",
                    if (s.autoplay) "Autoplay" else "No autoplay",
                ).joinToString(" · "),
                downloadsSummary = if (done.isEmpty()) "Nothing downloaded yet" else "${done.size} songs · ${"%.0f".format(done.sumOf { it.bytes } / 1048576.0)} MB",
                onOpen = { page = it },
            )
            "account" -> {
                TopBar("YouTube Music account", onBack = { page = null })
                AccountRow()
            }
            "playback" -> {
                TopBar("Playback and sound", onBack = { page = null })
                Section("Audio quality")
                TagRow(listOf("Best", "Data saver"), if (s.audioQuality == AudioQuality.BEST) 0 else 1, {
                    scope.launch { repo.setAudioQuality(if (it == 0) AudioQuality.BEST else AudioQuality.DATA_SAVER) }
                })
                Hint("Best is usually 160 kbps. Data saver uses the smallest stream.")
                Section("Playing")
                SwitchLine("Autoplay", "Keep going with similar songs when the queue ends", s.autoplay) { scope.launch { repo.setAutoplay(it) } }
                SwitchLine("Open lyrics first", "Show synced lyrics instead of the cover", s.lyricsFirst) { scope.launch { repo.setLyricsFirst(it) } }
                Section("Sound")
                SoundSection()
                Section("Sleep timer")
                val options = listOf(null, 15, 30, 45, 60)
                TagRow(listOf("Off", "15 min", "30 min", "45 min", "1 hour"), if (sleepAt == null) 0 else -1, { env.container.player.setSleepTimer(options[it]) })
                if (sleepAt != null) Hint("Pausing at ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(sleepAt))}.")
            }
            "downloads" -> {
                TopBar("Downloads", onBack = { page = null })
                DownloadsRow()
            }
            "reliability" -> {
                TopBar("Reliability", onBack = { page = null })
                val context = androidx.compose.ui.platform.LocalContext.current
                val power = context.getSystemService(android.os.PowerManager::class.java)
                val unrestricted = power?.isIgnoringBatteryOptimizations(context.packageName) == true
                ActionLine("Background playback",
                    if (unrestricted) "ReGx is exempt from battery optimisation." else "Some phones stop music in the background. Exempt ReGx to prevent it.",
                    if (unrestricted) null else "Open") {
                    runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
                ActionLine("Playback diagnostics", "How long each song took to start", "View") { env.nav.push(com.regx.ui.Screen.Diagnostics) }
            }
            "about" -> {
                TopBar("Setup and about", onBack = { page = null })
                ActionLine("Setup", "Choose the look, player, Home, sound and motion again", "Run setup") { env.nav.openSetup() }
                Section("About")
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonoLabel("ReGx ${BuildConfig.VERSION_NAME}")
                    Text("Music from YouTube Music, via NewPipe Extractor (unofficial). Synced lyrics from LRCLIB (lrclib.net). ReGx is not affiliated with either.", style = ReGxType.body14, color = c.textMuted)
                }
            }
        }
    }
}

private data class SettingRow(
    val group: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val summary: String,
    val keywords: String = "", val onClick: () -> Unit,
)

/**
 * The main Settings page: the Studio banner, then compact rows in three groups (Account and
 * playback, Appearance, Other). The search icon filters every row by name, summary and keywords.
 */
@Composable
private fun SettingsHome(accountSummary: String, playbackSummary: String, downloadsSummary: String, onOpen: (String) -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cfg = ReGx.config
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { cacheBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { env.container.cacheBytes() } }

    val themeName = com.regx.customization.Presets.all.firstOrNull { cfg == cfg.withLookOf(it.config) }?.name ?: "Custom"
    val accentName = ACCENT_NAMES[cfg.appearance.accent.uppercase()] ?: cfg.appearance.accent.uppercase()
    val fontSize = cfg.typography.scale.let { when { it < 0.95f -> "Small"; it < 1.05f -> "Normal"; it < 1.15f -> "Large"; else -> "Larger" } }
    val rows = listOf(
        SettingRow("Account and playback", Icons.Rounded.AccountCircle, "YouTube Music account", accountSummary, "sign in google login") { onOpen("account") },
        SettingRow("Account and playback", Icons.Rounded.GraphicEq, "Playback and sound", playbackSummary, "quality crossfade equalizer eq bass loudness autoplay lyrics sleep timer") { onOpen("playback") },
        SettingRow("Account and playback", Icons.Rounded.DownloadForOffline, "Downloads", downloadsSummary, "offline wifi storage") { onOpen("downloads") },
        SettingRow("Account and playback", Icons.Rounded.BatteryChargingFull, "Reliability", "Background playback and diagnostics", "battery timings") { onOpen("reliability") },
        SettingRow("Account and playback", Icons.Rounded.Info, "Setup and about", "ReGx ${BuildConfig.VERSION_NAME}", "version setup") { onOpen("about") },
        SettingRow("Appearance", Icons.Rounded.DarkMode, "Theme", themeName, "preset dark light") { env.nav.push(com.regx.ui.Screen.StudioAt("themes")) },
        SettingRow("Appearance", Icons.Rounded.Palette, "Accent colour", accentName, "color colour accent") { env.nav.push(com.regx.ui.Screen.StudioAt("APPEARANCE")) },
        SettingRow("Appearance", Icons.Rounded.TextFields, "Font size", fontSize, "text typography font") { env.nav.push(com.regx.ui.Screen.StudioAt("TYPOGRAPHY")) },
        SettingRow("Other", Icons.Rounded.DeleteSweep, "Clear cache",
            cacheBytes?.let { "Free up space · ${formatSize(it)}" } ?: "Free up space", "storage space") { confirmClear = true },
    )
    val shown = if (query.isBlank()) rows else rows.filter { r -> listOf(r.title, r.summary, r.keywords, r.group).any { it.contains(query.trim(), ignoreCase = true) } }

    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { if (searching) { searching = false; query = "" } else env.nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
        Text("Settings", style = ReGxType.heading, color = c.text, modifier = Modifier.weight(1f))
        IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(Icons.Rounded.Search, "Search settings", tint = c.text) }
    }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (searching) {
        com.regx.ui.components.SearchField(query, { query = it }, "Search settings", onSearch = {}, focusRequester = focus, modifier = Modifier.padding(vertical = 6.dp))
        androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
    if (query.isBlank()) StudioBanner { env.nav.push(com.regx.ui.Screen.Studio) }
    shown.groupBy { it.group }.forEach { (group, list) ->
        Text(group, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.textMuted,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 8.dp))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { r -> CategoryRow(r.icon, r.title, r.summary, r.onClick) }
        }
    }
    if (shown.isEmpty()) Text("No setting matches “${query.trim()}”.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.padding(20.dp))
    Spacer(Modifier.height(12.dp))

    if (confirmClear) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmClear = false },
        containerColor = c.surfaceStrong,
        title = { Text("Clear cache?", style = ReGxType.label14, color = c.text) },
        text = { Text("Removes saved audio, artwork and data that ReGx can fetch again. Your downloads, library and settings stay.", style = ReGxType.body14, color = c.textMuted) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                confirmClear = false
                scope.launch {
                    env.container.clearCache()
                    cacheBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { env.container.cacheBytes() }
                    env.toast("Cache cleared")
                }
            }) { Text("Clear", color = c.accent) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = c.textMuted) } },
    )
}

private val ACCENT_NAMES = mapOf(
    "#8B5CF6" to "Purple", "#6D6FE3" to "Indigo", "#0A84FF" to "Blue", "#007AFF" to "Blue", "#3CC8C8" to "Teal",
    "#1DB954" to "Green", "#FF7A59" to "Coral", "#F48FB1" to "Pink", "#FFD166" to "Yellow", "#B06DE3" to "Violet",
    "#EDEDED" to "White", "#00E5C3" to "Mint", "#5B5DD6" to "Indigo", "#8385EA" to "Lavender",
)

private fun formatSize(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.1f MB".format(b / (1L shl 20).toDouble())
    else -> "${b / 1024} KB"
}

/** One category on the main Settings page: icon, name, a one-line summary of its state. */
@Composable
private fun CategoryRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, summary: String, onClick: () -> Unit) {
    val c = ReGx.colors
    Row(
        Modifier.fillMaxWidth().clip(com.regx.ui.theme.ReGxShapes.lg).background(c.surface).tappable(onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.text)
            Text(summary, style = ReGxType.meta, color = c.textMuted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textDim)
    }
}

@Composable
private fun SwitchLine(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text)
            Text(description, style = ReGxType.body14, color = c.textMuted)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
    }
}

@Composable
private fun ActionLine(title: String, description: String, action: String?, onAction: () -> Unit) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text)
            Text(description, style = ReGxType.body14, color = c.textMuted)
        }
        if (action != null) { Spacer(Modifier.width(12.dp)); com.regx.ui.components.TintButton(action, onClick = onAction) }
    }
}

@Composable
private fun Section(title: String) = Text(title, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = ReGx.colors.text, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp))

@Composable
private fun Hint(text: String) = Text(text, style = ReGxType.body14, color = ReGx.colors.textMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

/** Signed out: what signing in gives you, and the button. Signed in: who, last sync, sync and sign out. */
@Composable
private fun AccountRow() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val account = env.container.account
    val s by account.state.collectAsState()
    var confirmSignOut by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    when (s.status) {
        com.regx.account.YouTubeAccount.Status.SIGNED_OUT -> {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Not signed in", style = ReGxType.label14, color = c.text)
                    Text("Sign in to bring your liked songs, playlists, albums and personal recommendations into ReGx. Likes sync both ways.", style = ReGxType.body14, color = c.textMuted)
                }
                com.regx.ui.components.TintButton("Sign in") { env.nav.push(com.regx.ui.Screen.SignIn) }
            }
        }
        else -> {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                com.regx.ui.components.Artwork(s.profile?.photo, s.profile?.name ?: "YouTube Music", Modifier.size(44.dp), androidx.compose.foundation.shape.CircleShape, 44.dp)
                androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.profile?.name ?: "Signed in", style = ReGxType.label14, color = c.text)
                    val line = when {
                        s.status == com.regx.account.YouTubeAccount.Status.EXPIRED -> "Sign-in expired. Sign in again to keep syncing."
                        s.syncing -> "Syncing…"
                        s.error != null -> s.error!!
                        s.lastSync > 0 -> "Synced ${android.text.format.DateUtils.getRelativeTimeSpanString(s.lastSync)} · ${s.playlists.size} playlists · ${s.albums.size} albums"
                        else -> s.profile?.handle ?: "YouTube Music"
                    }
                    Text(line, style = ReGxType.body14, color = if (s.status == com.regx.account.YouTubeAccount.Status.EXPIRED) c.accent else c.textMuted)
                }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.status == com.regx.account.YouTubeAccount.Status.EXPIRED) com.regx.ui.components.TintButton("Sign in again") { account.signOut(); env.nav.push(com.regx.ui.Screen.SignIn) }
                else com.regx.ui.components.TintButton("Sync now") { account.sync(force = true) }
                com.regx.ui.components.TintButton("Sign out") { confirmSignOut = true }
            }
            Hint("Your session stays on this phone, encrypted, and is only sent to music.youtube.com. Songs still play anonymously. Signing out keeps the likes already in ReGx.")
        }
    }
    if (confirmSignOut) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        containerColor = c.surface,
        title = { Text("Sign out of YouTube Music?", style = ReGxType.heading, color = c.text) },
        text = { Text("ReGx forgets your session and your YouTube playlists and home. Liked songs already in ReGx stay.", style = ReGxType.body14, color = c.textMuted) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmSignOut = false; account.signOut(); env.toast("Signed out") }) { Text("Sign out", color = c.accent, style = ReGxType.label14) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmSignOut = false }) { Text("Cancel", color = c.textMuted, style = ReGxType.label14) } },
    )
}

/** Crossfade, equalizer preset, bass boost, loudness boost. */
@Composable
private fun SoundSection() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val repo = env.container.settings
    val s by repo.settings.collectAsState(com.regx.data.Settings())
    val presets = remember { com.regx.playback.AudioEffects.presetNames() }

    @Composable
    fun SliderLine(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, text: String, onDone: (Float) -> Unit) {
        var v by remember(value) { mutableStateOf(value) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
                MonoLabel(text.replace("%v", v.roundToInt().toString()))
            }
            androidx.compose.material3.Slider(v, { v = it }, valueRange = range, steps = steps, onValueChangeFinished = { onDone(v) })
        }
    }

    SliderLine("Crossfade", s.crossfadeSec.toFloat(), 0f..12f, 11, if (s.crossfadeSec == 0) "Off" else "%v s") { scope.launch { repo.setCrossfade(it.roundToInt()) } }

    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Equalizer", style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(s.eqEnabled, { v -> scope.launch { repo.setEqEnabled(v); if (v && s.eqPreset.isEmpty()) presets.firstOrNull()?.let { repo.setEqPreset(it) } } }, enabled = presets.isNotEmpty())
    }
    if (presets.isEmpty()) Hint("This phone doesn't offer an equalizer to apps.")
    else if (s.eqEnabled) TagRow(presets, presets.indexOf(s.eqPreset), { scope.launch { repo.setEqPreset(presets[it]) } }, Modifier.padding(vertical = 6.dp))

    // Boosts are rarely changed: one tap away, open by itself when one is already on.
    var boosts by remember { mutableStateOf(s.bassBoost > 0 || s.loudnessBoost > 0) }
    if (boosts) {
        SliderLine("Bass boost", s.bassBoost / 10f, 0f..100f, 0, if (s.bassBoost == 0) "Off" else "%v %") { scope.launch { repo.setBassBoost((it * 10).roundToInt()) } }
        SliderLine("Loudness boost", s.loudnessBoost / 100f, 0f..10f, 9, if (s.loudnessBoost == 0) "Off" else "+%v dB") { scope.launch { repo.setLoudnessBoost((it * 100).roundToInt()) } }
        Hint("Keep loudness boost low to avoid distortion.")
    } else Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { com.regx.ui.components.TintButton("Bass and loudness boost") { boosts = true } }
}

@Composable
private fun DownloadsRow() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val settings by env.container.settings.settings.collectAsState(com.regx.data.Settings())
    val done = env.downloads.values.filter { it.status == com.regx.playback.Downloads.Status.DONE }
    var confirm by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (done.isEmpty()) "No songs downloaded" else "${done.size} songs · ${"%.0f".format(done.sumOf { it.bytes } / 1048576.0)} MB",
            style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f),
        )
        if (env.downloads.isNotEmpty()) com.regx.ui.components.TintButton("Remove all") { confirm = true }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Download on Wi-Fi only", style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(settings.wifiOnlyDownloads, { v -> scope.launch { env.container.settings.setWifiOnlyDownloads(v) } })
    }
    Hint("Downloaded songs are saved inside ReGx at the best quality and play with no connection. They stay until you remove them. To use one in another app, choose “Save to phone as file” in its menu (goes to Music/ReGx).")
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = c.surfaceStrong,
        title = { Text("Remove all downloads?", style = ReGxType.label14, color = c.text) },
        text = { Text("Every downloaded song will be deleted from this phone. Your likes and playlists are not affected.", style = ReGxType.body14, color = c.textMuted) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { confirm = false; env.container.downloads.removeAll(); env.toast("Downloads removed") }) { Text("Remove all", color = c.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel", color = c.textMuted) } },
    )
}

@Composable
private fun StudioBanner(onOpen: () -> Unit) {
    val c = ReGx.colors
    val shape = com.regx.ui.theme.ReGxShapes.lg
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(lerp(c.accent, Color.Black, 0.15f), lerp(c.accent, Color.Black, 0.55f))))
            .border(1.dp, c.accent.copy(alpha = 0.5f), shape)
            .tappable(onOpen).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Palette, null, tint = Color.White, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("Customization Studio", style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = ReGxType.body16.fontSize), color = Color.White)
            Text("Themes, colours, glass, layouts and more", style = ReGxType.meta, color = Color.White.copy(alpha = 0.8f))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White)
    }
}
