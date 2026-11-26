package com.toolbox.utilities.tools.productivity

import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlin.random.Random

object ProductivityTools {

    val specs: List<ToolSpec> = listOf(

        ToolSpec("brain_dump", listOf(ToolInput.Text("dump", "Write down everything on your mind", multiline = true)), "Sort it") { _, p, _ ->
            val lines = p.text("dump").split(Regex("[\\n.;]")).map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) fail("Write something first")
            val actions = lines.filter { Regex("^(call|email|buy|fix|finish|send|book|pay|schedule|write|clean|submit)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            val other = lines - actions.toSet()
            val out = buildString {
                if (actions.isNotEmpty()) { append("Looks actionable:\n"); actions.forEach { append("☐ $it\n") }; append("\n") }
                if (other.isNotEmpty()) { append("Everything else:\n"); other.forEach { append("• $it\n") } }
            }
            ToolResult.Text(out.trim(), "${lines.size} items sorted")
        },

        ToolSpec("countdown_timer", listOf(
            ToolInput.Text("target", "Target date & time (YYYY-MM-DD HH:MM)", placeholder = "2026-12-31 23:59"),
            ToolInput.Text("label", "What's it counting down to?", default = "the big day"),
        ), "Count down") { _, p, _ ->
            val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { isLenient = false }
            val target = runCatching { df.parse(p.text("target").trim()) }.getOrNull() ?: fail("Enter the date as YYYY-MM-DD HH:MM")
            val diffMs = target.time - System.currentTimeMillis()
            if (diffMs <= 0) return@ToolSpec ToolResult.Text("${p.text("label", "It")} already happened!", "Countdown")
            val days = diffMs / 86_400_000; val hours = (diffMs / 3_600_000) % 24; val mins = (diffMs / 60_000) % 60
            ToolResult.Text("$days days, $hours hours, $mins minutes\nuntil ${p.text("label", "the big day")}", "Countdown")
        },

        ToolSpec("daily_journal", listOf(ToolInput.Text("entry", "What happened today?", multiline = true)), "Save entry") { _, p, _ ->
            val date = SimpleDateFormat("EEEE, MMM d yyyy", Locale.getDefault()).format(Date())
            val text = p.text("entry").ifBlank { fail("Write something first") }
            ToolResult.Text("$date\n\n$text", "Journal entry saved to history")
        },

        ToolSpec("daily_standup", listOf(
            ToolInput.Text("yesterday", "What did you do yesterday?", multiline = true),
            ToolInput.Text("today", "What will you do today?", multiline = true),
            ToolInput.Text("blockers", "Any blockers?", multiline = true),
        ), "Format") { _, p, _ ->
            val date = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
            ToolResult.Text(
                "Standup — $date\n\nYesterday:\n${p.text("yesterday").ifBlank { "—" }}\n\nToday:\n${p.text("today").ifBlank { "—" }}\n\nBlockers:\n${p.text("blockers").ifBlank { "None" }}",
                "Standup notes",
            )
        },

        ToolSpec("decision_matrix", listOf(
            ToolInput.Text("options", "Options, one per line", multiline = true, placeholder = "Option A\nOption B"),
            ToolInput.Text("scores", "Scores, one line per option: option, criterion1, criterion2…", multiline = true, placeholder = "Option A, 8, 6, 7\nOption B, 5, 9, 8"),
        ), "Score") { _, p, _ ->
            val rows = p.text("scores").lines().filter { it.isNotBlank() }
            if (rows.isEmpty()) fail("Add scores for at least one option")
            val results = rows.map { row ->
                val parts = row.split(",").map { it.trim() }
                val name = parts.getOrElse(0) { "Option" }
                val scores = parts.drop(1).mapNotNull { it.toDoubleOrNull() }
                name to (if (scores.isEmpty()) 0.0 else scores.average())
            }.sortedByDescending { it.second }
            ToolResult.Text(results.mapIndexed { i, (name, avg) -> "${i + 1}. $name — avg score ${String.format(Locale.US, "%.1f", avg)}" }.joinToString("\n"), "Ranked")
        },

        ToolSpec("decision_wheel", listOf(ToolInput.Text("options", "Options, one per line", multiline = true, placeholder = "Pizza\nBurgers\nSushi")), "Spin") { _, p, _ ->
            val options = p.text("options").lines().map { it.trim() }.filter { it.isNotBlank() }
            if (options.size < 2) fail("Add at least 2 options")
            val pick = options[Random.nextInt(options.size)]
            ToolResult.Text("🎯 $pick", "The wheel landed on…")
        },

        ToolSpec("habit_tracker", listOf(
            ToolInput.Text("habit", "Habit name", default = "Drink water"),
            ToolInput.Number("currentStreak", "Current streak (days)", 0.0, 0.0, 1000.0, 1.0),
            ToolInput.Toggle("doneToday", "Done today?", true),
        ), "Log") { _, p, _ ->
            val streak = p.int("currentStreak", 0) + if (p.bool("doneToday", true)) 1 else 0
            val emoji = if (streak >= 30) "🏆" else if (streak >= 7) "🔥" else "🌱"
            ToolResult.Text("$emoji ${p.text("habit", "Habit")}: $streak day streak", "Logged")
        },

        ToolSpec("idea_parking_lot", listOf(ToolInput.Text("idea", "Park an idea here", multiline = true)), "Park it") { _, p, _ ->
            val idea = p.text("idea").ifBlank { fail("Write your idea first") }
            ToolResult.Text("💡 $idea\n\nParked ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())} — saved to history so you can get back to it later.", "Parked")
        },

        ToolSpec("pomodoro_timer", listOf(
            ToolInput.Number("work", "Work session", 25.0, 5.0, 90.0, 5.0, "min"),
            ToolInput.Number("shortBreak", "Short break", 5.0, 1.0, 30.0, 1.0, "min"),
            ToolInput.Number("longBreak", "Long break", 15.0, 5.0, 60.0, 5.0, "min"),
            ToolInput.Number("sessions", "Sessions before long break", 4.0, 1.0, 10.0, 1.0),
        ), "Plan sprint") { _, p, _ ->
            val sessions = p.int("sessions", 4)
            val totalWork = sessions * p.number("work", 25.0)
            val totalBreak = (sessions - 1) * p.number("shortBreak", 5.0) + p.number("longBreak", 15.0)
            ToolResult.Text(
                "${sessions} × ${p.int("work", 25)}min work + ${sessions - 1} × ${p.int("shortBreak", 5)}min break, then a ${p.int("longBreak", 15)}min break.\n\nTotal focus time: ${totalWork.toInt()} min\nTotal cycle time: ${(totalWork + totalBreak).toInt()} min",
                "Your Pomodoro plan",
            )
        },

        ToolSpec("statistics_visualizer", listOf(ToolInput.Text("numbers", "Numbers, comma or space separated", multiline = true, placeholder = "4, 8, 15, 16, 23, 42")), "Calculate") { _, p, _ ->
            val nums = Regex("-?[0-9]+(?:\\.[0-9]+)?").findAll(p.text("numbers")).map { it.value.toDouble() }.toList()
            if (nums.isEmpty()) fail("Enter some numbers")
            val sorted = nums.sorted()
            val mean = nums.average()
            val median = if (sorted.size % 2 == 0) (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2 else sorted[sorted.size / 2]
            val variance = nums.sumOf { (it - mean) * (it - mean) } / nums.size
            val mode = nums.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            ToolResult.Text(
                "Count: ${nums.size}\nSum: ${String.format(Locale.US, "%.2f", nums.sum())}\nMean: ${String.format(Locale.US, "%.2f", mean)}\nMedian: ${String.format(Locale.US, "%.2f", median)}\nMode: ${mode ?: "—"}\nMin: ${sorted.first()}  Max: ${sorted.last()}\nStd Dev: ${String.format(Locale.US, "%.2f", kotlin.math.sqrt(variance))}",
                "Statistics",
            )
        },

        ToolSpec("time_tracker", listOf(
            ToolInput.Text("task", "Task name", default = "Focused work"),
            ToolInput.Number("minutes", "Minutes spent", 30.0, 1.0, 1000.0, 1.0),
        ), "Log time") { _, p, _ ->
            val mins = p.int("minutes", 30)
            ToolResult.Text("${p.text("task", "Task")}: ${mins / 60}h ${mins % 60}m logged", "Time logged")
        },

        ToolSpec("typing_test", listOf(
            ToolInput.Text("passage", "Passage to type", default = "The quick brown fox jumps over the lazy dog while the sun sets slowly behind the hills."),
            ToolInput.Text("typed", "What you typed", multiline = true),
            ToolInput.Number("seconds", "Time taken", 30.0, 1.0, 600.0, 1.0, "s"),
        ), "Score") { _, p, _ ->
            val passage = p.text("passage"); val typed = p.text("typed")
            val words = passage.split(" ").size
            val seconds = p.number("seconds", 30.0)
            val wpm = (words / (seconds / 60.0)).roundToInt()
            var correct = 0
            for (i in typed.indices) if (i < passage.length && typed[i] == passage[i]) correct++
            val accuracy = if (typed.isEmpty()) 0.0 else correct.toDouble() / typed.length * 100
            ToolResult.Text("Speed: ~$wpm WPM\nAccuracy: ${String.format(Locale.US, "%.1f", accuracy)}%", "Result")
        },

        ToolSpec("world_clock", listOf(ToolInput.Choice("cities", "Show times for", listOf(
            "London, New York, Tokyo, Accra", "Accra, Lagos, Nairobi, Johannesburg", "Los Angeles, Chicago, London, Dubai", "Sydney, Singapore, Delhi, Accra",
        ))), "Show times") { _, p, _ ->
            val zoneMap = mapOf(
                "London" to "Europe/London", "New York" to "America/New_York", "Tokyo" to "Asia/Tokyo", "Accra" to "Africa/Accra",
                "Lagos" to "Africa/Lagos", "Nairobi" to "Africa/Nairobi", "Johannesburg" to "Africa/Johannesburg",
                "Los Angeles" to "America/Los_Angeles", "Chicago" to "America/Chicago", "Dubai" to "Asia/Dubai",
                "Sydney" to "Australia/Sydney", "Singapore" to "Asia/Singapore", "Delhi" to "Asia/Kolkata",
            )
            val cities = p.text("cities").split(",").map { it.trim() }
            val df = SimpleDateFormat("EEE, MMM d — HH:mm", Locale.getDefault())
            val lines = cities.map { city ->
                val tz = zoneMap[city] ?: TimeZone.getDefault().id
                df.timeZone = TimeZone.getTimeZone(tz)
                "$city: ${df.format(Date())}"
            }
            ToolResult.Text(lines.joinToString("\n"), "World clock")
        },
    )
}
