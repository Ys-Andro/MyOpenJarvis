package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

class OpenRouterProviderClient(
    private val baseUrl: String = ModelProvider.OPENROUTER.defaultEndpoint
) : AiProviderClient {

    override val provider: ModelProvider = ModelProvider.OPENROUTER

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = true,
        requiresApiKey = true,
        supportsCustomBaseUrl = false
    )

    private val openRouterHeaders = mapOf(
        "HTTP-Referer" to "https://jarvis.ai",
        "X-Title" to "Jarvis AI"
    )

    /**
     * OpenRouter's /models endpoint is public and returns 200 even with invalid credentials.
     * Authentication must verify against /auth/key, then query /models for model availability.
     */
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
                message = "La clave de OpenRouter está vacía."
            )
        }

        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            HttpTransportHelper.validateEndpointUrl(effectiveBase)
            val headers = OpenAiCompatibleSupport.buildAuthHeaders(trimmedKey, openRouterHeaders)

            val authResponse = HttpTransportHelper.get(
                endpoint = "$effectiveBase/auth/key",
                headers = headers
            )
            if (authResponse.code !in 200..299) {
                return ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = authResponse.code,
                    errorBody = authResponse.body,
                    apiKey = trimmedKey,
                    testedModelId = testModelId,
                    retryAfterMillis = authResponse.retryAfterMillis
                )
            }

            // Inspect credit balance / spending limit if provided in /auth/key payload
            val quotaCheck = checkOpenRouterQuota(authResponse.body)
            if (quotaCheck != null) {
                return quotaCheck
            }

            // Fetch models catalog (best-effort; auth already verified)
            val models = fetchAvailableModels(trimmedKey, effectiveBase).getOrDefault(emptyList())
            if (!testModelId.isNullOrBlank() &&
                testModelId != "openrouter/auto" &&
                models.isNotEmpty() &&
                models.none { it.equals(testModelId, ignoreCase = true) }
            ) {
                return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.MODEL_UNAVAILABLE,
                    message = "Clave autenticada, pero el modelo '$testModelId' no figura en OpenRouter.",
                    httpCode = authResponse.code,
                    availableModels = models,
                    testedModelId = testModelId
                )
            }

            ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.VALID,
                message = if (models.isNotEmpty()) {
                    "Conexión verificada en OpenRouter (${models.size} modelo(s) disponibles)."
                } else {
                    "Conexión y clave verificadas en OpenRouter."
                },
                httpCode = authResponse.code,
                availableModels = models,
                testedModelId = testModelId
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ProviderErrorClassifier.classifyException(provider, t, trimmedKey, testModelId)
        }
    }

    private fun checkOpenRouterQuota(authBody: String): ProviderValidationResult? {
        return try {
            val data = JSONObject(authBody).optJSONObject("data") ?: return null
            val hasFiniteLimit = !data.isNull("limit")
            if (hasFiniteLimit && !data.isNull("limit_remaining")) {
                val remaining = data.optDouble("limit_remaining", 1.0)
                if (remaining <= 0.0) {
                    return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.QUOTA_EXCEEDED,
                        message = "La clave de OpenRouter agotó su límite de crédito disponible.",
                        httpCode = 200
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun fetchAvailableModels(
        apiKey: String,
        customBaseUrl: String?
    ): Result<List<String>> {
        val effectiveBase = customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl
        return OpenAiCompatibleSupport.fetchModels(effectiveBase, apiKey, openRouterHeaders)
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
    ): Flow<String> = streamCompletionWithMetadata(
        apiKey = apiKey,
        model = model,
        prompt = prompt,
        history = history,
        settings = settings,
        customBaseUrl = customBaseUrl,
        imageBase64 = imageBase64,
        imageMimeType = imageMimeType,
        onResolvedModelId = null
    )

    override fun streamCompletionWithMetadata(
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        customBaseUrl: String?,
        imageBase64: String?,
        imageMimeType: String?,
        onResolvedModelId: ((String) -> Unit)?
    ): Flow<String> {
        val effectiveBase = customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl
        return OpenAiCompatibleSupport.streamChatCompletions(
            provider = provider,
            baseUrl = effectiveBase,
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            history = history,
            settings = settings,
            allowMultimodalForModel = capabilities.supportsMultimodal,
            imageBase64 = imageBase64,
            imageMimeType = imageMimeType,
            extraHeaders = openRouterHeaders,
            onResolvedModelId = onResolvedModelId
        )
    }
}
