package com.toolbox.utilities.tools.security

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.NetUtils
import java.security.SecureRandom
import kotlin.math.log2
import kotlin.math.pow

object SecurityTools {

    private val random = SecureRandom()
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.<>?"
    private const val AMBIGUOUS = "il1Lo0O"

    fun generate(length: Int, lower: Boolean, upper: Boolean, digits: Boolean, symbols: Boolean, excludeAmbiguous: Boolean): String {
        var pool = buildString { if (lower) append(LOWER); if (upper) append(UPPER); if (digits) append(DIGITS); if (symbols) append(SYMBOLS) }
        if (excludeAmbiguous) pool = pool.filter { it !in AMBIGUOUS }
        if (pool.isEmpty()) fail("Select at least one character type")
        return (1..length).map { pool[random.nextInt(pool.length)] }.joinToString("")
    }

    /** Rough entropy-based strength estimate; returns (label, entropyBits, crackTimeDescription). */
    fun strength(password: String): Triple<String, Double, String> {
        if (password.isEmpty()) return Triple("—", 0.0, "—")
        var poolSize = 0
        if (password.any { it in LOWER }) poolSize += 26
        if (password.any { it in UPPER }) poolSize += 26
        if (password.any { it in DIGITS }) poolSize += 10
        if (password.any { it in SYMBOLS || (!it.isLetterOrDigit()) }) poolSize += 32
        val entropy = password.length * log2(poolSize.coerceAtLeast(2).toDouble())
        val guessesPerSecond = 1_000_000_000.0 // offline fast-hash attacker, order of magnitude
        val seconds = 2.0.pow(entropy) / guessesPerSecond
        val label = when {
            entropy < 28 -> "Very weak"
            entropy < 36 -> "Weak"
            entropy < 60 -> "Reasonable"
            entropy < 80 -> "Strong"
            else -> "Very strong"
        }
        return Triple(label, entropy, humanTime(seconds))
    }

    private fun humanTime(seconds: Double): String = when {
        seconds < 1 -> "instantly"
        seconds < 60 -> "${seconds.toInt()} seconds"
        seconds < 3600 -> "${(seconds / 60).toInt()} minutes"
        seconds < 86400 -> "${(seconds / 3600).toInt()} hours"
        seconds < 31_536_000 -> "${(seconds / 86400).toInt()} days"
        seconds < 31_536_000_000.0 -> "${(seconds / 31_536_000).toInt()} years"
        else -> "centuries"
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "pw_generate",
            inputs = listOf(
                ToolInput.Number("length", "Length", 16.0, 4.0, 64.0, 1.0),
                ToolInput.Toggle("lower", "Lowercase (a-z)", true),
                ToolInput.Toggle("upper", "Uppercase (A-Z)", true),
                ToolInput.Toggle("digits", "Digits (0-9)", true),
                ToolInput.Toggle("symbols", "Symbols (!@#…)", true),
                ToolInput.Toggle("excludeAmbiguous", "Exclude ambiguous (l, 1, O, 0…)", false),
            ),
            actionLabel = "Generate",
            sensitive = true,
        ) { _, p, _ ->
            val pw = generate(p.int("length", 16), p.bool("lower", true), p.bool("upper", true), p.bool("digits", true), p.bool("symbols", true), p.bool("excludeAmbiguous"))
            val (label, entropy, crack) = strength(pw)
            ToolResult.Text("$pw\n\nStrength: $label (~${entropy.toInt()} bits)\nEstimated crack time: $crack", "Generated password", monospace = true)
        },

        ToolSpec(
            id = "pw_strength",
            inputs = listOf(ToolInput.Text("password", "Password", password = true)),
            actionLabel = "Check",
        ) { _, p, _ ->
            val pw = p.text("password").ifBlank { fail("Enter a password to check") }
            val (label, entropy, crack) = strength(pw)
            ToolResult.Text("Strength: $label\nEntropy: ~${entropy.toInt()} bits\nEstimated crack time (offline attack): $crack", "Password strength")
        },

        ToolSpec("cyber_risk_scorecard", listOf(
            ToolInput.Toggle("mfa", "I use 2FA/MFA on important accounts", true),
            ToolInput.Toggle("uniquePw", "I use a unique password per account", false),
            ToolInput.Toggle("updates", "I install software updates promptly", true),
            ToolInput.Toggle("backups", "I back up my important files", false),
            ToolInput.Toggle("publicWifi", "I avoid sensitive logins on public Wi-Fi", true),
            ToolInput.Toggle("phishingAware", "I check links before clicking in messages/emails", true),
        ), "Score me") { _, p, _ ->
            val checks = listOf("mfa" to "2FA/MFA", "uniquePw" to "Unique passwords", "updates" to "Prompt updates", "backups" to "Backups", "publicWifi" to "Careful on public Wi-Fi", "phishingAware" to "Phishing awareness")
            val passed = checks.count { p.bool(it.first) }
            val score = passed * 100 / checks.size
            val missed = checks.filterNot { p.bool(it.first) }.joinToString("\n") { "• ${it.second}" }
            ToolResult.Text("Score: $score/100\n\n${if (missed.isBlank()) "Great habits across the board!" else "Focus on:\n$missed"}", "Risk scorecard")
        },

        ToolSpec("cybersecurity_playbook", listOf(), "Show checklist") { _, _, _ ->
            ToolResult.Text(
                listOf(
                    "Turn on 2FA everywhere it's offered — prefer an authenticator app over SMS",
                    "Use a password manager and a unique password per site",
                    "Keep your OS, browser and apps updated",
                    "Back up important files in at least two places (cloud + local)",
                    "Never enter passwords after clicking a link from a message — go to the site directly",
                    "Lock your phone with a PIN/biometrics, not just a swipe",
                    "Review app permissions every few months",
                    "Be skeptical of urgency ('act now or lose access')",
                ).mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n\n"),
                "Everyday cybersecurity checklist",
            )
        },

        ToolSpec("ghana_scam_checker", listOf(ToolInput.Text("message", "Paste the suspicious message", multiline = true)), "Check") { _, p, _ ->
            val msg = p.text("message").ifBlank { fail("Paste a message first") }.lowercase()
            val redFlags = listOf(
                "momo pin" to "Asks for your MoMo PIN — never share this with anyone",
                "send money" to "Asks you to send money urgently",
                "won" to "Claims you've won something unexpectedly",
                "urgent" to "Creates false urgency",
                "block" to "Threatens your account will be blocked",
                "verify your account" to "Asks you to 'verify' account details",
                "click the link" to "Pushes you to click a link fast",
                "bit.ly" to "Uses a shortened/suspicious link",
                "agent" to "Claims to be a MoMo/bank agent contacting you first",
                "gift" to "Offers a surprise gift or prize",
            )
            val hits = redFlags.filter { msg.contains(it.first) }
            val verdict = when { hits.size >= 2 -> "🚩 High risk — this has strong scam signals"; hits.size == 1 -> "⚠️ Some risk — be cautious"; else -> "No obvious red flags detected, but stay alert" }
            ToolResult.Text("$verdict\n\n${if (hits.isEmpty()) "Still: never share PINs/OTPs, and verify unexpected requests by calling the person back directly." else hits.joinToString("\n") { "• ${it.second}" }}", "Result")
        },

        ToolSpec("incident_response", listOf(ToolInput.Choice("what", "What happened?", listOf("My account was hacked", "I clicked a phishing link", "I lost my phone", "I sent money to a scammer"))), "Get steps") { _, p, _ ->
            val steps = when (p.text("what")) {
                "My account was hacked" -> listOf("Change the password immediately from a trusted device", "Turn on 2FA", "Check & revoke unknown active sessions/devices", "Check recovery email/phone are still yours", "Notify contacts it may be compromised")
                "I clicked a phishing link" -> listOf("Don't enter any info on the page if you haven't already", "If you did enter a password, change it now everywhere it's reused", "Run a security scan on your device", "Watch your accounts for unusual activity")
                "I lost my phone" -> listOf("Use Find My Device to lock/erase it remotely", "Change passwords for email, banking and MoMo", "Contact your carrier to block the SIM", "Report to police if needed for insurance/records")
                else -> listOf("Contact your bank/MoMo provider immediately to report it", "Note transaction ID and time", "File a report with the police / telecom fraud unit", "Warn others if the scammer is impersonating someone known")
            }
            ToolResult.Text(steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"), "What to do now")
        },

        ToolSpec("ip_lookup", listOf(), "Look up my IP") { _, _, _ ->
            val root = NetUtils.getJson("https://ipapi.co/json/") as? JsonObject ?: fail("Couldn't read the lookup response")
            fun field(key: String): String? = (root[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val ip = field("ip") ?: fail(field("reason") ?: "Couldn't read your IP right now")
            ToolResult.Text("Public IP: $ip\nLocation: ${field("city") ?: "—"}, ${field("country_name") ?: "—"}\nISP: ${field("org") ?: "—"}", "IP lookup")
        },

        ToolSpec("phishing_quiz", listOf(
            ToolInput.Choice("q1", "1. An email says 'Verify your account or it will be suspended in 24 hours', with a link. You should:",
                listOf("Click it immediately to be safe", "Go to the official site directly instead of clicking", "Reply asking for more info")),
            ToolInput.Choice("q2", "2. A text claims you won a prize from a company you never entered a contest with. It's:",
                listOf("Probably a scam", "Definitely real", "Worth giving my bank details to claim")),
            ToolInput.Choice("q3", "3. The safest way to check if a bank email is real is to:",
                listOf("Click the link and log in", "Call the bank using the number on their official website/card", "Reply to the email asking if it's real")),
        ), "Submit") { _, p, _ ->
            val correct = mapOf("q1" to "Go to the official site directly instead of clicking", "q2" to "Probably a scam", "q3" to "Call the bank using the number on their official website/card")
            val score = correct.count { (k, v) -> p.text(k) == v }
            ToolResult.Text("You scored $score/${correct.size}\n\n${if (score == correct.size) "Perfect — you'd spot most phishing attempts!" else "Review: the safe move is always to go to the official site or call a verified number yourself, never trust links in unexpected messages."}", "Quiz result")
        },

        ToolSpec("privacy_checker", listOf(
            ToolInput.Toggle("locationOff", "Location sharing is off for apps that don't need it", false),
            ToolInput.Toggle("micCamera", "I've reviewed which apps can use my mic/camera", false),
            ToolInput.Toggle("adTracking", "I've limited ad tracking in my phone settings", false),
            ToolInput.Toggle("socialPrivate", "My social profiles aren't fully public", true),
            ToolInput.Toggle("appPermissions", "I regularly review app permissions", false),
        ), "Check") { _, p, _ ->
            val checks = listOf("locationOff" to "Location sharing limited", "micCamera" to "Mic/camera access reviewed", "adTracking" to "Ad tracking limited", "socialPrivate" to "Social profiles not fully public", "appPermissions" to "App permissions reviewed regularly")
            val passed = checks.count { p.bool(it.first) }
            val missed = checks.filterNot { p.bool(it.first) }
            ToolResult.Text("$passed/${checks.size} privacy habits in place\n\n${if (missed.isEmpty()) "Solid privacy hygiene!" else "Consider:\n" + missed.joinToString("\n") { "• ${it.second}" }}", "Privacy check")
        },

        ToolSpec("scam_analyzer", listOf(ToolInput.Text("message", "Paste any suspicious message", multiline = true)), "Analyze") { _, p, _ ->
            val msg = p.text("message").ifBlank { fail("Paste a message first") }
            val lower = msg.lowercase()
            val signals = listOf(
                "urgen" to "Urgency pressure", "act now" to "Urgency pressure", "password" to "Asks for credentials",
                "pin" to "Asks for a PIN", "bank" to "Mentions banking details", "verify" to "Asks you to 'verify' info",
                "wire" to "Asks for a wire transfer", "gift card" to "Asks for gift cards (classic scam pattern)",
                "click here" to "Pushes a link", "confidential" to "Asks to keep it secret",
            )
            val hits = signals.filter { lower.contains(it.first) }.map { it.second }.distinct()
            val linkCount = Regex("https?://|www\\.").findAll(lower).count()
            val score = (hits.size * 20 + linkCount * 10).coerceAtMost(100)
            ToolResult.Text("Risk score: $score/100\n\n${if (hits.isEmpty()) "No strong scam signals detected — still verify anything asking for money or credentials." else hits.joinToString("\n") { "• $it" }}", "Analysis")
        },

        ToolSpec("speed_test", listOf(), "Run test", note = "Downloads a small file to estimate your speed — uses a bit of data.") { _, _, progress ->
            progress(0.1f)
            val latency = NetUtils.latencyMs("speed.cloudflare.com")
            progress(0.3f)
            val speed = NetUtils.downloadSpeedMbps("https://speed.cloudflare.com/__down?bytes=10000000", maxBytes = 8_000_000L)
                ?: fail("Couldn't run the speed test — no response from the test server. Check your connection and try again.")
            progress(1f)
            ToolResult.Text("Download speed: ~${String.format(java.util.Locale.US, "%.1f", speed)} Mbps\nLatency: ${latency?.let { "$it ms" } ?: "—"}", "Speed test")
        },

        ToolSpec("whatsapp_audit", listOf(
            ToolInput.Toggle("twoStep", "Two-step verification is enabled", false),
            ToolInput.Toggle("lastSeenLimited", "'Last seen' & profile photo are limited to contacts", false),
            ToolInput.Toggle("readReceipts", "I've reviewed read receipt settings", true),
            ToolInput.Toggle("groupPrivacy", "'Who can add me to groups' is restricted", false),
            ToolInput.Toggle("linkedDevices", "I've checked linked devices recently", false),
        ), "Audit") { _, p, _ ->
            val checks = listOf("twoStep" to "Two-step verification", "lastSeenLimited" to "Last seen/photo privacy", "readReceipts" to "Read receipts reviewed", "groupPrivacy" to "Group add privacy", "linkedDevices" to "Linked devices checked")
            val passed = checks.count { p.bool(it.first) }
            val missed = checks.filterNot { p.bool(it.first) }
            ToolResult.Text("$passed/${checks.size} settings secured\n\n${if (missed.isEmpty()) "Your WhatsApp is well locked down!" else "Set these in WhatsApp Settings → Privacy:\n" + missed.joinToString("\n") { "• ${it.second}" }}", "Audit result")
        },
    )
}
