package com.toolbox.utilities.tools.extra

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.util.FileUtils
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.tasks.await
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Tools added in 1.3: target-size PDF compression and ID / passport photos. */
object ExtraTools {

    // ---------- Compress PDF to a target size ----------

    /** Re-encodes every embedded image as JPEG at [quality] (0..1), downscaled so its long side is at most [maxDim]. */
    private fun recompress(doc: PDDocument, quality: Float, maxDim: Int) {
        doc.pages.forEach { page ->
            val res = page.resources ?: return@forEach
            res.xObjectNames.toList().forEach { name ->
                runCatching {
                    val xo = res.getXObject(name)
                    if (xo is PDImageXObject) {
                        var bmp = xo.image
                        val scale = max(bmp.width, bmp.height).toFloat() / maxDim
                        if (scale > 1f) bmp = Bitmap.createScaledBitmap(bmp, (bmp.width / scale).toInt(), (bmp.height / scale).toInt(), true)
                        res.put(name, JPEGFactory.createFromImage(doc, bmp, quality))
                    }
                }
            }
        }
    }

    // Quality / max-dimension steps from gentle to aggressive.
    private val steps = listOf(85 to 2000, 72 to 1600, 60 to 1300, 50 to 1100, 40 to 900, 32 to 750, 25 to 640, 18 to 520)

    private suspend fun compressToTarget(ctx: Context, uri: Uri, targetBytes: Long, progress: (Float) -> Unit): ToolResult {
        val src = FileUtils.copyToCache(ctx, uri)
        val before = src.length()
        val base = FileUtils.baseName(ctx, uri)
        try {
            if (before <= targetBytes) {
                val copy = FileUtils.newOutput(ctx, "${base}_compressed.pdf"); src.copyTo(copy, overwrite = true)
                return ToolResult.Files(listOf(OutputFile(copy, "application/pdf")), "Already ${FileUtils.humanSize(before)} — under your target, so it was left as is.")
            }
            var best: File? = null
            var hit = false
            for ((i, step) in steps.withIndex()) {
                progress(i / steps.size.toFloat())
                val doc = PDDocument.load(src)
                recompress(doc, step.first / 100f, step.second)
                val tmp = File(src.parentFile, "attempt_${i}_${System.nanoTime()}.pdf")
                doc.save(tmp); doc.close()
                val prev = best
                if (prev == null || tmp.length() < prev.length()) { prev?.delete(); best = tmp } else tmp.delete()
                if ((best?.length() ?: Long.MAX_VALUE) <= targetBytes) { hit = true; break }
            }
            val smallest = best ?: fail("Couldn't compress this PDF")
            val out = FileUtils.newOutput(ctx, "${base}_compressed.pdf")
            smallest.copyTo(out, overwrite = true); smallest.delete()
            progress(1f)
            val summary = if (hit) "${FileUtils.humanSize(before)} → ${FileUtils.humanSize(out.length())} (target ${FileUtils.humanSize(targetBytes)} reached)"
            else "${FileUtils.humanSize(before)} → ${FileUtils.humanSize(out.length())}. This is as small as image recompression can make it — the target ${FileUtils.humanSize(targetBytes)} wasn't reachable (text-only or very large PDFs can't shrink further)."
            return ToolResult.Files(listOf(OutputFile(out, "application/pdf")), summary)
        } finally { src.delete() }
    }

    // ---------- ID / passport photo ----------

    private data class Size(val label: String, val w: Int, val h: Int)
    private val sizes = listOf(
        Size("35 × 45 mm (most passports & visas)", 413, 531),
        Size("2 × 2 in (US passport / visa)", 600, 600),
        Size("25 × 30 mm (small ID)", 295, 354),
        Size("Square 600 × 600 px (online forms)", 600, 600),
    )

    private val backgrounds = mapOf(
        "White" to Color.WHITE, "Light grey" to Color.rgb(224, 224, 224), "Light blue" to Color.rgb(176, 208, 240),
    )

    private suspend fun idPhoto(ctx: Context, uri: Uri, size: Size, bgName: String, removeBg: Boolean, sheet: Boolean, progress: (Float) -> Unit): ToolResult {
        var bmp = FileUtils.loadBitmap(ctx, uri, 2048)
        progress(0.15f)
        val bg = backgrounds[bgName]
        if (removeBg && bg != null) {
            val cut = ImageTools.removeBackground(bmp)
            val flat = Bitmap.createBitmap(cut.width, cut.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply { drawColor(bg); drawBitmap(cut, 0f, 0f, null) }
            cut.recycle(); bmp.recycle(); bmp = flat
        }
        progress(0.5f)

        // Find the face to centre the crop on it.
        val detector = FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build())
        val face = try { detector.process(InputImage.fromBitmap(bmp, 0)).await().maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } } finally { detector.close() }
        progress(0.7f)

        val aspect = size.w.toFloat() / size.h
        val cropH: Float; val centerX: Float; val top: Float
        if (face != null) {
            val b = face.boundingBox
            cropH = b.height() * 1.95f            // head + hair + shoulders, roughly passport framing
            centerX = b.exactCenterX()
            top = b.exactCenterY() - cropH * 0.46f // eyes near the upper-middle of the frame
        } else {
            cropH = minOf(bmp.height.toFloat(), bmp.width / aspect)
            centerX = bmp.width / 2f
            top = (bmp.height - cropH) / 2f
        }
        val cropW = cropH * aspect
        val left = centerX - cropW / 2f

        val photo = Bitmap.createBitmap(size.w, size.h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(bg ?: Color.WHITE)
        val m = Matrix().apply { postTranslate(-left, -top); postScale(size.w / cropW, size.h / cropH) }
        canvas.drawBitmap(bmp, m, Paint(Paint.FILTER_BITMAP_FLAG))
        bmp.recycle()

        val base = FileUtils.baseName(ctx, uri)
        val single = ImageTools.saveAs(ctx, photo, "${base}_id", "JPG", 95)
        val note = (if (face == null) "No face detected — centre-cropped instead. " else "") + "${size.w}×${size.h} px (300 dpi)."
        if (!sheet) { progress(1f); return ToolResult.Image(photo, single, note) }

        // 4 × 6 in print sheet (1800 × 1200 px at 300 dpi), as many copies as fit.
        val gap = 24
        val cols = max(1, (1800 - gap) / (size.w + gap)); val rows = max(1, (1200 - gap) / (size.h + gap))
        val sheetBmp = Bitmap.createBitmap(1800, 1200, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheetBmp).apply { drawColor(Color.WHITE) }
        val gridW = cols * size.w + (cols - 1) * gap; val gridH = rows * size.h + (rows - 1) * gap
        val x0 = (1800 - gridW) / 2; val y0 = (1200 - gridH) / 2
        val line = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 1f }
        for (r in 0 until rows) for (c in 0 until cols) {
            val x = x0 + c * (size.w + gap); val y = y0 + r * (size.h + gap)
            sc.drawBitmap(photo, null, Rect(x, y, x + size.w, y + size.h), null)
            sc.drawRect(x.toFloat(), y.toFloat(), (x + size.w).toFloat(), (y + size.h).toFloat(), line)
        }
        val sheetFile = ImageTools.saveAs(ctx, sheetBmp, "${base}_print_4x6", "JPG", 95)
        progress(1f)
        return ToolResult.Files(listOf(single, sheetFile), "$note Plus a 4×6 in sheet with ${cols * rows} copies — print it at 100% / actual size.")
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "pdf_compress_target",
            inputs = listOf(
                ToolInput.Files("pdf", "PDF file", Mime.PDF),
                ToolInput.Number("targetKb", "Target size", 200.0, 50.0, 10_000.0, 10.0, "KB"),
            ),
            actionLabel = "Compress to size",
            note = "Tries gentler settings first and only gets more aggressive until the file fits. Works by recompressing images — text-only PDFs won't shrink much.",
        ) { ctx, p, progress ->
            compressToTarget(ctx, p.file("pdf"), (p.number("targetKb", 200.0) * 1024).roundToInt().toLong(), progress)
        },
        ToolSpec(
            id = "id_photo",
            inputs = listOf(
                ToolInput.Files("img", "Front-facing photo", Mime.IMAGES),
                ToolInput.Choice("size", "Photo size", sizes.map { it.label }),
                ToolInput.Choice("bg", "Background", backgrounds.keys.toList()),
                ToolInput.Toggle("removeBg", "Replace the background", true),
                ToolInput.Toggle("sheet", "Also make a 4×6 in print sheet", true),
            ),
            actionLabel = "Make photo",
            note = "Runs fully on your phone. Use a plain, evenly lit photo, face straight to the camera — and check the result against your country's photo rules before submitting.",
        ) { ctx, p, progress ->
            val size = sizes.firstOrNull { it.label == p.text("size") } ?: sizes.first()
            idPhoto(ctx, p.file("img"), size, p.text("bg", "White"), p.bool("removeBg", true), p.bool("sheet", true), progress)
        },
    )
}
