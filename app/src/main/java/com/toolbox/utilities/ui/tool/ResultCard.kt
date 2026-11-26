package com.toolbox.utilities.ui.tool

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.ui.components.rememberReduceMotion
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.delay

/**
 * Shows a tool's result with an animated reveal.
 * [locked] = a Pro tool on a free account: defensive fallback only: Pro tools are hard-gated in NavGraph, so this should not normally be reached.
 * [sizeNote] = optional "4.2 MB → 810 KB · 81% smaller" line for compressors.
 */
@Composable
fun ResultCard(
    result: ToolResult,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    onUnlock: () -> Unit = {},
    sizeNote: String? = null,
) {
    val reduce = rememberReduceMotion()
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible, modifier = modifier.fillMaxWidth(),
        enter = if (reduce) fadeIn() else fadeIn() + slideInVertically { it / 5 } + expandVertically(),
    ) { ResultBody(result, locked, onUnlock, sizeNote) }
}

@Composable
private fun ResultBody(result: ToolResult, locked: Boolean, onUnlock: () -> Unit, sizeNote: String?) {
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    val check = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) check.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 350f)) }

    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp).scale(check.value))
                Spacer(Modifier.width(6.dp))
                Text("Done", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (sizeNote != null) {
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                    Text(sizeNote, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            when (result) {
                is ToolResult.Text -> {
                    val clipboard = LocalClipboardManager.current
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            result.text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium.let { if (result.monospace) it.copy(fontFamily = FontFamily.Monospace) else it },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (locked) UnlockButton(onUnlock, "Unlock Pro to copy & share")
                    else {
                        var copied by remember { mutableStateOf(false) }
                        LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { clipboard.setText(AnnotatedString(result.text)); copied = true },
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(50),
                            ) {
                                Crossfade(copied, label = "copy") { done ->
                                    Icon(if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp)); Text(if (copied) "Copied" else "Copy")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, result.text) }
                                    context.startActivity(Intent.createChooser(send, "Share result"))
                                },
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(50),
                            ) { Icon(Icons.Rounded.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Share") }
                        }
                    }
                }
                is ToolResult.Image -> {
                    Image(result.bitmap.asImageBitmap(), "Result image", Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium), contentScale = ContentScale.FillWidth)
                    if (result.caption.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(result.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    result.file?.let { file ->
                        Spacer(Modifier.height(10.dp))
                        if (locked) UnlockButton(onUnlock, "Unlock Pro to save & share") else FileActionsRow(listOf(file))
                    }
                }
                is ToolResult.Files -> {
                    if (result.summary.isNotBlank()) { Text(result.summary, style = MaterialTheme.typography.bodyMedium); Spacer(Modifier.height(10.dp)) }
                    result.files.forEach { f ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(f.file.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(FileUtils.humanSize(f.file.length()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (locked) UnlockButton(onUnlock, "Unlock Pro to save & share") else FileActionsRow(result.files)
                }
            }
        }
    }
}

@Composable
private fun UnlockButton(onUnlock: () -> Unit, label: String) {
    Column {
        Button(onClick = onUnlock, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) {
            Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(label)
        }
    }
}

@Composable
private fun FileActionsRow(files: List<OutputFile>) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = {
                files.forEach { FileUtils.saveToDevice(context, it.file, it.mime) }
                Toast.makeText(context, if (files.size == 1) "Saved to device" else "${files.size} files saved", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.weight(1f), shape = RoundedCornerShape(50),
        ) { Icon(Icons.Rounded.Download, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save") }

        FilledTonalButton(
            onClick = { FileUtils.share(context, files.map { it.file }, files.firstOrNull()?.mime ?: "*/*") },
            modifier = Modifier.weight(1f), shape = RoundedCornerShape(50),
        ) { Icon(Icons.Rounded.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Share") }

        if (files.size == 1) {
            FilledTonalButton(onClick = { FileUtils.openWith(context, files[0].file, files[0].mime) }, shape = RoundedCornerShape(50)) {
                Icon(Icons.Rounded.OpenInNew, "Open", Modifier.size(16.dp))
            }
        }
    }
}
