package com.toolbox.utilities.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.model.ToolRegistry
import com.toolbox.utilities.ui.components.IconChip
import com.toolbox.utilities.ui.components.ProBadge
import com.toolbox.utilities.ui.components.SectionHeader
import com.toolbox.utilities.ui.components.StaggerIn
import com.toolbox.utilities.ui.components.ToolRow
import com.toolbox.utilities.ui.components.headerContainerColor
import com.toolbox.utilities.ui.components.pressScale
import java.util.Locale

@Composable
fun HomeScreen(
    isPro: Boolean,
    onOpenTool: (Tool) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onSearch: () -> Unit,
    onPaywall: () -> Unit,
    onSettings: () -> Unit,
    onAllTools: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val userName by prefs.userName.collectAsState(initial = "there")
    val recentIds by prefs.recentTools.collectAsState(initial = emptyList())
    val recentTools = recentIds.mapNotNull { ToolRegistry.find(it) }
    val favoriteIds by prefs.favorites.collectAsState(initial = emptyList())
    val favoriteTools = favoriteIds.mapNotNull { ToolRegistry.find(it) }
    val popular = remember { ToolRegistry.popularFreeIds.mapNotNull { ToolRegistry.find(it) } }
    val ghanaTools = remember { ToolRegistry.ghanaToolIds.mapNotNull { ToolRegistry.find(it) } }
    val showGhana = remember { Locale.getDefault().country.equals("GH", ignoreCase = true) }
    val quick = remember {
        listOf("pdf_merge" to "Merge PDF", "pdf_compress_target" to "Compress", "qr_scan" to "Scan QR", "zip_extract" to "Unzip")
            .mapNotNull { (id, label) -> ToolRegistry.find(id)?.let { it to label } }
    }
    val scanTool = remember { ToolRegistry.find("scan_multi_pdf") }

    val listState = rememberLazyListState()
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40 } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header shrinks to just the search pill once you scroll.
        Surface(color = headerContainerColor(), shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp).animateContentSize()) {
                AnimatedVisibility(visible = !collapsed, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Hello,", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
                                Text(userName, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                            }
                            if (!isPro) Surface(color = Color.White.copy(alpha = 0.16f), shape = CircleShape, modifier = Modifier.clickable(role = Role.Button, onClick = onPaywall)) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp)); Text("Go Pro", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings", tint = Color.White) }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSearch)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Search ${ToolRegistry.tools.size} tools…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        LazyColumn(state = listState, contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // 1. Scan hero
            if (scanTool != null) item {
                StaggerIn(0) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().pressScale { onOpenTool(scanTool) }) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconChip(Icons.Rounded.DocumentScanner, Category.SCANNER.tint, size = 52.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Scan to PDF", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Use the camera to make a clean multi-page PDF", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                            }
                            if (!isPro) ProBadge(Modifier.padding(end = 6.dp))
                            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            // 2. Quick actions
            item {
                StaggerIn(1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        quick.forEach { (tool, label) ->
                            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.weight(1f).pressScale { onOpenTool(tool) }) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconChip(tool.icon, tool.category.tint, size = 40.dp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Made for Ghana (only when the phone's region is Ghana)
            if (showGhana && ghanaTools.isNotEmpty()) item {
                StaggerIn(2) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Made for Ghana 🇬🇭")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(ghanaTools, key = { it.id }) { tool -> ToolCard(tool, onOpenTool, width = 150) }
                        }
                    }
                }
            }

            // 3b. Favorites (starred tools)
            if (favoriteTools.isNotEmpty()) item {
                StaggerIn(3) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Favorites")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(favoriteTools, key = { it.id }) { tool -> ToolCard(tool, onOpenTool, width = 120) }
                        }
                    }
                }
            }

            // 4. Recently used
            if (recentTools.isNotEmpty()) item {
                StaggerIn(3) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Recently used")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recentTools, key = { it.id }) { tool -> ToolCard(tool, onOpenTool, width = 120) }
                        }
                    }
                }
            }

            // 5. Browse by category (one horizontal chip row instead of 22 big cards)
            item {
                StaggerIn(4) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Browse by category", action = "All tools", onAction = onAllTools)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(Category.entries.toList(), key = { it.id }) { cat ->
                                AssistChip(
                                    onClick = { onOpenCategory(cat) },
                                    label = { Text(cat.title) },
                                    leadingIcon = { Icon(cat.icon, null, tint = Color(cat.tint), modifier = Modifier.size(18.dp)) },
                                    shape = RoundedCornerShape(50),
                                )
                            }
                        }
                    }
                }
            }

            // 6. Popular (free only — never a lock on first impression)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Popular tools")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        popular.forEachIndexed { i, tool -> StaggerIn(5 + i) { ToolRow(tool, isPro) { onOpenTool(tool) } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolCard(tool: Tool, onOpenTool: (Tool) -> Unit, width: Int) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.width(width.dp).pressScale { onOpenTool(tool) }) {
        Column(Modifier.padding(12.dp)) {
            IconChip(tool.icon, tool.category.tint, size = 36.dp)
            Spacer(Modifier.height(8.dp))
            Text(tool.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, minLines = 2)
        }
    }
}
