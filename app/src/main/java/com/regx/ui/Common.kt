package com.regx.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.regx.AppContainer
import com.regx.model.Track
import com.regx.playback.PlayerState
import com.regx.ui.components.TrackActions
import kotlinx.coroutines.CancellationException

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val value: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

@Composable
fun <T> rememberLoad(vararg keys: Any?, block: suspend () -> T): State<Load<T>> =
    produceState<Load<T>>(Load.Loading, *keys) {
        value = Load.Loading
        value = try { Load.Ok(block()) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Load.Err(if (e is java.io.IOException) "Can't reach the server. Check your connection." else (e.message ?: "Something went wrong"))
        }
    }

/** Everything a screen needs, passed down from the root. */
class ScreenEnv(
    val container: AppContainer,
    val nav: Navigator,
    val cache: UiCache,
    val actions: TrackActions,
    val player: PlayerState,
    val likedIds: Set<String>,
    /** Offline downloads by track id. */
    val downloads: Map<String, com.regx.playback.Downloads.Item>,
    val contentPadding: PaddingValues,
    val toast: (String) -> Unit,
) {
    fun isPlaying(t: Track) = player.current?.id == t.id
    fun play(list: List<Track>, index: Int, shuffle: Boolean = false) = container.player.play(list, index, shuffle)
}

val LocalScreenEnv = staticCompositionLocalOf<ScreenEnv> { error("no env") }

val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

class PermissionState(granted: Boolean, private val ask: () -> Unit) {
    var granted by mutableStateOf(granted)
        internal set
    fun request() = ask()
}

/** Permission to read the phone's music files (asked only when the Local tab is used). */
@Composable
fun rememberAudioPermission(onGranted: () -> Unit = {}): PermissionState {
    val context = LocalContext.current
    val initial = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
    var holder: PermissionState? = null
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        holder?.granted = ok
        if (ok) onGranted()
    }
    val state = remember { PermissionState(initial) { launcher.launch(audioPermission) } }
    holder = state
    return state
}

/** True while the phone has a working internet connection (updates live). */
@Composable
fun rememberOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(android.net.ConnectivityManager::class.java) }
    fun now() = cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) ?: true
    var online by remember { mutableStateOf(now()) }
    androidx.compose.runtime.DisposableEffect(cm) {
        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) { online = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
            override fun onLost(network: android.net.Network) { online = now() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return online
}

fun makeToast(context: android.content.Context): (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
