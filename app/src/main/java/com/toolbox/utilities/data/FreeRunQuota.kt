package com.toolbox.utilities.data

/**
 * Daily free-run counter for Pro tools ("2 free runs per tool per day").
 * Stored as "yyyyMMdd|toolId:count,toolId:count"; a different date means the counters have reset.
 */
object FreeRunQuota {
    const val FREE_RUNS_PER_TOOL_PER_DAY = 2

    fun parse(raw: String?, today: String): Map<String, Int> {
        val parts = raw?.split("|", limit = 2) ?: return emptyMap()
        if (parts.size < 2 || parts[0] != today) return emptyMap()
        return parts[1].split(",").mapNotNull { entry ->
            val kv = entry.split(":")
            if (kv.size != 2) null else kv[1].toIntOrNull()?.let { kv[0] to it }
        }.toMap()
    }

    fun encode(counts: Map<String, Int>, today: String): String =
        today + "|" + counts.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun remaining(used: Int): Int = (FREE_RUNS_PER_TOOL_PER_DAY - used).coerceAtLeast(0)
}
