package com.toolbox.utilities.tools.security

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.util.FileUtils
import java.text.DateFormat
import java.util.Date

@Composable
fun SecureNotesScreen(onBack: () -> Unit, readOnly: Boolean = false, onUnlock: () -> Unit = {}) {
    // Keep notes out of screenshots, screen recordings and the recent-apps preview while this screen is open.
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    BiometricGate(title = "Secure notes", onBack = onBack) { SecureNotesContent(onBack, readOnly, onUnlock) }
}

@Composable
private fun SecureNotesContent(onBack: () -> Unit, readOnly: Boolean, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SecureNotesStore(context) }
    var notes by remember { mutableStateOf(store.all()) }
    val loadFailed = remember { store.lastLoadFailed }
    var editing by remember { mutableStateOf<SecureNotesStore.Note?>(null) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    AnimatedContent(targetState = editing, transitionSpec = { (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut()) }, label = "notes") { note ->
        if (note == null) {
            Scaffold(
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { if (readOnly) onUnlock() else editing = SecureNotesStore.Note(System.currentTimeMillis(), "", "", System.currentTimeMillis()) },
                        containerColor = MaterialTheme.colorScheme.primary,
                    ) { Icon(if (readOnly) Icons.Rounded.Lock else Icons.Rounded.Add, if (readOnly) "Unlock Pro to add notes" else "New note", tint = Color.White) }
                },
                containerColor = MaterialTheme.colorScheme.background,
            ) { pad ->
                Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
                    GreenHeader(title = "Secure notes", onBack = onBack, actions = {
                        if (notes.isNotEmpty()) IconButton(onClick = {
                            val text = notes.joinToString("\n\n———\n\n") { n -> (n.title.ifBlank { "Untitled" }) + "\n" + n.body }
                            FileUtils.shareText(context, "Secure notes export", text)
                        }) { Icon(Icons.Rounded.Share, "Export all notes as text", tint = Color.White) }
                    }) {
                        Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EnhancedEncryption, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                            Text("AES-256 encrypted · locked with your screen lock", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (readOnly) InfoCard("Pro has ended — your notes are still here. You can read, export or delete them; unlock Pro to add or edit.", Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
                    if (loadFailed) InfoCard("Some earlier notes couldn't be decrypted (the phone's secure key changed). The old file was kept as a backup and was not deleted; new notes are saved separately.", Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
                    if (notes.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No notes yet. Tap + to add a private note – it is encrypted with a key kept in your phone's secure hardware.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(notes, key = { it.id }) { n ->
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable { editing = n }) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(n.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleSmall)
                                    Text(n.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(df.format(Date(n.updated)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            var title by remember(note.id) { mutableStateOf(note.title) }
            var body by remember(note.id) { mutableStateOf(note.body) }
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                GreenHeader(title = if (note.title.isBlank()) "New note" else "Edit note", onBack = { editing = null }, actions = {
                    IconButton(onClick = { store.delete(note.id); notes = store.all(); editing = null }) { Icon(Icons.Rounded.Delete, "Delete", tint = Color.White) }
                    if (!readOnly) TextButton(onClick = { store.save(note.copy(title = title, body = body, updated = System.currentTimeMillis())); notes = store.all(); editing = null }) { Text("Save", color = Color.White) }
                })
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, readOnly = readOnly, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small)
                    OutlinedTextField(body, { body = it }, label = { Text("Note") }, readOnly = readOnly, modifier = Modifier.fillMaxWidth().weight(1f), shape = MaterialTheme.shapes.small)
                }
            }
        }
    }
}
