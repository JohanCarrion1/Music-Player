package com.example.musicplayer.data

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Size
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream

class AlbumArtProvider : ContentProvider() {

    private lateinit var cacheDir: File

    override fun onCreate(): Boolean {
        cacheDir = File(context?.filesDir, "album_art").apply { mkdirs() }
        return true
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val segments = uri.pathSegments
        return when (segments.firstOrNull()) {
            "audio" -> openAudioArt(uri)
            "video" -> openVideoThumb(uri)
            else -> null
        }
    }

    private fun openAudioArt(uri: Uri): ParcelFileDescriptor? {
        val albumId = uri.lastPathSegment?.toLongOrNull() ?: return null
        val songUri = uri.getQueryParameter("song") ?: return null
        val target = File(File(cacheDir, "audio"), "$albumId.jpg")
        if (!target.exists() || target.length() == 0L) {
            extractArtwork(context ?: return null, Uri.parse(songUri), target)
        }
        return if (target.exists() && target.length() > 0L) {
            ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
        } else {
            null
        }
    }

    private fun openVideoThumb(uri: Uri): ParcelFileDescriptor? {
        val videoId = uri.lastPathSegment?.toLongOrNull() ?: return null
        val target = File(File(cacheDir, "video"), "$videoId.jpg")
        if (!target.exists() || target.length() == 0L) {
            extractVideoThumbnail(context ?: return null, videoId, target)
        }
        return if (target.exists() && target.length() > 0L) {
            ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
        } else {
            null
        }
    }

    private fun extractArtwork(context: Context, songUri: Uri, target: File) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, songUri)
            val bytes = retriever.embeddedPicture ?: return
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
            writeJpeg(bitmap, target)
        } catch (_: Exception) {
            // sin carátula embebida, se usa el placeholder de la UI
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractVideoThumbnail(context: Context, videoId: Long, target: File) {
        val bitmap: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= 29) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    videoId,
                )
                context.contentResolver.loadThumbnail(uri, Size(512, 512), null)
            } else {
                MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    videoId,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null,
                )
            }
        } catch (_: Exception) {
            null
        }
        if (bitmap != null) writeJpeg(bitmap, target)
    }

    private fun writeJpeg(bitmap: Bitmap, target: File) {
        val dir = target.parentFile ?: return
        if (!dir.exists()) dir.mkdirs()
        val tmp = File.createTempFile("art", ".tmp", dir)
        try {
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (!target.exists()) {
                tmp.renameTo(target)
            } else {
                tmp.delete()
            }
        } catch (_: Exception) {
            tmp.delete()
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? =
        "image/jpeg"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        fun clearCache(context: Context) {
            runCatching {
                File(context.filesDir, "album_art").listFiles()?.let { files ->
                    File(context.filesDir, "album_art/audio").deleteRecursively()
                    File(context.filesDir, "album_art/video").deleteRecursively()
                    files.filter { it.isFile }.forEach { it.delete() }
                }
            }
        }

        fun dominantColor(context: Context, uri: Uri): Color? {
            if (uri == Uri.EMPTY) return null
            return runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = 8 }
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                } ?: return null
                val w = bitmap.width
                val h = bitmap.height
                var r = 0.0
                var g = 0.0
                var b = 0.0
                var weightSum = 0.0
                for (y in 0 until h step 2) {
                    for (x in 0 until w step 2) {
                        val p = bitmap.getPixel(x, y)
                        val sr = (p shr 16) and 0xFF
                        val sg = (p shr 8) and 0xFF
                        val sb = p and 0xFF
                        val max = maxOf(sr, sg, sb)
                        val min = minOf(sr, sg, sb)
                        val sat = if (max == 0) 0f else (max - min).toFloat() / max
                        val weight = 1.0 + sat * 3.0
                        r += sr * weight
                        g += sg * weight
                        b += sb * weight
                        weightSum += weight
                    }
                }
                bitmap.recycle()
                if (weightSum == 0.0) return null
                val cr = ((r / weightSum).toLong() and 0xFF).toInt()
                val cg = ((g / weightSum).toLong() and 0xFF).toInt()
                val cb = ((b / weightSum).toLong() and 0xFF).toInt()
                Color(0xFF000000L or
                    (cr.toLong() shl 16) or
                    (cg.toLong() shl 8) or
                    cb.toLong())
            }.getOrNull()
        }
    }
}