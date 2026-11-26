package com.toolbox.utilities.tools.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.ui.tool.ResultCard
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class MarkTool(val label: String, val color: Color, val width: Float) {
    PEN("Pen", Color(0xFF17201B), 4f), HIGHLIGHT("Highlight", Color(0x80FFEB3B), 26f), UNDERLINE("Underline", Color(0xFFE5484D), 4f), NOTE("Note", Color(0xFFF5B400), 0f), SIGN("Signature", Color(0xFF0B3D91), 5f)
}

private data class Stroke2(val tool: MarkTool, val points: List<Offset>, val text: String = "")

/**
 * Sign & annotate: renders a page, lets you draw (pen / highlight / underline / signature) or drop notes,
 * then flattens everything into the PDF with pdfbox.
 */
@Composable
fun PdfMarkupScreen(signMode: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdf by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    val strokes = remember { mutableStateMapOf<Int, List<Stroke2>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var tool by remember { mutableStateOf(if (signMode) MarkTool.SIGN else MarkTool.PEN) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var noteDialog by remember { mutableStateOf<Offset?>(null) }
    var result by remember { mutableStateOf<ToolResult?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun loadPage() {
        val uri = pdf ?: return
        scope.launch(Dispatchers.IO) {
            var bmp: Bitmap? = null
            PdfTools.renderPages(context, uri, 110, listOf(page)) { _, b -> bmp = b }
            withContext(Dispatchers.Main) { pageBmp = bmp }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        pdf = uri; page = 0; strokes.clear(); result = null
        scope.launch(Dispatchers.IO) { val d = PdfTools.load(context, uri); pageCount = d.numberOfPages; d.close(); loadPage() }
    }

    fun toPage(o: Offset, bmp: Bitmap): Offset {
        val scale = minOf(viewSize.width / bmp.width.toFloat(), viewSize.height / bmp.height.toFloat())
        val ox = (viewSize.width - bmp.width * scale) / 2; val oy = (viewSize.height - bmp.height * scale) / 2
        return Offset(((o.x - ox) / scale), ((o.y - oy) / scale))
    }

    fun save() {
        val uri = pdf ?: return
        busy = true
        scope.launch(Dispatchers.IO) {
            val r = runCatching {
                val doc = PdfTools.load(context, uri)
                strokes.forEach { (idx, list) ->
                    if (list.isEmpty()) return@forEach
                    val pg = doc.getPage(idx)
                    val box = pg.mediaBox
                    // Draw annotations into an overlay bitmap at 110 dpi then stamp it (keeps vector text untouched)
                    val scale = 110f / 72f
                    val w = (box.width * scale).toInt(); val h = (box.height * scale).toInt()
                    val overlay = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val c = Canvas(overlay)
                    list.forEach { s ->
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.tool.color.toArgbInt(); strokeWidth = s.tool.width; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                        when (s.tool) {
                            MarkTool.NOTE -> {
                                val pt = s.points.first()
                                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; color = android.graphics.Color.BLACK }
                                val bg = Paint().apply { color = 0xFFFFF176.toInt() }
                                val tw = tp.measureText(s.text) + 16
                                c.drawRoundRect(pt.x, pt.y - 26, pt.x + tw, pt.y + 8, 6f, 6f, bg)
                                c.drawText(s.text, pt.x + 8, pt.y, tp)
                            }
                            MarkTool.UNDERLINE -> { val a = s.points.first(); val b = s.points.last(); c.drawLine(a.x, a.y, b.x, a.y, p) }
                            else -> { val path = android.graphics.Path(); s.points.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }; c.drawPath(path, p) }
                        }
                    }
                    val img = LosslessFactory.createFromImage(doc, overlay)
                    PDPageContentStream(doc, pg, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 1f })
                        cs.drawImage(img, box.lowerLeftX, box.lowerLeftY, box.width, box.height)
                    }
                }
                PdfTools.save(context, doc, FileUtils.baseName(context, uri) + (if (signMode) "_signed" else "_annotated") + ".pdf")
            }
            withContext(Dispatchers.Main) {
                busy = false
                r.onSuccess { result = ToolResult.Files(listOf(it), "Saved with ${strokes.values.sumOf { l -> l.size }} annotation(s)") }.onFailure { Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = if (signMode) "Sign PDF" else "Annotate PDF", onBack = onBack, actions = {
            if (pdf != null) {
                IconButton(onClick = { strokes[page] = strokes[page]?.dropLast(1) ?: emptyList() }) { Icon(Icons.Rounded.Undo, "Undo", tint = Color.White) }
                TextButton(onClick = { save() }, enabled = !busy) { Text(if (busy) "Saving…" else "Save", color = Color.White) }
            }
        })
        if (pdf == null) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard(if (signMode) "Choose a PDF, then draw your signature directly where it belongs. You can also add a date note." else "Choose a PDF and mark it up: freehand pen, highlighter, underline and sticky notes. Everything is flattened into the file when you save.")
            Button(onClick = { picker.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(50)) { Text("Choose PDF") }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkTool.entries.filter { signMode || it != MarkTool.SIGN }.forEach { t -> FilterChip(tool == t, { tool = t }, { Text(t.label) }, shape = RoundedCornerShape(50)) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(MaterialTheme.shapes.medium).background(Color(0xFF9AA5A0)).onSizeChanged { viewSize = it }) {
                val bmp = pageBmp
                if (bmp == null) CircularProgressIndicator(Modifier.align(Alignment.Center)) else {
                    Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    androidx.compose.foundation.Canvas(
                        Modifier.fillMaxSize()
                            .pointerInput(tool, bmp) {
                                if (tool == MarkTool.NOTE) detectTapGestures { noteDialog = toPage(it, bmp) }
                                else detectDragGestures(
                                    onDragStart = { current = listOf(toPage(it, bmp)) },
                                    onDrag = { change, _ -> current = current + toPage(change.position, bmp) },
                                    onDragEnd = { if (current.size > 1) strokes[page] = (strokes[page] ?: emptyList()) + Stroke2(tool, current); current = emptyList() },
                                )
                            },
                    ) {
                        val scale = minOf(size.width / bmp.width, size.height / bmp.height)
                        val ox = (size.width - bmp.width * scale) / 2; val oy = (size.height - bmp.height * scale) / 2
                        fun map(o: Offset) = Offset(ox + o.x * scale, oy + o.y * scale)
                        ((strokes[page] ?: emptyList()) + if (current.size > 1) listOf(Stroke2(tool, current)) else emptyList()).forEach { s ->
                            when (s.tool) {
                                MarkTool.NOTE -> drawCircle(s.tool.color, 10f * scale, map(s.points.first()))
                                MarkTool.UNDERLINE -> { val a = map(s.points.first()); val b = map(s.points.last()); drawLine(s.tool.color, a, Offset(b.x, a.y), s.tool.width * scale, StrokeCap.Round) }
                                else -> { val path = Path(); s.points.forEachIndexed { i, o -> val m = map(o); if (i == 0) path.moveTo(m.x, m.y) else path.lineTo(m.x, m.y) }; drawPath(path, s.tool.color, style = Stroke(s.tool.width * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                FilledTonalButton(onClick = { if (page > 0) { page--; loadPage() } }, enabled = page > 0) { Text("Previous") }
                Text("Page ${page + 1} / $pageCount", style = MaterialTheme.typography.labelLarge)
                FilledTonalButton(onClick = { if (page < pageCount - 1) { page++; loadPage() } }, enabled = page < pageCount - 1) { Text("Next") }
            }
            result?.let { Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { ResultCard(it) } }
        }
    }

    noteDialog?.let { pos ->
        var text by remember { mutableStateOf(if (signMode) java.text.DateFormat.getDateInstance().format(java.util.Date()) else "") }
        AlertDialog(onDismissRequest = { noteDialog = null }, title = { Text("Add note") },
            text = { OutlinedTextField(text, { text = it }, placeholder = { Text("Note text") }) },
            confirmButton = { TextButton(onClick = { if (text.isNotBlank()) strokes[page] = (strokes[page] ?: emptyList()) + Stroke2(MarkTool.NOTE, listOf(pos), text); noteDialog = null }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { noteDialog = null }) { Text("Cancel") } })
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
