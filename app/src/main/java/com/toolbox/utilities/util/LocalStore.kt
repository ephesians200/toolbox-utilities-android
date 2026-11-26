package com.toolbox.utilities.util

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Tiny atomic JSON file store used by the trackers (habits, expenses, notes…). Never backed up, never uploaded. */
object LocalStore {
    private fun dir(ctx: Context) = File(ctx.filesDir, "store").apply { mkdirs() }

    fun read(ctx: Context, name: String): String? =
        File(dir(ctx), name).takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }

    fun write(ctx: Context, name: String, text: String) {
        val target = File(dir(ctx), name)
        val tmp = File(dir(ctx), "$name.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) { target.writeText(text); tmp.delete() }
    }
}

/** One row of a generic tracker (expense, subscription, job, journal…). Fields are stored as strings. */
@Serializable
data class Entry(val id: Long, val ts: Long, val f: Map<String, String>)

class EntryStore(private val ctx: Context, private val name: String) {
    private val json = Json { ignoreUnknownKeys = true }
    fun all(): List<Entry> = LocalStore.read(ctx, "$name.json")
        ?.let { runCatching { json.decodeFromString<List<Entry>>(it) }.getOrNull() } ?: emptyList()
    fun saveAll(list: List<Entry>) = LocalStore.write(ctx, "$name.json", json.encodeToString(list))
}
