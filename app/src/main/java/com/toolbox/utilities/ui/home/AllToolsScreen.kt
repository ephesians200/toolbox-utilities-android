package com.toolbox.utilities.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.model.ToolRegistry
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.ToolRow

@Composable
fun AllToolsScreen(isPro: Boolean, onOpenCategory: (Category) -> Unit, onOpenTool: (Tool) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        GreenHeader(title = "All tools")
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(Category.entries.toList(), key = { it.id }) { category ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(category.title, style = MaterialTheme.typography.titleMedium)
                    Text(category.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    ToolRegistry.byCategory(category).take(3).forEach { tool -> ToolRow(tool, isPro) { onOpenTool(tool) } }
                    if (ToolRegistry.byCategory(category).size > 3) {
                        androidx.compose.material3.TextButton(onClick = { onOpenCategory(category) }) {
                            Text("+${ToolRegistry.byCategory(category).size - 3} more", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
