package com.toolbox.utilities.tools.calc

import com.toolbox.utilities.util.RatesRepo
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

object CalcTools {

    // ---- Unit conversion tables (base unit = 1.0) ----
    private val length = mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0, "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344)
    private val weight = mapOf("mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.3495, "lb" to 453.592, "st" to 6350.29, "t" to 1_000_000.0)
    private val volume = mapOf("ml" to 1.0, "l" to 1000.0, "tsp" to 4.92892, "tbsp" to 14.7868, "cup" to 236.588, "fl oz" to 29.5735, "pt" to 473.176, "qt" to 946.353, "gal" to 3785.41)

    fun convert(table: Map<String, Double>, value: Double, from: String, to: String): Double {
        val f = table[from] ?: fail("Unknown unit $from"); val t = table[to] ?: fail("Unknown unit $to")
        return value * f / t
    }

    fun temperature(value: Double, from: String, to: String): Double {
        val c = when (from) { "°C" -> value; "°F" -> (value - 32) * 5 / 9; "K" -> value - 273.15; else -> fail("Unknown unit") }
        return when (to) { "°C" -> c; "°F" -> c * 9 / 5 + 32; "K" -> c + 273.15; else -> fail("Unknown unit") }
    }

    // Static offline rates vs USD (approximate – illustrative, not live).
    val currencyRates = linkedMapOf(
        "USD" to 1.0, "EUR" to 0.92, "GBP" to 0.79, "JPY" to 149.5, "CAD" to 1.36, "AUD" to 1.52,
        "CNY" to 7.24, "INR" to 83.3, "GHS" to 15.2, "NGN" to 1550.0, "ZAR" to 18.7, "CHF" to 0.88,
        "KES" to 129.0, "AED" to 3.67, "SAR" to 3.75, "XOF" to 600.0,
    )

    private fun fmt(v: Double): String = if (abs(v - v.roundToInt()) < 0.0005) v.roundToInt().toString() else String.format(Locale.US, "%.4g", v).trimEnd('0').trimEnd('.')

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "calc_units",
            inputs = listOf(
                ToolInput.Choice("category", "Category", listOf("Length", "Weight", "Volume", "Temperature")),
                ToolInput.Number("value", "Value", 1.0, -1_000_000.0, 1_000_000.0),
                ToolInput.Text("from", "From unit", default = "m"),
                ToolInput.Text("to", "To unit", default = "ft"),
            ),
            actionLabel = "Convert",
            note = "Length: mm cm m km in ft yd mi · Weight: mg g kg oz lb st t · Volume: ml l tsp tbsp cup \"fl oz\" pt qt gal · Temperature: °C °F K",
        ) { _, p, _ ->
            val v = p.number("value", 1.0); val from = p.text("from", "m"); val to = p.text("to", "ft")
            val result = when (p.text("category")) {
                "Length" -> convert(length, v, from, to)
                "Weight" -> convert(weight, v, from, to)
                "Volume" -> convert(volume, v, from, to)
                else -> temperature(v, from, to)
            }
            ToolResult.Text("${fmt(v)} $from = ${fmt(result)} $to", "Result")
        },

        ToolSpec(
            id = "calc_cooking",
            inputs = listOf(
                ToolInput.Number("value", "Amount", 1.0, 0.0, 100_000.0),
                ToolInput.Choice("from", "From", listOf("cup", "tbsp", "tsp", "ml", "fl oz", "g (water)")),
                ToolInput.Choice("to", "To", listOf("ml", "cup", "tbsp", "tsp", "fl oz", "g (water)")),
            ),
            actionLabel = "Convert",
        ) { _, p, _ ->
            fun toMl(u: String, v: Double) = if (u == "g (water)") v else convert(volume, v, u, "ml")
            fun fromMl(u: String, ml: Double) = if (u == "g (water)") ml else convert(volume, ml, "ml", u)
            val ml = toMl(p.text("from"), p.number("value", 1.0))
            val result = fromMl(p.text("to"), ml)
            ToolResult.Text("${fmt(p.number("value", 1.0))} ${p.text("from")} ≈ ${fmt(result)} ${p.text("to")}", "Result")
        },

        ToolSpec(
            id = "calc_currency",
            inputs = listOf(
                ToolInput.Number("value", "Amount", 100.0, 0.0, 100_000_000.0),
                ToolInput.Choice("from", "From", currencyRates.keys.toList()),
                ToolInput.Choice("to", "To", currencyRates.keys.toList(), default = "EUR"),
            ),
            actionLabel = "Convert",
            note = "Uses live rates when you're online, saved rates when you're not. The result says which one you got.",
        ) { ctx, p, _ ->
            val rates = RatesRepo.load(ctx)
            val from = p.text("from", "USD"); val to = p.text("to", "EUR")
            val fromRate = rates.perUsd[from] ?: fail("No rate available for $from")
            val toRate = rates.perUsd[to] ?: fail("No rate available for $to")
            val result = p.number("value", 100.0) / fromRate * toRate
            ToolResult.Text("${fmt(p.number("value", 100.0))} $from ≈ ${String.format(Locale.US, "%.2f", result)} $to\n\n${rates.label}", "Result")
        },

        ToolSpec(
            id = "calc_tip",
            inputs = listOf(
                ToolInput.Number("bill", "Bill total", 50.0, 0.0, 1_000_000.0),
                ToolInput.Number("tip", "Tip %", 15.0, 0.0, 100.0, 1.0, "%"),
                ToolInput.Number("people", "Split between", 1.0, 1.0, 50.0, 1.0, "people"),
            ),
            actionLabel = "Calculate",
        ) { _, p, _ ->
            val bill = p.number("bill", 50.0); val tipAmount = bill * p.number("tip", 15.0) / 100.0
            val total = bill + tipAmount; val people = p.int("people", 1).coerceAtLeast(1)
            ToolResult.Text(
                "Tip: ${String.format(Locale.US, "%.2f", tipAmount)}\nTotal: ${String.format(Locale.US, "%.2f", total)}\nPer person: ${String.format(Locale.US, "%.2f", total / people)}",
                "Tip breakdown",
            )
        },

        ToolSpec(
            id = "calc_loan",
            inputs = listOf(
                ToolInput.Number("amount", "Loan amount", 10000.0, 0.0, 100_000_000.0),
                ToolInput.Number("rate", "Annual interest rate", 8.0, 0.0, 100.0, 0.1, "%"),
                ToolInput.Number("months", "Term (months)", 36.0, 1.0, 480.0, 1.0),
            ),
            actionLabel = "Calculate",
        ) { _, p, _ ->
            val principal = p.number("amount", 10000.0); val months = p.int("months", 36)
            val r = p.number("rate", 8.0) / 100.0 / 12.0
            val emi = if (r == 0.0) principal / months else principal * r * (1 + r).pow(months) / ((1 + r).pow(months) - 1)
            val total = emi * months; val interest = total - principal
            ToolResult.Text(
                "Monthly payment: ${String.format(Locale.US, "%.2f", emi)}\nTotal payment: ${String.format(Locale.US, "%.2f", total)}\nTotal interest: ${String.format(Locale.US, "%.2f", interest)}",
                "Loan summary",
            )
        },

        ToolSpec(
            id = "calc_bmi",
            inputs = listOf(
                ToolInput.Number("weight", "Weight (kg)", 70.0, 1.0, 400.0),
                ToolInput.Number("height", "Height (cm)", 170.0, 30.0, 250.0),
            ),
            actionLabel = "Calculate",
        ) { _, p, _ ->
            val h = p.number("height", 170.0) / 100.0
            val bmi = p.number("weight", 70.0) / (h * h)
            val category = when { bmi < 18.5 -> "Underweight"; bmi < 25 -> "Normal weight"; bmi < 30 -> "Overweight"; else -> "Obese" }
            ToolResult.Text("BMI: ${String.format(Locale.US, "%.1f", bmi)}\nCategory: $category", "Result")
        },

        ToolSpec(
            id = "calc_date",
            inputs = listOf(
                ToolInput.Text("start", "Start date (YYYY-MM-DD)"),
                ToolInput.Text("end", "End date (YYYY-MM-DD) – empty = today"),
            ),
            actionLabel = "Calculate",
        ) { _, p, _ ->
            val df = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }
            val start = runCatching { df.parse(p.text("start").trim()) }.getOrNull() ?: fail("Enter start date as YYYY-MM-DD")
            val end = if (p.text("end").isBlank()) java.util.Date() else runCatching { df.parse(p.text("end").trim()) }.getOrNull() ?: fail("Enter end date as YYYY-MM-DD")
            val days = ((end.time - start.time) / 86_400_000L)
            ToolResult.Text("${abs(days)} days\n(${abs(days) / 7} weeks, ${abs(days) % 7} days)\n${String.format(Locale.US, "%.1f", abs(days) / 365.25)} years", "Difference")
        },

        ToolSpec(
            id = "calc_percent",
            inputs = listOf(
                ToolInput.Choice("mode", "Calculation", listOf("X% of Y", "X is what % of Y", "% change from X to Y")),
                ToolInput.Number("x", "X", 20.0, -1_000_000.0, 1_000_000.0),
                ToolInput.Number("y", "Y", 200.0, -1_000_000.0, 1_000_000.0),
            ),
            actionLabel = "Calculate",
        ) { _, p, _ ->
            val x = p.number("x", 20.0); val y = p.number("y", 200.0)
            val out = when (p.text("mode")) {
                "X% of Y" -> "$x% of $y = ${fmt(x / 100 * y)}"
                "X is what % of Y" -> "$x is ${fmt(if (y == 0.0) 0.0 else x / y * 100)}% of $y"
                else -> { val change = if (x == 0.0) 0.0 else (y - x) / x * 100; "Change from $x to $y = ${if (change >= 0) "+" else ""}${fmt(change)}%" }
            }
            ToolResult.Text(out, "Result")
        },
    )
}
