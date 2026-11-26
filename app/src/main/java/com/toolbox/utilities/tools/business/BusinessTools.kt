package com.toolbox.utilities.tools.business

import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import com.toolbox.utilities.util.NetUtils
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

object BusinessTools {

    private fun money(v: Double) = String.format(Locale.US, "%.2f", v)

    val specs: List<ToolSpec> = listOf(

        ToolSpec("adsense_calculator", listOf(
            ToolInput.Number("pageviews", "Monthly pageviews", 50000.0, 0.0, 100_000_000.0, 1000.0),
            ToolInput.Number("ctr", "Click-through rate", 1.5, 0.1, 20.0, 0.1, "%"),
            ToolInput.Number("cpc", "Avg. cost per click", 0.15, 0.01, 20.0, 0.01, "$"),
        ), "Estimate") { _, p, _ ->
            val clicks = p.number("pageviews", 50000.0) * p.number("ctr", 1.5) / 100.0
            val revenue = clicks * p.number("cpc", 0.15)
            ToolResult.Text("Estimated clicks: ${clicks.toInt()}\nEstimated monthly revenue: $${money(revenue)}\nEstimated yearly revenue: $${money(revenue * 12)}", "Estimate")
        },

        ToolSpec("bill_splitter", listOf(
            ToolInput.Number("total", "Bill total", 100.0, 0.0, 1_000_000.0),
            ToolInput.Number("tip", "Tip %", 10.0, 0.0, 100.0),
            ToolInput.Number("people", "Number of people", 2.0, 1.0, 50.0, 1.0),
        ), "Split") { _, p, _ ->
            val total = p.number("total", 100.0); val withTip = total * (1 + p.number("tip", 10.0) / 100.0)
            val people = p.int("people", 2).coerceAtLeast(1)
            ToolResult.Text("Total with tip: ${money(withTip)}\nEach person pays: ${money(withTip / people)}", "Split")
        },

        ToolSpec("compound_interest", listOf(
            ToolInput.Number("principal", "Starting amount", 1000.0, 0.0, 100_000_000.0),
            ToolInput.Number("monthly", "Monthly contribution", 100.0, 0.0, 1_000_000.0),
            ToolInput.Number("rate", "Annual interest rate", 8.0, 0.0, 50.0, 0.1, "%"),
            ToolInput.Number("years", "Years", 10.0, 1.0, 60.0, 1.0),
        ), "Calculate") { _, p, _ ->
            val r = p.number("rate", 8.0) / 100.0 / 12.0; val months = p.int("years", 10) * 12
            var balance = p.number("principal", 1000.0); var contributed = balance
            repeat(months) { balance = balance * (1 + r) + p.number("monthly", 100.0); contributed += p.number("monthly", 100.0) }
            ToolResult.Text("Final balance: ${money(balance)}\nTotal contributed: ${money(contributed)}\nInterest earned: ${money(balance - contributed)}", "Result")
        },

        ToolSpec("ecg_bill_estimator", listOf(
            ToolInput.Number("units", "Units used (kWh)", 200.0, 0.0, 20000.0, 1.0),
            ToolInput.Choice("tariff", "Customer class", listOf("Residential", "Non-Residential")),
        ), "Estimate", note = "Approximate PURC-style tiered tariff — check your actual ECG bill for exact rates.") { _, p, _ ->
            val units = p.number("units", 200.0)
            // Tiered residential bands, illustrative approximation
            val bill = if (p.text("tariff").startsWith("Residential")) {
                var remaining = units; var cost = 0.0
                val bands = listOf(50.0 to 0.55, 100.0 to 0.95, 150.0 to 1.35, 300.0 to 1.75, Double.MAX_VALUE to 2.25)
                for ((size, rate) in bands) { val use = minOf(remaining, size); cost += use * rate; remaining -= use; if (remaining <= 0) break }
                cost
            } else units * 1.85
            ToolResult.Text("Estimated bill: GHS ${money(bill)}\nUnits: ${units.toInt()} kWh", "Estimate")
        },

        ToolSpec("expense_tracker", listOf(
            ToolInput.Text("entries", "Expenses — one per line: name, amount", multiline = true, placeholder = "Rent, 1200\nGroceries, 350\nTransport, 120"),
        ), "Total") { _, p, _ ->
            val lines = p.text("entries").lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) fail("Add at least one expense line")
            var total = 0.0
            val rows = lines.map { line ->
                val parts = line.split(",")
                val name = parts.getOrElse(0) { "Item" }.trim()
                val amt = parts.getOrElse(1) { "0" }.trim().toDoubleOrNull() ?: 0.0
                total += amt
                "$name: ${money(amt)}"
            }
            ToolResult.Text(rows.joinToString("\n") + "\n\nTotal: ${money(total)}", "${lines.size} expenses")
        },

        ToolSpec("fire_calculator", listOf(
            ToolInput.Number("expenses", "Annual expenses", 24000.0, 0.0, 10_000_000.0),
            ToolInput.Number("saved", "Currently saved", 20000.0, 0.0, 100_000_000.0),
            ToolInput.Number("monthly", "Monthly savings", 800.0, 0.0, 1_000_000.0),
            ToolInput.Number("return_", "Expected annual return", 7.0, 0.0, 30.0, 0.1, "%"),
        ), "Calculate") { _, p, _ ->
            val target = p.number("expenses", 24000.0) * 25 // 4% rule
            val r = p.number("return_", 7.0) / 100.0 / 12.0
            var balance = p.number("saved", 20000.0); var months = 0
            while (balance < target && months < 1200) { balance = balance * (1 + r) + p.number("monthly", 800.0); months++ }
            val years = months / 12; val rem = months % 12
            ToolResult.Text("FIRE number (25× expenses): ${money(target)}\nTime to reach it: ${if (months >= 1200) "100+ years — increase savings" else "$years years, $rem months"}", "FIRE plan")
        },

        ToolSpec("freelance_rate_calculator", listOf(
            ToolInput.Number("goal", "Desired annual income", 60000.0, 0.0, 10_000_000.0),
            ToolInput.Number("weeks", "Working weeks per year", 46.0, 1.0, 52.0, 1.0),
            ToolInput.Number("hours", "Billable hours per week", 25.0, 1.0, 80.0, 1.0),
            ToolInput.Number("overhead", "Business overhead", 15.0, 0.0, 100.0, 1.0, "%"),
        ), "Calculate") { _, p, _ ->
            val billableHours = p.number("weeks", 46.0) * p.number("hours", 25.0)
            val target = p.number("goal", 60000.0) * (1 + p.number("overhead", 15.0) / 100.0)
            val rate = if (billableHours > 0) target / billableHours else 0.0
            ToolResult.Text("Billable hours/year: ${billableHours.toInt()}\nMinimum hourly rate: ${money(rate)}\nSuggested rate (with buffer): ${money(rate * 1.15)}", "Your rate")
        },

        ToolSpec("ghana_tax_calculator", listOf(ToolInput.Number("gross", "Gross monthly salary (GHS)", 4000.0, 0.0, 1_000_000.0)),
            "Calculate", note = "Approximate GRA PAYE bands — for guidance only, not tax advice.") { _, p, _ ->
            val gross = p.number("gross", 4000.0)
            val ssnit = gross * 0.055 // employee 5.5%
            val taxable = gross - ssnit
            val bands = listOf(490.0 to 0.0, 110.0 to 0.05, 130.0 to 0.10, 3166.67 to 0.175, 16000.0 to 0.25, 30520.0 to 0.30, Double.MAX_VALUE to 0.35)
            var remaining = taxable; var tax = 0.0
            for ((size, rate) in bands) { val use = minOf(remaining, size); tax += use * rate; remaining -= use; if (remaining <= 0) break }
            val net = gross - ssnit - tax
            ToolResult.Text("SSNIT (5.5%): ${money(ssnit)}\nEstimated PAYE: ${money(tax)}\nTake-home pay: GHS ${money(net)}", "Result")
        },

        ToolSpec("ghs_exchange_rate", listOf(ToolInput.Choice("currency", "Against", listOf("USD", "EUR", "GBP", "NGN", "ZAR"))), "Get rate") { _, p, _ ->
            val currency = p.text("currency", "USD")
            val rate = NetUtils.fetchJsonNumber("https://open.er-api.com/v6/latest/$currency", "GHS")
                ?: fail("Couldn't reach the exchange rate service. Check your connection and try again.")
            ToolResult.Text("1 $currency = ${String.format(Locale.US, "%.2f", rate)} GHS", "Live rate")
        },

        ToolSpec("invoice_generator", listOf(
            ToolInput.Text("from", "From (your name/business)"),
            ToolInput.Text("to", "Bill to"),
            ToolInput.Text("items", "Items — one per line: description, qty, price", multiline = true, placeholder = "Website design, 1, 1500\nHosting setup, 1, 200"),
            ToolInput.Number("tax", "Tax rate", 0.0, 0.0, 30.0, 0.5, "%"),
        ), "Generate PDF") { ctx, p, _ ->
            val items = p.text("items").lines().filter { it.isNotBlank() }.map { line ->
                val parts = line.split(","); val desc = parts.getOrElse(0) { "Item" }.trim()
                val qty = parts.getOrElse(1) { "1" }.trim().toDoubleOrNull() ?: 1.0
                val price = parts.getOrElse(2) { "0" }.trim().toDoubleOrNull() ?: 0.0
                Triple(desc, qty, price)
            }
            if (items.isEmpty()) fail("Add at least one item")
            val subtotal = items.sumOf { it.second * it.third }
            val tax = subtotal * p.number("tax") / 100.0
            val text = buildString {
                append("INVOICE\n\nFrom: ${p.text("from")}\nTo: ${p.text("to")}\n\n")
                items.forEach { (desc, qty, price) -> append("$desc  x${qty.toInt()}  @ ${money(price)}  = ${money(qty * price)}\n") }
                append("\nSubtotal: ${money(subtotal)}\nTax: ${money(tax)}\nTotal: ${money(subtotal + tax)}")
            }
            val out = com.toolbox.utilities.tools.docx.DocxTools.textToPdf(ctx, text, "invoice_${System.currentTimeMillis()}.pdf")
            ToolResult.Files(listOf(out), "Total: ${money(subtotal + tax)}")
        },

        ToolSpec("meeting_cost_calculator", listOf(
            ToolInput.Number("attendees", "Attendees", 6.0, 1.0, 200.0, 1.0),
            ToolInput.Number("avgSalary", "Avg. annual salary", 60000.0, 0.0, 10_000_000.0),
            ToolInput.Number("minutes", "Meeting length (minutes)", 60.0, 5.0, 480.0, 5.0),
        ), "Calculate") { _, p, _ ->
            val hourlyRate = p.number("avgSalary", 60000.0) / 2080.0 // ~ working hours/year
            val cost = hourlyRate * p.number("attendees", 6.0) * (p.number("minutes", 60.0) / 60.0)
            ToolResult.Text("This meeting costs approximately: ${money(cost)}\n(${p.int("attendees", 6)} people × ${money(hourlyRate)}/hr × ${p.number("minutes", 60.0)} min)", "Cost")
        },

        ToolSpec("momo_fee_calculator", listOf(
            ToolInput.Number("amount", "Amount to send (GHS)", 500.0, 1.0, 100_000.0),
            ToolInput.Choice("network", "Network", listOf("MTN MoMo", "AirtelTigo Money", "Telecel Cash")),
        ), "Calculate", note = "Approximate fee bands — networks adjust these periodically.") { _, p, _ ->
            val amt = p.number("amount", 500.0)
            val fee = when {
                amt <= 50 -> 0.5; amt <= 100 -> 1.0; amt <= 200 -> 2.0; amt <= 500 -> 4.5
                amt <= 1000 -> 8.0; amt <= 2000 -> 15.0; else -> amt * 0.01
            }
            val eLevy = if (amt > 100) (amt - 100) * 0.01 else 0.0
            ToolResult.Text("Transfer fee: GHS ${money(fee)}\nE-Levy (1% above GHS100): GHS ${money(eLevy)}\nTotal deducted: GHS ${money(fee + eLevy)}\nRecipient gets: GHS ${money(amt)}", "Breakdown")
        },

        ToolSpec("mortgage_calculator", listOf(
            ToolInput.Number("price", "Home price", 200000.0, 0.0, 100_000_000.0),
            ToolInput.Number("down", "Down payment", 40000.0, 0.0, 100_000_000.0),
            ToolInput.Number("rate", "Annual interest rate", 7.0, 0.0, 30.0, 0.1, "%"),
            ToolInput.Number("years", "Term (years)", 20.0, 1.0, 40.0, 1.0),
        ), "Calculate") { _, p, _ ->
            val principal = p.number("price", 200000.0) - p.number("down", 40000.0)
            if (principal <= 0) fail("Down payment can't be more than the home price")
            val r = p.number("rate", 7.0) / 100.0 / 12.0; val months = p.int("years", 20) * 12
            val payment = if (r == 0.0) principal / months else principal * r * (1 + r).pow(months) / ((1 + r).pow(months) - 1)
            ToolResult.Text("Loan amount: ${money(principal)}\nMonthly payment: ${money(payment)}\nTotal paid: ${money(payment * months)}\nTotal interest: ${money(payment * months - principal)}", "Result")
        },

        ToolSpec("net_worth_tracker", listOf(
            ToolInput.Text("assets", "Assets — one per line: name, value", multiline = true, placeholder = "Savings, 5000\nCar, 8000"),
            ToolInput.Text("liabilities", "Liabilities — one per line: name, value", multiline = true, placeholder = "Loan, 3000"),
        ), "Calculate") { _, p, _ ->
            fun sum(s: String) = s.lines().filter { it.isNotBlank() }.sumOf { it.split(",").getOrElse(1) { "0" }.trim().toDoubleOrNull() ?: 0.0 }
            val assets = sum(p.text("assets")); val liabilities = sum(p.text("liabilities"))
            ToolResult.Text("Total assets: ${money(assets)}\nTotal liabilities: ${money(liabilities)}\nNet worth: ${money(assets - liabilities)}", "Net worth")
        },

        ToolSpec("paycheck_calculator", listOf(
            ToolInput.Number("gross", "Gross pay (per period)", 3000.0, 0.0, 1_000_000.0),
            ToolInput.Number("taxRate", "Estimated total tax/deduction rate", 20.0, 0.0, 60.0, 1.0, "%"),
        ), "Calculate") { _, p, _ ->
            val gross = p.number("gross", 3000.0); val net = gross * (1 - p.number("taxRate", 20.0) / 100.0)
            ToolResult.Text("Gross pay: ${money(gross)}\nEstimated deductions: ${money(gross - net)}\nEstimated net pay: ${money(net)}", "Result")
        },

        ToolSpec("pricing_calculator", listOf(
            ToolInput.Number("cost", "Cost per unit", 10.0, 0.0, 1_000_000.0),
            ToolInput.Number("margin", "Desired profit margin", 40.0, 0.0, 95.0, 1.0, "%"),
        ), "Calculate") { _, p, _ ->
            val cost = p.number("cost", 10.0); val margin = p.number("margin", 40.0) / 100.0
            if (margin >= 1.0) fail("Margin must be under 100%")
            val price = cost / (1 - margin)
            ToolResult.Text("Sale price: ${money(price)}\nProfit per unit: ${money(price - cost)}\nMarkup: ${String.format(Locale.US, "%.1f", (price - cost) / cost * 100)}%", "Result")
        },

        ToolSpec("roi_calculator", listOf(
            ToolInput.Number("initial", "Initial investment", 1000.0, 0.0, 100_000_000.0),
            ToolInput.Number("final", "Final value", 1300.0, 0.0, 100_000_000.0),
            ToolInput.Number("years", "Years held", 1.0, 0.01, 60.0, 0.5),
        ), "Calculate") { _, p, _ ->
            val gain = p.number("final", 1300.0) - p.number("initial", 1000.0)
            val roi = if (p.number("initial") != 0.0) gain / p.number("initial") * 100 else 0.0
            val years = p.number("years", 1.0)
            val annualized = if (p.number("initial") > 0 && years > 0) ((p.number("final") / p.number("initial")).pow(1.0 / years) - 1) * 100 else 0.0
            ToolResult.Text("Total ROI: ${String.format(Locale.US, "%.1f", roi)}%\nGain: ${money(gain)}\nAnnualized return: ${String.format(Locale.US, "%.1f", annualized)}%", "Result")
        },

        ToolSpec("savings_goal_visualizer", listOf(
            ToolInput.Number("goal", "Savings goal", 5000.0, 1.0, 100_000_000.0),
            ToolInput.Number("saved", "Saved so far", 1200.0, 0.0, 100_000_000.0),
            ToolInput.Number("monthly", "Monthly contribution", 300.0, 1.0, 1_000_000.0),
        ), "Calculate") { _, p, _ ->
            val goal = p.number("goal", 5000.0); val saved = p.number("saved", 1200.0)
            val pct = (saved / goal * 100).coerceIn(0.0, 100.0)
            val remaining = (goal - saved).coerceAtLeast(0.0)
            val months = if (p.number("monthly") > 0) kotlin.math.ceil(remaining / p.number("monthly")).toInt() else 0
            val bar = "█".repeat((pct / 5).toInt()) + "░".repeat(20 - (pct / 5).toInt())
            ToolResult.Text("$bar  ${pct.toInt()}%\n\nSaved: ${money(saved)} of ${money(goal)}\nRemaining: ${money(remaining)}\nMonths to reach goal: $months", "Progress", monospace = true)
        },

        ToolSpec("startup_cost_calculator", listOf(
            ToolInput.Text("items", "Startup costs — one per line: name, amount", multiline = true, placeholder = "Registration, 500\nWebsite, 800\nInventory, 3000"),
            ToolInput.Number("runway", "Months of operating runway", 6.0, 1.0, 36.0, 1.0),
            ToolInput.Number("monthlyBurn", "Monthly operating cost", 1000.0, 0.0, 1_000_000.0),
        ), "Calculate") { _, p, _ ->
            val setup = p.text("items").lines().filter { it.isNotBlank() }.sumOf { it.split(",").getOrElse(1) { "0" }.trim().toDoubleOrNull() ?: 0.0 }
            val runway = p.number("runway", 6.0) * p.number("monthlyBurn", 1000.0)
            ToolResult.Text("One-time setup costs: ${money(setup)}\nOperating runway (${p.int("runway", 6)} months): ${money(runway)}\nTotal capital needed: ${money(setup + runway)}", "Result")
        },

        ToolSpec("subscription_tracker", listOf(
            ToolInput.Text("subs", "Subscriptions — one per line: name, monthly cost", multiline = true, placeholder = "Netflix, 15\nSpotify, 10\nCloud storage, 5"),
        ), "Total") { _, p, _ ->
            val lines = p.text("subs").lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) fail("Add at least one subscription")
            var monthly = 0.0
            val rows = lines.map { line -> val parts = line.split(","); val amt = parts.getOrElse(1) { "0" }.trim().toDoubleOrNull() ?: 0.0; monthly += amt; "${parts.getOrElse(0) { "Item" }.trim()}: ${money(amt)}/mo" }
            ToolResult.Text(rows.joinToString("\n") + "\n\nMonthly total: ${money(monthly)}\nYearly total: ${money(monthly * 12)}", "${lines.size} subscriptions")
        },

        ToolSpec("contract_generator", listOf(
            ToolInput.Text("partyA", "Party A (service provider)"),
            ToolInput.Text("partyB", "Party B (client)"),
            ToolInput.Text("scope", "Scope of work", multiline = true),
            ToolInput.Number("fee", "Total fee", 1000.0, 0.0, 10_000_000.0),
            ToolInput.Text("startDate", "Start date", placeholder = "YYYY-MM-DD"),
            ToolInput.Number("days", "Payment due (days after invoice)", 14.0, 1.0, 90.0, 1.0),
        ), "Generate PDF") { ctx, p, _ ->
            val a = p.text("partyA").ifBlank { fail("Enter Party A") }
            val b = p.text("partyB").ifBlank { fail("Enter Party B") }
            val text = """
                SERVICE AGREEMENT

                This agreement is between $a ("Provider") and $b ("Client"), effective ${p.text("startDate").ifBlank { "the date of signing" }}.

                1. SCOPE OF WORK
                ${p.text("scope").ifBlank { "To be defined by both parties." }}

                2. FEES
                Total fee: ${money(p.number("fee", 1000.0))}. Payment is due within ${p.int("days", 14)} days of invoice.

                3. TERM
                This agreement remains in effect until the scope of work is completed, unless terminated earlier in writing by either party.

                4. SIGNATURES

                Provider: $a                Date: __________

                Client: $b                Date: __________
            """.trimIndent()
            val out = com.toolbox.utilities.tools.docx.DocxTools.textToPdf(ctx, text, "contract_${System.currentTimeMillis()}.pdf")
            ToolResult.Files(listOf(out), "Contract ready")
        },

        ToolSpec("business_name_generator", listOf(
            ToolInput.Text("keyword", "A word describing your business", default = "spark"),
            ToolInput.Choice("style", "Style", listOf("Modern", "Playful", "Professional")),
        ), "Generate") { _, p, _ ->
            val kw = p.text("keyword", "spark").trim().ifBlank { "spark" }.replaceFirstChar { it.uppercase() }
            val modern = listOf("Hub", "Labs", "Works", "Co", "Loop", "Base", "Nest", "Grid")
            val playful = listOf("Buddy", "Pop", "Wiz", "Cloud", "Bee", "Fox", "Bloom")
            val pro = listOf("Group", "Partners", "Solutions", "Consulting", "Associates", "Ventures")
            val suffixes = when (p.text("style")) { "Playful" -> playful; "Professional" -> pro; else -> modern }
            val random = Random(kw.hashCode())
            val names = (1..8).map { "$kw${suffixes[random.nextInt(suffixes.size)]}" }.distinct()
            ToolResult.Text(names.joinToString("\n"), "Name ideas")
        },
    )
}
