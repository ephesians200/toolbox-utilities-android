package com.toolbox.utilities.ui.tracker

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.rememberReduceMotion
import com.toolbox.utilities.util.LocalStore
import com.toolbox.utilities.util.rememberHaptic
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val json = Json { ignoreUnknownKeys = true }

// ===================== Habits =====================

@Serializable
data class Habit(val id: Long, val name: String, val days: List<String>)

/** Consecutive days ending today (or yesterday, so the streak isn't lost until the day is over). */
fun streakOf(days: Set<String>, today: LocalDate = LocalDate.now()): Int {
    var d = if (today.toString() in days) today else today.minusDays(1)
    var n = 0
    while (d.toString() in days) { n++; d = d.minusDays(1) }
    return n
}

@Composable
fun HabitTrackerScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val habits = remember {
        mutableStateListOf<Habit>().also { list ->
            LocalStore.read(ctx, "habits.json")?.let { runCatching { json.decodeFromString<List<Habit>>(it) }.getOrNull() }?.let { list.addAll(it) }
        }
    }
    var adding by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val today = remember { LocalDate.now() }

    fun persist() = LocalStore.write(ctx, "habits.json", json.encodeToString(habits.toList()))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New habit") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            GreenHeader(title = "Habit tracker", onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (habits.isEmpty()) item {
                    Text("No habits yet. Add one — then check it off each day to build a real streak.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 32.dp, horizontal = 8.dp))
                }
                items(habits, key = { it.id }) { habit ->
                    HabitCard(
                        habit = habit, today = today,
                        onToggleToday = {
                            val set = habit.days.toMutableSet()
                            val key = today.toString()
                            val nowDone = if (key in set) { set.remove(key); false } else { set.add(key); true }
                            val i = habits.indexOfFirst { it.id == habit.id }
                            if (i >= 0) habits[i] = habit.copy(days = set.sorted())
                            persist(); if (nowDone) haptic(HapticFeedbackType.LongPress)
                        },
                        onDelete = {
                            val i = habits.indexOfFirst { it.id == habit.id }
                            if (i >= 0) {
                                habits.removeAt(i); persist()
                                scope.launch {
                                    if (snackbar.showSnackbar("Habit deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                                        habits.add(i.coerceIn(0, habits.size), habit); persist()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("New habit") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("e.g. Read 10 pages") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    habits.add(Habit(System.currentTimeMillis(), name.trim(), emptyList())); persist(); adding = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HabitCard(habit: Habit, today: LocalDate, onToggleToday: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val days = remember(habit.days) { habit.days.toSet() }
    val doneToday = today.toString() in days
    val streak = streakOf(days, today)
    val reduce = rememberReduceMotion()

    // Flame bounce when today gets checked off (skipped on first composition).
    val bounce = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(doneToday) {
        if (first) { first = false } else if (doneToday && !reduce) {
            bounce.animateTo(1.5f, spring(dampingRatio = 0.35f, stiffness = 500f))
            bounce.animateTo(1f, spring(dampingRatio = 0.5f))
        }
    }
    val flameColor by androidx.compose.animation.animateColorAsState(
        if (streak > 0) Color(0xFFFF7A1A) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), tween(300), label = "flame",
    )

    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(habit.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = flameColor, modifier = Modifier.size(24.dp).scale(bounce.value))
                Text("$streak", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 2.dp))
                Text(if (streak == 1) " day" else " days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete ${habit.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.height(6.dp))
            // Last 14 days, oldest → today
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (offset in 13 downTo 0) {
                    val d = today.minusDays(offset.toLong())
                    val done = d.toString() in days
                    val fill by animateFloatAsState(if (done) 1f else 0f, tween(250), label = "dot")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(18.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = fill))
                                .border(if (offset == 0) 2.dp else 1.dp, if (offset == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
                        )
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (doneToday) FilledTonalButton(onClick = onToggleToday, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Done today — tap to undo")
            } else Button(onClick = onToggleToday, modifier = Modifier.fillMaxWidth()) { Text("Mark done today") }
        }
    }
}

// ===================== Water =====================

@Serializable
data class WaterData(val goal: Int = 8, val counts: Map<String, Int> = emptyMap())

@Composable
fun WaterTrackerScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var data by remember {
        mutableStateOf(LocalStore.read(ctx, "water.json")?.let { runCatching { json.decodeFromString<WaterData>(it) }.getOrNull() } ?: WaterData())
    }
    val haptic = rememberHaptic()
    val today = remember { LocalDate.now() }
    val key = today.toString()
    val count = data.counts[key] ?: 0

    fun update(next: WaterData) { data = next; LocalStore.write(ctx, "water.json", json.encodeToString(next)) }
    fun setToday(v: Int) = update(data.copy(counts = data.counts + (key to v.coerceIn(0, 40))))

    val progress by animateFloatAsState((count.toFloat() / data.goal).coerceIn(0f, 1f), tween(600), label = "ring")
    val track = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    val bar = MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = "Water intake", onBack = onBack)
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 22.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, -90f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(bar, -90f, 360f * progress, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", style = MaterialTheme.typography.displayMedium)
                    Text("of ${data.goal} glasses", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (count >= data.goal) Text("Goal reached 🎉", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                FilledTonalIconButton(onClick = { setToday(count - 1) }, enabled = count > 0, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Remove, "Remove a glass") }
                FilledIconButton(onClick = { setToday(count + 1); haptic(HapticFeedbackType.LongPress) }, modifier = Modifier.size(72.dp)) { Icon(Icons.Rounded.Add, "Add a glass", modifier = Modifier.size(32.dp)) }
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
                IconButton(onClick = { update(data.copy(goal = (data.goal - 1).coerceAtLeast(1))) }) { Icon(Icons.Rounded.Remove, "Lower goal") }
                Text("${data.goal}", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { update(data.copy(goal = (data.goal + 1).coerceAtMost(30))) }) { Icon(Icons.Rounded.Add, "Raise goal") }
            }
            Spacer(Modifier.height(16.dp))
            Text("Last 7 days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Start))
            Row(Modifier.fillMaxWidth().height(90.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                for (offset in 6 downTo 0) {
                    val d = today.minusDays(offset.toLong())
                    val v = data.counts[d.toString()] ?: 0
                    val h by animateFloatAsState((v.toFloat() / maxOf(data.goal, v, 1)).coerceIn(0f, 1f), tween(500), label = "bar")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(Modifier.width(18.dp).height((52 * h).dp.coerceAtLeast(3.dp)).clip(MaterialTheme.shapes.extraSmall).background(if (v >= data.goal) bar else bar.copy(alpha = 0.45f)))
                        Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
