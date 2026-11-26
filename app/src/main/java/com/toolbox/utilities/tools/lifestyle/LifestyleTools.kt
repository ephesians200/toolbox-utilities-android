package com.toolbox.utilities.tools.lifestyle

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.NetUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.random.Random

object LifestyleTools {

    private val trivia = listOf(
        "The first computer mouse was made of wood." to true,
        "The @ symbol was first used in email in 1971." to true,
        "The first iPhone had a physical keyboard." to false,
        "QR codes were invented for tracking car parts in Japan." to true,
        "Wi-Fi stands for 'Wireless Fidelity'." to false,
        "The first 1GB hard drive weighed over 200kg." to true,
        "Bluetooth is named after a Viking king." to true,
        "The first computer virus was created to slow down a computer, not damage it." to true,
        "USB drives can only be plugged in one way, first try." to false,
        "The term 'bug' in software came from an actual moth found in a computer." to true,
    )

    val specs: List<ToolSpec> = listOf(

        ToolSpec("carbon_footprint", listOf(
            ToolInput.Number("carKm", "Car travel per week", 100.0, 0.0, 5000.0, 10.0, "km"),
            ToolInput.Number("flights", "Long-haul flights per year", 1.0, 0.0, 50.0, 1.0),
            ToolInput.Number("meatMeals", "Meat meals per week", 7.0, 0.0, 21.0, 1.0),
            ToolInput.Number("electricity", "Monthly electricity", 200.0, 0.0, 5000.0, 10.0, "kWh"),
        ), "Estimate") { _, p, _ ->
            val car = p.number("carKm", 100.0) * 52 * 0.12 // kg CO2 per km (approx petrol car)
            val flights = p.number("flights", 1.0) * 900.0
            val meat = p.number("meatMeals", 7.0) * 52 * 3.3
            val electricity = p.number("electricity", 200.0) * 12 * 0.45
            val total = (car + flights + meat + electricity) / 1000.0
            ToolResult.Text(
                "Car travel: ${(car / 1000).let { String.format(Locale.US, "%.2f", it) }} t CO₂/yr\nFlights: ${(flights / 1000).let { String.format(Locale.US, "%.2f", it) }} t CO₂/yr\nDiet: ${(meat / 1000).let { String.format(Locale.US, "%.2f", it) }} t CO₂/yr\nElectricity: ${(electricity / 1000).let { String.format(Locale.US, "%.2f", it) }} t CO₂/yr\n\nEstimated total: ${String.format(Locale.US, "%.2f", total)} tonnes CO₂/year\n(Global average is roughly 4-5 tonnes/year)",
                "Estimate",
            )
        },

        ToolSpec("compatibility_calculator", listOf(ToolInput.Text("nameA", "First name"), ToolInput.Text("nameB", "Second name")), "Calculate", note = "Just for fun — not a real relationship predictor!") { _, p, _ ->
            val a = p.text("nameA").ifBlank { fail("Enter both names") }
            val b = p.text("nameB").ifBlank { fail("Enter both names") }
            val seed = (a.lowercase() + b.lowercase()).hashCode()
            val pct = 40 + abs(Random(seed).nextInt(60))
            val verdict = when { pct >= 85 -> "Written in the stars ✨"; pct >= 65 -> "Pretty solid! 💫"; pct >= 45 -> "Could go either way 🤷"; else -> "Might be a stretch 😅" }
            ToolResult.Text("$a + $b = $pct%\n\n$verdict", "Compatibility")
        },

        ToolSpec("life_calculators", listOf(ToolInput.Text("birthdate", "Your birthdate (YYYY-MM-DD)"), ToolInput.Number("lifeExpectancy", "Life expectancy estimate", 73.0, 40.0, 110.0, 1.0, "years")), "Calculate") { _, p, _ ->
            val df = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val birth = runCatching { df.parse(p.text("birthdate").trim()) }.getOrNull() ?: fail("Enter your birthdate as YYYY-MM-DD")
            val daysLived = (System.currentTimeMillis() - birth.time) / 86_400_000L
            val yearsLived = daysLived / 365.25
            val totalDays = (p.number("lifeExpectancy", 73.0) * 365.25).toLong()
            val daysLeft = (totalDays - daysLived).coerceAtLeast(0)
            ToolResult.Text(
                "Days lived: $daysLived\nWeeks lived: ${daysLived / 7}\nYears lived: ${String.format(Locale.US, "%.1f", yearsLived)}\n\nEstimated days remaining: $daysLeft\nEstimated weeks remaining: ${daysLeft / 7}",
                "Life so far",
            )
        },

        ToolSpec("life_progress_bar", listOf(ToolInput.Choice("scope", "Show progress of", listOf("This year", "This month", "This week", "Today"))), "Show") { _, p, _ ->
            val cal = Calendar.getInstance()
            val (elapsed, total) = when (p.text("scope")) {
                "This month" -> cal.get(Calendar.DAY_OF_MONTH) to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                "This week" -> cal.get(Calendar.DAY_OF_WEEK) to 7
                "Today" -> (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) to (24 * 60)
                else -> cal.get(Calendar.DAY_OF_YEAR) to cal.getActualMaximum(Calendar.DAY_OF_YEAR)
            }
            val pct = (elapsed.toDouble() / total * 100).coerceIn(0.0, 100.0)
            val bar = "█".repeat((pct / 5).toInt()) + "░".repeat(20 - (pct / 5).toInt())
            ToolResult.Text("$bar\n${String.format(Locale.US, "%.1f", pct)}% of ${p.text("scope").replaceFirstChar { it.lowercase() }} gone", "Progress", monospace = true)
        },

        ToolSpec("nutrition_analyzer", listOf(
            ToolInput.Number("protein", "Protein", 30.0, 0.0, 500.0, 1.0, "g"),
            ToolInput.Number("carbs", "Carbs", 50.0, 0.0, 800.0, 1.0, "g"),
            ToolInput.Number("fat", "Fat", 15.0, 0.0, 300.0, 1.0, "g"),
        ), "Calculate") { _, p, _ ->
            val protein = p.number("protein", 30.0); val carbs = p.number("carbs", 50.0); val fat = p.number("fat", 15.0)
            val calories = protein * 4 + carbs * 4 + fat * 9
            ToolResult.Text(
                "Calories: ${calories.toInt()} kcal\nFrom protein: ${(protein * 4).toInt()} kcal (${String.format(Locale.US, "%.0f", protein * 4 / calories * 100)}%)\nFrom carbs: ${(carbs * 4).toInt()} kcal (${String.format(Locale.US, "%.0f", carbs * 4 / calories * 100)}%)\nFrom fat: ${(fat * 9).toInt()} kcal (${String.format(Locale.US, "%.0f", fat * 9 / calories * 100)}%)",
                "Breakdown",
            )
        },

        ToolSpec("screen_time_calculator", listOf(
            ToolInput.Number("daily", "Average daily screen time", 5.0, 0.0, 20.0, 0.5, "hrs"),
        ), "Calculate") { _, p, _ ->
            val daily = p.number("daily", 5.0)
            val weekly = daily * 7; val yearly = daily * 365
            ToolResult.Text(
                "Per week: ${String.format(Locale.US, "%.0f", weekly)} hours (${String.format(Locale.US, "%.1f", weekly / 24)} days)\nPer year: ${String.format(Locale.US, "%.0f", yearly)} hours (${String.format(Locale.US, "%.0f", yearly / 24)} days)\nOver a 60-year adult life: ~${String.format(Locale.US, "%.1f", yearly * 60 / 24 / 365.25)} years",
                "Estimate",
            )
        },

        ToolSpec("tech_trivia_generator", listOf(), "New question") { _, _, _ ->
            val (statement, isTrue) = trivia.random()
            ToolResult.Text("$statement\n\nTrue or False?\n\n(Answer: ${if (isTrue) "True" else "False"})", "Tech trivia")
        },

        ToolSpec("this_day_in_history", listOf(), "What happened today?") { _, _, _ ->
            val cal = Calendar.getInstance()
            val month = cal.get(Calendar.MONTH) + 1; val day = cal.get(Calendar.DAY_OF_MONTH)
            val root = NetUtils.getJson("https://byabbe.se/on-this-day/$month/$day/events.json") as? JsonObject
            val lines = (root?.get("events") as? JsonArray).orEmpty().mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val year = (o["year"] as? JsonPrimitive)?.content
                val text = (o["description"] as? JsonPrimitive)?.content
                if (year != null && text != null) "$year: $text" else null
            }.take(6)
            if (lines.isEmpty()) fail("No events found for today")
            ToolResult.Text(lines.joinToString("\n\n"), "This day in history")
        },

        ToolSpec("upgrade_calculator", listOf(
            ToolInput.Number("currentValue", "Current phone's resale value", 200.0, 0.0, 5000.0),
            ToolInput.Number("newPrice", "New phone price", 1000.0, 0.0, 10000.0),
            ToolInput.Number("yearsPlanned", "Years you'll keep the new one", 3.0, 1.0, 10.0, 1.0),
        ), "Calculate") { _, p, _ ->
            val netCost = p.number("newPrice", 1000.0) - p.number("currentValue", 200.0)
            val perYear = netCost / p.number("yearsPlanned", 3.0)
            val verdict = if (perYear < 150) "That's a pretty reasonable upgrade cost." else if (perYear < 300) "Worth it if you'll really use the new features." else "That's a steep yearly cost — maybe wait a cycle."
            ToolResult.Text("Net cost after trade-in: ${String.format(Locale.US, "%.2f", netCost)}\nCost per year: ${String.format(Locale.US, "%.2f", perYear)}\n\n$verdict", "Result")
        },

        ToolSpec("water_tracker", listOf(
            ToolInput.Number("glasses", "Glasses of water today", 4.0, 0.0, 30.0, 1.0),
            ToolInput.Number("goal", "Daily goal", 8.0, 1.0, 20.0, 1.0),
        ), "Log") { _, p, _ ->
            val glasses = p.int("glasses", 4); val goal = p.int("goal", 8)
            val pct = (glasses.toDouble() / goal * 100).coerceIn(0.0, 999.0)
            val bar = "█".repeat((pct / 10).toInt().coerceAtMost(10)) + "░".repeat((10 - (pct / 10).toInt()).coerceAtLeast(0))
            ToolResult.Text("$bar  $glasses/$goal glasses (${pct.toInt()}%)\n${if (glasses >= goal) "Goal reached! 💧" else "${goal - glasses} more to go"}", "Hydration", monospace = true)
        },
    )
}
