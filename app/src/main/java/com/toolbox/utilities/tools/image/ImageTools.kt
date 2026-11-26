package com.toolbox.utilities.tools.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.palette.graphics.Palette
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.tools.pdf.PdfTools
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.tasks.await
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

object ImageTools {

    private val FORMATS = listOf("JPG", "PNG", "WEBP", "BMP")

    /** Save in any supported format (BMP is written manually – Android has no BMP encoder). */
    fun saveAs(context: Context, bmp: Bitmap, baseName: String, format: String, quality: Int = 90): OutputFile {
        val ext = format.lowercase()
        val file = FileUtils.newOutput(context, "$baseName.$ext")
        if (ext == "bmp") writeBmp(bmp, file) else FileUtils.saveBitmap(bmp, file, FileUtils.formatFor(ext), quality)
        return OutputFile(file, FileUtils.mimeFor(ext))
    }

    private fun writeBmp(bmp: Bitmap, file: File) {
        val w = bmp.width; val h = bmp.height
        val rowBytes = ((24 * w + 31) / 32) * 4
        val imageSize = rowBytes * h
        val buf = ByteBuffer.allocate(54 + imageSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put('B'.code.toByte()).put('M'.code.toByte()).putInt(54 + imageSize).putInt(0).putInt(54)
        buf.putInt(40).putInt(w).putInt(h).putShort(1).putShort(24).putInt(0).putInt(imageSize).putInt(2835).putInt(2835).putInt(0).putInt(0)
        val row = IntArray(w)
        val pad = ByteArray(rowBytes - w * 3)
        for (y in h - 1 downTo 0) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            for (c in row) { buf.put((c and 0xFF).toByte()).put((c shr 8 and 0xFF).toByte()).put((c shr 16 and 0xFF).toByte()) }
            buf.put(pad)
        }
        file.writeBytes(buf.array())
    }

    private fun convertOne(ctx: Context, uri: Uri, format: String, quality: Int, maxDim: Int = 3072): OutputFile {
        val bmp = runCatching { FileUtils.loadBitmap(ctx, uri, maxDim) }.getOrElse {
            fail("Could not decode ${FileUtils.displayName(ctx, uri)} (TIFF is not supported by Android decoders)")
        }
        return saveAs(ctx, bmp, FileUtils.baseName(ctx, uri), format, quality).also { bmp.recycle() }
    }

    fun dHash(bmp: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bmp, 9, 8, true)
        var hash = 0L
        for (y in 0 until 8) for (x in 0 until 8) {
            val l = Color.luminance(small.getPixel(x, y)); val r = Color.luminance(small.getPixel(x + 1, y))
            hash = (hash shl 1) or (if (l > r) 1L else 0L)
        }
        return hash
    }

    suspend fun removeBackground(bmp: Bitmap): Bitmap {
        val segmenter = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())
        val mask = segmenter.process(InputImage.fromBitmap(bmp, 0)).await()
        val mw = mask.width; val mh = mask.height
        val buffer = mask.buffer
        val maskBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
        val px = IntArray(mw * mh)
        for (i in px.indices) { val c = buffer.float; val a = (c * 255).toInt().coerceIn(0, 255); px[i] = a shl 24 }
        maskBmp.setPixels(px, 0, mw, 0, 0, mw, mh)
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(bmp, 0f, 0f, null)
        val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN); isFilterBitmap = true }
        canvas.drawBitmap(Bitmap.createScaledBitmap(maskBmp, bmp.width, bmp.height, true), 0f, 0f, paint)
        segmenter.close()
        return out
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec("heic_to_jpg", listOf(ToolInput.Files("img", "HEIC photo", Mime.IMAGES), ToolInput.Number("q", "Quality", 92.0, 50.0, 100.0, 1.0, "%")), "Convert") { ctx, p, _ ->
            val out = convertOne(ctx, p.file("img"), "JPG", p.int("q", 92))
            ToolResult.Image(FileUtils.loadBitmap(ctx, Uri.fromFile(out.file), 1200), out, FileUtils.humanSize(out.file.length()))
        },

        ToolSpec("image_convert_batch", listOf(
            ToolInput.Files("imgs", "Images (HEIC, PNG, WebP, BMP, JPG)", Mime.IMAGES, multiple = true),
            ToolInput.Choice("format", "Output format", FORMATS),
            ToolInput.Number("q", "Quality", 90.0, 40.0, 100.0, 1.0, "%"),
        ), "Convert all") { ctx, p, progress ->
            val files = p.files("imgs")
            val outs = files.mapIndexed { i, u -> convertOne(ctx, u, p.text("format", "JPG"), p.int("q", 90)).also { progress((i + 1f) / files.size) } }
            ToolResult.Files(outs, "${outs.size} files converted")
        },

        PdfTools.imagesToPdfSpec.copy(id = "conv_images_to_pdf"),
        PdfTools.pdfToImagesSpec.copy(id = "conv_pdf_to_images"),

        ToolSpec("photo_convert", listOf(
            ToolInput.Files("img", "Image", Mime.IMAGES),
            ToolInput.Choice("format", "Output format", FORMATS, "PNG"),
            ToolInput.Number("q", "Quality (lossy formats)", 90.0, 40.0, 100.0, 1.0, "%"),
        ), "Convert") { ctx, p, _ ->
            val out = convertOne(ctx, p.file("img"), p.text("format", "PNG"), p.int("q", 90))
            ToolResult.Files(listOf(out), FileUtils.humanSize(out.file.length()))
        },

        ToolSpec("photo_crop_rotate", listOf(
            ToolInput.Files("img", "Image", Mime.IMAGES),
            ToolInput.Choice("rotate", "Rotate", listOf("None", "90° right", "180°", "90° left")),
            ToolInput.Choice("flip", "Flip", listOf("None", "Horizontal", "Vertical")),
            ToolInput.Choice("aspect", "Crop to aspect", listOf("Original", "1:1", "4:3", "3:4", "16:9", "9:16")),
            ToolInput.Number("zoom", "Crop zoom", 0.0, 0.0, 60.0, 1.0, "%"),
        ), "Apply") { ctx, p, _ ->
            var bmp = FileUtils.loadBitmap(ctx, p.file("img"))
            val m = Matrix()
            when (p.text("rotate")) { "90° right" -> m.postRotate(90f); "180°" -> m.postRotate(180f); "90° left" -> m.postRotate(-90f) }
            when (p.text("flip")) { "Horizontal" -> m.postScale(-1f, 1f); "Vertical" -> m.postScale(1f, -1f) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            val ratio = when (p.text("aspect")) { "1:1" -> 1f; "4:3" -> 4f / 3; "3:4" -> 3f / 4; "16:9" -> 16f / 9; "9:16" -> 9f / 16; else -> bmp.width.toFloat() / bmp.height }
            var cw = bmp.width; var ch = (cw / ratio).toInt()
            if (ch > bmp.height) { ch = bmp.height; cw = (ch * ratio).toInt() }
            val zoom = 1f - (p.number("zoom") / 100f).toFloat()
            cw = (cw * zoom).toInt(); ch = (ch * zoom).toInt()
            bmp = Bitmap.createBitmap(bmp, (bmp.width - cw) / 2, (bmp.height - ch) / 2, cw, ch)
            val out = saveAs(ctx, bmp, FileUtils.baseName(ctx, p.file("img")) + "_edited", "JPG", 92)
            ToolResult.Image(bmp, out, "${bmp.width} × ${bmp.height}")
        },

        ToolSpec("photo_compress", listOf(
            ToolInput.Files("imgs", "Images", Mime.IMAGES, multiple = true),
            ToolInput.Number("q", "Quality", 70.0, 20.0, 95.0, 5.0, "%"),
            ToolInput.Number("max", "Max dimension", 1920.0, 480.0, 4096.0, 80.0, "px"),
        ), "Compress") { ctx, p, progress ->
            val files = p.files("imgs")
            var before = 0L
            val outs = files.mapIndexed { i, u ->
                before += runCatching { FileUtils.open(ctx, u).use { it.available().toLong() } }.getOrDefault(0L)
                convertOne(ctx, u, "JPG", p.int("q", 70), p.int("max", 1920)).also { progress((i + 1f) / files.size) }
            }
            ToolResult.Files(outs, "${FileUtils.humanSize(before)} → ${FileUtils.humanSize(outs.sumOf { it.file.length() })}")
        },

        ToolSpec("photo_resize", listOf(
            ToolInput.Files("imgs", "Images", Mime.IMAGES, multiple = true),
            ToolInput.Choice("mode", "Resize by", listOf("Longest side (px)", "Width (px)", "Height (px)", "Percent")),
            ToolInput.Number("value", "Value", 1080.0, 1.0, 6000.0, 1.0),
            ToolInput.Choice("format", "Format", FORMATS),
        ), "Resize all") { ctx, p, progress ->
            val files = p.files("imgs")
            val v = p.number("value", 1080.0)
            val outs = files.mapIndexed { i, u ->
                val bmp = FileUtils.loadBitmap(ctx, u)
                val scale = when (p.text("mode")) { "Width (px)" -> v / bmp.width; "Height (px)" -> v / bmp.height; "Percent" -> v / 100.0; else -> v / maxOf(bmp.width, bmp.height) }
                val resized = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
                progress((i + 1f) / files.size)
                saveAs(ctx, resized, FileUtils.baseName(ctx, u) + "_resized", p.text("format", "JPG"))
            }
            ToolResult.Files(outs, "${outs.size} images resized")
        },

        ToolSpec("photo_watermark", listOf(
            ToolInput.Files("imgs", "Images", Mime.IMAGES, multiple = true),
            ToolInput.Text("text", "Watermark text", default = "© Toolbox"),
            ToolInput.Choice("pos", "Position", listOf("Bottom right", "Bottom left", "Center", "Top left", "Top right", "Tiled")),
            ToolInput.Number("opacity", "Opacity", 60.0, 10.0, 100.0, 5.0, "%"),
            ToolInput.Number("size", "Size", 5.0, 2.0, 15.0, 0.5, "% of width"),
        ), "Apply watermark") { ctx, p, progress ->
            val files = p.files("imgs")
            val outs = files.mapIndexed { i, u ->
                val bmp = FileUtils.loadBitmap(ctx, u)
                val c = Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; alpha = (p.number("opacity", 60.0) * 2.55).toInt()
                    textSize = bmp.width * (p.number("size", 5.0) / 100f).toFloat()
                    setShadowLayer(textSize / 12, 0f, 0f, Color.argb(160, 0, 0, 0)); isFakeBoldText = true
                }
                val text = p.text("text", "© Toolbox"); val tw = paint.measureText(text); val th = paint.textSize; val pad = th * 0.6f
                when (p.text("pos")) {
                    "Tiled" -> { var y = th; while (y < bmp.height + th) { var x = -tw / 2; while (x < bmp.width) { c.save(); c.rotate(-25f, x, y); c.drawText(text, x, y, paint); c.restore(); x += tw + pad * 3 }; y += th * 4 } }
                    "Bottom left" -> c.drawText(text, pad, bmp.height - pad, paint)
                    "Center" -> c.drawText(text, (bmp.width - tw) / 2, (bmp.height + th / 2) / 2, paint)
                    "Top left" -> c.drawText(text, pad, th + pad, paint)
                    "Top right" -> c.drawText(text, bmp.width - tw - pad, th + pad, paint)
                    else -> c.drawText(text, bmp.width - tw - pad, bmp.height - pad, paint)
                }
                progress((i + 1f) / files.size)
                saveAs(ctx, bmp, FileUtils.baseName(ctx, u) + "_wm", "JPG", 92)
            }
            ToolResult.Files(outs, "${outs.size} images watermarked")
        },

        ToolSpec("photo_exif", listOf(ToolInput.Files("imgs", "Images", Mime.IMAGES, multiple = true)), "Strip metadata",
            note = "Images are re-encoded without EXIF, GPS or camera data.") { ctx, p, progress ->
            val files = p.files("imgs")
            val outs = files.mapIndexed { i, u ->
                val bmp = FileUtils.loadBitmap(ctx, u)
                progress((i + 1f) / files.size)
                saveAs(ctx, bmp, FileUtils.baseName(ctx, u) + "_clean", if (FileUtils.displayName(ctx, u).lowercase().endsWith(".png")) "PNG" else "JPG", 95)
            }
            ToolResult.Files(outs, "Metadata removed from ${outs.size} images")
        },

        ToolSpec("photo_duplicates", listOf(
            ToolInput.Files("imgs", "Images to compare", Mime.IMAGES, multiple = true, min = 2),
            ToolInput.Number("threshold", "Similarity threshold", 6.0, 0.0, 16.0, 1.0, "bits"),
        ), "Find duplicates") { ctx, p, progress ->
            val files = p.files("imgs")
            val hashes = files.mapIndexed { i, u -> progress((i + 1f) / files.size); FileUtils.displayName(ctx, u) to dHash(FileUtils.loadBitmap(ctx, u, 256)) }
            val th = p.int("threshold", 6)
            val used = BooleanArray(hashes.size)
            val groups = mutableListOf<List<String>>()
            for (i in hashes.indices) {
                if (used[i]) continue
                val g = mutableListOf(hashes[i].first)
                for (j in i + 1 until hashes.size) if (!used[j] && java.lang.Long.bitCount(hashes[i].second xor hashes[j].second) <= th) { g += hashes[j].first; used[j] = true }
                if (g.size > 1) groups += g
            }
            val text = if (groups.isEmpty()) "No duplicates found among ${files.size} images."
            else groups.mapIndexed { i, g -> "Group ${i + 1}:\n" + g.joinToString("\n") { "  • $it" } }.joinToString("\n\n")
            ToolResult.Text(text, "${groups.size} duplicate group(s)")
        },

        ToolSpec("photo_bg_remove", listOf(ToolInput.Files("img", "Photo of a person", Mime.IMAGES)), "Remove background",
            note = "Uses ML Kit selfie segmentation on-device. Works best with people.") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 1600)
            val cut = removeBackground(bmp)
            val out = saveAs(ctx, cut, FileUtils.baseName(ctx, p.file("img")) + "_nobg", "PNG")
            ToolResult.Image(cut, out, "Transparent PNG")
        },

        ToolSpec("scan_ocr", listOf(ToolInput.Files("img", "Photo / scan", Mime.IMAGES)), "Recognize text") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 2048)
            val res = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bmp, 0)).await()
            ToolResult.Text(res.text.ifBlank { "No text found" }, "Recognized text")
        },

        ToolSpec("color_palette", listOf(ToolInput.Files("img", "Image", Mime.IMAGES), ToolInput.Number("n", "Colors", 6.0, 2.0, 16.0)), "Extract palette") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 600)
            val palette = Palette.from(bmp).maximumColorCount(p.int("n", 6) * 2).generate()
            val swatches = palette.swatches.sortedByDescending { it.population }.take(p.int("n", 6))
            if (swatches.isEmpty()) fail("Could not extract colors")
            val sw = 160; val strip = Bitmap.createBitmap(sw * swatches.size, 200, Bitmap.Config.ARGB_8888)
            val c = Canvas(strip); val paint = Paint()
            val total = swatches.sumOf { it.population }.toFloat()
            val lines = swatches.mapIndexed { i, s ->
                paint.color = s.rgb; c.drawRect(i * sw.toFloat(), 0f, (i + 1) * sw.toFloat(), 200f, paint)
                String.format("#%06X  rgb(%d, %d, %d)  %.0f%%", 0xFFFFFF and s.rgb, Color.red(s.rgb), Color.green(s.rgb), Color.blue(s.rgb), 100f * s.population / total)
            }
            val out = saveAs(ctx, strip, "palette_${System.currentTimeMillis()}", "PNG")
            ToolResult.Image(strip, out, lines.joinToString("\n"))
        },
    )
}
