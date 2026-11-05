package com.example.musicplayer.data

import android.content.Context
import android.provider.MediaStore
import com.example.musicplayer.tagging.AndroidTagWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LyricsRepository(private val context: Context) {

    suspend fun loadLyrics(song: Song): List<LyricLine> {
        if (song.isVideo) return emptyList()
        val fileLines = findLrcLines(song)
        if (fileLines.isNotEmpty()) return fileLines
        return embeddedLyrics(song)
    }

    private suspend fun findLrcLines(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        val file = findLrcFile(song) ?: return@withContext emptyList()
        runCatching { LyricsParser.parse(file.readText()) }.getOrDefault(emptyList())
    }

    private suspend fun findLrcFile(song: Song): File? {
        val path = dataPath(song) ?: return null
        val base = path.substringBeforeLast('.')
        val dir = path.substringBeforeLast('/', path)
        val fileName = File(path).nameWithoutExtension
        val candidates = mutableListOf<File>()
        candidates.add(File("$base.lrc"))
        candidates.add(File(dir, "Lyrics/$fileName.lrc"))
        candidates.add(File("$dir/Lyrics/$fileName.lrc"))
        File(dir).parentFile?.let { parent ->
            candidates.add(File(parent, "Lyrics/$fileName.lrc"))
        }
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    private suspend fun embeddedLyrics(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        runCatching {
            val writer = AndroidTagWriter(context)
            val temp = writer.tempFileFor(song.uri, "lyrics")
            val bytes = try {
                context.contentResolver.openInputStream(song.uri)?.use { it.readBytes() }
            } catch (_: Exception) {
                null
            }
            if (bytes == null) {
                emptyList<LyricLine>()
            } else {
                temp.writeBytes(bytes)
                val text = writer.readLyrics(temp) ?: return@runCatching emptyList<LyricLine>()
                LyricsParser.parse(text)
            }
        }.getOrDefault(emptyList())
    }

    private fun dataPath(song: Song): String? =
        runCatching {
            val projection = arrayOf(MediaStore.MediaColumns.DATA)
            context.contentResolver.query(song.uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
        }.getOrNull()
}