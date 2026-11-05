package com.example.musicplayer.ui.screens

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import coil.compose.AsyncImage
import com.example.musicplayer.data.AlbumArtProvider
import com.example.musicplayer.data.Song
import com.example.musicplayer.tagging.AndroidTagWriter
import com.example.musicplayer.tagging.TagEdits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.CompletableFuture

@Composable
fun EditTagsDialog(
    song: Song,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val writer = remember(context) { AndroidTagWriter(context) }
    val scope = rememberCoroutineScope()

    var loaded by remember(song.id) { mutableStateOf(false) }
    var saving by remember(song.id) { mutableStateOf(false) }
    var error by remember(song.id) { mutableStateOf<String?>(null) }

    var title by remember(song.id) { mutableStateOf("") }
    var artist by remember(song.id) { mutableStateOf("") }
    var album by remember(song.id) { mutableStateOf("") }
    var trackText by remember(song.id) { mutableStateOf("") }

    var newArtworkBytes by remember(song.id) { mutableStateOf<ByteArray?>(null) }
    var newArtworkMime by remember(song.id) { mutableStateOf<String?>(null) }
    var artworkReplaced by remember(song.id) { mutableStateOf(false) }

    var consentFuture by remember { mutableStateOf<CompletableFuture<Boolean>?>(null) }
    var writePermFuture by remember { mutableStateOf<CompletableFuture<Boolean>?>(null) }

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
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                if (bytes != null && bytes.isNotEmpty()) {
                    newArtworkBytes = bytes
                    newArtworkMime = if (mime.isBlank()) "image/jpeg" else mime
                    artworkReplaced = true
                }
            }
        }
    }

    LaunchedEffect(song.id) {
        runCatching {
            val temp = writer.copyToTemp(song.uri, "edittags")
            val tags = writer.readTags(temp)
            withContext(Dispatchers.Main) {
                title = tags.title ?: song.title
                artist = tags.artist ?: song.artist
                album = tags.album ?: song.album
                trackText = tags.track?.toString() ?: (song.trackNumber?.takeIf { it > 0 }?.toString() ?: "")
            }
        }
        loaded = true
    }

    fun writeToOriginal(uri: Uri, bytes: ByteArray): Boolean {
        val resolver = context.contentResolver
        return try {
            resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
            true
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= 30) {
                val future = CompletableFuture<Boolean>()
                consentFuture = future
                writeConsentLauncher.launch(
                    androidx.activity.result.IntentSenderRequest
                        .Builder(MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender)
                        .build(),
                )
                val granted = future.get()
                if (!granted) return false
                try {
                    resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                    true
                } catch (e: Exception) {
                    true
                }
            } else {
                val future = CompletableFuture<Boolean>()
                writePermFuture = future
                val permission = if (Build.VERSION.SDK_INT <= 28) {
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                } else {
                    "android.permission.WRITE_EXTERNAL_STORAGE"
                }
                writePermLauncher.launch(permission)
                val granted = future.get()
                if (!granted) return false
                try {
                    resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                    true
                } catch (e: Exception) {
                    false
                }
            }
        }
    }

    fun cleanTagWork() {
        runCatching { writer.tempDir().listFiles()?.forEach { it.delete() } }
    }

    fun onSaveClick() {
        val finalTitle = title.trim()
        if (finalTitle.isBlank()) {
            error = "El título no puede estar vacío."
            return
        }
        saving = true
        error = null
        scope.launch {
            val track = trackText.trim().toIntOrNull()
            val edits = TagEdits(
                title = finalTitle,
                artist = artist.trim().ifBlank { null },
                album = album.trim().ifBlank { null },
                track = track,
                artworkBytes = if (artworkReplaced) newArtworkBytes else null,
                artworkMime = if (artworkReplaced) newArtworkMime else null,
            )
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val temp = writer.copyToTemp(song.uri, "edittags")
                    val ok = writer.writeTags(temp, edits)
                    if (!ok) return@runCatching false
                    val bytes = temp.readBytes()
                    cleanTagWork()
                    writeToOriginal(song.uri, bytes)
                }.getOrDefault(false)
            }
            saving = false
            if (saved) {
                rescanMedia(context, song.uri)
                AlbumArtProvider.clearCache(context)
                onSaved()
            } else {
                error = "No se pudieron guardar las etiquetas. El formato del archivo quizá no sea\n" +
                    "editable (p. ej. MP4/AAC) o no se concedió permiso de escritura."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Editar etiquetas") },
        text = {
            when {
                !loaded -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                else -> Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArtworkBox(
                            song = song,
                            newArtworkBytes = newArtworkBytes,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Toca la carátula para cambiarla",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = artist,
                        onValueChange = { artist = it },
                        label = { Text("Artista") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = album,
                        onValueChange = { album = it },
                        label = { Text("Álbum") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = trackText,
                        onValueChange = { trackText = it },
                        label = { Text("Pista nº") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    error?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (saving) {
                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                )
            } else {
                TextButton(onClick = ::onSaveClick) {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            if (!saving) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
private fun ArtworkBox(
    song: Song,
    newArtworkBytes: ByteArray?,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (newArtworkBytes != null) {
            val bitmap = remember(newArtworkBytes) {
                BitmapFactory.decodeByteArray(newArtworkBytes, 0, newArtworkBytes.size)
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Nueva carátula",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Crop,
                )
            }
        } else if (song.albumArtUri != null) {
            AsyncImage(
                model = song.albumArtUri,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.Crop,
                fallback = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = "Añadir carátula",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cambiar carátula",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(14.dp),
        )
    }
}

private fun rescanMedia(context: Context, uri: Uri) {
    val dataPath = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
    }.getOrNull()
    if (dataPath != null) {
        runCatching {
            android.media.MediaScannerConnection.scanFile(context, arrayOf(dataPath), null, null)
        }
    }
}