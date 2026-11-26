package com.toolbox.utilities.tools.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.tasks.await
import kotlin.math.cos
import kotlin.math.sin

object PdfTools {

    fun load(context: Context, uri: Uri, password: String? = null): PDDocument =
        FileUtils.open(context, uri).use { PDDocument.load(it, password) }

    fun save(context: Context, doc: PDDocument, name: String): OutputFile {
        val out = FileUtils.newOutput(context, name)
        doc.save(out); doc.close()
        return OutputFile(out, "application/pdf")
    }

    /** "1-3,5,8-" style ranges → zero-based page indices */
    fun parseRanges(spec: String, pageCount: Int): List<Int> {
        if (spec.isBlank()) return (0 until pageCount).toList()
        val result = linkedSetOf<Int>()
        spec.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
            if (part.contains("-")) {
                val a = part.substringBefore("-").trim().toIntOrNull() ?: 1
                val b = part.substringAfter("-").trim().toIntOrNull() ?: pageCount
                for (p in a..b) if (p in 1..pageCount) result += p - 1
            } else part.toIntOrNull()?.let { if (it in 1..pageCount) result += it - 1 }
        }
        if (result.isEmpty()) fail("No valid pages in \"$spec\" (document has $pageCount pages)")
        return result.toList()
    }

    fun pageCount(context: Context, uri: Uri): Int {
        val f = FileUtils.copyToCache(context, uri)
        try {
            ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd -> PdfRenderer(pfd).use { return it.pageCount } }
        } finally { f.delete() }
    }

    fun renderPages(context: Context, uri: Uri, dpi: Int = 150, pages: List<Int>? = null, onPage: (Int, Bitmap) -> Unit) {
        val file = FileUtils.copyToCache(context, uri)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val indices = pages ?: (0 until renderer.pageCount).toList()
                indices.forEach { i ->
                    renderer.openPage(i).use { page ->
                        val scale = dpi / 72f
                        val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        onPage(i, bmp)
                    }
                }
            }
        }
        file.delete()
    }

    fun imagesToPdf(context: Context, uris: List<Uri>, name: String, fitPage: Boolean): OutputFile {
        val doc = PDDocument()
        uris.forEach { uri ->
            val bmp = FileUtils.loadBitmap(context, uri, 2500)
            val img = JPEGFactory.createFromImage(doc, bmp, 0.9f)
            val page = if (fitPage) PDPage(PDRectangle.A4) else PDPage(PDRectangle(bmp.width.toFloat(), bmp.height.toFloat()))
            doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                val box = page.mediaBox
                if (fitPage) {
                    val margin = 24f
                    val scale = minOf((box.width - 2 * margin) / bmp.width, (box.height - 2 * margin) / bmp.height)
                    val w = bmp.width * scale; val h = bmp.height * scale
                    cs.drawImage(img, (box.width - w) / 2, (box.height - h) / 2, w, h)
                } else cs.drawImage(img, 0f, 0f, box.width, box.height)
            }
            bmp.recycle()
        }
        return save(context, doc, name)
    }

    val imagesToPdfSpec = ToolSpec(
        id = "images_to_pdf",
        inputs = listOf(ToolInput.Files("images", "Images (in order)", Mime.IMAGES, multiple = true), ToolInput.Toggle("fit", "Fit to A4 page", true)),
        actionLabel = "Create PDF",
    ) { ctx, p, _ ->
        val out = imagesToPdf(ctx, p.files("images"), "images_${System.currentTimeMillis()}.pdf", p.bool("fit", true))
        ToolResult.Files(listOf(out), "${p.files("images").size} images → 1 PDF")
    }

    val pdfToImagesSpec = ToolSpec(
        id = "pdf_to_images",
        inputs = listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Text("pages", "Pages (e.g. 1-3,5) – empty = all"),
            ToolInput.Choice("format", "Format", listOf("JPG", "PNG")),
            ToolInput.Number("dpi", "Resolution", 150.0, 72.0, 300.0, 1.0, "dpi"),
        ),
        actionLabel = "Export images",
    ) { ctx, p, progress ->
        val uri = p.file("pdf")
        val base = FileUtils.baseName(ctx, uri)
        val ext = p.text("format", "JPG").lowercase()
        val outputs = mutableListOf<OutputFile>()
        val pages = parseRanges(p.text("pages"), pageCount(ctx, uri))
        renderPages(ctx, uri, p.int("dpi", 150), pages) { i, bmp ->
            val file = FileUtils.newOutput(ctx, "${base}_page${i + 1}.$ext")
            FileUtils.saveBitmap(bmp, file, FileUtils.formatFor(ext), 90)
            outputs += OutputFile(file, FileUtils.mimeFor(ext))
            bmp.recycle()
            progress(outputs.size.toFloat() / pages.size)
        }
        ToolResult.Files(outputs, "${outputs.size} page images")
    }

    val specs: List<ToolSpec> = listOf(
        pdfToImagesSpec,
        imagesToPdfSpec,

        ToolSpec("pdf_merge", listOf(ToolInput.Files("pdfs", "PDF files (in order)", Mime.PDF, multiple = true, min = 2)), "Merge") { ctx, p, _ ->
            val merger = PDFMergerUtility()
            val out = FileUtils.newOutput(ctx, "merged_${System.currentTimeMillis()}.pdf")
            p.files("pdfs").forEach { merger.addSource(FileUtils.copyToCache(ctx, it)) }
            merger.destinationFileName = out.absolutePath
            merger.mergeDocuments(null)
            ToolResult.Files(listOf(OutputFile(out, "application/pdf")), "${p.files("pdfs").size} files merged")
        },

        ToolSpec("pdf_split", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Choice("mode", "Split mode", listOf("Every page", "Page ranges", "Every N pages")),
            ToolInput.Text("ranges", "Ranges (e.g. 1-3, 4-6) or N", placeholder = "1-3, 4-6"),
        ), "Split") { ctx, p, progress ->
            val doc = load(ctx, p.file("pdf"))
            val base = FileUtils.baseName(ctx, p.file("pdf"))
            val n = doc.numberOfPages
            val groups: List<List<Int>> = when (p.text("mode", "Every page")) {
                "Every page" -> (0 until n).map { listOf(it) }
                "Every N pages" -> { val k = p.text("ranges").trim().toIntOrNull() ?: fail("Enter N"); (0 until n).chunked(k) }
                else -> p.text("ranges").split(",").filter { it.isNotBlank() }.map { parseRanges(it, n) }
            }
            val outs = groups.mapIndexed { gi, pages ->
                val d = PDDocument()
                pages.forEach { d.importPage(doc.getPage(it)) }
                progress((gi + 1f) / groups.size)
                save(ctx, d, "${base}_part${gi + 1}.pdf")
            }
            doc.close()
            ToolResult.Files(outs, "${outs.size} parts")
        },

        ToolSpec("pdf_reorder", listOf(ToolInput.Files("pdf", "PDF file", Mime.PDF), ToolInput.Text("order", "New order (e.g. 3,1,2,4)", placeholder = "3,1,2")), "Reorder") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val order = parseRanges(p.text("order"), doc.numberOfPages)
            val d = PDDocument()
            order.forEach { d.importPage(doc.getPage(it)) }
            (0 until doc.numberOfPages).filter { it !in order }.forEach { d.importPage(doc.getPage(it)) }
            val out = save(ctx, d, FileUtils.baseName(ctx, p.file("pdf")) + "_reordered.pdf")
            doc.close()
            ToolResult.Files(listOf(out))
        },

        ToolSpec("pdf_delete", listOf(ToolInput.Files("pdf", "PDF file", Mime.PDF), ToolInput.Text("pages", "Pages to delete (e.g. 2,5-6)", placeholder = "2,5-6")), "Delete pages") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val del = parseRanges(p.text("pages"), doc.numberOfPages).sortedDescending()
            if (del.size >= doc.numberOfPages) fail("Cannot delete every page")
            del.forEach { doc.removePage(it) }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_edited.pdf")), "${del.size} pages removed")
        },

        ToolSpec("pdf_rotate", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Choice("angle", "Rotate", listOf("90° clockwise", "180°", "90° counter-clockwise")),
            ToolInput.Text("pages", "Pages (empty = all)"),
        ), "Rotate") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val delta = when (p.text("angle")) { "180°" -> 180; "90° counter-clockwise" -> 270; else -> 90 }
            parseRanges(p.text("pages"), doc.numberOfPages).forEach { i -> val pg = doc.getPage(i); pg.rotation = (pg.rotation + delta) % 360 }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_rotated.pdf")))
        },

        ToolSpec("pdf_crop", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Number("top", "Top margin to trim", 0.0, 0.0, 300.0, 1.0, "pt"),
            ToolInput.Number("bottom", "Bottom margin to trim", 0.0, 0.0, 300.0, 1.0, "pt"),
            ToolInput.Number("left", "Left margin to trim", 0.0, 0.0, 300.0, 1.0, "pt"),
            ToolInput.Number("right", "Right margin to trim", 0.0, 0.0, 300.0, 1.0, "pt"),
        ), "Crop") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            doc.pages.forEach { pg ->
                val m = pg.mediaBox
                pg.cropBox = PDRectangle(
                    m.lowerLeftX + p.number("left").toFloat(), m.lowerLeftY + p.number("bottom").toFloat(),
                    m.width - p.number("left").toFloat() - p.number("right").toFloat(),
                    m.height - p.number("top").toFloat() - p.number("bottom").toFloat()
                )
            }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_cropped.pdf")))
        },

        ToolSpec("pdf_compress", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Number("quality", "Image quality", 55.0, 20.0, 90.0, 5.0, "%"),
            ToolInput.Number("maxDim", "Max image size", 1400.0, 600.0, 3000.0, 100.0, "px"),
        ), "Compress") { ctx, p, progress ->
            val src = FileUtils.copyToCache(ctx, p.file("pdf"))
            val before = src.length()
            val doc = PDDocument.load(src)
            val q = (p.number("quality", 55.0) / 100f).toFloat()
            val maxDim = p.int("maxDim", 1400)
            val total = doc.numberOfPages
            doc.pages.forEachIndexed { idx, page ->
                val res = page.resources ?: return@forEachIndexed
                res.xObjectNames.toList().forEach { name ->
                    runCatching {
                        val xo = res.getXObject(name)
                        if (xo is PDImageXObject) {
                            var bmp = xo.image
                            val scale = maxOf(bmp.width, bmp.height).toFloat() / maxDim
                            if (scale > 1f) bmp = Bitmap.createScaledBitmap(bmp, (bmp.width / scale).toInt(), (bmp.height / scale).toInt(), true)
                            res.put(name, JPEGFactory.createFromImage(doc, bmp, q))
                        }
                    }
                }
                progress((idx + 1f) / total)
            }
            val out = save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_compressed.pdf")
            src.delete()
            ToolResult.Files(listOf(out), "${FileUtils.humanSize(before)} → ${FileUtils.humanSize(out.file.length())}")
        },

        ToolSpec("pdf_protect", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Text("user", "Password to open", password = true),
            ToolInput.Text("owner", "Owner password (optional)", password = true),
            ToolInput.Toggle("noPrint", "Disallow printing", false),
            ToolInput.Toggle("noCopy", "Disallow copying text", false),
        ), "Protect") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val user = p.text("user").ifBlank { fail("Enter a password") }
            val ap = AccessPermission().apply { setCanPrint(!p.bool("noPrint")); setCanExtractContent(!p.bool("noCopy")) }
            val policy = StandardProtectionPolicy(p.text("owner").ifBlank { user }, user, ap).apply { encryptionKeyLength = 128 }
            doc.protect(policy)
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_protected.pdf")))
        },

        ToolSpec("pdf_unlock", listOf(ToolInput.Files("pdf", "Protected PDF", Mime.PDF), ToolInput.Text("password", "Current password", password = true)), "Remove password") { ctx, p, _ ->
            val doc = runCatching { load(ctx, p.file("pdf"), p.text("password")) }.getOrElse { fail("Wrong password or unsupported encryption") }
            doc.isAllSecurityToBeRemoved = true
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_unlocked.pdf")))
        },

        ToolSpec("pdf_watermark", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Text("text", "Watermark text", default = "CONFIDENTIAL"),
            ToolInput.Number("size", "Font size", 48.0, 12.0, 120.0, 2.0, "pt"),
            ToolInput.Number("opacity", "Opacity", 25.0, 5.0, 100.0, 5.0, "%"),
            ToolInput.Toggle("diagonal", "Diagonal", true),
        ), "Add watermark") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val font = PDType1Font.HELVETICA_BOLD
            val text = p.text("text", "CONFIDENTIAL")
            val size = p.number("size", 48.0).toFloat()
            val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = (p.number("opacity", 25.0) / 100f).toFloat() }
            doc.pages.forEach { page ->
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(gs)
                    cs.setNonStrokingColor(120, 120, 120)
                    val w = font.getStringWidth(text) / 1000 * size
                    val box = page.mediaBox
                    val angle = if (p.bool("diagonal", true)) Math.toRadians(35.0) else 0.0
                    val cx = box.width / 2; val cy = box.height / 2
                    val x = cx - (w / 2) * cos(angle).toFloat(); val y = cy - (w / 2) * sin(angle).toFloat()
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.setTextMatrix(Matrix.getRotateInstance(angle, x, y))
                    cs.showText(text)
                    cs.endText()
                }
            }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_watermarked.pdf")))
        },

        ToolSpec("pdf_page_numbers", listOf(
            ToolInput.Files("pdf", "PDF file", Mime.PDF),
            ToolInput.Choice("pos", "Position", listOf("Bottom center", "Bottom right", "Top right", "Top center")),
            ToolInput.Choice("style", "Style", listOf("1", "Page 1", "1 / N")),
            ToolInput.Number("start", "Start number", 1.0, 1.0, 999.0),
        ), "Add numbers") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val n = doc.numberOfPages
            val font = PDType1Font.HELVETICA
            doc.pages.forEachIndexed { i, page ->
                val num = i + p.int("start", 1)
                val label = when (p.text("style", "1")) { "Page 1" -> "Page $num"; "1 / N" -> "$num / ${n + p.int("start", 1) - 1}"; else -> "$num" }
                val w = font.getStringWidth(label) / 1000 * 11
                val box = page.mediaBox
                val (x, y) = when (p.text("pos")) {
                    "Bottom right" -> box.width - w - 36 to 24f
                    "Top right" -> box.width - w - 36 to box.height - 30
                    "Top center" -> (box.width - w) / 2 to box.height - 30
                    else -> (box.width - w) / 2 to 24f
                }
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.beginText(); cs.setFont(font, 11f); cs.setNonStrokingColor(60, 60, 60); cs.newLineAtOffset(x, y); cs.showText(label); cs.endText()
                }
            }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_numbered.pdf")))
        },

        ToolSpec("pdf_fill_form", listOf(
            ToolInput.Files("pdf", "PDF form", Mime.PDF),
            ToolInput.Text("values", "Field values (one per line: name = value)", placeholder = "Name = Jane Doe\nEmail = jane@mail.com", multiline = true),
            ToolInput.Toggle("flatten", "Flatten (make read-only)", false),
        ), "Fill form", note = "Run once with empty values to list the field names.") { ctx, p, _ ->
            val doc = load(ctx, p.file("pdf"))
            val form = doc.documentCatalog.acroForm ?: fail("This PDF has no fillable form fields")
            val values = p.text("values").lines().mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
            if (values.isEmpty()) {
                val list = form.fieldTree.joinToString("\n") { "• ${it.fullyQualifiedName}  (${it.fieldType})" }
                doc.close()
                return@ToolSpec ToolResult.Text(list.ifBlank { "No fields found" }, "Fields in this form")
            }
            var filled = 0
            values.forEach { (k, v) -> form.getField(k)?.let { runCatching { it.setValue(v); filled++ } } }
            if (p.bool("flatten")) runCatching { form.flatten() }
            ToolResult.Files(listOf(save(ctx, doc, FileUtils.baseName(ctx, p.file("pdf")) + "_filled.pdf")), "$filled fields filled")
        },

        ToolSpec("pdf_ocr", listOf(ToolInput.Files("pdf", "PDF file", Mime.PDF), ToolInput.Text("pages", "Pages (empty = all)")), "Recognize text") { ctx, p, progress ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val sb = StringBuilder()
            val bitmaps = mutableListOf<Pair<Int, Bitmap>>()
            val pages = parseRanges(p.text("pages"), pageCount(ctx, p.file("pdf")))
            renderPages(ctx, p.file("pdf"), 200, pages) { i, bmp -> bitmaps += i to bmp }
            bitmaps.forEachIndexed { idx, (i, bmp) ->
                val res = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
                sb.append("——— Page ${i + 1} ———\n").append(res.text).append("\n\n")
                bmp.recycle()
                progress((idx + 1f) / bitmaps.size)
            }
            ToolResult.Text(sb.toString().ifBlank { "No text recognized" }, "Recognized text")
        },
    )
}
