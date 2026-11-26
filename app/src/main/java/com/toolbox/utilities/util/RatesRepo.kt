package com.toolbox.utilities.util

import android.content.Context
import com.toolbox.utilities.tools.calc.CalcTools
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.text.DateFormat
import java.util.Date

/** Live exchange rates with an on-device cache and a built-in offline table as the last fallback. */
object RatesRepo {
    private const val URL = "https://open.er-api.com/v6/latest/USD"
    private const val CACHE = "rates_cache.json"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable private data class Cached(val time: Long, val rates: Map<String, Double>)

    data class Rates(val perUsd: Map<String, Double>, val label: String)

    suspend fun load(ctx: Context): Rates {
        try {
            val root = NetUtils.getJson(URL).jsonObject
            val map = (root["rates"] as? JsonObject)?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.doubleOrNull?.let { k to it } }?.toMap().orEmpty()
            if (map.size >= 20) {
                LocalStore.write(ctx, CACHE, json.encodeToString(Cached(System.currentTimeMillis(), map)))
                return Rates(map, "Live rates · updated just now")
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
        }
        val cached = LocalStore.read(ctx, CACHE)?.let { runCatching { json.decodeFromString<Cached>(it) }.getOrNull() }
        if (cached != null) {
            val whenText = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(cached.time))
            return Rates(cached.rates, "Offline — using rates saved $whenText")
        }
        return Rates(CalcTools.currencyRates, "Offline — approximate built-in rates (not live)")
    }
}
