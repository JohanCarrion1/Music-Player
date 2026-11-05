package com.example.musicplayer.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class M3uStore(private val context: Context) {

    private data class Entry(val path: String, val title: String, val duration: Long)

    suspend fun exportPlaylist(playlist: Playlist, songs: List<Song>): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val idToPath = indexPaths().entries.associate { (path, id) -> id to path }
                val sb = StringBuilder("#EXTM3U\n")
                playlist.songIds.forEach { id ->
                    val song = songs.find { it.id == id } ?: return@forEach
                    val path = idToPath[id]
                    if (path != null) {
                        sb.append("#EXTINF:${song.durationMs / 1000},${song.title} - ${song.artist}\n")
                        sb.append(path).append('\n')
                    }
                }
                val fileName = "${playlist.name}.m3u"
                val content = sb.toString().toByteArray(Charsets.UTF_8)
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "audio/x-mpegurl")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values,
                    ) ?: return@runCatching false
                    val written = context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content)
                        out.flush()
                        true
                    } ?: false
                    val finishValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    context.contentResolver.update(uri, finishValues, null, null)
                    written
                } else {
                    val downloads = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS,
                    )
                    if (!downloads.exists()) downloads.mkdirs()
                    val file = File(downloads, fileName)
                    file.writeBytes(content)
                    true
                }
            }.getOrDefault(false)
        }

    suspend fun parsePlaylist(uri: Uri, hint: String?): Pair<String, List<Long>>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: return@runCatching null
                val paths = mutableListOf<String>()
                text.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                        paths.add(normalize(trimmed))
                    }
                }
                val idByPath = indexPaths()
                val ids = paths.mapNotNull { path -> idByPath[normalize(path)] }
                if (ids.isEmpty()) return@runCatching null
                val name = hint?.takeIf { it.isNotBlank() } ?: "Importada " +
                    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                name to ids
            }.getOrNull()
        }

    private fun indexPaths(): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.MediaColumns.DATA,
        )
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            while (cursor.moveToNext()) {
                if (dataCol >= 0) {
                    cursor.getString(dataCol)?.let { result[normalize(it)] = cursor.getLong(idCol) }
                }
            }
        }
        return result
    }

    private fun normalize(path: String): String {
        var p = path.trim().ifEmpty { return path }
        if (p.startsWith("file://")) {
            p = p.removePrefix("file://")
        }
        p = p.substringAfterLast("content://", p)
        return p.replace('\\', '/')
    }
}