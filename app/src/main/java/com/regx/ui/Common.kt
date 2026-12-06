package com.regx.ui

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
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
    val contentPadding: PaddingValues,
    val toast: (String) -> Unit,
) {
    fun isPlaying(t: Track) = player.current?.id == t.id
    fun play(list: List<Track>, index: Int, shuffle: Boolean = false) = container.player.play(list, index, shuffle)
}

val LocalScreenEnv = staticCompositionLocalOf<ScreenEnv> { error("no env") }

fun makeToast(context: android.content.Context): (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
