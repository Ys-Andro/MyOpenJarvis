package com.example.jarvisai.data.api.gemini

import android.util.Log
import com.example.BuildConfig
import com.example.jarvisai.data.api.provider.HttpTransportHelper
import com.example.jarvisai.data.api.provider.ProviderErrorClassifier
import com.example.jarvisai.domain.model.ModelProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection

class GeminiApiClient(
    private val baseUrl: String = BASE_URL
) {

    companion object {
        private const val TAG = "GeminiApiClient"
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    }

    /**
     * Streams completion tokens from the Gemini streamGenerateContent endpoint using SSE/chunked response.
     * The API key is securely transmitted via the "x-goog-api-key" header instead of the URL query string.
     */
    fun streamGenerateContent(
        apiKey: String,
        modelName: String,
        prompt: String,
        history: List<GeminiMessage>,
        systemPrompt: String?,
        config: GeminiGenerationConfig,
        inlineData: GeminiInlineData? = null
    ): Flow<String> = flow {
        var currentConfig = config
        var thinkingRetried = false
        var transientAttempt = 0
        var emittedAny = false

        while (true) {
            val endpoint = "$baseUrl/$modelName:streamGenerateContent?alt=sse"
            val url = HttpTransportHelper.validateEndpointUrl(endpoint)
            val requestJson = GeminiJsonMapper.buildRequestBody(prompt, history, systemPrompt, currentConfig, inlineData, modelName)

            var connection: HttpURLConnection? = null
            var reader: BufferedReader? = null
            var retryDelayMs: Long? = null
            var retryImmediately = false

            try {
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    doInput = true
                    connectTimeout = 8000
                    readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream")
                    if (apiKey.isNotBlank()) {
                        setRequestProperty("x-goog-api-key", apiKey)
                    }
                }

                OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
                    writer.write(requestJson)
                    writer.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    val retryAfterMillis = HttpTransportHelper.parseRetryAfterMillis(
                        connection.getHeaderField("Retry-After")
                    )
                    val errorStream = connection.errorStream
                    val errorBody = errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $responseCode"
                    val isThinkingError = responseCode == 400 && (
                        errorBody.contains("thinking", ignoreCase = true) ||
                        errorBody.contains("thinkingConfig", ignoreCase = true) ||
                        errorBody.contains("thinkingLevel", ignoreCase = true) ||
                        errorBody.contains("thinkingBudget", ignoreCase = true)
                    )

                    if (!thinkingRetried && !emittedAny && isThinkingError && currentConfig.thinkingLevel != "low") {
                        thinkingRetried = true
                        currentConfig = currentConfig.copy(thinkingLevel = "low", thinkingBudget = null)
                        if (BuildConfig.DEBUG) {
                            val safeBody = ProviderErrorClassifier.sanitizeErrorMessage(errorBody, apiKey)
                            Log.w(TAG, "Retrying Gemini request with thinkingLevel='low' after rejection: $safeBody")
                        }
                        retryImmediately = true
                    } else {
                        val classified = ProviderErrorClassifier.classifyHttpError(
                            provider = ModelProvider.GEMINI,
                            httpCode = responseCode,
                            errorBody = errorBody,
                            apiKey = apiKey,
                            testedModelId = modelName,
                            retryAfterMillis = retryAfterMillis
                        )
                        if (!emittedAny && classified.isRetryable && transientAttempt < HttpTransportHelper.MAX_RETRY_ATTEMPTS) {
                            retryDelayMs = HttpTransportHelper.computeBackoffDelayMs(transientAttempt, retryAfterMillis)
                        } else {
                            val detailedError = ProviderErrorClassifier.sanitizeErrorMessage(
                                parseErrorMessage(errorBody, responseCode),
                                apiKey
                            )
                            if (BuildConfig.DEBUG) {
                                Log.e(TAG, "Gemini API error ($responseCode): $detailedError")
                            }
                            throw IllegalStateException(detailedError)
                        }
                    }
                } else {
                    reader = BufferedReader(InputStreamReader(connection.inputStream, "UTF-8"))
                    var line: String?

                    while (currentCoroutineContext().isActive) {
                        line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val jsonPayload = trimmed.removePrefix("data:").trim()
                            if (jsonPayload.isNotEmpty() && jsonPayload != "[DONE]") {
                                val token = GeminiJsonMapper.parseStreamChunk(jsonPayload)
                                if (token.isNotEmpty()) {
                                    emittedAny = true
                                    emit(token)
                                }
                            }
                        }
                    }
                    break
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (!emittedAny && ProviderErrorClassifier.isRetryableException(t) &&
                    transientAttempt < HttpTransportHelper.MAX_RETRY_ATTEMPTS
                ) {
                    retryDelayMs = HttpTransportHelper.computeBackoffDelayMs(transientAttempt)
                } else {
                    val safeMsg = if (t is IllegalStateException) {
                        ProviderErrorClassifier.sanitizeErrorMessage(t.message, apiKey)
                    } else {
                        ProviderErrorClassifier.classifyException(ModelProvider.GEMINI, t, apiKey, modelName).message
                    }
                    throw IllegalStateException(safeMsg.ifBlank { "Error al comunicarse con Google Gemini." })
                }
            } finally {
                try {
                    reader?.close()
                } catch (_: Exception) {}
                connection?.disconnect()
            }

            if (retryImmediately) {
                continue
            }
            if (retryDelayMs != null) {
                transientAttempt++
                delay(retryDelayMs)
                continue
            }
            break
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Test connection with a minimal request to validate the API key.
     * Transmits the key in the "x-goog-api-key" header.
     */
    suspend fun validateApiKey(apiKey: String, modelName: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("API Key está vacía"))
        }

        var connection: HttpURLConnection? = null
        try {
            val endpoint = "$baseUrl/$modelName:generateContent"
            val url = HttpTransportHelper.validateEndpointUrl(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("x-goog-api-key", apiKey)
                }
            }

            val simpleBody = JSONObject().apply {
                val part = JSONObject().put("text", "ping")
                val content = JSONObject().put("role", "user").put("parts", JSONArray().put(part))
                put("contents", JSONArray().put(content))
                val config = JSONObject().put("maxOutputTokens", 2)
                put("generationConfig", config)
            }

            OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
                writer.write(simpleBody.toString())
                writer.flush()
            }

            val code = connection.responseCode
            if (code in 200..299) {
                Result.success(true)
            } else {
                val err = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
                val detailedError = ProviderErrorClassifier.sanitizeErrorMessage(
                    parseErrorMessage(err, code),
                    apiKey
                )
                if (BuildConfig.DEBUG) {
                    Log.e(TAG, "Gemini API validation error ($code): $detailedError")
                }
                Result.failure(IllegalStateException(detailedError))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val safe = ProviderErrorClassifier.classifyException(ModelProvider.GEMINI, e, apiKey, modelName).message
            Result.failure(IllegalStateException(safe))
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseErrorMessage(errorBody: String, httpCode: Int): String {
        val message = try {
            val json = JSONObject(errorBody)
            json.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (httpCode) {
            400 -> if (message.isNotBlank()) "Solicitud inválida (400): $message" else "Solicitud inválida (HTTP 400)."
            401 -> "API Key de Gemini no válida o expirada (HTTP 401)."
            403 -> "La API Key no tiene permisos para este modelo o proyecto en Gemini (HTTP 403)."
            404 -> if (message.isNotBlank()) "Modelo o endpoint no encontrado en Gemini (404): $message" else "Modelo o endpoint no encontrado en Gemini (HTTP 404)."
            408 -> "Tiempo de espera agotado en Gemini (HTTP 408)."
            413 -> "La solicitud o imagen supera el tamaño permitido por Gemini (HTTP 413)."
            429 -> "Límite de cuota o solicitudes excedido en Gemini (HTTP 429). Intenta de nuevo en unos momentos."
            500 -> "Error interno temporal en los servidores de Gemini (HTTP 500)."
            502 -> "Puerta de enlace inválida en Gemini (HTTP 502)."
            503 -> "Servidor de Gemini no disponible temporalmente (HTTP 503). Intenta más tarde."
            504 -> "Tiempo de espera agotado en la puerta de enlace de Gemini (HTTP 504)."
            else -> if (message.isNotBlank()) "Error de Gemini ($httpCode): $message" else "Error de Gemini (HTTP $httpCode)"
        }
    }
}
