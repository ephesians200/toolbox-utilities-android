package com.toolbox.utilities.tools.text

import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import java.util.Base64
import java.util.Locale

object TextTools {

    fun wordCount(s: String): Triple<Int, Int, Int> {
        val words = s.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val chars = s.length
        val lines = if (s.isEmpty()) 0 else s.count { it == '\n' } + 1
        return Triple(words, chars, lines)
    }

    fun toCase(s: String, mode: String): String = when (mode) {
        "UPPERCASE" -> s.uppercase(Locale.getDefault())
        "lowercase" -> s.lowercase(Locale.getDefault())
        "Title Case" -> s.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.getDefault()) } }
        "Sentence case" -> s.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
        "camelCase" -> {
            val parts = s.split(Regex("[\\s_-]+")).filter { it.isNotBlank() }
            if (parts.isEmpty()) "" else parts.first().lowercase() + parts.drop(1).joinToString("") { it.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) } }
        }
        "PascalCase" -> s.split(Regex("[\\s_-]+")).filter { it.isNotBlank() }.joinToString("") { it.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) } }
        "snake_case" -> s.trim().split(Regex("[\\s-]+")).filter { it.isNotBlank() }.joinToString("_") { it.lowercase() }
        "kebab-case" -> s.trim().split(Regex("[\\s_]+")).filter { it.isNotBlank() }.joinToString("-") { it.lowercase() }
        else -> s
    }

    fun diff(a: String, b: String): String {
        val aLines = a.lines(); val bLines = b.lines()
        val n = aLines.size; val m = bLines.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0)
            lcs[i][j] = if (aLines[i] == bLines[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        val sb = StringBuilder()
        var i = 0; var j = 0
        while (i < n && j < m) {
            when {
                aLines[i] == bLines[j] -> { sb.append("  ").append(aLines[i]).append('\n'); i++; j++ }
                lcs[i + 1][j] >= lcs[i][j + 1] -> { sb.append("- ").append(aLines[i]).append('\n'); i++ }
                else -> { sb.append("+ ").append(bLines[j]).append('\n'); j++ }
            }
        }
        while (i < n) { sb.append("- ").append(aLines[i]).append('\n'); i++ }
        while (j < m) { sb.append("+ ").append(bLines[j]).append('\n'); j++ }
        return sb.toString().ifBlank { "No differences" }
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "text_count",
            inputs = listOf(ToolInput.Text("text", "Text", multiline = true)),
            actionLabel = "Count",
        ) { _, p, _ ->
            val (w, c, l) = wordCount(p.text("text"))
            ToolResult.Text("Words: $w\nCharacters: $c\nLines: $l", "Counts")
        },

        ToolSpec(
            id = "text_case",
            inputs = listOf(
                ToolInput.Text("text", "Text", multiline = true),
                ToolInput.Choice("mode", "Convert to", listOf("UPPERCASE", "lowercase", "Title Case", "Sentence case", "camelCase", "PascalCase", "snake_case", "kebab-case")),
            ),
            actionLabel = "Convert",
        ) { _, p, _ -> ToolResult.Text(toCase(p.text("text"), p.text("mode", "UPPERCASE")), "Converted text") },

        ToolSpec(
            id = "text_diff",
            inputs = listOf(ToolInput.Text("a", "Original text", multiline = true), ToolInput.Text("b", "Changed text", multiline = true)),
            actionLabel = "Compare",
            note = "Lines starting with − were removed, + were added.",
        ) { _, p, _ -> ToolResult.Text(diff(p.text("a"), p.text("b")), "Differences", monospace = true) },

        ToolSpec(
            id = "text_replace",
            inputs = listOf(
                ToolInput.Text("text", "Text", multiline = true),
                ToolInput.Text("find", "Find"),
                ToolInput.Text("replace", "Replace with"),
                ToolInput.Toggle("regex", "Use regex", false),
                ToolInput.Toggle("caseSensitive", "Case sensitive", true),
            ),
            actionLabel = "Replace",
        ) { _, p, _ ->
            val find = p.text("find").ifBlank { fail("Enter text to find") }
            val out = if (p.bool("regex")) {
                val opts = if (p.bool("caseSensitive", true)) emptySet() else setOf(RegexOption.IGNORE_CASE)
                runCatching { Regex(find, opts).replace(p.text("text"), p.text("replace")) }.getOrElse { fail("Invalid regex: ${it.message}") }
            } else if (p.bool("caseSensitive", true)) p.text("text").replace(find, p.text("replace"))
            else Regex(Regex.escape(find), RegexOption.IGNORE_CASE).replace(p.text("text"), p.text("replace"))
            ToolResult.Text(out, "Result")
        },

        ToolSpec(
            id = "text_encode",
            inputs = listOf(
                ToolInput.Text("text", "Text", multiline = true),
                ToolInput.Choice("mode", "Operation", listOf("Base64 encode", "Base64 decode", "URL encode", "URL decode")),
            ),
            actionLabel = "Run",
        ) { _, p, _ ->
            val text = p.text("text")
            val out = when (p.text("mode")) {
                "Base64 encode" -> Base64.getEncoder().encodeToString(text.toByteArray())
                "Base64 decode" -> runCatching { String(Base64.getDecoder().decode(text.trim())) }.getOrElse { fail("Not valid Base64") }
                "URL encode" -> java.net.URLEncoder.encode(text, "UTF-8")
                else -> runCatching { java.net.URLDecoder.decode(text, "UTF-8") }.getOrElse { fail("Not valid URL encoding") }
            }
            ToolResult.Text(out, "Result", monospace = true)
        },

        ToolSpec(
            id = "text_regex",
            inputs = listOf(
                ToolInput.Text("pattern", "Pattern"),
                ToolInput.Text("text", "Test text", multiline = true),
                ToolInput.Toggle("ignoreCase", "Ignore case", false),
            ),
            actionLabel = "Test",
        ) { _, p, _ ->
            val pattern = p.text("pattern").ifBlank { fail("Enter a pattern") }
            val opts = if (p.bool("ignoreCase")) setOf(RegexOption.IGNORE_CASE) else emptySet()
            val regex = runCatching { Regex(pattern, opts) }.getOrElse { fail("Invalid regex: ${it.message}") }
            val matches = regex.findAll(p.text("text")).toList()
            val out = if (matches.isEmpty()) "No matches" else matches.mapIndexed { i, m ->
                "Match ${i + 1} @ ${m.range.first}-${m.range.last}: \"${m.value}\"" + if (m.groupValues.size > 1) "\n  groups: ${m.groupValues.drop(1)}" else ""
            }.joinToString("\n")
            ToolResult.Text(out, "${matches.size} match(es)", monospace = true)
        },

        ToolSpec(
            id = "csv_json",
            inputs = listOf(
                ToolInput.Files("file", "CSV or JSON file", Mime.CSV_JSON),
                ToolInput.Choice("dir", "Direction", listOf("CSV → JSON", "JSON → CSV")),
            ),
            actionLabel = "Convert",
        ) { ctx, p, _ ->
            val uri = p.file("file")
            val raw = FileUtils.readText(ctx, uri)
            val base = FileUtils.baseName(ctx, uri)
            if (p.text("dir").startsWith("CSV")) {
                val rows = parseCsv(raw)
                if (rows.isEmpty()) fail("Empty CSV")
                val header = rows.first()
                val json = StringBuilder("[\n")
                rows.drop(1).forEachIndexed { i, row ->
                    json.append("  {")
                    json.append(header.indices.joinToString(", ") { idx -> "\"${jsonEscape(header[idx])}\": \"${jsonEscape(row.getOrElse(idx) { "" })}\"" })
                    json.append("}").append(if (i < rows.size - 2) ",\n" else "\n")
                }
                json.append("]")
                val out = FileUtils.newOutput(ctx, "$base.json"); out.writeText(json.toString())
                ToolResult.Files(listOf(OutputFile(out, "application/json")), "${rows.size - 1} rows")
            } else {
                val keys = Regex("\"(.*?)\"\\s*:").findAll(raw).map { it.groupValues[1] }.distinct().toList()
                if (keys.isEmpty()) fail("Could not detect JSON fields")
                val objects = Regex("\\{[^{}]*}").findAll(raw).toList()
                val sb = StringBuilder(keys.joinToString(",") { csvEscape(it) }).append("\n")
                objects.forEach { obj ->
                    val values = keys.map { k -> Regex("\"${Regex.escape(k)}\"\\s*:\\s*\"(.*?)\"").find(obj.value)?.groupValues?.get(1) ?: "" }
                    sb.append(values.joinToString(",") { csvEscape(it) }).append("\n")
                }
                val out = FileUtils.newOutput(ctx, "$base.csv"); out.writeText(sb.toString())
                ToolResult.Files(listOf(OutputFile(out, "text/csv")), "${objects.size} rows")
            }
        },
    )

    private fun parseCsv(raw: String): List<List<String>> = raw.lines().filter { it.isNotBlank() }.map { line ->
        val cells = mutableListOf<String>(); val cur = StringBuilder(); var inQuotes = false; var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { cells += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        cells += cur.toString()
        cells
    }

    private fun jsonEscape(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
    private fun csvEscape(s: String) = if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"${s.replace("\"", "\"\"")}\"" else s
}
