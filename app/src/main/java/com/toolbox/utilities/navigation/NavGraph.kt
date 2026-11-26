package com.toolbox.utilities.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import com.toolbox.utilities.ui.components.Favorites
import com.toolbox.utilities.ui.components.LocalAnimScope
import com.toolbox.utilities.ui.components.LocalFavorites
import com.toolbox.utilities.ui.components.LocalSharedScope
import com.toolbox.utilities.ui.components.rememberReduceMotion
import com.toolbox.utilities.ui.tracker.EntryTrackerScreen
import com.toolbox.utilities.ui.tracker.HabitTrackerScreen
import com.toolbox.utilities.ui.tracker.TrackerConfigs
import com.toolbox.utilities.util.EntryStore
import com.toolbox.utilities.ui.tracker.WaterTrackerScreen
import com.toolbox.utilities.util.rememberHaptic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.toolbox.utilities.billing.BillingManager
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.model.ToolRegistry
import com.toolbox.utilities.tools.calc.CalculatorScreen
import com.toolbox.utilities.tools.color.ColorPickerScreen
import com.toolbox.utilities.tools.framework.ToolSpecs
import com.toolbox.utilities.tools.ocr.BusinessCardScreen
import com.toolbox.utilities.tools.pdf.PdfMarkupScreen
import com.toolbox.utilities.tools.qr.QrGenerateScreen
import com.toolbox.utilities.tools.qr.QrScanScreen
import com.toolbox.utilities.tools.scanner.DocumentScannerScreen
import com.toolbox.utilities.tools.security.SecureNotesScreen
import com.toolbox.utilities.ui.history.HistoryScreen
import com.toolbox.utilities.ui.home.AllToolsScreen
import com.toolbox.utilities.ui.home.CategoryScreen
import com.toolbox.utilities.ui.home.HomeScreen
import com.toolbox.utilities.ui.paywall.PaywallScreen
import com.toolbox.utilities.ui.search.SearchScreen
import com.toolbox.utilities.ui.settings.SettingsScreen
import com.toolbox.utilities.ui.tool.GenericToolScreen
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val TOOLS = "tools"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val PAYWALL = "paywall?tool={tool}"
    const val CATEGORY = "category/{id}"
    const val TOOL = "tool/{id}"
    fun paywall(toolId: String? = null) = "paywall?tool=${toolId ?: ""}"
    fun category(c: Category) = "category/${c.id}"
    fun tool(t: Tool) = "tool/${t.id}"
}

private val tabs = listOf(Routes.HOME, Routes.TOOLS, Routes.HISTORY, Routes.SETTINGS)

/** Makes the destination's animation scope available so a tool icon can fly from a list row into its screen. */
@Composable
private fun AnimatedContentScope.Scoped(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAnimScope provides this) { content() }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ToolboxNavGraph(billing: BillingManager) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val prefs = remember { AppPrefs.get(context) }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val isPro by prefs.isPro.collectAsState(initial = false)
    val favoriteIds by prefs.favorites.collectAsState(initial = emptyList())
    val favorites = remember(favoriteIds) { Favorites(favoriteIds.toSet()) { id -> scope.launch { prefs.toggleFavorite(id) } } }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in tabs

    fun openTool(tool: Tool) {
        scope.launch { prefs.touchRecent(tool.id) }
        nav.navigate(Routes.tool(tool))
    }
    fun goTab(r: String) = nav.navigate(r) { popUpTo(Routes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true }

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this, LocalFavorites provides favorites) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = nav, startDestination = Routes.HOME,
                    enterTransition = { slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300)) },
                    exitTransition = { fadeOut(tween(200)) },
                    popEnterTransition = { fadeIn(tween(250)) },
                    popExitTransition = { slideOutHorizontally(tween(250)) { it / 4 } + fadeOut(tween(250)) },
                ) {
                    composable(Routes.HOME, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
                        Scoped {
                            HomeScreen(
                                isPro = isPro, onOpenTool = ::openTool, onOpenCategory = { nav.navigate(Routes.category(it)) },
                                onSearch = { nav.navigate(Routes.SEARCH) }, onPaywall = { nav.navigate(Routes.paywall()) },
                                onSettings = { goTab(Routes.SETTINGS) }, onAllTools = { goTab(Routes.TOOLS) },
                            )
                        }
                    }
                    composable(Routes.TOOLS, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
                        Scoped { AllToolsScreen(isPro, onOpenCategory = { nav.navigate(Routes.category(it)) }, onOpenTool = ::openTool) }
                    }
                    composable(Routes.HISTORY, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) { HistoryScreen(isPro, onPaywall = { nav.navigate(Routes.paywall()) }) }
                    composable(Routes.SETTINGS, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) { SettingsScreen(billing, isPro, { nav.navigate(Routes.paywall()) }, null) }
                    composable(Routes.SEARCH, enterTransition = { slideInVertically { it / 5 } + fadeIn() }, popExitTransition = { slideOutVertically { it / 5 } + fadeOut() }) {
                        Scoped { SearchScreen(isPro, ::openTool) { nav.popBackStack() } }
                    }
                    composable(Routes.PAYWALL, enterTransition = { slideInVertically { it } }, popExitTransition = { slideOutVertically { it } }) { entry ->
                        val locked = entry.arguments?.getString("tool")?.takeIf { it.isNotBlank() }?.let { ToolRegistry.find(it) }
                        PaywallScreen(billing, locked) { nav.popBackStack() }
                    }
                    composable(Routes.CATEGORY) { entry ->
                        val cat = Category.entries.first { it.id == entry.arguments?.getString("id") }
                        Scoped { CategoryScreen(cat, isPro, ::openTool) { nav.popBackStack() } }
                    }
                    composable(Routes.TOOL) { entry ->
                        val tool = ToolRegistry.find(entry.arguments?.getString("id") ?: "") ?: return@composable
                        Scoped {
                            // Every Pro tool is hard-locked behind the paywall for free users. The only exception is a data tool
                            // (secure notes, trackers) in which the user ALREADY has saved data from a previous Pro period: it opens
                            // read-only so they can view/export/delete their own data. With no existing data it is locked like the rest.
                            val hasOwnData = remember(tool.id) {
                                when {
                                    tool.id == "secure_notes" -> java.io.File(context.filesDir, "store/secure_notes.enc").exists()
                                    TrackerConfigs.byId.containsKey(tool.id) -> EntryStore(context, tool.id).all().isNotEmpty()
                                    else -> false
                                }
                            }
                            if (tool.isPro && !isPro && !hasOwnData) PaywallScreen(billing, tool) { nav.popBackStack() }
                            else ToolHost(tool, nav, isPro)
                        }
                    }
                }

                AnimatedVisibility(visible = showBar, modifier = Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    BottomBar(route, onTab = { r -> goTab(r) }, onScan = { haptic(HapticFeedbackType.LongPress); ToolRegistry.find("qr_scan")?.let(::openTool) })
                }
            }
        }
    }
}

@Composable
private fun ToolHost(tool: Tool, nav: NavHostController, isPro: Boolean) {
    val back: () -> Unit = { nav.popBackStack() }
    when (tool.id) {
        "qr_scan" -> QrScanScreen(back)
        "qr_generate" -> QrGenerateScreen(isPro, back)
        "qr_history" -> HistoryScreen(isPro, scansOnly = true, onPaywall = { nav.navigate(Routes.paywall("qr_history")) }, onBack = back)
        "scan_single" -> DocumentScannerScreen(multiPagePdf = false, onBack = back)
        "scan_multi_pdf" -> DocumentScannerScreen(multiPagePdf = true, onBack = back)
        "color_picker" -> ColorPickerScreen(back)
        "calculator" -> CalculatorScreen(back)
        "secure_notes" -> SecureNotesScreen(back, readOnly = tool.isPro && !isPro, onUnlock = { nav.navigate(Routes.paywall(tool.id)) })
        "card_scan" -> BusinessCardScreen(back)
        "pdf_sign" -> PdfMarkupScreen(signMode = true, onBack = back)
        "pdf_annotate" -> PdfMarkupScreen(signMode = false, onBack = back)
        "habit_tracker" -> HabitTrackerScreen(back)
        "water_tracker" -> WaterTrackerScreen(back)
        else -> {
            val tracker = TrackerConfigs.byId[tool.id]
            val spec = ToolSpecs.get(tool.id)
            when {
                tracker != null -> EntryTrackerScreen(tracker, readOnly = tool.isPro && !isPro, onUnlock = { nav.navigate(Routes.paywall(tool.id)) }, onBack = back)
                spec != null -> GenericToolScreen(tool, spec, onBack = back)
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Coming soon") }
            }
        }
    }
}

@Composable
private fun BottomBar(route: String?, onTab: (String) -> Unit, onScan: () -> Unit) {
    val reduce = rememberReduceMotion()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val idle by rememberInfiniteTransition(label = "pulse").animateFloat(1f, 1.07f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "idle")
    val pop by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "pop")

    Box(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).shadow(12.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface,
        ) {
            Row(Modifier.height(66.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tab(Icons.Rounded.Home, "Home", route == Routes.HOME, Modifier.weight(1f)) { onTab(Routes.HOME) }
                Tab(Icons.Rounded.GridView, "Tools", route == Routes.TOOLS, Modifier.weight(1f)) { onTab(Routes.TOOLS) }
                Spacer(Modifier.width(64.dp))
                Tab(Icons.Rounded.History, "History", route == Routes.HISTORY, Modifier.weight(1f)) { onTab(Routes.HISTORY) }
                Tab(Icons.Rounded.Tune, "Options", route == Routes.SETTINGS, Modifier.weight(1f)) { onTab(Routes.SETTINGS) }
            }
        }
        // Centre scan button: gentle idle pulse, springy "pop" when pressed
        FloatingActionButton(
            onClick = onScan, interactionSource = src, shape = CircleShape, containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-4).dp).size(60.dp).graphicsLayer {
                val s = (if (reduce) 1f else idle) * pop; scaleX = s; scaleY = s
            },
            elevation = FloatingActionButtonDefaults.elevation(8.dp),
        ) { Icon(Icons.Rounded.QrCodeScanner, "Scan QR code", Modifier.size(28.dp)) }
    }
}

/** Whole tab is the tap target (not just a 32 dp icon); a soft pill marks the selected tab. */
@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, tween(200), label = "tint")
    val pill by animateFloatAsState(if (selected) 1f else 0f, tween(250), label = "pill")
    val scale by animateFloatAsState(if (selected) 1.12f else 1f, spring(dampingRatio = 0.5f), label = "tabScale")
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(20.dp)).selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.width(56.dp).height(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = pill)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
