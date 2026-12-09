package com.audio.nplayer.core.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Thrown for non-2xx answers; [code] 401/403 means the sign-in is no longer valid. */
class HttpException(val code: Int, message: String) : IOException("HTTP $code: $message")

/** Tiny JSON-over-HTTP client on HttpURLConnection (no extra library). */
internal object Http {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    suspend fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.setMethod(method)
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
            if (code !in 200..299) throw HttpException(code, text.take(MAX_ERROR_CHARS))
            text
        } finally {
            c.disconnect()
        }
    }

    suspend fun bytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray? = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (c.responseCode !in 200..299) return@withContext null
            c.inputStream.use { it.readBytes() }.takeIf { it.size <= MAX_IMAGE_BYTES }
        } catch (e: IOException) {
            null
        } finally {
            c.disconnect()
        }
    }

    /**
     * HttpURLConnection rejects PATCH in setRequestMethod, but Android's implementation sends
     * whatever is in the public `method` field, so set that directly for PATCH.
     */
    private fun HttpURLConnection.setMethod(method: String) {
        if (method != "PATCH") {
            requestMethod = method
            return
        }
        val field = HttpURLConnection::class.java.getDeclaredField("method")
        field.isAccessible = true
        field.set(this, method)
    }

    inline fun <reified T> decode(text: String): T = json.decodeFromString(text)

    /**
     * "http://host:8096/" → "http://host:8096". Without a scheme, local-network addresses get
     * http:// (home servers rarely have TLS) and everything else gets https://, so a password is
     * never sent unencrypted over the internet unless the user typed http:// themselves.
     */
    fun normalizeBaseUrl(input: String): String {
        val trimmed = input.trim().trimEnd('/')
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val host = trimmed.substringBefore('/').substringBeforeLast(':').lowercase()
        return (if (isLocalHost(host)) "http://" else "https://") + trimmed
    }

    private fun isLocalHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa")) return true
        if ('.' !in host) return true // single-label name on the LAN, e.g. "nas"
        val parts = host.split('.').map { it.toIntOrNull() ?: return false }
        if (parts.size != 4) return false
        val (a, b) = parts
        return a == 10 || a == 127 || (a == 192 && b == 168) || (a == 172 && b in 16..31) ||
            (a == 169 && b == 254) || (a == 100 && b in 64..127) // last: CGNAT range used by Tailscale
    }

    private const val TIMEOUT_MS = 15_000
    private const val MAX_ERROR_CHARS = 200
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
}
