package com.toolbox.utilities.ui.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.model.ToolRegistry
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.SectionHeader
import com.toolbox.utilities.ui.components.ToolRow
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(isPro: Boolean, onOpenTool: (Tool) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val recent by prefs.recentSearches.collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<Category?>(null) }
    val results = remember(query, category) {
        val base = if (query.isBlank()) emptyList() else ToolRegistry.search(query)
        val cat = category
        when {
            cat != null && query.isBlank() -> ToolRegistry.byCategory(cat)
            cat != null -> base.filter { it.category == cat }
            else -> base
        }
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    fun openTool(tool: Tool) {
        if (query.isNotBlank()) scope.launch { prefs.addSearch(query) }
        onOpenTool(tool)
    }

    Column(Modifier.fillMaxSize()) {
        GreenHeader(title = "Search", onBack = onBack) {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("Search ${ToolRegistry.tools.size} tools…") },
                        singleLine = true, modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color.Transparent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; focusManager.clearFocus() }) { Icon(Icons.Rounded.Clear, "Clear search") }
                }
            }
        }

        // Category filters
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Category.entries.toList(), key = { it.id }) { cat ->
                FilterChip(
                    selected = category == cat, onClick = { category = if (category == cat) null else cat },
                    label = { Text(cat.title) }, shape = RoundedCornerShape(50),
                    leadingIcon = { Icon(cat.icon, null, tint = Color(cat.tint), modifier = Modifier.size(16.dp)) },
                )
            }
        }

        when {
            query.isBlank() && category == null -> LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (recent.isNotEmpty()) item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { SectionHeader("Recent searches") }
                            TextButton(onClick = { scope.launch { prefs.clearSearches() } }) { Text("Clear") }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recent, key = { it }) { r ->
                                AssistChip(onClick = { query = r }, label = { Text(r) }, leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(16.dp)) }, shape = RoundedCornerShape(50))
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Try searching for")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ToolRegistry.searchSuggestions, key = { it }) { s -> SuggestionChip(onClick = { query = s }, label = { Text(s) }, shape = RoundedCornerShape(50)) }
                        }
                        Text("Tip: you can type what you want to do — “combine”, “shrink”, “cedi”, “passport”.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                    }
                }
            }
            results.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(category?.let { "No “$query” tools in ${it.title}" } ?: "No tools match “$query”", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (category != null) TextButton(onClick = { category = null }) { Text("Search all categories") }
                }
            }
            else -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { tool -> ToolRow(tool, isPro) { openTool(tool) } }
            }
        }
    }
}
