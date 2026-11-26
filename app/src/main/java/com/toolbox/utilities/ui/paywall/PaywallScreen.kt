package com.toolbox.utilities.ui.paywall

import android.app.Activity
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.billing.BillingManager
import com.toolbox.utilities.billing.BillingManager.Plan
import com.toolbox.utilities.model.Category
import com.toolbox.utilities.model.Tool
import com.toolbox.utilities.ui.components.IconChip
import com.toolbox.utilities.ui.components.StaggerIn
import com.toolbox.utilities.ui.components.rememberReduceMotion
import com.toolbox.utilities.ui.components.shimmerSweep
import kotlin.math.roundToInt

private val perks = listOf(
    "Save, share and export results from every Pro tool",
    "PDF, video, audio and batch processing with no limits",
    "Multi-page scan → PDF, signing, annotating",
    "New tools added at no extra cost",
)

private data class CompareRow(val label: String, val free: String, val pro: String)
private val comparison = listOf(
    CompareRow("Everyday tools (QR, calculators, text, security…)", "✓", "✓"),
    CompareRow("Run any Pro tool to preview the result", "✓", "✓"),
    CompareRow("Save, share & copy Pro results", "—", "✓"),
    CompareRow("Scan to multi-page PDF, sign & annotate", "—", "✓"),
)

@Composable
fun PaywallScreen(billing: BillingManager, lockedTool: Tool?, onBack: () -> Unit) {
    val context = LocalContext.current
    val plans by billing.plans.collectAsState()
    val message by billing.message.collectAsState()
    val reduce = rememberReduceMotion()
    var picked by remember { mutableStateOf<Plan?>(null) }
    val selected = plans.firstOrNull { it.plan == picked } ?: plans.firstOrNull { it.plan == Plan.YEARLY } ?: plans.firstOrNull()

    LaunchedEffect(Unit) { billing.start() }
    LaunchedEffect(message) { message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); billing.clearMessage() } }

    // Slowly drifting gradient behind the header
    val primary = MaterialTheme.colorScheme.primary
    val drift by rememberInfiniteTransition(label = "bg").animateFloat(0f, 1f, infiniteRepeatable(tween(7000), RepeatMode.Reverse), label = "drift")
    val top = lerp(primary, Color.Black, 0.28f * (if (reduce) 0f else drift))

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, MaterialTheme.colorScheme.background)))) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text("Toolbox Pro", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Everything in all ${Category.entries.size} categories, fully unlocked.", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)

                // The tool that brought the person here
                if (lockedTool != null) {
                    Spacer(Modifier.height(18.dp))
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconChip(lockedTool.icon, lockedTool.category.tint)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(lockedTool.name, style = MaterialTheme.typography.titleSmall)
                                Text(lockedTool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Unlock Pro to use this tool.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        perks.forEachIndexed { i, perk ->
                            StaggerIn(i) {
                                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(perk, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                // Free vs Pro
                Spacer(Modifier.height(14.dp))
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.weight(1f))
                            Text("Free", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
                            Text("Pro", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
                        }
                        comparison.forEach { row ->
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { Mark(row.free) }
                                Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { Mark(row.pro, strong = true) }
                            }
                        }
                    }
                }

                // Plans
                Spacer(Modifier.height(18.dp))
                if (plans.isEmpty()) {
                    Text("Loading plans from Google Play…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val monthly = plans.firstOrNull { it.plan == Plan.MONTHLY }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        plans.forEach { info ->
                            val saving = if (info.plan == Plan.YEARLY && monthly != null && monthly.micros > 0)
                                (100 - info.micros * 100.0 / (monthly.micros * 12)).roundToInt().takeIf { it >= 5 } else null
                            PlanCard(info, selected = info.plan == selected?.plan, saving = saving) { picked = info.plan }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).navigationBarsPadding()) {
                val label = when {
                    selected == null -> "Loading…"
                    selected.trial != null -> "Start ${selected.trial} free trial"
                    selected.plan == Plan.LIFETIME -> "Unlock forever — ${selected.price}"
                    selected.plan == Plan.YEARLY -> "Subscribe — ${selected.price} / year"
                    else -> "Subscribe — ${selected.price} / month"
                }
                Button(
                    onClick = { selected?.let { s -> (context as? Activity)?.let { billing.launchPurchase(it, s.plan) } } },
                    enabled = selected != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(50)).shimmerSweep(),
                    shape = RoundedCornerShape(50),
                ) { Text(label, style = MaterialTheme.typography.titleMedium) }
                TextButton(onClick = { billing.refreshPurchases() }, modifier = Modifier.fillMaxWidth()) { Text("Restore purchases") }
                Text(
                    when {
                        selected?.plan == Plan.LIFETIME -> "One-time purchase. No subscription, no renewals."
                        selected?.trial != null -> "Free for ${selected.trial}, then ${selected.price}. Cancel any time before the trial ends in Play Store subscriptions."
                        else -> "Cancel anytime from Play Store subscriptions. Renews automatically until cancelled."
                    },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Mark(value: String, strong: Boolean = false) {
    when (value) {
        "✓" -> Icon(Icons.Rounded.Check, "Included", tint = if (strong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        "—" -> Icon(Icons.Rounded.Remove, "Not included", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
        else -> Text(value, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PlanCard(info: BillingManager.PlanInfo, selected: Boolean, saving: Int?, onSelect: () -> Unit) {
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), tween(200), label = "border")
    val (title, period) = when (info.plan) {
        Plan.MONTHLY -> "Monthly" to "per month"
        Plan.YEARLY -> "Yearly" to "per year"
        Plan.LIFETIME -> "Lifetime" to "one-time"
    }
    Surface(
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(if (selected) 2.dp else 1.dp, border),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    if (saving != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(color = MaterialTheme.colorScheme.tertiary, shape = RoundedCornerShape(50)) {
                            Text("Save $saving%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF17201B), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
                if (info.trial != null) Text("${info.trial} free trial", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(info.price, style = MaterialTheme.typography.titleSmall)
                Text(period, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
