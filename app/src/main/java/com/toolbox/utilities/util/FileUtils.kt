package com.toolbox.utilities.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import com.toolbox.utilities.tools.framework.ToolException

object FileUtils {

    fun outputDir(context: Context): File = File(context.cacheDir, "outputs").apply { mkdirs() }

    /** A file path inside [dir] that doesn't exist yet: "name.ext", then "name (1).ext", "name (2).ext"… */
    fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
        var i = 1
        while (f.exists()) { f = File(dir, "$base ($i)$ext"); i++ }
        return f
    }

    fun newOutput(context: Context, name: String): File {
        val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        return uniqueFile(outputDir(context), safe)
    }

    /** Size in bytes of a picked document, or 0 when the provider doesn't say. */
    fun sizeOf(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") return uri.path?.let { File(it).length() } ?: 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) { val i = c.getColumnIndex(OpenableColumns.SIZE); if (i >= 0 && !c.isNull(i)) return c.getLong(i) }
        }
        return 0L
    }

    fun displayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") return uri.lastPathSegment ?: "file"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) c.getString(idx)?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    fun baseName(context: Context, uri: Uri): String = displayName(context, uri).substringBeforeLast('.')

    fun open(context: Context, uri: Uri): InputStream = context.contentResolver.openInputStream(uri) ?: error("Cannot open file")

    fun copyToCache(context: Context, uri: Uri, nameOverride: String? = null): File {
        val dir = File(context.cacheDir, "inputs").apply { mkdirs() }
        val name = nameOverride ?: displayName(context, uri)
        val out = File(dir, "${System.nanoTime()}_$name")
        open(context, uri).use { i -> FileOutputStream(out).use { o -> i.copyTo(o) } }
        return out
    }

    /** Largest file we will load fully into memory; bigger ones fail with a friendly message instead of an OutOfMemoryError. */
    const val MAX_IN_MEMORY_BYTES = 32L * 1024 * 1024

    private fun requireSmallEnough(context: Context, uri: Uri) {
        val size = sizeOf(context, uri)
        if (size > MAX_IN_MEMORY_BYTES) throw ToolException("That file is too large (${humanSize(size)}) for this tool. Try a file under ${humanSize(MAX_IN_MEMORY_BYTES)}.")
    }

    /** Reads at most [limit] bytes, throwing a friendly error if the stream is longer (covers providers that don't report a size). */
    private fun InputStream.readBounded(limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = read(buf)
            if (n < 0) break
            total += n
            if (total > limit) throw ToolException("That file is too large for this tool. Try a file under ${humanSize(limit)}.")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun readBytes(context: Context, uri: Uri): ByteArray { requireSmallEnough(context, uri); return open(context, uri).use { it.readBounded(MAX_IN_MEMORY_BYTES) } }
    fun readText(context: Context, uri: Uri): String { requireSmallEnough(context, uri); return String(open(context, uri).use { it.readBounded(MAX_IN_MEMORY_BYTES) }, Charsets.UTF_8) }

    /** Plain-text share sheet (used to export data from read-only screens). */
    fun shareText(context: Context, title: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, title); putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(send, title))
    }

    fun loadBitmap(context: Context, uri: Uri, maxDim: Int = 3072): Bitmap {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val w = info.size.width; val h = info.size.height
                val scale = maxOf(w, h).toFloat() / maxDim
                if (scale > 1f) decoder.setTargetSize((w / scale).toInt(), (h / scale).toInt())
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(context, uri).use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (maxOf(opts.outWidth, opts.outHeight) / sample > maxDim) sample *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = sample; inMutable = true }
            open(context, uri).use { BitmapFactory.decodeStream(it, null, o2) } ?: error("Unsupported image")
        }
        return if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, true)
    }

    fun saveBitmap(bitmap: Bitmap, file: File, format: Bitmap.CompressFormat, quality: Int = 90): File {
        FileOutputStream(file).use { bitmap.compress(format, quality, it) }
        return file
    }

    fun formatFor(ext: String): Bitmap.CompressFormat = when (ext.lowercase()) {
        "png" -> Bitmap.CompressFormat.PNG
        "webp" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        else -> Bitmap.CompressFormat.JPEG
    }

    fun mimeFor(ext: String): String = when (ext.lowercase()) {
        "png" -> "image/png"; "webp" -> "image/webp"; "bmp" -> "image/bmp"; "gif" -> "image/gif"
        "jpg", "jpeg" -> "image/jpeg"; "pdf" -> "application/pdf"; "zip" -> "application/zip"
        "txt" -> "text/plain"; "json" -> "application/json"; "csv" -> "text/csv"
        "mp4" -> "video/mp4"; "m4a" -> "audio/mp4"; "wav" -> "audio/wav"; "aac" -> "audio/aac"; "mp3" -> "audio/mpeg"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        else -> "application/octet-stream"
    }

    fun uriFor(context: Context, file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun share(context: Context, files: List<File>, mime: String) {
        val uris = ArrayList(files.map { uriFor(context, it) })
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
        else Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
        intent.type = mime
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openWith(context: Context, file: File, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(context, file), mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** Saves into Downloads/Toolbox (or Pictures/Movies/Music/Toolbox for media) using MediaStore. */
    fun saveToDevice(context: Context, file: File, mime: String): Uri? {
        val isImage = mime.startsWith("image/"); val isVideo = mime.startsWith("video/"); val isAudio = mime.startsWith("audio/")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                val dir = when { isImage -> Environment.DIRECTORY_PICTURES; isVideo -> Environment.DIRECTORY_MOVIES; isAudio -> Environment.DIRECTORY_MUSIC; else -> Environment.DIRECTORY_DOWNLOADS }
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/Toolbox")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = when {
            isImage -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            isVideo -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            isAudio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            Build.VERSION.SDK_INT >= 29 -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }
        val uri = resolver.insert(collection, values) ?: return null
        resolver.openOutputStream(uri)?.use { out: OutputStream -> file.inputStream().use { it.copyTo(out) } }
        if (Build.VERSION.SDK_INT >= 29) {
            values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun humanSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    /** Deletes cached inputs/outputs older than [maxAgeMs] (default one day). Safe to call on a background thread at startup. */
    fun purgeStaleCache(context: Context, maxAgeMs: Long = 24L * 60 * 60 * 1000): Long {
        var freed = 0L
        val cutoff = System.currentTimeMillis() - maxAgeMs
        listOf(outputDir(context), File(context.cacheDir, "inputs")).forEach { dir ->
            dir.walkBottomUp().forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) { freed += f.length(); f.delete() }
                else if (f.isDirectory && f != dir && f.list().isNullOrEmpty()) f.delete()
            }
        }
        return freed
    }

    fun clearCaches(context: Context): Long {
        var freed = 0L
        listOf(outputDir(context), File(context.cacheDir, "inputs")).forEach { dir ->
            dir.walkBottomUp().forEach { f -> if (f.isFile) { freed += f.length(); f.delete() } }
        }
        return freed
    }
}
