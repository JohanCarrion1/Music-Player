package com.example.musicplayer.ui.screens

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicplayer.data.MediaFileOps
import com.example.musicplayer.data.Playlist
import com.example.musicplayer.data.Song
import com.example.musicplayer.ui.components.PlayerBar
import com.example.musicplayer.viewmodel.PlayerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.CompletableFuture

@Composable
fun FoldersContent(
    state: PlayerUiState,
    onPlayItem: (Song) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    onAddToPlaylist: (Playlist, Song) -> Unit,
    onNewPlaylist: (Song) -> Unit,
    onEditTags: (Song) -> Unit,
    onExcludedChanged: (List<String>) -> Unit,
    onRefresh: () -> Unit,
) {
    val context = LocalContextSafe()
    val scope = rememberCoroutineScope()
    val ops = remember(context) { MediaFileOps(context) }

    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var manageExcludedOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var renameTarget by remember { mutableStateOf<Song?>(null) }
    var moveTarget by remember { mutableStateOf<Song?>(null) }
    var deleteTarget by remember { mutableStateOf<Song?>(null) }

    var consentFuture by remember { mutableStateOf<CompletableFuture<Boolean>?>(null) }
    var writePermFuture by remember { mutableStateOf<CompletableFuture<Boolean>?>(null) }
    var deleteFuture by remember { mutableStateOf<CompletableFuture<Boolean>?>(null) }

    val writeConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        consentFuture?.complete(result.resultCode == Activity.RESULT_OK)
    }
    val writePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        writePermFuture?.complete(granted)
    }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        deleteFuture?.complete(result.resultCode == Activity.RESULT_OK)
    }

    fun writeConsent(uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT >= 30) {
            val future = CompletableFuture<Boolean>()
            consentFuture = future
            val sender = MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
            writeConsentLauncher.launch(
                androidx.activity.result.IntentSenderRequest.Builder(sender).build(),
            )
            return future.get()
        }
        val future = CompletableFuture<Boolean>()
        writePermFuture = future
        writePermLauncher.launch(
            if (Build.VERSION.SDK_INT <= 28) {
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            } else {
                "android.permission.WRITE_EXTERNAL_STORAGE"
            },
        )
        return future.get()
    }

    fun deleteConsent(uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT >= 30) {
            val future = CompletableFuture<Boolean>()
            deleteFuture = future
            val sender = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender
            deleteLauncher.launch(
                androidx.activity.result.IntentSenderRequest.Builder(sender).build(),
            )
            return future.get()
        }
        return true
    }

    val allItems = remember(state.songs, state.videos) { state.songs + state.videos }
    val excluded = state.excludedFolders.toSet()
    val visibleFolders = remember(state.folders, excluded) {
        state.folders.filterNot { it in excluded }
    }

    fun completeOp(message: String?) {
        error = message
        busy = false
        renameTarget = null
        moveTarget = null
        deleteTarget = null
        onRefresh()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectedFolder != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedFolder = null }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver")
                }
                Text(
                    text = selectedFolder!!,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = {
                    onExcludedChanged((excluded + selectedFolder!!).toList())
                    selectedFolder = null
                }) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = "Ocultar esta carpeta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Text(
                text = "Carpetas",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        when {
            busy -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            selectedFolder == null -> FolderList(
                folders = visibleFolders,
                items = allItems,
                onSelect = { selectedFolder = it },
                onManageExcluded = { manageExcludedOpen = true },
                hasExcluded = state.excludedFolders.isNotEmpty(),
            )

            else -> {
                val folderItems = allItems.filter { it.folder == selectedFolder }
                if (folderItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("Esta carpeta no tiene elementos visibles.")
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = { selectedFolder = null }) {
                                Text("Volver")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = rememberLazyListState(),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        items(folderItems, key = { "${it.isVideo}_${it.id}" }) { song ->
                            SongRow(
                                song = song,
                                isCurrent = state.currentSong?.id == song.id && state.currentSong?.isVideo == song.isVideo,
                                onPlay = { onPlayItem(song) },
                                playlists = state.playlists,
                                onAddToPlaylist = { playlist -> onAddToPlaylist(playlist, song) },
                                onNewPlaylist = { onNewPlaylist(song) },
                                onEditTags = {
                                    if (!song.isVideo) onEditTags(song)
                                },
                                onRename = {
                                    if (!song.isVideo) renameTarget = song
                                },
                                onMove = {
                                    if (!song.isVideo) moveTarget = song
                                },
                                onDelete = { deleteTarget = song },
                            )
                        }
                    }
                }
            }
        }

        state.currentSong?.let { song ->
            PlayerBar(
                song = song,
                isPlaying = state.isPlaying,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onClick = onOpenPlayer,
            )
        }
    }

    renameTarget?.let { song ->
        val currentName = remember(song) {
            ops.displayNameOf(song.uri) ?: song.title
        }
        var newName by remember(song) { mutableStateOf(currentName) }
        AlertDialog(
            onDismissRequest = { if (!busy) renameTarget = null },
            title = { Text("Renombrar archivo") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && newName.isNotBlank() &&
                        newName != currentName &&
                        !newName.contains('/') &&
                        !newName.contains('\\'),
                    onClick = {
                        busy = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                ops.rename(song.uri, newName, ::writeConsent)
                            }
                            completeOp(if (ok) null else "No se pudo renombrar (permiso denegado o nombre inválido).")
                        }
                    },
                ) {
                    Text("Renombrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) renameTarget = null }) {
                    Text("Cancelar")
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }

    moveTarget?.let { song ->
        var target by remember(song) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!busy) moveTarget = null },
            title = { Text("Mover a carpeta") },
            text = {
                Column {
                    Text(
                        text = "Indica la ruta relativa de música, ej. Music/Carpeta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        singleLine = true,
                        placeholder = { Text("Music/Carpeta") },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && target.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                ops.move(song.uri, target, ::writeConsent)
                            }
                            completeOp(if (ok) null else "No se pudo mover el archivo.")
                        }
                    },
                ) {
                    Text("Mover")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) moveTarget = null }) {
                    Text("Cancelar")
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }

    deleteTarget?.let { song ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleteTarget = null },
            title = { Text("Eliminar archivo") },
            text = { Text("¿Eliminar \"${song.title}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                ops.delete(song.uri, ::deleteConsent)
                            }
                            if (ok) {
                                completeOp(null)
                            } else {
                                busy = false
                                deleteTarget = null
                            }
                        }
                    },
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) deleteTarget = null }) {
                    Text("Cancelar")
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }

    if (manageExcludedOpen) {
        ExcludedFoldersDialog(
            excludedFolders = state.excludedFolders,
            onRemove = { folder ->
                onExcludedChanged(state.excludedFolders.filterNot { it == folder })
            },
            onDismiss = { manageExcludedOpen = false },
        )
    }

    error?.let {
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Error") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = { error = null }) {
                    Text("OK")
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun FolderList(
    folders: List<String>,
    items: List<Song>,
    onSelect: (String) -> Unit,
    onManageExcluded: () -> Unit,
    hasExcluded: Boolean,
) {
    if (folders.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No se encontraron carpetas con música o video.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        if (hasExcluded) {
            item {
                TextButton(
                    onClick = onManageExcluded,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Gestionar carpetas ocultas")
                }
                HorizontalDivider()
            }
        }
        items(folders, key = { it }) { folder ->
            val count = items.count { it.folder == folder }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(folder) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 14.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (count == 1) "1 elemento" else "$count elementos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExcludedFoldersDialog(
    excludedFolders: List<String>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Carpetas ocultas") },
        text = {
            Column {
                Text(
                    text = "Estas carpetas no se muestran en la biblioteca.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (excludedFolders.isEmpty()) {
                    Text(
                        text = "Ninguna carpeta oculta.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    excludedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRemove(folder) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Toca para volver a incluirla",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
private fun LocalContextSafe() = androidx.compose.ui.platform.LocalContext.current