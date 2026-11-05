package com.example.musicplayer.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicRepository(private val context: Context) {

    suspend fun loadSongs(excludedFolders: Set<String> = emptySet()): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val trackColumn = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val dateColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumId = cursor.getLong(albumIdColumn)
                val duration = cursor.getLong(durationColumn)
                if (duration <= 0) continue

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
                val folder = mediaFolder(cursor)
                if (folder != null && folder in excludedFolders) continue

                val artUri = if (albumId > 0) {
                    Uri.parse("content://com.example.musicplayer.albumart/audio/$albumId")
                        .buildUpon()
                        .appendQueryParameter("song", contentUri.toString())
                        .build()
                } else {
                    null
                }

                songs.add(
                    Song(
                        id = id,
                        title = cursor.getString(titleColumn)?.takeIf { it.isNotBlank() } ?: "Desconocido",
                        artist = cursor.getString(artistColumn)?.takeIf { it.isNotBlank() } ?: "Desconocido",
                        album = cursor.getString(albumColumn)?.takeIf { it.isNotBlank() } ?: "Álbum desconocido",
                        durationMs = duration,
                        uri = contentUri,
                        albumArtUri = artUri,
                        trackNumber = if (trackColumn >= 0) {
                            cursor.getInt(trackColumn).takeIf { it > 0 }
                        } else null,
                        dateAddedMs = if (dateColumn >= 0) {
                            cursor.getLong(dateColumn).takeIf { it > 0 }?.let { it * 1000L }
                        } else null,
                        sizeBytes = if (sizeColumn >= 0) cursor.getLong(sizeColumn) else null,
                        folder = mediaFolder(cursor),
                    ),
                )
            }
        }
        songs
    }

    suspend fun loadVideos(excludedFolders: Set<String> = emptySet()): List<Song> = withContext(Dispatchers.IO) {
        val videos = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE,
        )
        val sortOrder = "${MediaStore.Video.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val dateColumn = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
                val folder = mediaFolder(cursor)
                if (folder != null && folder in excludedFolders) continue

                videos.add(
                    Song(
                        id = id,
                        title = cursor.getString(titleColumn)?.takeIf { it.isNotBlank() }
                            ?: "Video",
                        artist = "Video",
                        album = "Videos",
                        durationMs = cursor.getLong(durationColumn),
                        uri = contentUri,
                        albumArtUri = Uri.parse(
                            "content://com.example.musicplayer.albumart/video/$id",
                        ),
                        isVideo = true,
                        dateAddedMs = if (dateColumn >= 0) {
                            cursor.getLong(dateColumn).takeIf { it > 0 }?.let { it * 1000L }
                        } else null,
                        sizeBytes = if (sizeColumn >= 0) cursor.getLong(sizeColumn) else null,
                        folder = mediaFolder(cursor),
                    ),
                )
            }
        }
        videos
    }

    suspend fun loadFolders(): List<String> = withContext(Dispatchers.IO) {
        val folders = linkedSetOf<String>()
        collectFolders(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, folders)
        collectFolders(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, folders)
        folders.sorted()
    }

    private fun collectFolders(uri: Uri, into: MutableSet<String>) {
        val projection = arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DATA)
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val relative = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val data = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                while (cursor.moveToNext()) {
                    if (Build.VERSION.SDK_INT >= 29 && relative >= 0) {
                        cursor.getString(relative)?.takeIf { it.isNotBlank() }?.trimEnd('/')
                            ?.let { into.add(it) }
                    } else if (data >= 0) {
                        cursor.getString(data)?.takeIf { it.isNotBlank() }?.let { path ->
                            path.substringBeforeLast('/', "")?.takeIf { it.isNotBlank() }
                                ?.let { into.add(it) }
                        }
                    }
                }
            }
        }
    }

    private fun mediaFolder(cursor: android.database.Cursor): String? {
        if (Build.VERSION.SDK_INT >= 29) {
            val relative = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            if (relative >= 0) {
                cursor.getString(relative)?.takeIf { it.isNotBlank() }?.let {
                    return it.trimEnd('/')
                }
            }
        }
        val data = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
        if (data >= 0) {
            cursor.getString(data)?.takeIf { it.isNotBlank() }?.let { path ->
                val parent = path.substringBeforeLast('/', "")
                return if (parent.isBlank()) null else parent
            }
        }
        return null
    }
}