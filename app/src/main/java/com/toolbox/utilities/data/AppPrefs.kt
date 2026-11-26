package com.toolbox.utilities.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "toolbox_prefs")

/** Small key/value settings + local history store. Everything stays on the device. Use [AppPrefs.get]. */
class AppPrefs(private val context: Context) {

    companion object {
        @Volatile private var instance: AppPrefs? = null

        /** One shared instance for the whole process (DataStore must only have one active instance per file). */
        fun get(context: Context): AppPrefs =
            instance ?: synchronized(this) { instance ?: AppPrefs(context.applicationContext).also { instance = it } }
    }

    enum class ThemeMode { SYSTEM, LIGHT, DARK }

    @Serializable
    data class HistoryItem(val id: Long, val kind: String, val title: String, val detail: String, val timestamp: Long)

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic")
        val HAPTICS = booleanPreferencesKey("haptics")
        val PRO = booleanPreferencesKey("pro_unlocked")
        val DEBUG_PRO = booleanPreferencesKey("debug_pro")
        val JPEG_QUALITY = intPreferencesKey("jpeg_quality")
        val USER_NAME = stringPreferencesKey("user_name")
        val HISTORY = stringPreferencesKey("history")
        val RECENT_TOOLS = stringPreferencesKey("recent_tools")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val KEEP_HISTORY = booleanPreferencesKey("keep_history")
        val FAVORITES = stringPreferencesKey("favorites")
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun decodeHistory(p: Preferences): List<HistoryItem> =
        p[Keys.HISTORY]?.let { runCatching { json.decodeFromString<List<HistoryItem>>(it) }.getOrNull() } ?: emptyList()

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { p -> runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM) }
    val dynamicColor: Flow<Boolean> = context.dataStore.data.map { it[Keys.DYNAMIC] ?: false }
    val haptics: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAPTICS] ?: true }
    val keepHistory: Flow<Boolean> = context.dataStore.data.map { it[Keys.KEEP_HISTORY] ?: true }
    val jpegQuality: Flow<Int> = context.dataStore.data.map { it[Keys.JPEG_QUALITY] ?: 85 }
    val userName: Flow<String> = context.dataStore.data.map { it[Keys.USER_NAME] ?: "there" }
    val isPro: Flow<Boolean> = context.dataStore.data.map { (it[Keys.PRO] ?: false) || (it[Keys.DEBUG_PRO] ?: false) }
    val debugPro: Flow<Boolean> = context.dataStore.data.map { it[Keys.DEBUG_PRO] ?: false }
    /** Tool ids the user starred, in the order they were added. */
    val favorites: Flow<List<String>> = context.dataStore.data.map { p -> p[Keys.FAVORITES]?.split(",")?.filter { it.isNotBlank() } ?: emptyList() }

    suspend fun toggleFavorite(toolId: String) {
        context.dataStore.edit { p ->
            val cur = p[Keys.FAVORITES]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            p[Keys.FAVORITES] = (if (toolId in cur) cur - toolId else cur + toolId).joinToString(",")
        }
    }

    val history: Flow<List<HistoryItem>> = context.dataStore.data.map { decodeHistory(it) }
    val recentTools: Flow<List<String>> = context.dataStore.data.map { p -> p[Keys.RECENT_TOOLS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList() }
    val recentSearches: Flow<List<String>> = context.dataStore.data.map { p -> p[Keys.RECENT_SEARCHES]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList() }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = mode.name }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC] = v }
    suspend fun setHaptics(v: Boolean) = context.dataStore.edit { it[Keys.HAPTICS] = v }
    suspend fun setKeepHistory(v: Boolean) = context.dataStore.edit { it[Keys.KEEP_HISTORY] = v }
    suspend fun setJpegQuality(v: Int) = context.dataStore.edit { it[Keys.JPEG_QUALITY] = v }
    suspend fun setUserName(v: String) = context.dataStore.edit { it[Keys.USER_NAME] = v }
    suspend fun setPro(v: Boolean) = context.dataStore.edit { it[Keys.PRO] = v }
    suspend fun setDebugPro(v: Boolean) = context.dataStore.edit { it[Keys.DEBUG_PRO] = v }

    /** [detail] keeps up to 600 characters so the History screen can show the real result, not just a teaser. */
    suspend fun addHistory(kind: String, title: String, detail: String) {
        context.dataStore.edit { p ->
            if (p[Keys.KEEP_HISTORY] == false) return@edit
            val now = System.currentTimeMillis()
            val next = (listOf(HistoryItem(now, kind, title, detail.take(600), now)) + decodeHistory(p)).take(200)
            p[Keys.HISTORY] = json.encodeToString(next)
        }
    }

    suspend fun removeHistory(id: Long) {
        context.dataStore.edit { p -> p[Keys.HISTORY] = json.encodeToString(decodeHistory(p).filterNot { it.id == id }) }
    }

    /** Puts a swiped-away item back (undo), keeping newest-first order. */
    suspend fun restoreHistory(item: HistoryItem) {
        context.dataStore.edit { p ->
            val next = (decodeHistory(p) + item).distinctBy { it.id }.sortedByDescending { it.timestamp }.take(200)
            p[Keys.HISTORY] = json.encodeToString(next)
        }
    }

    suspend fun clearHistory() = context.dataStore.edit { it.remove(Keys.HISTORY) }

    suspend fun touchRecent(toolId: String) {
        context.dataStore.edit { p ->
            val cur = p[Keys.RECENT_TOOLS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            p[Keys.RECENT_TOOLS] = (listOf(toolId) + cur.filter { it != toolId }).take(8).joinToString(",")
        }
    }

    suspend fun addSearch(query: String) {
        val q = query.trim().replace("\n", " ")
        if (q.length < 2) return
        context.dataStore.edit { p ->
            val cur = p[Keys.RECENT_SEARCHES]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
            p[Keys.RECENT_SEARCHES] = (listOf(q) + cur.filterNot { it.equals(q, true) }).take(8).joinToString("\n")
        }
    }

    suspend fun clearSearches() = context.dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
}
