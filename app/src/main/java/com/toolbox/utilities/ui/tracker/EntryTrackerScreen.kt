package com.toolbox.utilities.ui.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.ui.components.StaggerIn
import com.toolbox.utilities.util.Entry
import com.toolbox.utilities.util.EntryStore
import com.toolbox.utilities.util.FileUtils
import com.toolbox.utilities.util.rememberHaptic
import kotlinx.coroutines.launch

/** One screen that powers expense, subscription, job, net-worth, time, journal and idea trackers. Data is saved on-device. */
@Composable
fun EntryTrackerScreen(config: TrackerConfig, readOnly: Boolean = false, onUnlock: () -> Unit = {}, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { EntryStore(ctx, config.toolId) }
    val entries = remember { mutableStateListOf<Entry>().also { it.addAll(store.all().sortedByDescending { e -> e.ts }) } }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var adding by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()

    fun persist() = store.saveAll(entries.toList())

    fun delete(e: Entry) {
        val index = entries.indexOf(e)
        if (index < 0) return
        entries.removeAt(index); persist()
        scope.launch {
            val r = snackbar.showSnackbar("Deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) { entries.add(index.coerceIn(0, entries.size), e); persist() }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (readOnly) onUnlock() else adding = true },
                icon = { Icon(if (readOnly) Icons.Rounded.Lock else Icons.Rounded.Add, null) },
                text = { Text(if (readOnly) "Unlock Pro to add" else config.addLabel) },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            GreenHeader(title = config.title, onBack = onBack, actions = {
                if (entries.isNotEmpty()) IconButton(onClick = {
                    val text = entries.joinToString("\n") { e ->
                        listOf(config.rowTitle(e), config.rowSubtitle(e), config.rowTrailing(e)).filter { it.isNotBlank() }.joinToString(" · ")
                    }
                    FileUtils.shareText(ctx, config.title, text)
                }) { Icon(Icons.Rounded.Share, "Export ${config.title} as text", tint = Color.White) }
            })
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (readOnly) item {
                    InfoCard("Pro has ended — your data is still here. You can view, export or delete entries; unlock Pro to add or edit.")
                }
                item {
                    val stats = config.summary(entries)
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            stats.forEach { (label, value) ->
                                Column(Modifier.weight(1f)) {
                                    Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                                }
                            }
                        }
                    }
                }
                if (entries.isEmpty()) item {
                    Text(config.emptyHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 32.dp, horizontal = 8.dp))
                }
                items(entries, key = { it.id }) { e ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().animateItem().clickable(enabled = !readOnly) { editing = e }) {
                        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(config.rowTitle(e), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Text(config.rowSubtitle(e), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val trailing = config.rowTrailing(e)
                            if (trailing.isNotBlank()) Text(trailing, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 8.dp))
                            IconButton(onClick = { delete(e) }) { Icon(Icons.Rounded.Delete, "Delete ${config.rowTitle(e)}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        val current = editing
        EntryDialog(
            config = config, initial = current,
            onDismiss = { adding = false; editing = null },
            onSave = { values ->
                if (current == null) entries.add(0, Entry(System.currentTimeMillis(), System.currentTimeMillis(), values))
                else { val i = entries.indexOfFirst { it.id == current.id }; if (i >= 0) entries[i] = current.copy(f = values) }
                persist(); haptic(HapticFeedbackType.LongPress)
                adding = false; editing = null
            },
        )
    }
}

@Composable
private fun EntryDialog(config: TrackerConfig, initial: Entry?, onDismiss: () -> Unit, onSave: (Map<String, String>) -> Unit) {
    val values = remember {
        mutableStateMapOf<String, String>().also { m ->
            config.fields.forEach { f -> m[f.key] = initial?.f?.get(f.key) ?: if (f.kind == FieldKind.CHOICE) f.options.first() else "" }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) config.addLabel else "Edit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                config.fields.forEach { f ->
                    when (f.kind) {
                        FieldKind.CHOICE -> Column {
                            Text(f.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                f.options.forEach { o -> FilterChip(selected = values[f.key] == o, onClick = { values[f.key] = o }, label = { Text(o) }) }
                            }
                        }
                        else -> OutlinedTextField(
                            value = values[f.key].orEmpty(), onValueChange = { values[f.key] = it; error = null },
                            label = { Text(f.label) }, singleLine = f.kind != FieldKind.MULTILINE,
                            minLines = if (f.kind == FieldKind.MULTILINE) 3 else 1,
                            keyboardOptions = KeyboardOptions(keyboardType = if (f.kind == FieldKind.NUMBER) KeyboardType.Decimal else KeyboardType.Text),
                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                        )
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val problem = config.fields.firstNotNullOfOrNull { f ->
                    val v = values[f.key].orEmpty().trim()
                    when (f.kind) {
                        FieldKind.NUMBER -> if (v.toDoubleOrNull()?.let { it >= 0 } != true) "Enter a valid ${f.label.lowercase()}" else null
                        FieldKind.CHOICE -> null
                        else -> if (f.key == config.fields.first().key && v.isBlank()) "Please fill in “${f.label}”" else null
                    }
                }
                if (problem != null) error = problem else onSave(values.mapValues { it.value.trim() })
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
