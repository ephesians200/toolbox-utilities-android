package com.toolbox.utilities.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.toolbox.utilities.BuildConfig
import com.toolbox.utilities.billing.BillingManager
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.ProBadge
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(billing: BillingManager, isPro: Boolean, onPaywall: () -> Unit, onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val userName by prefs.userName.collectAsState(initial = "there")
    val themeMode by prefs.themeMode.collectAsState(initial = AppPrefs.ThemeMode.SYSTEM)
    val dynamicColor by prefs.dynamicColor.collectAsState(initial = false)
    val haptics by prefs.haptics.collectAsState(initial = true)
    val keepHistory by prefs.keepHistory.collectAsState(initial = true)
    val jpegQuality by prefs.jpegQuality.collectAsState(initial = 85)
    val debugPro by prefs.debugPro.collectAsState(initial = false)
    var showNameDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        GreenHeader(title = "Options", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {

            item {
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().settingsClickable { showNameDialog = true }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(userName, style = MaterialTheme.typography.titleMedium)
                            Text("Tap to edit your name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isPro) ProBadge() else FilledTonalButton(onClick = onPaywall) { Text("Go Pro") }
                    }
                }
            }

            item { SettingsSection("Appearance") {
                SettingsRow(Icons.Rounded.DarkMode, "Theme", subtitle = themeMode.name.lowercase().replaceFirstChar { it.uppercase() }) {
                    ThemeChips(themeMode) { scope.launch { prefs.setThemeMode(it) } }
                }
                SettingsSwitchRow(Icons.Rounded.Palette, "Dynamic color (Material You)", dynamicColor) { scope.launch { prefs.setDynamicColor(it) } }
            } }

            item { SettingsSection("Behavior") {
                SettingsSwitchRow(Icons.Rounded.Vibration, "Haptic feedback", haptics) { scope.launch { prefs.setHaptics(it) } }
                SettingsSwitchRow(Icons.Rounded.History, "Keep local history", keepHistory) { scope.launch { prefs.setKeepHistory(it) } }
                SettingsSliderRow(Icons.Rounded.HighQuality, "Default JPEG quality", jpegQuality) { scope.launch { prefs.setJpegQuality(it) } }
            } }

            item { SettingsSection("Subscription") {
                SettingsRow(Icons.Rounded.WorkspacePremium, if (isPro) "Toolbox Pro active" else "Unlock Toolbox Pro", subtitle = if (isPro) "Thanks for supporting the app!" else "All tools, no limits") {
                    if (!isPro) TextButton(onClick = onPaywall) { Text("Upgrade") }
                }
                SettingsRow(Icons.Rounded.Restore, "Restore purchases", onClick = { billing.refreshPurchases() })
                if (BuildConfig.DEBUG) SettingsSwitchRow(Icons.Rounded.BugReport, "Debug: force Pro unlocked", debugPro) { scope.launch { prefs.setDebugPro(it) } }
            } }

            item { SettingsSection("About") {
                SettingsRow(Icons.Rounded.Info, "Version", subtitle = BuildConfig.VERSION_NAME)
                SettingsRow(Icons.Rounded.PrivacyTip, "Privacy", subtitle = "Your files are processed on this phone and never uploaded. Only a few tools go online when you run them: live currency rates, IP lookup, speed test, SEO audit and This-day-in-history. Purchases go through Google Play.")
            } }
        }
    }

    if (showNameDialog) {
        var text by remember { mutableStateOf(userName) }
        Dialog(onDismissRequest = { showNameDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(20.dp)) {
                    Text("Your name", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(4.dp))
                        Button(onClick = { scope.launch { prefs.setUserName(text.ifBlank { "there" }) }; showNameDialog = false }) { Text("Save") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
    }
}

@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().settingsClickable(enabled = onClick != null) { onClick?.invoke() }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsSwitchRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingsRow(icon, title, onClick = { onChange(!checked) }) { Switch(checked = checked, onCheckedChange = onChange) }
}

@Composable
private fun SettingsSliderRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: Int, onChange: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("$value%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.toFloat(), onValueChange = { onChange(it.toInt()) }, valueRange = 30f..100f, steps = 6)
    }
}

@Composable
private fun ThemeChips(current: AppPrefs.ThemeMode, onSelect: (AppPrefs.ThemeMode) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppPrefs.ThemeMode.entries.forEach { mode ->
            val selected = mode == current
            FilterChip(
                selected = selected, onClick = { onSelect(mode) },
                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                shape = RoundedCornerShape(50),
            )
        }
    }
}

private fun Modifier.settingsClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    if (enabled) this.clickable(onClick = onClick) else this
