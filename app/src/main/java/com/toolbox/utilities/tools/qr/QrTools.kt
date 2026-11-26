package com.toolbox.utilities.tools.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.util.FileUtils

object QrTools {

    fun encode(content: String, size: Int, format: BarcodeFormat = BarcodeFormat.QR_CODE): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
        val matrix: BitMatrix = runCatching { MultiFormatWriter().encode(content, format, size, size, hints) }.getOrElse { fail("Could not generate code: ${it.message}") }
        val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        for (x in 0 until matrix.width) for (y in 0 until matrix.height) bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
        return bmp
    }

    fun wifi(ssid: String, password: String, security: String, hidden: Boolean): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:")
        val sec = if (security == "nopass") "nopass" else security
        return "WIFI:T:$sec;S:${esc(ssid)};${if (sec == "nopass") "" else "P:${esc(password)};"}H:${if (hidden) "true" else "false"};;"
    }

    fun vcard(name: String, phone: String, email: String, org: String, web: String): String = buildString {
        append("BEGIN:VCARD\nVERSION:3.0\n")
        append("N:$name\nFN:$name\n")
        if (org.isNotBlank()) append("ORG:$org\n")
        if (phone.isNotBlank()) append("TEL;TYPE=CELL:$phone\n")
        if (email.isNotBlank()) append("EMAIL:$email\n")
        if (web.isNotBlank()) append("URL:$web\n")
        append("END:VCARD")
    }

    fun batchGenerate(context: Context, lines: List<String>, size: Int, onProgress: (Float) -> Unit): List<OutputFile> {
        val outputs = mutableListOf<OutputFile>()
        lines.forEachIndexed { i, line ->
            if (line.isBlank()) return@forEachIndexed
            val bmp = encode(line.trim(), size)
            outputs += ImageTools.saveAs(context, bmp, "qr_batch_${i + 1}", "PNG")
            onProgress((i + 1f) / lines.size)
        }
        return outputs
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "qr_batch",
            inputs = listOf(
                ToolInput.Text("lines", "One value per line", multiline = true, placeholder = "https://example.com/1\nhttps://example.com/2"),
                ToolInput.Number("size", "Image size", 768.0, 256.0, 1600.0, 32.0, "px"),
            ),
            actionLabel = "Generate all",
        ) { ctx, p, progress ->
            val lines = p.text("lines").lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) fail("Enter at least one line of text")
            val outputs = batchGenerate(ctx, lines, p.int("size", 768), progress)
            ToolResult.Files(outputs, "${outputs.size} QR codes generated")
        },
    )
}
