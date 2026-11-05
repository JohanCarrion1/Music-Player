package com.example.musicplayer.data

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaFileOps(private val context: Context) {

    suspend fun delete(uri: Uri, consent: suspend (Uri) -> Boolean): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= 30) {
            consent(uri)
        } else {
            try {
                context.contentResolver.delete(uri, null, null) >= 0
            } catch (e: SecurityException) {
                if (consent(uri)) {
                    runCatching { context.contentResolver.delete(uri, null, null) >= 0 }
                        .getOrDefault(true)
                } else {
                    false
                }
            }
        }
    }

    suspend fun rename(uri: Uri, newDisplayName: String, consent: suspend (Uri) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val name = newDisplayName.trim()
            if (name.isBlank() || name.contains('/') || name.contains('\\')) return@withContext false
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                }
                try {
                    context.contentResolver.update(uri, values, null, null) > 0
                } catch (e: SecurityException) {
                    if (consent(uri)) {
                        runCatching { context.contentResolver.update(uri, values, null, null) > 0 }
                            .getOrDefault(false)
                    } else false
                }
            } else {
                val path = dataPath(uri) ?: return@withContext false
                val file = File(path)
                val renamed = File(file.parentFile, name)
                runCatching {
                    val ok = file.renameTo(renamed)
                    if (ok) {
                        MediaScannerConnection.scanFile(
                            context,
                            arrayOf(renamed.absolutePath),
                            null,
                            null,
                        )
                    }
                    ok
                }.getOrDefault(false)
            }
        }

    suspend fun move(uri: Uri, targetRelativePath: String, consent: suspend (Uri) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val target = targetRelativePath.trim().trim('/')
            if (target.isBlank()) return@withContext false
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$target/")
                }
                try {
                    context.contentResolver.update(uri, values, null, null) > 0
                } catch (e: SecurityException) {
                    if (consent(uri)) {
                        runCatching { context.contentResolver.update(uri, values, null, null) > 0 }
                            .getOrDefault(false)
                    } else false
                }
            } else {
                val path = dataPath(uri) ?: return@withContext false
                val file = File(path)
                val targetDir = File(file.parentFile.parentFile, target)
                if (!targetDir.exists()) targetDir.mkdirs()
                runCatching {
                    val ok = file.renameTo(File(targetDir, file.name))
                    if (ok) {
                        MediaScannerConnection.scanFile(
                            context,
                            arrayOf(file.absolutePath, File(targetDir, file.name).absolutePath),
                            null,
                            null,
                        )
                    }
                    ok
                }.getOrDefault(false)
            }
        }

    fun displayNameOf(uri: Uri): String? {
        val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun isAudioUri(uri: Uri): Boolean = uri.pathSegments.lastOrNull()?.startsWith("audio", ignoreCase = true) == true

    private fun dataPath(uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
                }
        }.getOrNull()
}