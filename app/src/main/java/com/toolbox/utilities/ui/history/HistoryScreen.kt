package com.toolbox.utilities.ui.history

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.ui.components.GreenHeader
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(isPro: Boolean, scansOnly: Boolean = false, onPaywall: () -> Unit, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val all by prefs.history.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    val items = remember(all, scansOnly, query) {
        val base = if (scansOnly) all.filter { it.kind == "scan" } else all
        val q = query.trim()
        if (q.isEmpty()) base else base.filter { it.title.contains(q, ignoreCase = true) || it.detail.contains(q, ignoreCase = true) }
    }
    val hasAny = all.isNotEmpty()
    val df = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val snackbar = remember { SnackbarHostState() }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GreenHeader(
                title = if (scansOnly) "Scan history" else "History",
                onBack = onBack,
                actions = {
                    if (items.isNotEmpty()) IconButton(onClick = { confirmClear = true }) { Icon(Icons.Rounded.DeleteOutline, "Clear all history", tint = Color.White) }
                },
            )
            if (hasAny) OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search history") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp),
            )
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.HistoryToggleOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(if (query.isNotBlank()) "No matches for “$query”" else if (scansOnly) "No scans yet" else "Nothing here yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Things you scan or run will show up here", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Text("Tap an item to see the full result · swipe to delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
                    items(items, key = { it.id }) { entry ->
                        val state = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
                            if (target == SwipeToDismissBoxValue.Settled) false else {
                                scope.launch {
                                    prefs.removeHistory(entry.id)
                                    if (snackbar.showSnackbar("Removed from history", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) prefs.restoreHistory(entry)
                                }
                                true
                            }
                        })
                        SwipeToDismissBox(
                            state = state, modifier = Modifier.animateItem(),
                            backgroundContent = {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.medium).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            },
                        ) {
                            val expanded = expandedId == entry.id
                            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().animateContentSize().clickable { expandedId = if (expanded) null else entry.id }) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (entry.kind == "scan") Icons.Rounded.QrCode2 else Icons.Rounded.Build, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (entry.detail.isNotBlank() && !expanded) Text(entry.detail.replace("\n", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(df.format(Date(entry.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (expanded && entry.detail.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(entry.detail, style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = { clipboard.setText(AnnotatedString(entry.detail)) }) {
                                            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear history?") },
        text = { Text("This removes everything in your history on this phone. It can't be undone.") },
        confirmButton = { TextButton(onClick = { scope.launch { prefs.clearHistory() }; confirmClear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )
}
