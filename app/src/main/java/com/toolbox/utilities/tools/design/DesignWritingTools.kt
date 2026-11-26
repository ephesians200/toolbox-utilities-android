package com.toolbox.utilities.tools.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.toolbox.utilities.tools.color.ColorTools
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.random.Random

object DesignWritingTools {

    private val loremWords = "lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod tempor incididunt ut labore et dolore magna aliqua ut enim ad minim veniam quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat".split(" ")

    private suspend fun speakToFile(context: Context, text: String, file: java.io.File): Boolean = suspendCancellableCoroutine { cont ->
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status != TextToSpeech.SUCCESS) { if (cont.isActive) cont.resume(false); return@TextToSpeech }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { if (cont.isActive) cont.resume(true); tts?.shutdown() }
                override fun onError(utteranceId: String?) { if (cont.isActive) cont.resume(false); tts?.shutdown() }
            })
            val id = "tts_${System.currentTimeMillis()}"
            val result = tts?.synthesizeToFile(text, android.os.Bundle(), file, id)
            if (result != TextToSpeech.SUCCESS && cont.isActive) cont.resume(false)
        }
        cont.invokeOnCancellation { tts?.shutdown() }
    }

    val specs: List<ToolSpec> = listOf(

        ToolSpec("color_palette_from_base", listOf(ToolInput.Text("color", "Base color", placeholder = "#2F80ED, rgb(47,128,237) or hsl(214,80%,56%)")), "Generate palette") { _, p, _ ->
            val input = p.text("color").ifBlank { fail("Enter a color first") }
            val (r, g, b) = ColorTools.parseToRgb(input)
            val (h, s, l) = ColorTools.rgbToHsl(r, g, b)
            val shades = listOf(0.9f, 0.75f, 0.6f, l, 0.4f, 0.25f, 0.12f).distinct()
            val lines = shades.map { lightness ->
                val (rr, gg, bb) = ColorTools.hslToRgb(h, s, lightness)
                "#%02X%02X%02X".format(rr, gg, bb)
            }
            ToolResult.Text(lines.joinToString("\n"), "Tonal palette", monospace = true)
        },

        ToolSpec("favicon_generator", listOf(ToolInput.Files("photo", "Photo or logo", Mime.IMAGES)), "Generate sizes") { ctx, p, _ ->
            val src = FileUtils.loadBitmap(ctx, p.file("photo"), 512)
            val sizes = listOf(16, 32, 48, 64, 128, 192, 512)
            val outputs = sizes.map { size ->
                val scaled = Bitmap.createScaledBitmap(src, size, size, true)
                ImageTools.saveAs(ctx, scaled, "favicon_${size}x$size", "PNG")
            }
            ToolResult.Files(outputs, "${outputs.size} sizes generated")
        },

        ToolSpec("gradient_generator", listOf(
            ToolInput.Text("from", "Start color", default = "#2F80ED"),
            ToolInput.Text("to", "End color", default = "#EB5757"),
            ToolInput.Choice("direction", "Direction", listOf("Left to right", "Top to bottom", "Diagonal")),
        ), "Generate") { ctx, p, _ ->
            val (r1, g1, b1) = ColorTools.parseToRgb(p.text("from", "#2F80ED"))
            val (r2, g2, b2) = ColorTools.parseToRgb(p.text("to", "#EB5757"))
            val w = 600; val h = 300
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val (x0, y0, x1, y1) = when (p.text("direction")) {
                "Top to bottom" -> listOf(0f, 0f, 0f, h.toFloat())
                "Diagonal" -> listOf(0f, 0f, w.toFloat(), h.toFloat())
                else -> listOf(0f, 0f, w.toFloat(), 0f)
            }
            val paint = Paint().apply {
                shader = LinearGradient(x0, y0, x1, y1, android.graphics.Color.rgb(r1, g1, b1), android.graphics.Color.rgb(r2, g2, b2), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            val fromHex = "#%02X%02X%02X".format(r1, g1, b1); val toHex = "#%02X%02X%02X".format(r2, g2, b2)
            val angle = when (p.text("direction")) { "Top to bottom" -> "180deg"; "Diagonal" -> "135deg"; else -> "90deg" }
            val out = ImageTools.saveAs(ctx, bmp, "gradient_${System.currentTimeMillis()}", "PNG")
            ToolResult.Image(bmp, out, "linear-gradient($angle, $fromHex, $toHex)")
        },

        ToolSpec("lorem_ipsum", listOf(
            ToolInput.Number("count", "How many", 3.0, 1.0, 50.0, 1.0),
            ToolInput.Choice("unit", "Unit", listOf("Paragraphs", "Sentences", "Words")),
        ), "Generate") { _, p, _ ->
            val n = p.int("count", 3)
            val random = Random(System.nanoTime())
            fun sentence(): String {
                val len = 6 + random.nextInt(10)
                val words = (1..len).map { loremWords[random.nextInt(loremWords.size)] }
                return words.joinToString(" ").replaceFirstChar { it.uppercase() } + "."
            }
            val out = when (p.text("unit")) {
                "Words" -> (1..n).map { loremWords[random.nextInt(loremWords.size)] }.joinToString(" ")
                "Sentences" -> (1..n).joinToString(" ") { sentence() }
                else -> (1..n).joinToString("\n\n") { (1..4).joinToString(" ") { sentence() } }
            }
            ToolResult.Text(out, "Lorem ipsum")
        },

        ToolSpec("placeholder_image", listOf(
            ToolInput.Number("width", "Width", 600.0, 32.0, 4000.0, 1.0, "px"),
            ToolInput.Number("height", "Height", 400.0, 32.0, 4000.0, 1.0, "px"),
            ToolInput.Text("color", "Background color", default = "#94A3B8"),
            ToolInput.Toggle("showSize", "Show dimensions as text", true),
        ), "Generate") { ctx, p, _ ->
            val w = p.int("width", 600).coerceAtLeast(1); val h = p.int("height", 400).coerceAtLeast(1)
            val (r, g, b) = ColorTools.parseToRgb(p.text("color", "#94A3B8"))
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(android.graphics.Color.rgb(r, g, b))
            if (p.bool("showSize", true)) {
                val label = "${w} × ${h}"
                val paint = Paint().apply { color = android.graphics.Color.WHITE; textSize = (minOf(w, h) / 8f).coerceAtLeast(14f); textAlign = Paint.Align.CENTER; isAntiAlias = true; alpha = 200 }
                canvas.drawText(label, w / 2f, h / 2f + paint.textSize / 3, paint)
            }
            val out = ImageTools.saveAs(ctx, bmp, "placeholder_${w}x$h", "PNG")
            ToolResult.Image(bmp, out, "${w} × ${h}")
        },

        ToolSpec("text_to_speech", listOf(ToolInput.Text("text", "Text to read aloud", multiline = true)), "Speak & save") { ctx, p, _ ->
            val text = p.text("text").ifBlank { fail("Enter some text first") }
            val file = FileUtils.newOutput(ctx, "speech_${System.currentTimeMillis()}.wav")
            val ok = speakToFile(ctx, text, file)
            if (!ok || !file.exists() || file.length() == 0L) fail("Couldn't generate speech — make sure a text-to-speech engine is installed on this device")
            ToolResult.Files(listOf(OutputFile(file, "audio/wav")), "Audio ready")
        },

        ToolSpec("username_generator", listOf(
            ToolInput.Text("word", "A name or word", default = "alex"),
            ToolInput.Toggle("addNumber", "Add a number", true),
        ), "Generate") { _, p, _ ->
            val word = p.text("word", "alex").trim().ifBlank { "alex" }.replace(" ", "").lowercase()
            val prefixes = listOf("the", "real", "its", "im", "mr", "official")
            val suffixes = listOf("_", ".", "x", "hq", "official")
            val random = Random(word.hashCode())
            val names = mutableSetOf<String>()
            names += word
            repeat(6) {
                val style = random.nextInt(4)
                val num = if (p.bool("addNumber", true)) random.nextInt(100).toString() else ""
                names += when (style) {
                    0 -> "${prefixes.random(random)}_$word$num"
                    1 -> "$word${suffixes.random(random)}$num"
                    2 -> "$word${random.nextInt(999)}"
                    else -> "${word}_${prefixes.random(random)}"
                }
            }
            ToolResult.Text(names.take(7).joinToString("\n"), "Username ideas")
        },
    )
}
