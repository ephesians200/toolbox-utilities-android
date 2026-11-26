package com.toolbox.utilities.tools.framework

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File

/**
 * Declarative description of a tool: what inputs it needs and how to run it.
 * The generic tool screen renders the inputs and the result, so most tools
 * are just a few lines of code.
 */
sealed class ToolInput(open val key: String, open val label: String) {
    data class Files(override val key: String, override val label: String, val mimeTypes: List<String>, val multiple: Boolean = false, val min: Int = 1, val hint: String = "") : ToolInput(key, label)
    data class Text(override val key: String, override val label: String, val placeholder: String = "", val default: String = "", val multiline: Boolean = false, val password: Boolean = false) : ToolInput(key, label)
    data class Number(override val key: String, override val label: String, val default: Double, val min: Double, val max: Double, val step: Double = 1.0, val unit: String = "") : ToolInput(key, label)
    data class Choice(override val key: String, override val label: String, val options: List<String>, val default: String = options.first()) : ToolInput(key, label)
    data class Toggle(override val key: String, override val label: String, val default: Boolean = false) : ToolInput(key, label)
}

class ToolParams(val files: Map<String, List<Uri>>, val values: Map<String, String>) {
    fun files(key: String): List<Uri> = files[key] ?: emptyList()
    fun file(key: String): Uri = files(key).firstOrNull() ?: error("Please pick a file first")
    fun text(key: String, default: String = ""): String = values[key] ?: default
    fun number(key: String, default: Double = 0.0): Double = values[key]?.toDoubleOrNull() ?: default
    fun int(key: String, default: Int = 0): Int = number(key, default.toDouble()).toInt()
    fun bool(key: String, default: Boolean = false): Boolean = values[key]?.toBooleanStrictOrNull() ?: default
}

data class OutputFile(val file: File, val mime: String)

sealed class ToolResult {
    data class Text(val text: String, val title: String = "Result", val monospace: Boolean = false) : ToolResult()
    data class Image(val bitmap: Bitmap, val file: OutputFile? = null, val caption: String = "") : ToolResult()
    data class Files(val files: List<OutputFile>, val summary: String = "") : ToolResult()
}

class ToolException(message: String) : Exception(message)

data class ToolSpec(
    val id: String,
    val inputs: List<ToolInput>,
    val actionLabel: String = "Run",
    val note: String = "",
    /** true when the result is a secret (e.g. a generated password): it is never written to History. */
    val sensitive: Boolean = false,
    val run: suspend (context: Context, params: ToolParams, progress: (Float) -> Unit) -> ToolResult,
)

fun fail(message: String): Nothing = throw ToolException(message)

// Common MIME groups
object Mime {
    val PDF = listOf("application/pdf")
    val IMAGES = listOf("image/*")
    val VIDEO = listOf("video/*")
    val AUDIO = listOf("audio/*")
    val DOCX = listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/octet-stream")
    val ANY = listOf("*/*")
    val ZIP = listOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
    val ARCHIVE = listOf("application/zip", "application/x-7z-compressed", "application/vnd.rar", "application/x-rar-compressed", "application/octet-stream", "*/*")
    val CSV_JSON = listOf("text/*", "application/json", "text/comma-separated-values", "text/csv", "application/octet-stream")
}
