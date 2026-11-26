package com.toolbox.utilities.tools.docx

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Minimal, dependency-free DOCX handling: a .docx is a ZIP archive whose
 * word/document.xml carries the body text inside <w:t> runs. We don't try to
 * preserve rich formatting – text in, text (or a fresh, simply-formatted
 * document) out.
 */
object DocxTools {

    /** Reads the current zip entry but refuses anything over 32 MB, so a crafted .docx can't exhaust memory. */
    private fun java.io.InputStream.readCapped(limit: Int = 32 * 1024 * 1024): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = read(buf)
            if (n < 0) break
            total += n
            if (total > limit) fail("This document is too large to open on this phone.")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun readZipEntry(file: File, entryName: String): String? {
        ZipInputStream(file.inputStream()).use { zin ->
            var e: ZipEntry? = zin.nextEntry
            while (e != null) {
                if (e.name == entryName) return zin.readCapped().toString(Charsets.UTF_8)
                e = zin.nextEntry
            }
        }
        return null
    }

    /** Extracts plain text, paragraph by paragraph, from a docx file. */
    fun extractParagraphs(context: Context, uri: Uri): List<String> {
        val file = FileUtils.copyToCache(context, uri)
        try {
            val xml = readZipEntry(file, "word/document.xml") ?: fail("This doesn't look like a valid .docx file")
            val paragraphs = Regex("<w:p[ >].*?</w:p>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { p ->
                Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL).findAll(p.value).joinToString("") { unescapeXml(it.groupValues[1]) }
            }.toList()
            return paragraphs
        } finally { file.delete() }
    }

    fun extractText(context: Context, uri: Uri): String = extractParagraphs(context, uri).joinToString("\n")

    private fun unescapeXml(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
    private fun escapeXml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    /** Builds a fresh, minimal but valid .docx from plain paragraphs. */
    fun createDocx(context: Context, paragraphs: List<String>, name: String): OutputFile {
        val out = FileUtils.newOutput(context, name)
        val bodyXml = paragraphs.joinToString("") { para ->
            "<w:p><w:r><w:t xml:space=\"preserve\">${escapeXml(para)}</w:t></w:r></w:p>"
        }
        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:body>$bodyXml<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr></w:body>
</w:document>"""
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
        ZipOutputStream(out.outputStream()).use { zos ->
            fun entry(name: String, content: String) { zos.putNextEntry(ZipEntry(name)); zos.write(content.toByteArray(Charsets.UTF_8)); zos.closeEntry() }
            entry("[Content_Types].xml", contentTypes)
            entry("_rels/.rels", rootRels)
            entry("word/document.xml", documentXml)
        }
        return OutputFile(out, Mime.DOCX.first())
    }

    private fun wrapText(text: String, font: PDType1Font, size: Float, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        text.split("\n").forEach { para ->
            if (para.isBlank()) { lines += ""; return@forEach }
            var line = StringBuilder()
            para.split(" ").forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (font.getStringWidth(candidate) / 1000 * size > maxWidth && line.isNotEmpty()) { lines += line.toString(); line = StringBuilder(word) }
                else line = StringBuilder(candidate)
            }
            lines += line.toString()
        }
        return lines
    }

    fun textToPdf(context: Context, text: String, name: String): OutputFile {
        val doc = PDDocument()
        val font = PDType1Font.HELVETICA
        val size = 11f; val margin = 50f
        var page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        var y = page.mediaBox.height - margin
        var cs = PDPageContentStream(doc, page)
        val lines = wrapText(text, font, size, page.mediaBox.width - 2 * margin)
        cs.setFont(font, size)
        cs.beginText(); cs.newLineAtOffset(margin, y); cs.setLeading(size * 1.3f)
        lines.forEach { line ->
            if (y < margin + size) {
                cs.endText(); cs.close()
                page = PDPage(PDRectangle.A4); doc.addPage(page)
                y = page.mediaBox.height - margin
                cs = PDPageContentStream(doc, page); cs.setFont(font, size); cs.beginText(); cs.newLineAtOffset(margin, y); cs.setLeading(size * 1.3f)
            }
            cs.showText(line.ifEmpty { " " }); cs.newLine(); y -= size * 1.3f
        }
        cs.endText(); cs.close()
        val out = FileUtils.newOutput(context, name)
        doc.save(out); doc.close()
        return OutputFile(out, "application/pdf")
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "docx_to_text",
            inputs = listOf(ToolInput.Files("docx", "Word document", Mime.DOCX)),
            actionLabel = "Extract text",
        ) { ctx, p, _ -> ToolResult.Text(extractText(ctx, p.file("docx")).ifBlank { "No text found" }, "Extracted text") },

        ToolSpec(
            id = "docx_to_pdf",
            inputs = listOf(ToolInput.Files("docx", "Word document", Mime.DOCX)),
            actionLabel = "Convert to PDF",
            note = "Converts the text content; original fonts and layout are not preserved.",
        ) { ctx, p, _ ->
            val uri = p.file("docx")
            val text = extractText(ctx, uri)
            val out = textToPdf(ctx, text, FileUtils.baseName(ctx, uri) + ".pdf")
            ToolResult.Files(listOf(out))
        },

        ToolSpec(
            id = "docx_merge",
            inputs = listOf(ToolInput.Files("files", "Word documents (in order)", Mime.DOCX, multiple = true, min = 2)),
            actionLabel = "Merge",
        ) { ctx, p, _ ->
            val paragraphs = p.files("files").flatMapIndexed { i, uri -> extractParagraphs(ctx, uri) + if (i < p.files("files").size - 1) listOf("") else emptyList() }
            val out = createDocx(ctx, paragraphs, "merged_${System.currentTimeMillis()}.docx")
            ToolResult.Files(listOf(out), "${p.files("files").size} documents merged")
        },

        ToolSpec(
            id = "docx_replace",
            inputs = listOf(ToolInput.Files("docx", "Word document", Mime.DOCX), ToolInput.Text("find", "Find"), ToolInput.Text("replace", "Replace with")),
            actionLabel = "Replace",
        ) { ctx, p, _ ->
            val find = p.text("find").ifBlank { fail("Enter text to find") }
            val uri = p.file("docx")
            val paragraphs = extractParagraphs(ctx, uri).map { it.replace(find, p.text("replace")) }
            val out = createDocx(ctx, paragraphs, FileUtils.baseName(ctx, uri) + "_replaced.docx")
            ToolResult.Files(listOf(out))
        },

        ToolSpec(
            id = "docx_strip",
            inputs = listOf(ToolInput.Files("docx", "Word document", Mime.DOCX)),
            actionLabel = "Strip formatting",
            note = "Produces a clean document with plain paragraphs and default styling.",
        ) { ctx, p, _ ->
            val uri = p.file("docx")
            val out = createDocx(ctx, extractParagraphs(ctx, uri), FileUtils.baseName(ctx, uri) + "_plain.docx")
            ToolResult.Files(listOf(out))
        },
    )
}
