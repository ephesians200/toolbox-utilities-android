package com.toolbox.utilities.tools.color

import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ColorTools {

    fun parseToRgb(input: String): Triple<Int, Int, Int> {
        val s = input.trim()
        return when {
            s.startsWith("#") || s.matches(Regex("^[0-9a-fA-F]{6}$")) -> {
                val hex = s.removePrefix("#")
                if (hex.length != 6) fail("Enter a 6-digit HEX color, e.g. #2F80ED")
                Triple(hex.substring(0, 2).toInt(16), hex.substring(2, 4).toInt(16), hex.substring(4, 6).toInt(16))
            }
            s.startsWith("rgb", true) -> {
                val nums = Regex("[0-9]+").findAll(s).map { it.value.toInt() }.toList()
                if (nums.size < 3) fail("Expected rgb(r, g, b)")
                Triple(nums[0].coerceIn(0, 255), nums[1].coerceIn(0, 255), nums[2].coerceIn(0, 255))
            }
            s.startsWith("hsl", true) -> {
                val nums = Regex("[0-9.]+").findAll(s).map { it.value.toFloat() }.toList()
                if (nums.size < 3) fail("Expected hsl(h, s%, l%)")
                hslToRgb(nums[0], nums[1] / 100f, nums[2] / 100f)
            }
            else -> fail("Enter a color as HEX (#2F80ED), rgb(r,g,b) or hsl(h,s%,l%)")
        }
    }

    fun hslToRgb(h: Float, s: Float, l: Float): Triple<Int, Int, Int> {
        if (s == 0f) { val v = (l * 255).roundToInt(); return Triple(v, v, v) }
        fun hue2rgb(p: Float, q: Float, tIn: Float): Float {
            var t = tIn; if (t < 0) t += 1; if (t > 1) t -= 1
            return when { t < 1f / 6 -> p + (q - p) * 6 * t; t < 1f / 2 -> q; t < 2f / 3 -> p + (q - p) * (2f / 3 - t) * 6; else -> p }
        }
        val q = if (l < 0.5f) l * (1 + s) else l + s - l * s
        val p = 2 * l - q
        val hn = h / 360f
        val r = hue2rgb(p, q, hn + 1f / 3); val g = hue2rgb(p, q, hn); val b = hue2rgb(p, q, hn - 1f / 3)
        return Triple((r * 255).roundToInt(), (g * 255).roundToInt(), (b * 255).roundToInt())
    }

    fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf))
        val l = (mx + mn) / 2
        if (mx == mn) return Triple(0f, 0f, l)
        val d = mx - mn
        val s = if (l > 0.5f) d / (2 - mx - mn) else d / (mx + mn)
        val h = when (mx) {
            rf -> (gf - bf) / d + (if (gf < bf) 6 else 0)
            gf -> (bf - rf) / d + 2
            else -> (rf - gf) / d + 4
        } * 60
        return Triple(h, s, l)
    }

    fun describe(colorInt: Int): String = describe((colorInt shr 16) and 0xFF, (colorInt shr 8) and 0xFF, colorInt and 0xFF)

    fun describe(r: Int, g: Int, b: Int): String {
        val hex = "#%02X%02X%02X".format(r, g, b)
        val (h, s, l) = rgbToHsl(r, g, b)
        val k = 1 - max(r, max(g, b)) / 255.0
        val c = if (k < 1.0) (1 - r / 255.0 - k) / (1 - k) else 0.0
        val m = if (k < 1.0) (1 - g / 255.0 - k) / (1 - k) else 0.0
        val y = if (k < 1.0) (1 - b / 255.0 - k) / (1 - k) else 0.0
        return "HEX: $hex\nRGB: rgb($r, $g, $b)\nHSL: hsl(${h.roundToInt()}, ${(s * 100).roundToInt()}%, ${(l * 100).roundToInt()}%)\nCMYK: cmyk(${(c * 100).roundToInt()}%, ${(m * 100).roundToInt()}%, ${(y * 100).roundToInt()}%, ${(k * 100).roundToInt()}%)"
    }

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            id = "color_convert",
            inputs = listOf(ToolInput.Text("color", "Color", placeholder = "#2F80ED, rgb(47,128,237) or hsl(214,80%,56%)")),
            actionLabel = "Convert",
        ) { _, p, _ ->
            val input = p.text("color").ifBlank { fail("Enter a color first") }
            val (r, g, b) = parseToRgb(input)
            ToolResult.Text(describe(r, g, b), "All formats", monospace = true)
        },
    )
}
