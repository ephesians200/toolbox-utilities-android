package com.toolbox.utilities.ui.tool

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.tools.framework.ToolException
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolParams
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.HeaderToolIcon
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.ui.components.SkeletonCard
import com.toolbox.utilities.util.FileUtils
import com.toolbox.utilities.util.rememberHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.round
import kotlin.math.roundToInt

/** Turns exceptions into messages a person can act on (never a stack-trace-looking string). */
private fun friendlyError(e: Throwable): String = when (e) {
    is ToolException -> e.message ?: "Something went wrong."
    is OutOfMemoryError -> "That file is too big for this phone to process at once. Try a smaller file, or fewer files at a time."
    is SecurityException -> "Toolbox lost access to that file. Please pick it again."
    is FileNotFoundException -> "That file couldn't be found any more. Please pick it again."
    is IOException -> "Couldn't read or write the file. Check that your phone has free storage, then try again."
    else -> e.message?.takeIf { it.isNotBlank() && it.length < 140 } ?: "Something went wrong. Please try again, or try a different file."
}

@Composable
fun GenericToolScreen(tool: Tool, spec: ToolSpec, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val listState = rememberLazyListState()

    val fileValues = remember { mutableStateMapOf<String, List<Uri>>() }
    val textValues = remember {
        mutableStateMapOf<String, String>().apply {
            spec.inputs.forEach { input ->
                when (input) {
                    is ToolInput.Text -> put(input.key, input.default)
                    is ToolInput.Number -> put(input.key, if (input.default == input.default.toLong().toDouble()) input.default.toLong().toString() else input.default.toString())
                    is ToolInput.Choice -> put(input.key, input.default)
                    is ToolInput.Toggle -> put(input.key, input.default.toString())
                    is ToolInput.Files -> {}
                }
            }
        }
    }

    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<ToolResult?>(null) }
    var sizeNote by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val requiredFilesOk = spec.inputs.filterIsInstance<ToolInput.Files>().all { (fileValues[it.key]?.size ?: 0) >= it.min }

    fun run() {
        error = null; result = null; sizeNote = null; running = true; progress = 0f
        scope.launch {
            try {
                val params = ToolParams(fileValues.toMap(), textValues.toMap())
                val inputBytes = withContext(Dispatchers.IO) { fileValues.values.flatten().sumOf { FileUtils.sizeOf(context, it) } }
                // Tools do heavy file work, so never run them on the main thread.
                val r = withContext(Dispatchers.Default) { spec.run(context, params, { p -> progress = p }) }
                if (r is ToolResult.Files && inputBytes > 0 && (tool.id.contains("compress") || tool.id.contains("resize"))) {
                    val out = r.files.sumOf { it.file.length() }
                    if (out in 1 until inputBytes) sizeNote = "${FileUtils.humanSize(inputBytes)} → ${FileUtils.humanSize(out)} · ${(100 - out * 100 / inputBytes)}% smaller"
                }
                result = r
                haptic(HapticFeedbackType.LongPress)
                prefs.touchRecent(tool.id)
                val summary = when (r) {
                    is ToolResult.Text -> r.text
                    is ToolResult.Image -> r.caption
                    is ToolResult.Files -> r.summary.ifBlank { "${r.files.size} file(s)" }
                }
                if (!spec.sensitive) prefs.addHistory("tool", tool.name, summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = friendlyError(e)
            } finally {
                running = false
            }
        }
    }

    LaunchedEffect(result, error) {
        if (result != null || error != null) listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    }

    Column(Modifier.fillMaxSize()) {
        GreenHeader(title = tool.name, onBack = onBack, leading = { HeaderToolIcon(tool) })
        LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text(tool.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (spec.note.isNotBlank()) item { InfoCard(spec.note) }

            items(spec.inputs, key = { it.key }) { input ->
                when (input) {
                    is ToolInput.Files -> FilesField(input, fileValues[input.key] ?: emptyList()) { fileValues[input.key] = it }
                    is ToolInput.Text -> TextField_(input, textValues[input.key] ?: input.default) { textValues[input.key] = it }
                    is ToolInput.Number -> NumberField(input, textValues[input.key]?.toDoubleOrNull() ?: input.default) { textValues[input.key] = it.toString() }
                    is ToolInput.Choice -> ChoiceField(input, textValues[input.key] ?: input.default) { textValues[input.key] = it }
                    is ToolInput.Toggle -> ToggleField(input, textValues[input.key]?.toBooleanStrictOrNull() ?: input.default) { textValues[input.key] = it.toString() }
                }
            }

            if (running && result == null) item { SkeletonCard() }

            error?.let { msg ->
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { run() }, enabled = !running && requiredFilesOk) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Try again")
                            }
                        }
                    }
                }
            }

            result?.let { r ->
                item { ResultCard(r, sizeNote = sizeNote) }
                item {
                    TextButton(onClick = { run() }, enabled = !running && requiredFilesOk) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Run again")
                    }
                }
            }
        }

        // Run button is pinned so it's always reachable, however long the form is.
        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (running) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant)
                Button(onClick = { run() }, enabled = !running && requiredFilesOk, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(50)) {
                    if (running) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(spec.actionLabel) }
                }
                if (!requiredFilesOk && !running) Text("Select the required file(s) to continue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) { Text(text, style = MaterialTheme.typography.titleSmall) }

@Composable
private fun FileThumb(uri: Uri) {
    val context = LocalContext.current
    val isImage = remember(uri) { runCatching { context.contentResolver.getType(uri)?.startsWith("image/") == true }.getOrDefault(false) }
    if (isImage) {
        AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
    } else {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).then(Modifier), contentAlignment = Alignment.Center) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize()) {}
            Icon(Icons.Rounded.InsertDriveFile, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun FilesField(input: ToolInput.Files, selected: List<Uri>, onChange: (List<Uri>) -> Unit) {
    val context = LocalContext.current
    val multiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> if (uris.isNotEmpty()) onChange(uris) }
    val singleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { onChange(listOf(it)) } }
    val mimeType = input.mimeTypes.firstOrNull() ?: "*/*"
    fun pick() { if (input.multiple) multiLauncher.launch(mimeType) else singleLauncher.launch(mimeType) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(input.label)
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                if (selected.isEmpty()) {
                    OutlinedButton(onClick = { pick() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) {
                        Icon(Icons.Rounded.AttachFile, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text(if (input.multiple) "Choose files" else "Choose a file")
                    }
                } else {
                    selected.forEachIndexed { i, uri ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            FileThumb(uri)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(FileUtils.displayName(context, uri), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                val size = remember(uri) { FileUtils.sizeOf(context, uri) }
                                if (size > 0) Text(FileUtils.humanSize(size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (input.multiple && selected.size > 1) {
                                // Order matters for merge-style tools: move a file up or down.
                                IconButton(enabled = i > 0, onClick = { onChange(selected.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, "Move ${FileUtils.displayName(context, uri)} up", modifier = Modifier.size(20.dp))
                                }
                                IconButton(enabled = i < selected.lastIndex, onClick = { onChange(selected.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, "Move ${FileUtils.displayName(context, uri)} down", modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { onChange(selected.filterIndexed { idx, _ -> idx != i }) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, "Remove ${FileUtils.displayName(context, uri)}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { pick() }) { Text(if (input.multiple) "Add / change files" else "Change file") }
                }
                if (input.hint.isNotBlank()) Text(input.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NumberField(input: ToolInput.Number, value: Double, onChange: (Double) -> Unit) {
    val step = if (input.step > 0) input.step else 1.0
    fun snap(v: Double) = (round(v * 1_000_000) / 1_000_000).coerceIn(input.min, input.max)
    val display = if (value == value.toLong().toDouble()) value.toLong().toString() else "%.2f".format(value)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { FieldLabel(input.label) }
            // Stepper for precise values, slider below for quick big moves.
            FilledTonalIconButton(onClick = { onChange(snap(value - step)) }, enabled = value > input.min, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Remove, "Decrease ${input.label}", Modifier.size(18.dp)) }
            Text("$display${if (input.unit.isNotBlank()) " ${input.unit}" else ""}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 72.dp).padding(horizontal = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FilledTonalIconButton(onClick = { onChange(snap(value + step)) }, enabled = value < input.max, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Add, "Increase ${input.label}", Modifier.size(18.dp)) }
        }
        val steps = if (input.step > 0) (((input.max - input.min) / input.step).roundToInt() - 1).coerceAtLeast(0) else 0
        Slider(
            value = value.toFloat().coerceIn(input.min.toFloat(), input.max.toFloat()),
            onValueChange = { onChange(snap(it.toDouble())) },
            valueRange = input.min.toFloat()..input.max.toFloat(),
            steps = if (steps > 200) 0 else steps,
        )
    }
}

@Composable
private fun TextField_(input: ToolInput.Text, value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(input.label)
        OutlinedTextField(
            value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
            placeholder = { if (input.placeholder.isNotBlank()) Text(input.placeholder) },
            singleLine = !input.multiline, minLines = if (input.multiline) 3 else 1,
            visualTransformation = if (input.password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            shape = MaterialTheme.shapes.medium,
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ChoiceField(input: ToolInput.Choice, value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(input.label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            input.options.forEach { option ->
                FilterChip(selected = option == value, onClick = { onChange(option) }, label = { Text(option) }, shape = RoundedCornerShape(50))
            }
        }
    }
}

@Composable
private fun ToggleField(input: ToolInput.Toggle, value: Boolean, onChange: (Boolean) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(input.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = value, onCheckedChange = onChange)
        }
    }
}
