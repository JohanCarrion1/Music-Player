package com.example.musicplayer.data

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val albumArtUri: Uri?,
    val isVideo: Boolean = false,
    val trackNumber: Int? = null,
    val dateAddedMs: Long? = null,
    val folder: String? = null,
    val sizeBytes: Long? = null,
)