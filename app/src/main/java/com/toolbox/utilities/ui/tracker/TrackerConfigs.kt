package com.toolbox.utilities.ui.tracker

import com.toolbox.utilities.util.Entry
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FieldKind { TEXT, MULTILINE, NUMBER, CHOICE }

data class TrackerField(val key: String, val label: String, val kind: FieldKind = FieldKind.TEXT, val options: List<String> = emptyList())

/** Describes a list-style tracker: what to ask for, how to show a row, and what to total at the top. */
data class TrackerConfig(
    val toolId: String,
    val title: String,
    val addLabel: String,
    val emptyHint: String,
    val fields: List<TrackerField>,
    val rowTitle: (Entry) -> String,
    val rowSubtitle: (Entry) -> String,
    val rowTrailing: (Entry) -> String = { "" },
    val summary: (List<Entry>) -> List<Pair<String, String>>,
)

private fun Entry.num(key: String) = f[key]?.toDoubleOrNull() ?: 0.0
private fun money(v: Double) = String.format(Locale.US, "%,.2f", v)
private fun dateOf(e: Entry): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.ts))
private fun startOfDay(offsetDays: Int = 0): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); add(Calendar.DAY_OF_YEAR, offsetDays)
}.timeInMillis
private fun startOfMonth(): Long = Calendar.getInstance().apply {
    set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
private fun hm(minutes: Double): String { val m = minutes.toInt(); return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }

object TrackerConfigs {
    private val expenseCategories = listOf("Food", "Transport", "Bills", "Airtime & data", "Shopping", "Health", "Other")
    private val jobStatuses = listOf("Saved", "Applied", "Interview", "Offer", "Rejected")

    val byId: Map<String, TrackerConfig> = listOf(
        TrackerConfig(
            "expense_tracker", "Expense tracker", "Add expense", "No expenses yet. Tap Add expense — everything is saved on this phone.",
            listOf(TrackerField("what", "What was it for?"), TrackerField("amount", "Amount", FieldKind.NUMBER), TrackerField("cat", "Category", FieldKind.CHOICE, expenseCategories)),
            rowTitle = { it.f["what"].orEmpty() }, rowSubtitle = { "${it.f["cat"]} · ${dateOf(it)}" }, rowTrailing = { money(it.num("amount")) },
            summary = { list ->
                val month = list.filter { it.ts >= startOfMonth() }
                val top = month.groupBy { it.f["cat"] }.mapValues { (_, v) -> v.sumOf { it.num("amount") } }.maxByOrNull { it.value }
                listOf("This month" to money(month.sumOf { it.num("amount") }), "All time" to money(list.sumOf { it.num("amount") }), "Top category" to (top?.key ?: "—"))
            },
        ),
        TrackerConfig(
            "subscription_tracker", "Subscription tracker", "Add subscription", "No subscriptions yet. Add Netflix, data bundles, gym — see what they really cost.",
            listOf(TrackerField("name", "Name"), TrackerField("cost", "Cost", FieldKind.NUMBER), TrackerField("cycle", "Billed", FieldKind.CHOICE, listOf("Monthly", "Yearly"))),
            rowTitle = { it.f["name"].orEmpty() }, rowSubtitle = { it.f["cycle"].orEmpty() },
            rowTrailing = { money(it.num("cost")) + if (it.f["cycle"] == "Yearly") " /yr" else " /mo" },
            summary = { list ->
                val monthly = list.sumOf { if (it.f["cycle"] == "Yearly") it.num("cost") / 12 else it.num("cost") }
                listOf("Per month" to money(monthly), "Per year" to money(monthly * 12), "Subscriptions" to list.size.toString())
            },
        ),
        TrackerConfig(
            "job_tracker", "Job application tracker", "Add application", "No applications yet. Track each one from saved to offer.",
            listOf(TrackerField("company", "Company"), TrackerField("role", "Role"), TrackerField("status", "Status", FieldKind.CHOICE, jobStatuses), TrackerField("notes", "Notes", FieldKind.MULTILINE)),
            rowTitle = { "${it.f["company"]} — ${it.f["role"]}" }, rowSubtitle = { "${it.f["status"]} · ${dateOf(it)}" },
            summary = { list -> listOf("Applied" to list.count { it.f["status"] == "Applied" }.toString(), "Interviews" to list.count { it.f["status"] == "Interview" }.toString(), "Offers" to list.count { it.f["status"] == "Offer" }.toString()) },
        ),
        TrackerConfig(
            "net_worth_tracker", "Net worth tracker", "Add item", "Add your assets (cash, savings, property) and liabilities (loans, debts).",
            listOf(TrackerField("label", "Name"), TrackerField("kind", "Type", FieldKind.CHOICE, listOf("Asset", "Liability")), TrackerField("amount", "Amount", FieldKind.NUMBER)),
            rowTitle = { it.f["label"].orEmpty() }, rowSubtitle = { "${it.f["kind"]} · ${dateOf(it)}" },
            rowTrailing = { (if (it.f["kind"] == "Liability") "−" else "+") + money(it.num("amount")) },
            summary = { list ->
                val assets = list.filter { it.f["kind"] != "Liability" }.sumOf { it.num("amount") }
                val debts = list.filter { it.f["kind"] == "Liability" }.sumOf { it.num("amount") }
                listOf("Assets" to money(assets), "Liabilities" to money(debts), "Net worth" to money(assets - debts))
            },
        ),
        TrackerConfig(
            "time_tracker", "Time tracker", "Log time", "No time logged yet. Add what you worked on and for how long.",
            listOf(TrackerField("task", "Task"), TrackerField("minutes", "Minutes", FieldKind.NUMBER)),
            rowTitle = { it.f["task"].orEmpty() }, rowSubtitle = { dateOf(it) }, rowTrailing = { hm(it.num("minutes")) },
            summary = { list ->
                listOf("Today" to hm(list.filter { it.ts >= startOfDay() }.sumOf { it.num("minutes") }),
                    "Last 7 days" to hm(list.filter { it.ts >= startOfDay(-6) }.sumOf { it.num("minutes") }),
                    "All time" to hm(list.sumOf { it.num("minutes") }))
            },
        ),
        TrackerConfig(
            "daily_journal", "Daily journal", "New entry", "Your journal is empty. Write the first entry — it stays on this phone.",
            listOf(TrackerField("entry", "What's on your mind?", FieldKind.MULTILINE)),
            rowTitle = { it.f["entry"].orEmpty().lineSequence().firstOrNull().orEmpty().take(70) }, rowSubtitle = { dateOf(it) },
            summary = { list -> listOf("Entries" to list.size.toString(), "This week" to list.count { it.ts >= startOfDay(-6) }.toString()) },
        ),
        TrackerConfig(
            "idea_parking_lot", "Idea parking lot", "Park an idea", "Nothing parked yet. Park ideas here so they stop distracting you.",
            listOf(TrackerField("idea", "The idea", FieldKind.MULTILINE), TrackerField("status", "Status", FieldKind.CHOICE, listOf("Parked", "Doing", "Done"))),
            rowTitle = { it.f["idea"].orEmpty().lineSequence().firstOrNull().orEmpty().take(70) }, rowSubtitle = { "${it.f["status"]} · ${dateOf(it)}" },
            summary = { list -> listOf("Parked" to list.count { it.f["status"] == "Parked" }.toString(), "Doing" to list.count { it.f["status"] == "Doing" }.toString(), "Done" to list.count { it.f["status"] == "Done" }.toString()) },
        ),
    ).associateBy { it.toolId }
}
