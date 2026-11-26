package com.toolbox.utilities.tools.creator

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.tools.image.ImageTools
import com.toolbox.utilities.util.FileUtils
import com.toolbox.utilities.util.NetUtils
import kotlin.random.Random

object CreatorTools {

    private val spamWords = listOf("free", "buy now", "act now", "urgent", "click here", "guarantee", "winner", "100%", "risk-free", "limited time")

    val specs: List<ToolSpec> = listOf(

        ToolSpec("blog_outline_generator", listOf(
            ToolInput.Text("topic", "Blog topic", default = "how to save money on groceries"),
            ToolInput.Number("points", "Number of main sections", 5.0, 3.0, 10.0, 1.0),
        ), "Generate") { _, p, _ ->
            val topic = p.text("topic").ifBlank { fail("Enter a topic") }
            val n = p.int("points", 5)
            val angles = listOf("Why it matters", "Common mistakes people make", "Step-by-step approach", "Tools & resources that help", "Real examples", "What to avoid", "How to measure success", "Advanced tips", "Frequently asked questions", "Key takeaways")
            val sections = angles.shuffled(Random(topic.hashCode())).take(n)
            val out = buildString {
                append("Title: ${topic.replaceFirstChar { it.uppercase() }}\n\n")
                append("Introduction — hook the reader on why $topic matters\n\n")
                sections.forEachIndexed { i, s -> append("${i + 1}. $s\n") }
                append("\nConclusion — recap + call to action")
            }
            ToolResult.Text(out, "Outline")
        },

        ToolSpec("brand_pitch", listOf(
            ToolInput.Text("brand", "Brand / product name"),
            ToolInput.Text("audience", "Who it's for"),
            ToolInput.Text("benefit", "Main benefit"),
        ), "Generate") { _, p, _ ->
            val brand = p.text("brand").ifBlank { fail("Enter a brand name") }
            val templates = listOf(
                "$brand helps ${p.text("audience").ifBlank { "people" }} ${p.text("benefit").ifBlank { "get more done" }} — without the hassle.",
                "For ${p.text("audience").ifBlank { "busy people" }} who want ${p.text("benefit").ifBlank { "results" }}, $brand makes it simple.",
                "$brand: ${p.text("benefit").ifBlank { "better, faster, easier" }} for ${p.text("audience").ifBlank { "everyone" }}.",
            )
            ToolResult.Text(templates.joinToString("\n\n"), "Pitch options")
        },

        ToolSpec("content_calendar", listOf(
            ToolInput.Text("themes", "One theme per day (Mon–Sun), comma separated", placeholder = "Tips, Behind the scenes, Q&A, Tutorial, User story, Promo, Recap"),
        ), "Build calendar") { _, p, _ ->
            val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val themes = p.text("themes").split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (themes.isEmpty()) fail("Add at least one theme")
            val lines = days.mapIndexed { i, d -> "$d: ${themes[i % themes.size]}" }
            ToolResult.Text(lines.joinToString("\n"), "This week's calendar")
        },

        ToolSpec("email_subject_tester", listOf(ToolInput.Text("subject", "Email subject line")), "Score") { _, p, _ ->
            val s = p.text("subject").ifBlank { fail("Enter a subject line") }
            var score = 100
            val notes = mutableListOf<String>()
            if (s.length > 60) { score -= 15; notes += "Too long (${s.length} chars) — aim under 60" }
            if (s.length < 15) { score -= 10; notes += "A bit short — add more context" }
            val spamHits = spamWords.count { s.contains(it, ignoreCase = true) }
            if (spamHits > 0) { score -= spamHits * 15; notes += "$spamHits spam-trigger word(s) found" }
            if (s == s.uppercase() && s.any { it.isLetter() }) { score -= 20; notes += "ALL CAPS reads as shouting" }
            if (Regex("[!?]{2,}").containsMatchIn(s)) { score -= 10; notes += "Multiple punctuation marks look spammy" }
            if (!Regex("[!?]").containsMatchIn(s) && s.length < 40) { score += 5 }
            score = score.coerceIn(0, 100)
            ToolResult.Text("Score: $score/100\n\n${if (notes.isEmpty()) "Looks solid!" else notes.joinToString("\n") { "• $it" }}", "Result")
        },

        ToolSpec("hashtag_analyzer", listOf(ToolInput.Text("hashtags", "Hashtags, space or comma separated", placeholder = "#tech #ghana #startup")), "Analyze") { _, p, _ ->
            val tags = Regex("#?[A-Za-z0-9_]+").findAll(p.text("hashtags")).map { it.value.removePrefix("#") }.filter { it.isNotBlank() }.toList()
            if (tags.isEmpty()) fail("Add at least one hashtag")
            val tooLong = tags.filter { it.length > 20 }
            val tooGeneric = tags.filter { it.lowercase() in setOf("love", "instagood", "photooftheday", "follow", "like") }
            val notes = mutableListOf<String>()
            notes += "${tags.size} hashtags (sweet spot is usually 5-15)"
            if (tooLong.isNotEmpty()) notes += "Long tags may get cut off: ${tooLong.joinToString(", ")}"
            if (tooGeneric.isNotEmpty()) notes += "Very generic, low reach value: ${tooGeneric.joinToString(", ")}"
            notes += "Mix broad + niche tags for the best reach"
            ToolResult.Text(notes.joinToString("\n"), "Analysis")
        },

        ToolSpec("hook_generator", listOf(ToolInput.Text("topic", "What's the post about?", default = "morning routines")), "Generate") { _, p, _ ->
            val topic = p.text("topic").ifBlank { fail("Enter a topic") }
            val hooks = listOf(
                "Nobody tells you this about $topic…", "I was wrong about $topic. Here's what changed my mind.",
                "The $topic mistake everyone makes (and how to fix it)", "3 things I wish I knew before $topic",
                "Stop doing $topic like this.", "This is the only $topic advice you actually need.",
                "$topic looks simple. It isn't.",
            )
            ToolResult.Text(hooks.shuffled(Random(topic.hashCode())).take(5).joinToString("\n\n"), "Hook ideas")
        },

        ToolSpec("hook_scorer", listOf(ToolInput.Text("hook", "Your opening line", multiline = true)), "Score") { _, p, _ ->
            val hook = p.text("hook").ifBlank { fail("Enter your hook") }
            var score = 50
            val notes = mutableListOf<String>()
            if (hook.length in 20..90) { score += 15 } else notes += "Ideal length is roughly 20-90 characters"
            if (Regex("\\b(you|your)\\b", RegexOption.IGNORE_CASE).containsMatchIn(hook)) { score += 15; notes += "Speaks directly to the reader — good" }
            if (Regex("[0-9]").containsMatchIn(hook)) { score += 10; notes += "Has a number — boosts specificity" }
            if (Regex("\\?").containsMatchIn(hook)) { score += 10; notes += "Question creates curiosity" }
            if (Regex("\\b(secret|nobody|mistake|wrong|stop|never)\\b", RegexOption.IGNORE_CASE).containsMatchIn(hook)) { score += 10; notes += "Uses a curiosity/contrarian trigger word" }
            score = score.coerceIn(0, 100)
            ToolResult.Text("Score: $score/100\n\n${notes.joinToString("\n") { "• $it" }}", "Result")
        },

        ToolSpec("meme_generator", listOf(
            ToolInput.Files("photo", "Photo", Mime.IMAGES),
            ToolInput.Text("top", "Top text"),
            ToolInput.Text("bottom", "Bottom text"),
        ), "Generate") { ctx, p, _ ->
            val src = FileUtils.loadBitmap(ctx, p.file("photo"), 1600)
            val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(bmp)
            val textSize = bmp.width / 10f
            val paint = Paint().apply {
                color = Color.WHITE; this.textSize = textSize; typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
                textAlign = Paint.Align.CENTER; isAntiAlias = true
            }
            val stroke = Paint(paint).apply { style = Paint.Style.STROKE; strokeWidth = textSize / 12f; color = Color.BLACK }
            fun draw(text: String, y: Float) {
                if (text.isBlank()) return
                val upper = text.uppercase()
                canvas.drawText(upper, bmp.width / 2f, y, stroke)
                canvas.drawText(upper, bmp.width / 2f, y, paint)
            }
            draw(p.text("top"), textSize * 1.2f)
            draw(p.text("bottom"), bmp.height - textSize * 0.5f)
            val out = ImageTools.saveAs(ctx, bmp, "meme_${System.currentTimeMillis()}", "JPG")
            ToolResult.Image(bmp, out, "Meme ready")
        },

        ToolSpec("meta_tag_generator", listOf(
            ToolInput.Text("title", "Page title"),
            ToolInput.Text("description", "Meta description", multiline = true),
            ToolInput.Text("url", "Page URL", placeholder = "https://example.com"),
            ToolInput.Text("image", "Social image URL", placeholder = "https://example.com/image.jpg"),
        ), "Generate") { _, p, _ ->
            val title = p.text("title").ifBlank { fail("Enter a page title") }
            val desc = p.text("description")
            val tags = """
                <title>$title</title>
                <meta name="description" content="$desc">
                <meta property="og:title" content="$title">
                <meta property="og:description" content="$desc">
                <meta property="og:url" content="${p.text("url")}">
                <meta property="og:image" content="${p.text("image")}">
                <meta name="twitter:card" content="summary_large_image">
                <meta name="twitter:title" content="$title">
                <meta name="twitter:description" content="$desc">
            """.trimIndent()
            ToolResult.Text(tags, "Meta tags", monospace = true)
        },

        ToolSpec("product_description_generator", listOf(
            ToolInput.Text("product", "Product name"),
            ToolInput.Text("features", "Key features, comma separated", placeholder = "waterproof, 20hr battery, lightweight"),
            ToolInput.Choice("tone", "Tone", listOf("Punchy", "Premium", "Friendly")),
        ), "Generate") { _, p, _ ->
            val product = p.text("product").ifBlank { fail("Enter a product name") }
            val features = p.text("features").split(",").map { it.trim() }.filter { it.isNotBlank() }
            val featureLine = if (features.isEmpty()) "thoughtfully designed details" else features.joinToString(", ")
            val desc = when (p.text("tone")) {
                "Premium" -> "$product is crafted for those who expect more — $featureLine, refined down to the last detail."
                "Friendly" -> "Meet $product — your new favorite. It's got $featureLine, and honestly, you're going to love it."
                else -> "$product. $featureLine. Nothing you don't need, everything you do."
            }
            ToolResult.Text(desc, "Description")
        },

        ToolSpec("seo_auditor", listOf(ToolInput.Text("url", "Page URL", placeholder = "https://example.com")), "Audit", note = "Fetches the live page and checks a handful of basic on-page SEO signals.") { _, p, _ ->
            var url = p.text("url").trim().ifBlank { fail("Enter a URL") }
            if (!url.startsWith("http")) url = "https://$url"
            val html = NetUtils.getOrThrow(url)
            val title = Regex("<title[^>]*>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)?.trim()
            val desc = Regex("<meta[^>]+name=[\"']description[\"'][^>]+content=[\"'](.*?)[\"']", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            val h1Count = Regex("<h1[ >]", RegexOption.IGNORE_CASE).findAll(html).count()
            val imgTags = Regex("<img[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
            val imgsMissingAlt = imgTags.count { !it.contains("alt=", ignoreCase = true) }
            val hasViewport = html.contains("viewport", ignoreCase = true)
            val notes = mutableListOf<String>()
            notes += "Title: ${title?.take(70) ?: "MISSING"} (${title?.length ?: 0} chars — ideal 30-60)"
            notes += "Meta description: ${if (desc == null) "MISSING" else "${desc.length} chars — ideal 70-155"}"
            notes += "H1 tags: $h1Count ${if (h1Count == 1) "(good)" else "(should usually be exactly 1)"}"
            notes += "Images without alt text: $imgsMissingAlt of ${imgTags.size}"
            notes += "Mobile viewport tag: ${if (hasViewport) "present" else "MISSING"}"
            ToolResult.Text(notes.joinToString("\n"), "SEO check")
        },

        ToolSpec("social_caption_generator", listOf(
            ToolInput.Text("topic", "What's the post about?"),
            ToolInput.Choice("tone", "Tone", listOf("Casual", "Inspiring", "Funny")),
            ToolInput.Toggle("hashtags", "Add hashtags", true),
        ), "Generate") { _, p, _ ->
            val topic = p.text("topic").ifBlank { fail("Enter a topic") }
            val body = when (p.text("tone")) {
                "Inspiring" -> "Every step toward $topic counts. Keep going — future you will thank you. ✨"
                "Funny" -> "Me: I'll be responsible about $topic.\nAlso me: *immediately does the opposite* 😅"
                else -> "Just here vibing with $topic today. 🙂"
            }
            val tags = if (p.bool("hashtags", true)) "\n\n#" + topic.split(" ").filter { it.isNotBlank() }.joinToString(" #") { it.lowercase() } else ""
            ToolResult.Text(body + tags, "Caption")
        },

        ToolSpec("viral_post_analyzer", listOf(ToolInput.Text("post", "Your post text", multiline = true)), "Check") { _, p, _ ->
            val post = p.text("post").ifBlank { fail("Paste your post text") }
            val checklist = listOf(
                "Hook in first line" to ((post.lines().firstOrNull()?.length ?: 0) in 10..100),
                "Has a clear point of view" to Regex("\\b(I think|I believe|here's why|the truth is)\\b", RegexOption.IGNORE_CASE).containsMatchIn(post),
                "Asks for engagement" to Regex("[?]|comment|share|tag|thoughts").containsMatchIn(post.lowercase()),
                "Not too long" to (post.length < 1200),
                "Uses line breaks" to post.contains("\n"),
                "Has a number or list" to Regex("[0-9]").containsMatchIn(post),
            )
            val passed = checklist.count { it.second }
            ToolResult.Text("Score: $passed/${checklist.size}\n\n" + checklist.joinToString("\n") { (label, ok) -> "${if (ok) "✅" else "⬜"} $label" }, "Checklist")
        },

        ToolSpec("youtube_title_optimizer", listOf(ToolInput.Text("title", "Video title")), "Score") { _, p, _ ->
            val title = p.text("title").ifBlank { fail("Enter a title") }
            var score = 50
            val notes = mutableListOf<String>()
            if (title.length in 40..70) { score += 20; notes += "Good length for search + display" } else notes += "Ideal length is 40-70 characters (yours: ${title.length})"
            if (Regex("[0-9]").containsMatchIn(title)) { score += 10; notes += "Contains a number" }
            if (Regex("\\b(how to|why|best|vs|review)\\b", RegexOption.IGNORE_CASE).containsMatchIn(title)) { score += 15; notes += "Uses a proven search pattern" }
            if (title == title.uppercase() && title.any { it.isLetter() }) { score -= 15; notes += "ALL CAPS can hurt trust" }
            score = score.coerceIn(0, 100)
            ToolResult.Text("Score: $score/100\n\n${notes.joinToString("\n") { "• $it" }}", "Result")
        },
    )
}
