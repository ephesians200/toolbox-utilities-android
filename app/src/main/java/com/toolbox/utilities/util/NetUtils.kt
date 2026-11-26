package com.toolbox.utilities.util

import com.toolbox.utilities.BuildConfig
import com.toolbox.utilities.tools.framework.ToolException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Small dependency-free networking helpers for the few tools that need live internet data.
 * Failures are turned into specific, human-readable [ToolException]s (offline vs timeout vs server error)
 * instead of a generic "check your connection".
 */
object NetUtils {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private class HttpStatus(val code: Int) : IOException("The server replied with an error ($code).")

    private fun describe(e: Throwable): String = when (e) {
        is UnknownHostException -> "No internet connection — couldn't reach the server."
        is SocketTimeoutException -> "The server took too long to answer. Try again in a moment."
        is SSLException -> "Secure connection failed. Check your phone's date/time and network."
        is ConnectException -> "Couldn't connect to the server. Try again in a moment."
        is HttpStatus -> if (e.code == 429) "Too many requests right now — wait a minute and retry." else (e.message ?: "Server error.")
        else -> "Network problem: ${e.message ?: e.javaClass.simpleName}"
    }

    /** GET [urlStr] and return the body, or throw a [ToolException] with a specific reason. */
    suspend fun getOrThrow(urlStr: String, timeoutMs: Int = 9000): String = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", "Toolbox-Android/${BuildConfig.VERSION_NAME}")
            val code = conn.responseCode
            if (code !in 200..299) throw HttpStatus(code)
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw ToolException(describe(e))
        } finally {
            conn?.disconnect()
        }
    }

    /** Null on any failure — only for optional lookups where a specific reason isn't needed. */
    suspend fun get(urlStr: String, timeoutMs: Int = 9000): String? =
        try { getOrThrow(urlStr, timeoutMs) } catch (e: ToolException) { null }

    suspend fun getJson(urlStr: String): JsonElement {
        val body = getOrThrow(urlStr)
        return try { json.parseToJsonElement(body) } catch (e: SerializationException) {
            throw ToolException("The server sent a response we couldn't read.")
        }
    }

    private fun JsonElement.find(key: String): JsonElement? = when (this) {
        is JsonObject -> this[key] ?: values.firstNotNullOfOrNull { it.find(key) }
        is JsonArray -> firstNotNullOfOrNull { it.find(key) }
        else -> null
    }

    /** First numeric value stored under [key] anywhere in the JSON response. */
    suspend fun fetchJsonNumber(urlStr: String, key: String): Double? =
        (getJson(urlStr).find(key) as? JsonPrimitive)?.doubleOrNull

    /** First string value stored under [key] anywhere in the JSON response. */
    suspend fun fetchJsonString(urlStr: String, key: String): String? =
        (getJson(urlStr).find(key) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    /** Rough one-shot download speed test in Mbps, downloading up to [maxBytes] from [urlStr]. */
    suspend fun downloadSpeedMbps(urlStr: String, maxBytes: Long = 5_000_000L, timeoutMs: Int = 12000): Double? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", "Toolbox-Android/1.3")
            val start = System.nanoTime()
            var total = 0L
            conn.inputStream.use { stream ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (stream.read(buffer).also { read = it } != -1 && total < maxBytes) total += read
            }
            val seconds = (System.nanoTime() - start) / 1_000_000_000.0
            if (seconds <= 0) return@runCatching null
            (total * 8.0 / 1_000_000.0) / seconds
        }.getOrNull()
    }

    /** Rough latency in milliseconds via a raw TCP connect to host:443. */
    suspend fun latencyMs(host: String, timeoutMs: Int = 4000): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val start = System.nanoTime()
            Socket().use { it.connect(InetSocketAddress(host, 443), timeoutMs) }
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
        }.getOrNull()
    }
}
