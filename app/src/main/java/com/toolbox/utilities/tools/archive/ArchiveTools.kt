package com.toolbox.utilities.tools.archive

import android.content.Context
import android.net.Uri
import com.github.junrar.Archive
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArchiveTools {

    fun unzip(context: Context, uri: Uri, onEntry: (Float) -> Unit): List<OutputFile> {
        val src = FileUtils.copyToCache(context, uri)
        val outDir = File(FileUtils.outputDir(context), "unzip_${System.currentTimeMillis()}").apply { mkdirs() }
        val outputs = mutableListOf<OutputFile>()
        val root = outDir.canonicalFile
        ZipInputStream(src.inputStream()).use { zin ->
            var entry: ZipEntry? = zin.nextEntry
            var count = 0
            while (entry != null) {
                if (!entry.isDirectory) {
                    // Zip-slip guard: the resolved path must stay inside outDir; duplicate names get " (1)", " (2)"…
                    val target = File(outDir, entry.name.replace('\\', '/')).canonicalFile
                    if (target.path.startsWith(root.path + File.separator)) {
                        target.parentFile?.mkdirs()
                        val outFile = FileUtils.uniqueFile(target.parentFile ?: outDir, target.name)
                        FileOutputStream(outFile).use { out -> zin.copyTo(out) }
                        outputs += OutputFile(outFile, guessMime(outFile.name))
                        count++
                    }
                }
                zin.closeEntry(); entry = zin.nextEntry
                onEntry((count % 50) / 50f)
            }
        }
        src.delete()
        if (outputs.isEmpty()) fail("Archive is empty or could not be read")
        return outputs
    }

    fun zip(context: Context, uris: List<Uri>, name: String): OutputFile {
        val out = FileUtils.newOutput(context, name)
        ZipOutputStream(out.outputStream()).use { zos ->
            val used = mutableSetOf<String>()
            uris.forEach { uri ->
                val raw = FileUtils.displayName(context, uri)
                var displayName = raw; var n = 1
                while (!used.add(displayName)) { displayName = raw.substringBeforeLast('.', raw) + " ($n)" + (if (raw.contains('.')) "." + raw.substringAfterLast('.') else ""); n++ }
                zos.putNextEntry(ZipEntry(displayName))
                FileUtils.open(context, uri).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return OutputFile(out, "application/zip")
    }

    fun extractRarOr7z(context: Context, uri: Uri): List<OutputFile> {
        val src = FileUtils.copyToCache(context, uri)
        val outDir = File(FileUtils.outputDir(context), "extract_${System.currentTimeMillis()}").apply { mkdirs() }
        val outputs = mutableListOf<OutputFile>()
        val lower = src.name.lowercase()
        try {
            if (lower.endsWith(".rar")) {
                Archive(src).use { archive ->
                    var header = archive.nextFileHeader()
                    while (header != null) {
                        if (!header.isDirectory) {
                            val outFile = FileUtils.uniqueFile(outDir, header.fileNameString.replace("\\", "/").substringAfterLast('/'))
                            FileOutputStream(outFile).use { out -> archive.extractFile(header, out) }
                            outputs += OutputFile(outFile, guessMime(outFile.name))
                        }
                        header = archive.nextFileHeader()
                    }
                }
            } else if (lower.endsWith(".7z")) {
                SevenZFile.builder().setFile(src).get().use { sevenZ ->
                    var entry = sevenZ.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val outFile = FileUtils.uniqueFile(outDir, entry.name.substringAfterLast('/'))
                            FileOutputStream(outFile).use { out ->
                                var read: Int
                                val chunk = ByteArray(64 * 1024)
                                while (sevenZ.read(chunk).also { read = it } > 0) out.write(chunk, 0, read)
                            }
                            outputs += OutputFile(outFile, guessMime(outFile.name))
                        }
                        entry = sevenZ.nextEntry
                    }
                }
            } else fail("Only .rar and .7z are supported here – use Unzip for .zip files")
        } finally { src.delete() }
        if (outputs.isEmpty()) fail("Archive is empty, encrypted, or could not be read")
        return outputs
    }

    private fun guessMime(name: String): String {
        val ext = name.substringAfterLast('.', "")
        return FileUtils.mimeFor(ext)
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "zip_extract",
            inputs = listOf(ToolInput.Files("zip", "ZIP file", Mime.ZIP)),
            actionLabel = "Extract",
        ) { ctx, p, progress ->
            val outputs = unzip(ctx, p.file("zip"), progress)
            ToolResult.Files(outputs, "${outputs.size} file(s) extracted")
        },

        ToolSpec(
            id = "zip_create",
            inputs = listOf(ToolInput.Files("files", "Files to zip", Mime.ANY, multiple = true), ToolInput.Text("name", "Archive name", default = "archive")),
            actionLabel = "Create ZIP",
        ) { ctx, p, _ ->
            val name = p.text("name", "archive").ifBlank { "archive" }
            val out = zip(ctx, p.files("files"), "$name.zip")
            ToolResult.Files(listOf(out), "${p.files("files").size} files zipped")
        },

        ToolSpec(
            id = "archive_extract",
            inputs = listOf(ToolInput.Files("archive", "RAR or 7z file", Mime.ARCHIVE)),
            actionLabel = "Extract",
            note = "Read-only extraction. Encrypted archives are not supported.",
        ) { ctx, p, _ ->
            val outputs = extractRarOr7z(ctx, p.file("archive"))
            ToolResult.Files(outputs, "${outputs.size} file(s) extracted")
        },
    )
}
