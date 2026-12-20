package com.example.jarvisai.data.api.provider

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

internal data class HttpResponsePayload(
    val code: Int,
    val body: String,
    val retryAfterMillis: Long? = null
)

internal object HttpTransportHelper {

    const val MAX_RETRY_ATTEMPTS: Int = 2
    const val DEFAULT_BASE_RETRY_DELAY_MS: Long = 200L
    const val MAX_RETRY_DELAY_MS: Long = 3_000L

    fun parseRetryAfterMillis(headerValue: String?): Long? {
        val raw = headerValue?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val seconds = raw.toLongOrNull() ?: return null
        return (seconds.coerceAtLeast(0L) * 1000L).coerceAtMost(MAX_RETRY_DELAY_MS)
    }

    fun computeBackoffDelayMs(attempt: Int, retryAfterMillis: Long? = null, baseDelayMs: Long = DEFAULT_BASE_RETRY_DELAY_MS): Long {
        if (retryAfterMillis != null && retryAfterMillis >= 0L) {
            return retryAfterMillis.coerceAtMost(MAX_RETRY_DELAY_MS)
        }
        val safeAttempt = attempt.coerceIn(0, 4)
        return (baseDelayMs * (1L shl safeAttempt)).coerceAtMost(MAX_RETRY_DELAY_MS)
    }

    fun validateEndpointUrl(rawUrl: String): URL {
        val trimmed = rawUrl.trim().trimEnd('/')
        require(trimmed.isNotBlank()) { "La URL del servidor está vacía." }
        val url = URL(trimmed)
        val isLocal = url.host.equals("localhost", ignoreCase = true) ||
            url.host == "127.0.0.1" ||
            url.host == "::1" ||
            url.host == "[::1]"
        if (url.protocol != "https" && !isLocal) {
            throw IllegalArgumentException("Solo se permiten endpoints HTTPS fuera del dispositivo local.")
        }
        return url
    }

    suspend fun get(
        endpoint: String,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 10000,
        readTimeoutMs: Int = 15000
    ): HttpResponsePayload = execute(
        method = "GET",
        endpoint = endpoint,
        headers = headers,
        body = null,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs
    )

    suspend fun postJson(
        endpoint: String,
        headers: Map<String, String> = emptyMap(),
        jsonBody: String,
        connectTimeoutMs: Int = 10000,
        readTimeoutMs: Int = 20000
    ): HttpResponsePayload = execute(
        method = "POST",
        endpoint = endpoint,
        headers = headers,
        body = jsonBody,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs
    )

    private suspend fun execute(
        method: String,
        endpoint: String,
        headers: Map<String, String>,
        body: String?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpResponsePayload = withContext(Dispatchers.IO) {
        val url = validateEndpointUrl(endpoint)
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                doInput = true
                doOutput = body != null
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                headers.forEach { (key, value) ->
                    setRequestProperty(key, value)
                }
            }

            if (body != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
            }

            val code = connection.responseCode
            val retryAfterMillis = parseRetryAfterMillis(connection.getHeaderField("Retry-After"))
            val stream: InputStream? = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponsePayload(code = code, body = text, retryAfterMillis = retryAfterMillis)
        } finally {
            connection?.disconnect()
        }
    }

    fun parseOpenAiModelsList(body: String): List<String>? {
        return try {
            val json = JSONObject(body)
            val data = json.optJSONArray("data") ?: return null
            buildList {
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id").orEmpty().trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
