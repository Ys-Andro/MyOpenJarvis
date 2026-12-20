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

internal object OpenAiCompatibleSupport {

    private val openAiReasoningModelRegex = Regex("^o[134](-.*)?$", RegexOption.IGNORE_CASE)

    fun resolveWireModelId(provider: ModelProvider, modelId: String): String {
        val trimmed = modelId.trim()
        return if (provider == ModelProvider.CUSTOM_OPENAI) {
            trimmed.removePrefix("custom/").trim()
        } else {
            trimmed
        }
    }

    private fun isOpenAiReasoningModel(provider: ModelProvider, modelId: String): Boolean {
        return provider == ModelProvider.OPENAI && openAiReasoningModelRegex.matches(modelId.trim())
    }

    fun cleanHistoryContent(content: String): String {
        return content
            .replace(Regex("\\[JARVIS_ACTION:\\s*\\{[\\s\\S]*?\\}\\]"), "")
            .replace(Regex("```(?:json)?\\s*\\{[\\s\\S]*?\"action\"[\\s\\S]*?\\}\\s*```"), "")
            .replace(Regex("(?m)^\\s*✓\\s*.*$", RegexOption.MULTILINE), "")
            .replace(Regex("(?m)^\\s*⚠️\\s*.*$", RegexOption.MULTILINE), "")
            .replace(Regex("(?m)^\\s*🚫\\s*.*$", RegexOption.MULTILINE), "")
            .replace(Regex("(?m)^\\s*🔒\\s*.*$", RegexOption.MULTILINE), "")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun buildAuthHeaders(apiKey: String, extraHeaders: Map<String, String> = emptyMap()): Map<String, String> {
        return buildMap {
            if (apiKey.isNotBlank()) {
                put("Authorization", "Bearer ${apiKey.trim()}")
            }
            putAll(extraHeaders)
        }
    }

    suspend fun fetchModels(
        baseUrl: String,
        apiKey: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): Result<List<String>> {
        return try {
            val response = HttpTransportHelper.get(
                endpoint = "${baseUrl.trimEnd('/')}/models",
                headers = buildAuthHeaders(apiKey, extraHeaders)
            )
            if (response.code in 200..299) {
                val parsed = HttpTransportHelper.parseOpenAiModelsList(response.body)
                if (parsed != null) {
                    Result.success(parsed)
                } else {
                    Result.failure(IllegalStateException("Respuesta inválida de /models"))
                }
            } else {
                Result.failure(IllegalStateException("HTTP ${response.code}"))
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val safe = ProviderErrorClassifier.sanitizeErrorMessage(t.message, apiKey)
            Result.failure(IllegalStateException(safe.ifBlank { "Error al consultar /models" }))
        }
    }

    suspend fun validateViaModelsEndpoint(
        provider: ModelProvider,
        baseUrl: String,
        apiKey: String,
        testModelId: String? = null,
        requireApiKey: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap()
    ): ProviderValidationResult {
        val trimmedKey = apiKey.trim()
        if (requireApiKey && trimmedKey.isBlank()) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.INVALID_KEY,
                message = "La clave de ${provider.displayName} está vacía."
            )
        }

        val cleanBase = baseUrl.trim().trimEnd('/')
        return try {
            HttpTransportHelper.validateEndpointUrl(cleanBase)
            val headers = buildAuthHeaders(trimmedKey, extraHeaders)
            val response = HttpTransportHelper.get(
                endpoint = "$cleanBase/models",
                headers = headers
            )
            if (response.code !in 200..299) {
                return ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = response.code,
                    errorBody = response.body,
                    apiKey = trimmedKey,
                    testedModelId = testModelId,
                    retryAfterMillis = response.retryAfterMillis
                )
            }

            val models = HttpTransportHelper.parseOpenAiModelsList(response.body)
                ?: return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.CONNECTION_ERROR,
                    message = "El servidor respondió HTTP ${response.code}, pero no devolvió un listado JSON válido de modelos.",
                    httpCode = response.code
                )

            if (!testModelId.isNullOrBlank() && models.isNotEmpty() && models.none { it.equals(testModelId, ignoreCase = true) }) {
                // Probe specific model endpoint if available before declaring unavailable
                val probe = HttpTransportHelper.get(
                    endpoint = "$cleanBase/models/$testModelId",
                    headers = headers
                )
                if (probe.code !in 200..299) {
                    return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.MODEL_UNAVAILABLE,
                        message = "Conexión autenticada, pero el modelo '$testModelId' no está disponible en ${provider.displayName}.",
                        httpCode = probe.code,
                        availableModels = models,
                        testedModelId = testModelId
                    )
                }
            }

            ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.VALID,
                message = if (models.isNotEmpty()) {
                    "Conexión verificada (${models.size} modelo(s) disponibles)."
                } else {
                    "Conexión verificada con ${provider.displayName}."
                },
                httpCode = response.code,
                availableModels = models,
                testedModelId = testModelId
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ProviderErrorClassifier.classifyException(provider, t, trimmedKey, testModelId)
        }
    }

    suspend fun probeChatCompletion(
        provider: ModelProvider,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpResponsePayload {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val wireModelId = resolveWireModelId(provider, modelId)
        val body = JSONObject().apply {
            put("model", wireModelId)
            put("stream", false)
            if (isOpenAiReasoningModel(provider, wireModelId)) {
                put("max_completion_tokens", 1)
            } else {
                put("max_tokens", 1)
            }
            put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put("content", "ping")
                )
            )
        }.toString()
        return HttpTransportHelper.postJson(
            endpoint = "$cleanBase/chat/completions",
            headers = buildAuthHeaders(apiKey, extraHeaders),
            jsonBody = body
        )
    }

    fun streamChatCompletions(
        provider: ModelProvider,
        baseUrl: String,
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        allowMultimodalForModel: Boolean,
        imageBase64: String? = null,
        imageMimeType: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        onResolvedModelId: ((String) -> Unit)? = null
    ): Flow<String> = flow {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val endpoint = "$cleanBase/chat/completions"
        val endpointUrl = HttpTransportHelper.validateEndpointUrl(endpoint)
        val wireModelId = resolveWireModelId(provider, model.id)
        val isReasoning = isOpenAiReasoningModel(provider, wireModelId)

        val requestJson = JSONObject().apply {
            put("model", wireModelId)
            put("stream", true)
            if (isReasoning) {
                put("max_completion_tokens", settings.maxTokens)
            } else {
                put("temperature", settings.temperature)
                put("top_p", settings.topP)
                put("max_tokens", settings.maxTokens)
            }

            val messagesArray = JSONArray()
            if (settings.systemPrompt.isNotBlank()) {
                messagesArray.put(JSONObject().apply {
                    put("role", "system")
                    put("content", settings.systemPrompt)
                })
            }
            for (msg in history) {
                val clean = cleanHistoryContent(msg.content)
                if (clean.isBlank()) continue
                messagesArray.put(JSONObject().apply {
                    put("role", if (msg.role == Role.USER) "user" else "assistant")
                    put("content", clean)
                })
            }

            if (allowMultimodalForModel && model.supportsImages && !imageBase64.isNullOrBlank()) {
                val contentArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", prompt)
                    })
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            val mime = imageMimeType ?: "image/jpeg"
                            put("url", "data:$mime;base64,$imageBase64")
                        })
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
        var lastReportedModelId: String? = null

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
                    readTimeout = 60000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream")
                    buildAuthHeaders(apiKey, extraHeaders).forEach { (k, v) ->
                        setRequestProperty(k, v)
                    }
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
                        testedModelId = wireModelId,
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
                            if (payload == "[DONE]") break
                            if (payload.isNotEmpty()) {
                                try {
                                    val json = JSONObject(payload)
                                    if (onResolvedModelId != null && !json.isNull("model")) {
                                        val reportedModel = json.optString("model", "").trim()
                                        if (reportedModel.isNotEmpty() &&
                                            !reportedModel.equals("null", ignoreCase = true) &&
                                            reportedModel != lastReportedModelId
                                        ) {
                                            lastReportedModelId = reportedModel
                                            onResolvedModelId(reportedModel)
                                        }
                                    }
                                    val choices = json.optJSONArray("choices")
                                    if (choices != null && choices.length() > 0) {
                                        val delta = choices.getJSONObject(0).optJSONObject("delta")
                                        val text = if (delta != null && !delta.isNull("content")) {
                                            delta.optString("content", "")
                                        } else {
                                            ""
                                        }
                                        if (text.isNotEmpty()) {
                                            emittedAny = true
                                            emit(text)
                                        }
                                    } else {
                                        val error = json.optJSONObject("error")?.optString("message")
                                        if (!error.isNullOrBlank()) {
                                            throw IllegalStateException(
                                                ProviderErrorClassifier.sanitizeErrorMessage(error, apiKey)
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
                        ProviderErrorClassifier.classifyException(provider, t, apiKey, wireModelId)
                    }
                    if (classified != null) {
                        throw IllegalStateException(classified.message)
                    }
                    throw IllegalStateException(
                        ProviderErrorClassifier.sanitizeErrorMessage(t.message, apiKey)
                            .ifBlank { "Error al comunicarse con ${provider.displayName}." }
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
