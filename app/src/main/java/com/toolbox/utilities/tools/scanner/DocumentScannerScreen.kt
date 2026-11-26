package com.toolbox.utilities.tools.scanner

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.ui.tool.ResultCard
import com.toolbox.utilities.util.FileUtils

/** ML Kit Document Scanner: edge detection, perspective correction, filters – all on-device. */
@Composable
fun DocumentScannerScreen(multiPagePdf: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var pages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var result by remember { mutableStateOf<ToolResult?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val scan = GmsDocumentScanningResult.fromActivityResultIntent(res.data) ?: return@rememberLauncherForActivityResult
        pages = scan.pages?.map { it.imageUri } ?: emptyList()
        val outs = mutableListOf<OutputFile>()
        scan.pdf?.uri?.let { pdf ->
            val f = FileUtils.newOutput(context, "scan_${System.currentTimeMillis()}.pdf")
            FileUtils.open(context, pdf).use { i -> f.outputStream().use { i.copyTo(it) } }
            outs += OutputFile(f, "application/pdf")
        }
        pages.forEachIndexed { i, u ->
            val f = FileUtils.newOutput(context, "scan_${System.currentTimeMillis()}_p${i + 1}.jpg")
            FileUtils.open(context, u).use { s -> f.outputStream().use { s.copyTo(it) } }
            outs += OutputFile(f, "image/jpeg")
        }
        result = ToolResult.Files(outs, if (multiPagePdf) "${pages.size} page(s) scanned to PDF" else "Scanned image ready")
    }

    fun start() {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(if (multiPagePdf) 50 else 1)
            .setResultFormats(if (multiPagePdf) GmsDocumentScannerOptions.RESULT_FORMAT_PDF or GmsDocumentScannerOptions.RESULT_FORMAT_JPEG else GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(context as Activity)
            .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { Toast.makeText(context, "Scanner unavailable: ${it.message}", Toast.LENGTH_LONG).show() }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = if (multiPagePdf) "Multi-page scan → PDF" else "Document scan", onBack = onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("Automatic edge detection, perspective correction and clean-up filters. ${if (multiPagePdf) "Scan as many pages as you like – they are combined into one PDF." else "Single page, saved as an image. Upgrade to Pro for multi-page PDFs."}")
            Button(onClick = { start() }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(50)) {
                Icon(Icons.Rounded.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text(if (pages.isEmpty()) "Start scanning" else "Scan again")
            }
            if (pages.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pages) { u -> AsyncImage(u, null, Modifier.height(180.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Fit) }
            }
            result?.let { ResultCard(it) }
            if (pages.isEmpty()) Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text("Point your camera at a document.\nThe scanner finds the edges for you.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
