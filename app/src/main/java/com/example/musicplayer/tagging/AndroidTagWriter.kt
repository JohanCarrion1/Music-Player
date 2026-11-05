package com.example.musicplayer.tagging

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.images.AndroidArtwork
import java.io.File

data class TagEdits(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val track: Int? = null,
    val artworkBytes: ByteArray? = null,
    val artworkMime: String? = null,
) {
    val hasArtwork: Boolean get() = artworkBytes != null
}

class AndroidTagWriter(private val context: Context) {

    private val fileIo = AudioFileIO()

    fun tempDir(): File = File(context.cacheDir, "tagwork").apply { mkdirs() }

    fun tempFileFor(uri: Uri, purpose: String): File {
        val name = "${purpose}_${uri.hashCode().toLong().let { if (it < 0) -it else it }}"
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val ext = when {
            mime?.contains("flac") == true || uri.lastPathSegment?.contains(".flac", true) == true -> "flac"
            mime?.contains("m4a") == true || mime?.contains("mp4") == true -> "m4a"
            else -> "mp3"
        }
        return File(tempDir(), "$name.$ext")
    }

    fun readTags(file: File): TagEdits {
        val tag = readTag(file) ?: return TagEdits()
        val str = { k: FieldKey -> tag.getFirst(k)?.takeIf { it.isNotBlank() } }
        return TagEdits(
            title = str(FieldKey.TITLE),
            artist = str(FieldKey.ARTIST),
            album = str(FieldKey.ALBUM),
            track = str(FieldKey.TRACK)?.toIntOrNull(),
        )
    }

    fun readLyrics(file: File): String? =
        runCatching { readTag(file)?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() } }.getOrNull()

    private fun readTag(file: File): org.jaudiotagger.tag.Tag? =
        runCatching { fileIo.readFile(file).tag }.getOrNull()

    fun writeTags(file: File, edits: TagEdits): Boolean {
        return try {
            val audioFile = fileIo.readFile(file)
            val tag = audioFile.tagOrCreateAndSetDefault
            edits.title?.let { safeSetText(tag, FieldKey.TITLE, it) }
            edits.artist?.let { safeSetText(tag, FieldKey.ARTIST, it) }
            edits.album?.let { safeSetText(tag, FieldKey.ALBUM, it) }
            if (edits.track != null) {
                safeSetText(tag, FieldKey.TRACK, edits.track.toString())
            }
            if (edits.hasArtwork) {
                edits.artworkBytes?.let { bytes ->
                    val artwork = AndroidArtwork()
                    artwork.binaryData = bytes
                    artwork.mimeType = edits.artworkMime ?: "image/jpeg"
                    runCatching { tag.deleteArtworkField() }
                    tag.setField(artwork)
                }
            }
            audioFile.commit()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun safeSetText(tag: org.jaudiotagger.tag.Tag, key: FieldKey, value: String) {
        runCatching { tag.setField(key, value) }
            .onFailure { runCatching { tag.deleteField(key) }.onSuccess { runCatching { tag.setField(key, value) } } }
    }

    fun copyToTemp(uri: Uri, purpose: String): File {
        val temp = tempFileFor(uri, purpose)
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        return temp
    }

    suspend fun editedBytes(uri: Uri, purpose: String, edit: (File) -> Boolean): ByteArray? =
        withContext(Dispatchers.IO) {
            runCatching {
                val temp = copyToTemp(uri, purpose)
                if (!edit(temp)) return@runCatching null
                temp.readBytes()
            }.getOrNull()
        }
}