package com.toolbox.utilities.tools.qr

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@kotlin.OptIn(ExperimentalPermissionsApi::class)
@Composable
fun QrScanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val permission = rememberPermissionState(Manifest.permission.CAMERA)
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var result by remember { mutableStateOf<Barcode?>(null) }
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!permission.status.isGranted) permission.launchPermissionRequest() }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        GreenHeader(title = "Scan", onBack = onBack)
        Box(Modifier.weight(1f)) {
            if (permission.status.isGranted) {
                AndroidView(factory = { ctx ->
                    val view = PreviewView(ctx)
                    val executor = Executors.newSingleThreadExecutor()
                    val scanner = BarcodeScanning.getClient()
                    ProcessCameraProvider.getInstance(ctx).let { future ->
                        future.addListener({
                            val provider = future.get()
                            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                            analysis.setAnalyzer(executor) { proxy ->
                                val media = proxy.image
                                if (media == null || paused) { proxy.close(); return@setAnalyzer }
                                scanner.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                                    .addOnSuccessListener { codes ->
                                        codes.firstOrNull()?.let { code ->
                                            if (!paused) {
                                                paused = true; result = code
                                                scope.launch { prefs.addHistory("scan", typeLabel(code), code.rawValue ?: code.displayValue ?: "") }
                                            }
                                        }
                                    }
                                    .addOnCompleteListener { proxy.close() }
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                    view
                }, modifier = Modifier.fillMaxSize())
                ScannerOverlay()
            } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = { permission.launchPermissionRequest() }) { Text("Allow camera") }
            }

            this@Column.AnimatedVisibility(visible = result != null, modifier = Modifier.align(Alignment.BottomCenter)) {
                val code = result ?: return@AnimatedVisibility
                val value = code.rawValue ?: code.displayValue ?: ""
                Surface(Modifier.padding(16.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                    Column(Modifier.padding(16.dp)) {
                        Text(typeLabel(code), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 6, modifier = Modifier.padding(vertical = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { clipboard.setText(AnnotatedString(value)); Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy") }
                            if (code.valueType == Barcode.TYPE_URL || value.startsWith("http")) FilledTonalButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value))) } }) { Icon(Icons.Rounded.OpenInNew, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Open") }
                            if (code.valueType == Barcode.TYPE_WIFI) FilledTonalButton(onClick = { context.startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)) }) { Text("Wi-Fi settings") }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = { result = null; paused = false }, shape = RoundedCornerShape(50)) { Text("Scan again") }
                        }
                    }
                }
            }
        }
    }
}

private fun typeLabel(code: Barcode) = when (code.valueType) {
    Barcode.TYPE_URL -> "Website"; Barcode.TYPE_WIFI -> "Wi-Fi network"; Barcode.TYPE_CONTACT_INFO -> "Contact"; Barcode.TYPE_EMAIL -> "Email"
    Barcode.TYPE_PHONE -> "Phone"; Barcode.TYPE_SMS -> "SMS"; Barcode.TYPE_GEO -> "Location"; Barcode.TYPE_PRODUCT -> "Product barcode"; Barcode.TYPE_ISBN -> "ISBN"
    Barcode.TYPE_CALENDAR_EVENT -> "Calendar event"; else -> if (code.format == Barcode.FORMAT_QR_CODE) "QR code" else "Barcode"
}

@Composable
private fun ScannerOverlay() {
    val anim = rememberInfiniteTransition(label = "scan").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "line")
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension * 0.65f
        val left = (size.width - s) / 2; val top = (size.height - s) / 2 - size.height * 0.08f
        val len = s * 0.15f; val stroke = Stroke(8f, cap = StrokeCap.Round)
        val c = Color.White
        listOf(Offset(left, top), Offset(left + s, top), Offset(left, top + s), Offset(left + s, top + s)).forEachIndexed { i, o ->
            val dx = if (i % 2 == 0) 1 else -1; val dy = if (i < 2) 1 else -1
            drawLine(c, o, Offset(o.x + dx * len, o.y), stroke.width, StrokeCap.Round)
            drawLine(c, o, Offset(o.x, o.y + dy * len), stroke.width, StrokeCap.Round)
        }
        drawRect(Color(0xFF4CCB84).copy(alpha = 0.8f), Offset(left + 12, top + 12 + (s - 24) * anim.value), Size(s - 24, 3f))
    }
}

@Composable
fun QrGenerateScreen(isPro: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var type by remember { mutableStateOf("Text") }
    val f = remember { mutableStateMapOf<String, String>() }
    var bmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val types = listOf("Text", "URL", "Wi-Fi", "Contact", "Email", "Phone", "SMS", "Barcode")

    fun content(): String = when (type) {
        "URL" -> f["url"].orEmpty().let { if (it.startsWith("http")) it else "https://$it" }
        "Wi-Fi" -> QrTools.wifi(f["ssid"].orEmpty(), f["pw"].orEmpty(), f["sec"] ?: "WPA", f["hidden"] == "true")
        "Contact" -> QrTools.vcard(f["name"].orEmpty(), f["phone"].orEmpty(), f["email"].orEmpty(), f["org"].orEmpty(), f["web"].orEmpty())
        "Email" -> "mailto:${f["email"]}?subject=${Uri.encode(f["subject"].orEmpty())}&body=${Uri.encode(f["body"].orEmpty())}"
        "Phone" -> "tel:${f["phone"]}"
        "SMS" -> "smsto:${f["phone"]}:${f["body"].orEmpty()}"
        else -> f["text"].orEmpty()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = "Generate QR", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { t -> FilterChip(selected = type == t, onClick = { type = t; bmp = null }, label = { Text(t) }, shape = RoundedCornerShape(50)) }
            }
            @Composable fun field(key: String, label: String, multi: Boolean = false) = OutlinedTextField(f[key] ?: "", { f[key] = it }, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = !multi, minLines = if (multi) 3 else 1, shape = MaterialTheme.shapes.small)
            when (type) {
                "Text" -> field("text", "Text", true)
                "URL" -> field("url", "Website address")
                "Wi-Fi" -> { field("ssid", "Network name (SSID)"); field("pw", "Password")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("WPA", "WEP", "nopass").forEach { s -> FilterChip((f["sec"] ?: "WPA") == s, { f["sec"] = s }, { Text(if (s == "nopass") "Open" else s) }) } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(f["hidden"] == "true", { f["hidden"] = it.toString() }); Spacer(Modifier.width(8.dp)); Text("Hidden network") } }
                "Contact" -> { field("name", "Full name"); field("phone", "Phone"); field("email", "Email"); field("org", "Company"); field("web", "Website") }
                "Email" -> { field("email", "To"); field("subject", "Subject"); field("body", "Message", true) }
                "Phone" -> field("phone", "Phone number")
                "SMS" -> { field("phone", "Phone number"); field("body", "Message", true) }
                "Barcode" -> { field("text", "Numbers / text (Code 128)"); InfoCard("Product barcodes (EAN-13) need exactly 12 digits; use Code 128 for free text.") }
            }
            Button(onClick = {
                error = null
                runCatching {
                    val c = content().ifBlank { throw Exception("Enter some content first") }
                    bmp = QrTools.encode(c, 768, if (type == "Barcode") BarcodeFormat.CODE_128 else BarcodeFormat.QR_CODE)
                }.onFailure { error = it.message }
            }, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) { Text("Generate") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            bmp?.let { b ->
                Surface(shape = MaterialTheme.shapes.medium, color = Color.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(b.asImageBitmap(), null, Modifier.fillMaxWidth(0.8f).clip(MaterialTheme.shapes.small))
                        Text(content(), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Color.DarkGray, maxLines = 3, modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { val out = ImageTools.saveAs(context, b, "qr_${System.currentTimeMillis()}", "PNG"); FileUtils.saveToDevice(context, out.file, "image/png"); Toast.makeText(context, "Saved to Pictures/Toolbox", Toast.LENGTH_SHORT).show() }, shape = RoundedCornerShape(50)) { Text("Save") }
                            FilledTonalButton(onClick = { val out = ImageTools.saveAs(context, b, "qr_${System.currentTimeMillis()}", "PNG"); FileUtils.share(context, listOf(out.file), "image/png") }, shape = RoundedCornerShape(50)) { Icon(Icons.Rounded.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share") }
                        }
                    }
                }
            }
            if (!isPro) InfoCard("Need many codes at once? Batch generate is part of Toolbox Pro.")
            Spacer(Modifier.height(24.dp))
        }
    }
}
