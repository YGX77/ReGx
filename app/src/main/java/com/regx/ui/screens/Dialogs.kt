package com.regx.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.regx.AppContainer
import com.regx.model.Track
import com.regx.ui.components.ListRow
import com.regx.ui.components.TintButton
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

@Composable
fun NewPlaylistDialog(onDismiss: () -> Unit, initial: String = "", confirm: String = "Create", onConfirm: (String) -> Unit) {
    val c = ReGx.colors
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = ReGxShapes.lg,
        title = { Text(if (confirm == "Create") "New playlist" else "Rename playlist", style = ReGxType.heading, color = c.text) },
        text = {
            OutlinedTextField(
                name, { name = it }, singleLine = true, placeholder = { Text("Playlist name", color = c.textDim) },
                shape = ReGxShapes.md,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, cursorColor = c.accent, focusedTextColor = c.text, unfocusedTextColor = c.text),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm, color = c.accent, style = ReGxType.label14) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted, style = ReGxType.label14) } },
    )
}

/** Pick a playlist for [tracks]; returns a confirmation message (or null if cancelled). */
@Composable
fun AddToPlaylistDialog(container: AppContainer, tracks: List<Track>, onDone: (String?) -> Unit) {
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val playlists by container.library.playlists.collectAsState(emptyList())
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NewPlaylistDialog(onDismiss = { creating = false }) { name ->
            scope.launch { val id = container.library.createPlaylist(name); container.library.addToPlaylist(id, tracks); onDone("Added to $name") }
        }
        return
    }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        containerColor = c.surface,
        shape = ReGxShapes.lg,
        title = { Text("Add to playlist", style = ReGxType.heading, color = c.text) },
        text = {
            Column {
                TintButton("New playlist", Icons.Rounded.Add) { creating = true }
                val account by container.account.state.collectAsState()
                val ytPlaylists = if (account.signedIn) container.account.editablePlaylists else emptyList()
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(playlists, key = { it.id }) { p ->
                        ListRow(p.name, "${p.trackCount} songs", p.artworkUri, {
                            scope.launch { container.library.addToPlaylist(p.id, tracks); onDone("Added to ${p.name}") }
                        })
                    }
                    items(ytPlaylists, key = { "yt" + it.id }) { p ->
                        ListRow(p.title, "YouTube Music playlist", p.artworkUri, {
                            scope.launch {
                                val ok = container.account.addToPlaylist(p, tracks)
                                onDone(if (ok) "Added to ${p.title} on YouTube Music" else "Couldn't add to ${p.title}")
                            }
                        })
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel", color = c.textMuted, style = ReGxType.label14) } },
    )
}
