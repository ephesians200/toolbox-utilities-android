package com.toolbox.utilities.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.model.ToolRegistry
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.ui.components.ToolRow

@Composable
fun CategoryScreen(category: Category, isPro: Boolean, onOpenTool: (Tool) -> Unit, onBack: () -> Unit) {
    val tools = ToolRegistry.byCategory(category)
    Column(Modifier.fillMaxSize()) {
        GreenHeader(title = category.title, onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { InfoCard(category.subtitle) }
            items(tools, key = { it.id }) { tool -> ToolRow(tool, isPro) { onOpenTool(tool) } }
        }
    }
}
