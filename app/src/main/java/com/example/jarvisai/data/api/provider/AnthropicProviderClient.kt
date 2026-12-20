package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection

class AnthropicProviderClient(
    private val baseUrl: String = ModelProvider.ANTHROPIC.defaultEndpoint
) : AiProviderClient {

    companion object {
        const val ANTHROPIC_VERSION = "2026-10-21"
        private const val DEFAULT_VALIDATION_MODEL = "claude-haiku-5-5"
    }

    override val provider: ModelProvider = ModelProvider.ANTHROPIC

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = true,
        requiresApiKey = true,
        supportsCustomBaseUrl = false
    )

    private fun authHeaders(apiKey: String): Map<String, String> = mapOf(
        "x-api-key" to apiKey.trim(),
        "anthropic-version" to ANTHROPIC_VERSION
    )

    override suspend fun validateApiKey(
        apiKey: String,
        customBaseUrl: String?,
        testModelId: String?
    ): ProviderValidationResult {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.INVALID_KEY,
                message = "La clave de Anthropic Claude está vacía."
            )
        }

        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            HttpTransportHelper.validateEndpointUrl(effectiveBase)
            val headers = authHeaders(trimmedKey)
            val modelsResponse = HttpTransportHelper.get(
                endpoint = "$effectiveBase/models",
                headers = headers
            )

            if (modelsResponse.code in 200..299) {
                val models = HttpTransportHelper.parseOpenAiModelsList(modelsResponse.body)
                    ?: return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.CONNECTION_ERROR,
                        message = "Anthropic respondió HTTP ${modelsResponse.code}, pero no devolvió un listado JSON válido de modelos.",
                        httpCode = modelsResponse.code
                    )

                if (!testModelId.isNullOrBlank() && models.isNotEmpty() && models.none { it.equals(testModelId, ignoreCase = true) }) {
                    return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.MODEL_UNAVAILABLE,
                        message = "Clave autenticada, pero el modelo '$testModelId' no está disponible en Anthropic.",
                        httpCode = modelsResponse.code,
                        availableModels = models,
                        testedModelId = testModelId
                    )
                }

                return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.VALID,
                    message = if (models.isNotEmpty()) {
                        "Conexión verificada (${models.size} modelo(s) Claude disponibles)."
                    } else {
                        "Conexión verificada con Anthropic Claude."
                    },
                    httpCode = modelsResponse.code,
                    availableModels = models,
                    testedModelId = testModelId
                )
            }

            // Some Anthropic proxies may not expose /models (404); fallback to minimal /messages probe.
            if (modelsResponse.code == 404 && !modelsResponse.body.contains("model", ignoreCase = true)) {
                val modelToTest = testModelId?.takeIf { it.isNotBlank() } ?: DEFAULT_VALIDATION_MODEL
                val probeBody = JSONObject().apply {
                    put("model", modelToTest)
                    put("max_tokens", 1)
                    put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
                }.toString()
                val msgResponse = HttpTransportHelper.postJson(
                    endpoint = "$effectiveBase/messages",
                    headers = headers,
                    jsonBody = probeBody
                )
                return if (msgResponse.code in 200..299) {
                    ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.VALID,
                        message = "Conexión verificada con Anthropic Claude.",
                        httpCode = msgResponse.code,
                        testedModelId = modelToTest
                    )
                } else {
                    ProviderErrorClassifier.classifyHttpError(
                        provider = provider,
                        httpCode = msgResponse.code,
                        errorBody = msgResponse.body,
                        apiKey = trimmedKey,
                        testedModelId = modelToTest,
                        retryAfterMillis = msgResponse.retryAfterMillis
                    )
                }
            }

            ProviderErrorClassifier.classifyHttpError(
                provider = provider,
                httpCode = modelsResponse.code,
                errorBody = modelsResponse.body,
                apiKey = trimmedKey,
                testedModelId = testModelId,
                retryAfterMillis = modelsResponse.retryAfterMillis
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ProviderErrorClassifier.classifyException(provider, t, trimmedKey, testModelId)
        }
    }

    override suspend fun fetchAvailableModels(
        apiKey: String,
        customBaseUrl: String?
    ): Result<List<String>> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) return Result.failure(IllegalArgumentException("API Key vacía"))
        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            val response = HttpTransportHelper.get(
                endpoint = "$effectiveBase/models",
                headers = authHeaders(trimmedKey)
            )
            if (response.code in 200..299) {
                val models = HttpTransportHelper.parseOpenAiModelsList(response.body)
                if (models != null) Result.success(models)
                else Result.failure(IllegalStateException("Formato de modelos Anthropic inválido"))
            } else {
                val classified = ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = response.code,
                    errorBody = response.body,
                    apiKey = trimmedKey,
                    retryAfterMillis = response.retryAfterMillis
                )
                Result.failure(IllegalStateException(classified.message))
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val safe = ProviderErrorClassifier.sanitizeErrorMessage(t.message, trimmedKey)
            Result.failure(IllegalStateException(safe.ifBlank { "Error al consultar modelos de Anthropic" }))
        }
    }

    override fun streamCompletion(
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        customBaseUrl: String?,
        imageBase64: String?,
        imageMimeType: String?
    ): Flow<String> = flow {
        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        val endpointUrl = HttpTransportHelper.validateEndpointUrl("$effectiveBase/messages")

        val requestJson = JSONObject().apply {
            put("model", model.id)
            put("stream", true)
            put("max_tokens", settings.maxTokens)
            // Under anthropic-version 2026-10-21 (and Claude 4.7+/5.x), temperature/top_p/top_k are rejected with HTTP 400.
            if (settings.systemPrompt.isNotBlank()) {
                put("system", settings.systemPrompt)
            }

            val messagesArray = JSONArray()
            for (msg in history) {
                val clean = OpenAiCompatibleSupport.cleanHistoryContent(msg.content)
                if (clean.isBlank()) continue
                messagesArray.put(JSONObject().apply {
                    put("role", if (msg.role == Role.USER) "user" else "assistant")
                    put("content", clean)
                })
            }

            if (model.supportsImages && !imageBase64.isNullOrBlank()) {
                val contentArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "image")
                        put("source", JSONObject().apply {
                            put("type", "base64")
                            put("media_type", imageMimeType ?: "image/jpeg")
                            put("data", imageBase64)
                        })
                    })
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", prompt)
                    })
                }
                messagesArray.put(JSONObject().apply {
                    put("role", "user")
                    put("content", contentArray)
                })
            } else {
                messagesArray.put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            }
            put("messages", messagesArray)
        }.toString()

        var attempt = 0
        var emittedAny = false

        while (true) {
            var connection: HttpURLConnection? = null
            var reader: BufferedReader? = null
            var retryDelayMs: Long? = null

            try {
                connection = (endpointUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    doInput = true
                    connectTimeout = 8000
                    readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream")
                    authHeaders(apiKey).forEach { (k, v) -> setRequestProperty(k, v) }
                }

                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(requestJson)
                    writer.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    val retryAfterMillis = HttpTransportHelper.parseRetryAfterMillis(
                        connection.getHeaderField("Retry-After")
                    )
                    val errorBody = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: "HTTP $responseCode"
                    val classified = ProviderErrorClassifier.classifyHttpError(
                        provider = provider,
                        httpCode = responseCode,
                        errorBody = errorBody,
                        apiKey = apiKey,
                        testedModelId = model.id,
                        retryAfterMillis = retryAfterMillis
                    )
                    if (!emittedAny && classified.isRetryable && attempt < HttpTransportHelper.MAX_RETRY_ATTEMPTS) {
                        retryDelayMs = HttpTransportHelper.computeBackoffDelayMs(attempt, retryAfterMillis)
                    } else {
                        throw IllegalStateException("${classified.status.displayLabel} ($responseCode): ${classified.message}")
                    }
                } else {
                    reader = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
                    var line: String?
                    while (currentCoroutineContext().isActive) {
                        line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (trimmed.startsWith("data:")) {
                            val payload = trimmed.removePrefix("data:").trim()
                            if (payload.isNotEmpty() && payload != "[DONE]") {
                                try {
                                    val json = JSONObject(payload)
                                    when (json.optString("type")) {
                                        "content_block_delta" -> {
                                            val delta = json.optJSONObject("delta")
                                            val text = if (delta != null && !delta.isNull("text")) {
                                                delta.optString("text", "")
                                            } else {
                                                ""
                                            }
                                            if (text.isNotEmpty()) {
                                                emittedAny = true
                                                emit(text)
                                            }
                                        }
                                        "error" -> {
                                            val errMsg = json.optJSONObject("error")?.optString("message").orEmpty()
                                            throw IllegalStateException(
                                                ProviderErrorClassifier.sanitizeErrorMessage(errMsg, apiKey)
                                                    .ifBlank { "Error de streaming en Anthropic" }
                                            )
                                        }
                                    }
                                } catch (e: Exception) {
                                    if (e is IllegalStateException) throw e
                                }
                            }
                        }
                    }
                    break
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (!emittedAny && ProviderErrorClassifier.isRetryableException(t) && attempt < HttpTransportHelper.MAX_RETRY_ATTEMPTS) {
                    retryDelayMs = HttpTransportHelper.computeBackoffDelayMs(attempt)
                } else {
                    val classified = if (t is IllegalStateException) {
                        null
                    } else {
                        ProviderErrorClassifier.classifyException(provider, t, apiKey, model.id)
                    }
                    if (classified != null) {
                        throw IllegalStateException(classified.message)
                    }
                    throw IllegalStateException(
                        ProviderErrorClassifier.sanitizeErrorMessage(t.message, apiKey)
                            .ifBlank { "Error al comunicarse con Anthropic." }
                    )
                }
            } finally {
                try { reader?.close() } catch (_: Exception) {}
                connection?.disconnect()
            }

            if (retryDelayMs != null) {
                attempt++
                delay(retryDelayMs)
                continue
            }
            break
        }
    }.flowOn(Dispatchers.IO)
}
