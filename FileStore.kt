package com.abdul3ziz.downloader.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File

/** Saves finished files into the public Downloads/VideoDownloader folder. */
object FileStore {
    const val FOLDER = "VideoDownloader"

    fun mimeOf(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: when (name.substringAfterLast('.', "").lowercase()) {
                "opus" -> "audio/ogg"; "mkv" -> "video/x-matroska"; else -> "application/octet-stream"
            }

    /** Returns the Uri (API 29+) or file path (older) string of the saved file. */
    fun save(context: Context, src: File): String {
        val name = src.name
        val mime = mimeOf(name)
        return if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("insert failed")
            try {
                resolver.openOutputStream(uri)!!.use { out -> src.inputStream().use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri.toString()
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)
            dir.mkdirs()
            var dest = File(dir, name)
            var n = 1
            while (dest.exists()) {
                dest = File(dir, "${src.nameWithoutExtension} ($n).${src.extension}"); n++
            }
            src.copyTo(dest)
            android.media.MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
            dest.absolutePath
        }
    }

    fun toUri(ref: String): Uri = if (ref.startsWith("content://")) Uri.parse(ref) else Uri.fromFile(File(ref))
}
