package com.example.jarvisai.data.api.provider

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.gemini.GeminiGenerationConfig
import com.example.jarvisai.data.api.gemini.GeminiInlineData
import com.example.jarvisai.data.api.gemini.GeminiMessage
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class GeminiProviderClient(
    private val geminiApiClient: GeminiApiClient = GeminiApiClient(),
    private val baseUrl: String = ModelProvider.GEMINI.defaultEndpoint
) : AiProviderClient {

    override val provider: ModelProvider = ModelProvider.GEMINI

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = true,
        requiresApiKey = true,
        supportsCustomBaseUrl = false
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
                message = "La clave de Google Gemini está vacía."
            )
        }

        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            HttpTransportHelper.validateEndpointUrl(effectiveBase)
            val headers = mapOf("x-goog-api-key" to trimmedKey)
            val listResponse = HttpTransportHelper.get(
                endpoint = "$effectiveBase/models",
                headers = headers
            )
            if (listResponse.code !in 200..299) {
                return ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = listResponse.code,
                    errorBody = listResponse.body,
                    apiKey = trimmedKey,
                    testedModelId = testModelId,
                    retryAfterMillis = listResponse.retryAfterMillis
                )
            }

            val models = parseGeminiModels(listResponse.body)
                ?: return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.CONNECTION_ERROR,
                    message = "Gemini respondió HTTP ${listResponse.code}, pero el listado de modelos no es válido.",
                    httpCode = listResponse.code
                )

            if (!testModelId.isNullOrBlank() && models.isNotEmpty() && models.none { it.equals(testModelId, ignoreCase = true) }) {
                val modelProbe = HttpTransportHelper.get(
                    endpoint = "$effectiveBase/models/$testModelId",
                    headers = headers
                )
                if (modelProbe.code !in 200..299) {
                    val classified = ProviderErrorClassifier.classifyHttpError(
                        provider = provider,
                        httpCode = modelProbe.code,
                        errorBody = modelProbe.body,
                        apiKey = trimmedKey,
                        testedModelId = testModelId,
                        retryAfterMillis = modelProbe.retryAfterMillis
                    )
                    return if (modelProbe.code == 404) {
                        classified.copy(
                            status = ValidationStatus.MODEL_UNAVAILABLE,
                            availableModels = models
                        )
                    } else {
                        classified
                    }
                }
            }

            ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.VALID,
                message = if (models.isNotEmpty()) {
                    "Conexión verificada (${models.size} modelo(s) Gemini disponibles)."
                } else {
                    "Conexión verificada con Google Gemini."
                },
                httpCode = listResponse.code,
                availableModels = models,
                testedModelId = testModelId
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
        if (trimmedKey.isBlank()) {
            return Result.failure(IllegalArgumentException("API Key vacía"))
        }
        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            val response = HttpTransportHelper.get(
                endpoint = "$effectiveBase/models",
                headers = mapOf("x-goog-api-key" to trimmedKey)
            )
            if (response.code in 200..299) {
                val models = parseGeminiModels(response.body)
                if (models != null) Result.success(models)
                else Result.failure(IllegalStateException("Formato inválido de modelos de Gemini"))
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
            Result.failure(IllegalStateException(safe.ifBlank { "Error al consultar modelos de Gemini" }))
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
    ): Flow<String> {
        val geminiHistory = history.mapNotNull { msg ->
            val cleanText = OpenAiCompatibleSupport.cleanHistoryContent(msg.content)
            if (cleanText.isNotBlank()) {
                GeminiMessage(
                    role = if (msg.role == Role.USER) "user" else "model",
                    text = cleanText
                )
            } else null
        }

        val inlineData = if (model.supportsImages && !imageBase64.isNullOrBlank()) {
            GeminiInlineData(
                mimeType = imageMimeType ?: "image/jpeg",
                base64Data = imageBase64
            )
        } else null

        val isComplexOrVision = inlineData != null || prompt.length > 400 ||
            listOf("planifica", "analiza", "codigo", "programacion", "detallada", "investiga", "paso a paso")
                .any { prompt.contains(it, ignoreCase = true) }
        val thinkingLevel = if (isComplexOrVision) "high" else "low"
        val thinkingBudget = if (model.id.contains("gemini-2.5-flash") && !isComplexOrVision) 0 else null

        val streamingClient = if (baseUrl == ModelProvider.GEMINI.defaultEndpoint && customBaseUrl.isNullOrBlank()) {
            geminiApiClient
        } else {
            val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
            GeminiApiClient(baseUrl = "$effectiveBase/models")
        }

        return streamingClient.streamGenerateContent(
            apiKey = apiKey,
            modelName = model.id,
            prompt = prompt,
            history = geminiHistory,
            systemPrompt = settings.systemPrompt,
            config = GeminiGenerationConfig(
                temperature = settings.temperature,
                topP = settings.topP,
                topK = settings.topK,
                maxOutputTokens = settings.maxTokens,
                thinkingLevel = if (model.id.startsWith("gemini-3")) thinkingLevel else null,
                thinkingBudget = thinkingBudget
            ),
            inlineData = inlineData
        )
    }

    private fun parseGeminiModels(body: String): List<String>? {
        return try {
            val json = JSONObject(body)
            val arr = json.optJSONArray("models") ?: return null
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawName = obj.optString("name").trim()
                    if (rawName.isEmpty()) continue
                    val methods = obj.optJSONArray("supportedGenerationMethods")
                    if (methods != null && methods.length() > 0) {
                        var supportsGenerateContent = false
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j).equals("generateContent", ignoreCase = true)) {
                                supportsGenerateContent = true
                                break
                            }
                        }
                        if (!supportsGenerateContent) continue
                    }
                    add(rawName.removePrefix("models/"))
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
