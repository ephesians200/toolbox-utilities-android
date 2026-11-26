package com.toolbox.utilities.tools.color

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.util.FileUtils

@Composable
fun ColorPickerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val history = remember { mutableStateListOf<Int>() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { bitmap = FileUtils.loadBitmap(context, it, 1600); picked = null } }
    val swatch by animateColorAsState(picked?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant, label = "swatch")

    fun pick(x: Float, y: Float) {
        val b = bitmap ?: return
        if (viewSize.width == 0) return
        val scale = minOf(viewSize.width / b.width.toFloat(), viewSize.height / b.height.toFloat())
        val dw = b.width * scale; val dh = b.height * scale
        val ox = (viewSize.width - dw) / 2; val oy = (viewSize.height - dh) / 2
        val px = ((x - ox) / scale).toInt().coerceIn(0, b.width - 1); val py = ((y - oy) / scale).toInt().coerceIn(0, b.height - 1)
        picked = b.getPixel(px, py) or (0xFF shl 24)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = "Color picker", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { picker.launch(arrayOf("image/*")) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text(if (bitmap == null) "Choose a photo" else "Choose another photo") }
            bitmap?.let { b ->
                Box(
                    Modifier.fillMaxWidth().height(340.dp).clip(MaterialTheme.shapes.medium).background(Color.Black)
                        .onSizeChanged { viewSize = it }
                        .pointerInput(b) { detectTapGestures { pick(it.x, it.y); picked?.let { c -> history.remove(c); history.add(0, c) } } }
                        .pointerInput(b) { detectDragGestures(onDragEnd = { picked?.let { c -> history.remove(c); history.add(0, c) } }) { change, _ -> pick(change.position.x, change.position.y) } },
                ) { Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                InfoCard("Tap or drag on the photo to pick a color.")
            } ?: InfoCard("Pick any color from a photo, screenshot or design. Values are shown as HEX, RGB, HSL, HSV and CMYK.")
            picked?.let { c ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(swatch))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ColorTools.describe(c), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                            TextButton(onClick = { clipboard.setText(AnnotatedString(String.format("#%06X", 0xFFFFFF and c))); Toast.makeText(context, "HEX copied", Toast.LENGTH_SHORT).show() }) { Text("Copy HEX") }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                Text("Recent picks", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    history.take(8).forEach { c -> Box(Modifier.size(36.dp).clip(CircleShape).background(Color(c)).pointerInput(c) { detectTapGestures { picked = c } }) }
                }
            }
        }
    }
}
