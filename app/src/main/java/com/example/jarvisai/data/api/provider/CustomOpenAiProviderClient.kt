package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class CustomOpenAiProviderClient : AiProviderClient {

    override val provider: ModelProvider = ModelProvider.CUSTOM_OPENAI

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = true,
        requiresApiKey = false,
        supportsCustomBaseUrl = true
    )

    override suspend fun validateApiKey(
        apiKey: String,
        customBaseUrl: String?,
        testModelId: String?
    ): ProviderValidationResult {
        val rawUrl = customBaseUrl.orEmpty().trim().trimEnd('/')
        if (rawUrl.isBlank()) {
            return ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.CONNECTION_ERROR,
                message = "Ingresa la URL base del servidor compatible con OpenAI (ej. https://tu-servidor/v1)."
            )
        }

        val trimmedKey = apiKey.trim()
        val wireTestModelId = testModelId?.trim()?.removePrefix("custom/")?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("default", ignoreCase = true) }
        return try {
            HttpTransportHelper.validateEndpointUrl(rawUrl)
            val headers = OpenAiCompatibleSupport.buildAuthHeaders(trimmedKey)

            val modelsResponse = HttpTransportHelper.get(
                endpoint = "$rawUrl/models",
                headers = headers
            )

            if (modelsResponse.code in 200..299) {
                val models = HttpTransportHelper.parseOpenAiModelsList(modelsResponse.body)
                    ?: return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.CONNECTION_ERROR,
                        message = "El servidor respondió HTTP ${modelsResponse.code}, pero /models no devolvió JSON compatible con OpenAI.",
                        httpCode = modelsResponse.code
                    )

                if (wireTestModelId != null &&
                    models.isNotEmpty() &&
                    models.none { it.equals(wireTestModelId, ignoreCase = true) }
                ) {
                    return ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.MODEL_UNAVAILABLE,
                        message = "Servidor conectado, pero el modelo '$wireTestModelId' no está disponible.",
                        httpCode = modelsResponse.code,
                        availableModels = models,
                        testedModelId = wireTestModelId
                    )
                }

                return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.VALID,
                    message = if (models.isNotEmpty()) {
                        "Servidor conectado (${models.size} modelo(s) detectados)."
                    } else {
                        "Servidor compatible con OpenAI conectado."
                    },
                    httpCode = modelsResponse.code,
                    availableModels = models,
                    testedModelId = wireTestModelId ?: testModelId
                )
            }

            // Fallback: some minimal OpenAI proxies expose /chat/completions without /models
            if ((modelsResponse.code == 404 || modelsResponse.code == 405) && wireTestModelId != null) {
                val probe = OpenAiCompatibleSupport.probeChatCompletion(
                    provider = provider,
                    baseUrl = rawUrl,
                    apiKey = trimmedKey,
                    modelId = wireTestModelId
                )
                return if (probe.code in 200..299) {
                    ProviderValidationResult(
                        provider = provider,
                        status = ValidationStatus.VALID,
                        message = "Conexión verificada vía /chat/completions.",
                        httpCode = probe.code,
                        testedModelId = wireTestModelId
                    )
                } else {
                    ProviderErrorClassifier.classifyHttpError(
                        provider = provider,
                        httpCode = probe.code,
                        errorBody = probe.body,
                        apiKey = trimmedKey,
                        testedModelId = wireTestModelId,
                        retryAfterMillis = probe.retryAfterMillis
                    )
                }
            }

            ProviderErrorClassifier.classifyHttpError(
                provider = provider,
                httpCode = modelsResponse.code,
                errorBody = modelsResponse.body,
                apiKey = trimmedKey,
                testedModelId = wireTestModelId ?: testModelId,
                retryAfterMillis = modelsResponse.retryAfterMillis
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ProviderErrorClassifier.classifyException(provider, t, trimmedKey, wireTestModelId ?: testModelId)
        }
    }

    override suspend fun fetchAvailableModels(
        apiKey: String,
        customBaseUrl: String?
    ): Result<List<String>> {
        val rawUrl = customBaseUrl.orEmpty().trim().trimEnd('/')
        if (rawUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("URL del servidor personalizada vacía"))
        }
        return try {
            HttpTransportHelper.validateEndpointUrl(rawUrl)
            OpenAiCompatibleSupport.fetchModels(rawUrl, apiKey)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val safe = ProviderErrorClassifier.sanitizeErrorMessage(t.message, apiKey)
            Result.failure(IllegalStateException(safe.ifBlank { "Error al consultar modelos del servidor personalizado" }))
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
        val effectiveBase = customBaseUrl.orEmpty().trim().trimEnd('/')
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
            imageMimeType = imageMimeType
        )
    }
}
