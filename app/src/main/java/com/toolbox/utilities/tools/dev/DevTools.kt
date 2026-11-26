package com.toolbox.utilities.tools.dev

import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlin.random.Random

object DevTools {

    fun prettyJson(input: String): String {
        val sb = StringBuilder(); var indent = 0; var inString = false; var i = 0
        fun newline() { sb.append('\n'); repeat(indent) { sb.append("  ") } }
        while (i < input.length) {
            val c = input[i]
            if (inString) {
                sb.append(c)
                if (c == '\\' && i + 1 < input.length) { sb.append(input[i + 1]); i += 2; continue }
                if (c == '"') inString = false
                i++; continue
            }
            when (c) {
                '"' -> { inString = true; sb.append(c) }
                '{', '[' -> {
                    sb.append(c)
                    val next = input.getOrNull(i + 1)
                    if (next == '}' || next == ']') { sb.append(next); i += 2; continue }
                    indent++; newline()
                }
                '}', ']' -> { indent--; newline(); sb.append(c) }
                ',' -> { sb.append(c); newline() }
                ':' -> sb.append(": ")
                ' ', '\n', '\t', '\r' -> {}
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString()
    }

    private fun validateJson(s: String): Boolean {
        var depthCurly = 0; var depthSquare = 0; var inString = false; var i = 0
        while (i < s.length) {
            val c = s[i]
            if (inString) { if (c == '\\') { i += 2; continue }; if (c == '"') inString = false }
            else when (c) {
                '"' -> inString = true
                '{' -> depthCurly++; '}' -> depthCurly--
                '[' -> depthSquare++; ']' -> depthSquare--
            }
            i++
        }
        return depthCurly == 0 && depthSquare == 0 && !inString
    }

    fun hash(algorithm: String, bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "dev_base64",
            inputs = listOf(ToolInput.Text("text", "Text", multiline = true), ToolInput.Choice("mode", "Operation", listOf("Encode", "Decode"))),
            actionLabel = "Run",
        ) { _, p, _ ->
            val out = if (p.text("mode") == "Decode") runCatching { String(Base64.getDecoder().decode(p.text("text").trim())) }.getOrElse { fail("Not valid Base64") }
            else Base64.getEncoder().encodeToString(p.text("text").toByteArray())
            ToolResult.Text(out, "Result", monospace = true)
        },

        ToolSpec(
            id = "dev_uuid",
            inputs = listOf(ToolInput.Number("count", "How many", 1.0, 1.0, 100.0, 1.0), ToolInput.Toggle("upper", "Uppercase", false)),
            actionLabel = "Generate",
        ) { _, p, _ ->
            val n = p.int("count", 1)
            val list = (1..n).map { UUID.randomUUID().toString() }.let { if (p.bool("upper")) it.map(String::uppercase) else it }
            ToolResult.Text(list.joinToString("\n"), "$n UUID(s)", monospace = true)
        },

        ToolSpec(
            id = "dev_json",
            inputs = listOf(ToolInput.Text("json", "JSON", multiline = true)),
            actionLabel = "Format",
        ) { _, p, _ ->
            val raw = p.text("json").ifBlank { fail("Paste some JSON first") }
            if (!validateJson(raw)) fail("Unbalanced braces/brackets – this doesn't look like valid JSON")
            ToolResult.Text(prettyJson(raw), "Formatted JSON", monospace = true)
        },

        ToolSpec(
            id = "dev_hash",
            inputs = listOf(ToolInput.Text("text", "Text", multiline = true)),
            actionLabel = "Hash",
        ) { _, p, _ ->
            val bytes = p.text("text").toByteArray()
            val out = listOf("MD5", "SHA-1", "SHA-256", "SHA-512").joinToString("\n\n") { alg -> "$alg:\n${hash(alg, bytes)}" }
            ToolResult.Text(out, "Hashes", monospace = true)
        },

        ToolSpec("cron_builder", listOf(
            ToolInput.Choice("minute", "Minute", listOf("Every minute", "0", "15", "30", "45")),
            ToolInput.Choice("hour", "Hour", listOf("Every hour", "0", "6", "9", "12", "18", "22")),
            ToolInput.Choice("day", "Day of month", listOf("Every day", "1", "15")),
            ToolInput.Choice("weekday", "Day of week", listOf("Every day", "Mon-Fri", "Sat-Sun", "Mon")),
        ), "Build") { _, p, _ ->
            val min = p.text("minute").let { if (it.startsWith("Every")) "*" else it }
            val hr = p.text("hour").let { if (it.startsWith("Every")) "*" else it }
            val dom = p.text("day").let { if (it.startsWith("Every")) "*" else it }
            val dow = when (p.text("weekday")) { "Mon-Fri" -> "1-5"; "Sat-Sun" -> "6,0"; "Mon" -> "1"; else -> "*" }
            val expr = "$min $hr $dom * $dow"
            ToolResult.Text("$expr\n\nRuns at ${if (min == "*") "every minute" else "minute $min"}, ${if (hr == "*") "every hour" else "hour $hr"}, ${if (dom == "*") "every day of the month" else "on day $dom"}, ${if (dow == "*") "every day of the week" else "on $dow (0=Sun)"}.", "Cron expression", monospace = true)
        },

        ToolSpec("fake_data_generator", listOf(
            ToolInput.Number("count", "How many records", 5.0, 1.0, 50.0, 1.0),
            ToolInput.Choice("type", "Type", listOf("People", "Emails only", "Addresses")),
        ), "Generate") { _, p, _ ->
            val first = listOf("James", "Ama", "Kwame", "Aisha", "Liam", "Fatima", "Noah", "Efua", "David", "Zara")
            val last = listOf("Mensah", "Owusu", "Smith", "Johnson", "Boateng", "Osei", "Appiah", "Brown", "Asante", "Wilson")
            val streets = listOf("Independence Ave", "Liberation Rd", "Ring Rd", "Spintex Rd", "High St", "Oak Lane")
            val n = p.int("count", 5)
            val random = Random(System.nanoTime())
            val rows = (1..n).map {
                val f = first.random(random); val l = last.random(random)
                val email = "${f.lowercase()}.${l.lowercase()}${random.nextInt(100)}@example.com"
                when (p.text("type")) {
                    "Emails only" -> email
                    "Addresses" -> "${random.nextInt(999) + 1} ${streets.random(random)}, ${listOf("Accra", "Kumasi", "Lagos", "Nairobi").random(random)}"
                    else -> "$f $l — $email — +233 ${random.nextInt(900000000) + 100000000}"
                }
            }
            ToolResult.Text(rows.joinToString("\n"), "$n fake records", monospace = true)
        },

        ToolSpec("jwt_decoder", listOf(ToolInput.Text("token", "JWT", multiline = true)), "Decode") { _, p, _ ->
            val token = p.text("token").trim().ifBlank { fail("Paste a JWT first") }
            val parts = token.split(".")
            if (parts.size < 2) fail("That doesn't look like a JWT (expected header.payload.signature)")
            fun decodePart(s: String): String = runCatching {
                val padded = s.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) }
                prettyJson(String(Base64.getDecoder().decode(padded)))
            }.getOrElse { "Could not decode" }
            ToolResult.Text("HEADER\n${decodePart(parts[0])}\n\nPAYLOAD\n${decodePart(parts[1])}", "Decoded JWT", monospace = true)
        },

        ToolSpec("tech_stack_recommender", listOf(
            ToolInput.Choice("project", "What are you building?", listOf("Simple website", "Web app with users/login", "Mobile app", "API / backend service", "Data pipeline")),
            ToolInput.Choice("team", "Team experience", listOf("Solo beginner", "Solo experienced", "Small team")),
        ), "Recommend") { _, p, _ ->
            val stack = when (p.text("project")) {
                "Simple website" -> "Static site: HTML/CSS + a framework like Astro or plain Next.js, hosted on Vercel/Netlify."
                "Web app with users/login" -> "Next.js or Django/Rails + PostgreSQL + an auth provider (Clerk/Auth0/Firebase Auth), hosted on Vercel/Render/Fly.io."
                "Mobile app" -> "React Native or Flutter for cross-platform; Kotlin/Compose or Swift/SwiftUI if you're going native on one platform."
                "API / backend service" -> "Node.js (Express/Fastify) or Python (FastAPI) + PostgreSQL, containerized with Docker."
                else -> "Python (pandas/Airflow) for orchestration, a warehouse like BigQuery/Snowflake, dbt for transforms."
            }
            val note = if (p.text("team") == "Solo beginner") "\n\nStart with the framework that has the best docs and community — you'll move faster than optimizing for 'best' tech." else ""
            ToolResult.Text(stack + note, "Suggested stack")
        },

        ToolSpec("url_parser", listOf(ToolInput.Text("url", "URL", placeholder = "https://example.com/path?query=1#section")), "Parse") { _, p, _ ->
            val raw = p.text("url").trim().ifBlank { fail("Enter a URL") }
            val uri = runCatching { java.net.URI(raw) }.getOrElse { fail("That's not a valid URL") }
            val query = uri.query?.split("&")?.filter { it.isNotBlank() }?.joinToString("\n") { "  ${it.substringBefore("=")} = ${it.substringAfter("=", "")}" } ?: "  (none)"
            ToolResult.Text(
                "Scheme: ${uri.scheme ?: "—"}\nHost: ${uri.host ?: "—"}\nPort: ${if (uri.port == -1) "default" else uri.port.toString()}\nPath: ${uri.path?.ifBlank { "/" } ?: "/"}\nFragment: ${uri.fragment ?: "—"}\n\nQuery params:\n$query",
                "URL breakdown", monospace = true,
            )
        },
    )
}
