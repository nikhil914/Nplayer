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

    /** "http://host:8096/" or "host:8096" → "http://host:8096". */
    fun normalizeBaseUrl(input: String): String {
        val trimmed = input.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
    }

    private const val TIMEOUT_MS = 15_000
    private const val MAX_ERROR_CHARS = 200
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
}
