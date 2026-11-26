package com.toolbox.utilities.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool

/** True when the active color scheme is dark (works with the in-app theme switch and dynamic color). */
@Composable
fun isDarkScheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Bright brand green in light mode; the deeper green container in dark mode so headers don't glare. */
@Composable
fun headerContainerColor(): Color = if (isDarkScheme()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary

/** The rounded-bottom header used across almost every screen. */
@Composable
fun GreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    leading: (@Composable () -> Unit)? = null,
    content: @Composable (ColumnScope.() -> Unit)? = null,
) {
    Surface(
        color = headerContainerColor(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBackIosNew, "Back", tint = Color.White, modifier = Modifier.size(18.dp)) }
                } else Spacer(Modifier.width(16.dp))
                leading?.let { it(); Spacer(Modifier.width(10.dp)) }
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                Spacer(Modifier.width(8.dp))
            }
            content?.let { Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = it) }
        }
    }
}

@Composable
fun InfoCard(text: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.tertiary, shape = RoundedCornerShape(50), modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFF17201B), modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text("PRO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF17201B))
        }
    }
}

/** Small tinted rounded-square icon chip used for tool/category icons. */
@Composable
fun IconChip(icon: ImageVector, tint: Long, size: androidx.compose.ui.unit.Dp = 44.dp, sharedKey: String? = null) {
    val color = Color(tint)
    val shared = if (sharedKey != null) Modifier.sharedIcon(sharedKey) else Modifier
    Box(
        modifier = shared.size(size).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.5f)) }
}

/** The tool's icon shown inside the header of its screen (target of the shared-element transition). */
@Composable
fun HeaderToolIcon(tool: Tool) {
    Box(
        Modifier.sharedIcon("icon-${tool.id}").size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.20f)),
        contentAlignment = Alignment.Center,
    ) { Icon(tool.icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

/** The user's starred tools, provided once at the top of the nav graph so any [ToolRow] can show and toggle its star. */
class Favorites(val ids: Set<String>, val toggle: (String) -> Unit)

val LocalFavorites = compositionLocalOf { Favorites(emptySet()) { } }

@Composable
fun ToolRow(tool: Tool, isPro: Boolean, shared: Boolean = true, onClick: () -> Unit) {
    val locked = tool.isPro && !isPro
    val favorites = LocalFavorites.current
    val starred = tool.id in favorites.ids
    Surface(
        color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().pressScale(onClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(tool.icon, tool.category.tint, sharedKey = if (shared) "icon-${tool.id}" else null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tool.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = { favorites.toggle(tool.id) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (starred) "Remove ${tool.name} from favorites" else "Add ${tool.name} to favorites",
                    tint = if (starred) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (locked) Icon(Icons.Rounded.Lock, "Pro tool — unlock to use", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            else if (tool.isPro) ProBadge()
        }
    }
}

@Composable
fun CategoryCard(category: Category, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = Color(category.tint)
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = modifier.pressScale(onClick)) {
        Column(Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.10f)))),
                contentAlignment = Alignment.Center,
            ) { Icon(category.icon, null, tint = color, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.height(10.dp))
            Text(category.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("$count tools", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
    }
}
