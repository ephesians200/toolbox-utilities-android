package com.toolbox.utilities.tools.career

import com.toolbox.utilities.tools.docx.DocxTools
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CareerTools {

    private val cityIndex = mapOf(
        "Accra" to 45.0, "Lagos" to 42.0, "Nairobi" to 40.0, "Johannesburg" to 48.0,
        "London" to 100.0, "New York" to 100.0, "Dubai" to 80.0, "Remote (low cost)" to 35.0,
    )

    val specs: List<ToolSpec> = listOf(

        ToolSpec("career_matcher", listOf(
            ToolInput.Choice("strength", "You're best at", listOf("Solving logical problems", "Creating & designing things", "Persuading & connecting with people", "Organizing & planning")),
            ToolInput.Choice("environment", "You prefer to work", listOf("Alone, deep focus", "In a small close-knit team", "Leading a group", "Meeting new people constantly")),
            ToolInput.Choice("motivation", "What matters most", listOf("Steady income & stability", "Creative freedom", "Making an impact", "Growth & learning fast")),
        ), "Match me") { _, p, _ ->
            val scores = mutableMapOf("Software / Data" to 0, "Design / Creative" to 0, "Sales / Marketing" to 0, "Operations / Project Management" to 0, "Entrepreneurship" to 0)
            fun MutableMap<String, Int>.add(key: String, n: Int) { this[key] = (this[key] ?: 0) + n }
            when (p.text("strength")) {
                "Solving logical problems" -> scores.add("Software / Data", 2)
                "Creating & designing things" -> scores.add("Design / Creative", 2)
                "Persuading & connecting with people" -> scores.add("Sales / Marketing", 2)
                else -> scores.add("Operations / Project Management", 2)
            }
            when (p.text("environment")) {
                "Alone, deep focus" -> scores.add("Software / Data", 1)
                "Leading a group" -> scores.add("Entrepreneurship", 2)
                "Meeting new people constantly" -> scores.add("Sales / Marketing", 1)
                else -> scores.add("Operations / Project Management", 1)
            }
            when (p.text("motivation")) {
                "Creative freedom" -> scores.add("Design / Creative", 1)
                "Making an impact" -> scores.add("Entrepreneurship", 1)
                "Growth & learning fast" -> scores.add("Software / Data", 1)
                else -> scores.add("Operations / Project Management", 1)
            }
            val top = scores.entries.sortedByDescending { it.value }
            ToolResult.Text("Best fit: ${top[0].key}\nAlso consider: ${top[1].key}", "Your match")
        },

        ToolSpec("cover_letter_generator", listOf(
            ToolInput.Text("name", "Your name"),
            ToolInput.Text("role", "Role you're applying for"),
            ToolInput.Text("company", "Company name"),
            ToolInput.Text("strengths", "2-3 relevant strengths, comma separated", placeholder = "attention to detail, fast learner, team player"),
            ToolInput.Text("why", "Why this company (one line)", multiline = true),
        ), "Draft it") { _, p, _ ->
            val strengths = p.text("strengths").split(",").map { it.trim() }.filter { it.isNotBlank() }
            val strengthLine = when (strengths.size) { 0 -> "a strong work ethic"; 1 -> strengths[0]; else -> strengths.dropLast(1).joinToString(", ") + " and " + strengths.last() }
            val letter = """
                Dear Hiring Manager,

                I'm writing to apply for the ${p.text("role").ifBlank { "position" }} role at ${p.text("company").ifBlank { "your company" }}. ${p.text("why").ifBlank { "Your company's work stood out to me, and I'd love to contribute to it." }}

                I bring $strengthLine, and I'm confident these would let me make an impact quickly on your team.

                I'd welcome the chance to discuss how I can help ${p.text("company").ifBlank { "your team" }} reach its goals. Thank you for your time and consideration.

                Sincerely,
                ${p.text("name").ifBlank { "Your Name" }}
            """.trimIndent()
            ToolResult.Text(letter, "Draft cover letter")
        },

        ToolSpec("job_tracker", listOf(
            ToolInput.Text("company", "Company"),
            ToolInput.Text("role", "Role"),
            ToolInput.Choice("status", "Status", listOf("Applied", "Phone Screen", "Interview", "Offer", "Rejected")),
            ToolInput.Text("notes", "Notes", multiline = true),
        ), "Log application") { _, p, _ ->
            val date = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
            ToolResult.Text("${p.text("role")} @ ${p.text("company")}\nStatus: ${p.text("status")}\nLogged: $date\n\n${p.text("notes")}", "Saved to history")
        },

        ToolSpec("resume_builder", listOf(
            ToolInput.Text("name", "Full name"),
            ToolInput.Text("contact", "Email / phone", placeholder = "you@email.com · +233 000 000 000"),
            ToolInput.Text("summary", "Summary (2-3 lines)", multiline = true),
            ToolInput.Text("experience", "Experience — one per line: role, company, dates, one-line detail", multiline = true, placeholder = "Marketing Intern, Acme Ltd, 2024-2025, Grew social reach 3x"),
            ToolInput.Text("education", "Education — one per line: degree, school, year", multiline = true, placeholder = "BSc Computer Science, University of Ghana, 2024"),
            ToolInput.Text("skills", "Skills, comma separated"),
        ), "Build PDF") { ctx, p, _ ->
            val name = p.text("name").ifBlank { fail("Enter your name") }
            val sb = StringBuilder()
            sb.append(name.uppercase()).append("\n").append(p.text("contact")).append("\n\n")
            if (p.text("summary").isNotBlank()) sb.append("SUMMARY\n").append(p.text("summary")).append("\n\n")
            val exp = p.text("experience").lines().filter { it.isNotBlank() }
            if (exp.isNotEmpty()) {
                sb.append("EXPERIENCE\n")
                exp.forEach { line -> val parts = line.split(","); sb.append(parts.getOrElse(0) { "" }.trim()).append(" — ").append(parts.getOrElse(1) { "" }.trim())
                    .append(" (").append(parts.getOrElse(2) { "" }.trim()).append(")\n").append(parts.getOrElse(3) { "" }.trim()).append("\n\n") }
            }
            val edu = p.text("education").lines().filter { it.isNotBlank() }
            if (edu.isNotEmpty()) { sb.append("EDUCATION\n"); edu.forEach { sb.append(it.trim()).append("\n") }; sb.append("\n") }
            if (p.text("skills").isNotBlank()) sb.append("SKILLS\n").append(p.text("skills"))
            val out = DocxTools.textToPdf(ctx, sb.toString(), "${name.replace(" ", "_")}_resume.pdf")
            ToolResult.Files(listOf(out), "Resume ready")
        },

        ToolSpec("salary_comparison", listOf(
            ToolInput.Number("offerA", "Offer A salary", 60000.0, 0.0, 10_000_000.0),
            ToolInput.Choice("cityA", "Offer A city", cityIndex.keys.toList()),
            ToolInput.Number("offerB", "Offer B salary", 65000.0, 0.0, 10_000_000.0),
            ToolInput.Choice("cityB", "Offer B city", cityIndex.keys.toList(), default = "London"),
        ), "Compare", note = "Uses a rough built-in cost-of-living index — treat as a starting point, not exact.") { _, p, _ ->
            val a = p.number("offerA", 60000.0) / (cityIndex[p.text("cityA")] ?: 100.0)
            val b = p.number("offerB", 65000.0) / (cityIndex[p.text("cityB")] ?: 100.0)
            val better = if (a >= b) "A" else "B"
            ToolResult.Text(
                "Offer A adjusted value: ${String.format(Locale.US, "%.0f", a * 100)}\nOffer B adjusted value: ${String.format(Locale.US, "%.0f", b * 100)}\n\nBetter real value: Offer $better",
                "Comparison",
            )
        },
    )
}
