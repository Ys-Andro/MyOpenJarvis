package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class NvidiaNimProviderClient(
    private val baseUrl: String = ModelProvider.NVIDIA.defaultEndpoint
) : AiProviderClient {

    companion object {
        private const val DEFAULT_PROBE_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b"
        private val NON_CHAT_KEYWORDS = listOf(
            "embedding", "embed", "rerank", "reward", "guard", "safety",
            "ocr", "parse", "asr", "tts", "whisper", "clip", "dino", "corridor"
        )
    }

    private fun isLikelyChatModel(modelId: String): Boolean {
        val lower = modelId.lowercase()
        return NON_CHAT_KEYWORDS.none { it in lower }
    }

    override val provider: ModelProvider = ModelProvider.NVIDIA

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = true,
        requiresApiKey = true,
        supportsCustomBaseUrl = false
    )

    /**
     * NVIDIA NIM's /models catalog can respond publicly without rejecting bad Bearer tokens.
     * Validates /models first, then performs a minimal 1-token /chat/completions probe
     * to verify real authentication, permissions, credits/quota, and model access.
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
                message = "La clave de NVIDIA NIM está vacía."
            )
        }

        val effectiveBase = (customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl).trimEnd('/')
        return try {
            HttpTransportHelper.validateEndpointUrl(effectiveBase)
            val headers = OpenAiCompatibleSupport.buildAuthHeaders(trimmedKey)

            val modelsResponse = HttpTransportHelper.get(
                endpoint = "$effectiveBase/models",
                headers = headers
            )
            if (modelsResponse.code !in 200..299) {
                return ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = modelsResponse.code,
                    errorBody = modelsResponse.body,
                    apiKey = trimmedKey,
                    testedModelId = testModelId,
                    retryAfterMillis = modelsResponse.retryAfterMillis
                )
            }

            val models = HttpTransportHelper.parseOpenAiModelsList(modelsResponse.body)
                ?: return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.CONNECTION_ERROR,
                    message = "NVIDIA NIM respondió HTTP ${modelsResponse.code}, pero no devolvió una lista JSON de modelos válida.",
                    httpCode = modelsResponse.code
                )

            if (!testModelId.isNullOrBlank() && models.isNotEmpty() && models.none { it.equals(testModelId, ignoreCase = true) }) {
                return ProviderValidationResult(
                    provider = provider,
                    status = ValidationStatus.MODEL_UNAVAILABLE,
                    message = "El modelo '$testModelId' no está disponible en NVIDIA NIM.",
                    httpCode = modelsResponse.code,
                    availableModels = models,
                    testedModelId = testModelId
                )
            }

            val probeModel = when {
                !testModelId.isNullOrBlank() -> testModelId
                models.any { it.equals(DEFAULT_PROBE_MODEL, ignoreCase = true) } -> DEFAULT_PROBE_MODEL
                else -> models.firstOrNull { isLikelyChatModel(it) } ?: DEFAULT_PROBE_MODEL
            }

            val probeResponse = OpenAiCompatibleSupport.probeChatCompletion(
                provider = provider,
                baseUrl = effectiveBase,
                apiKey = trimmedKey,
                modelId = probeModel
            )

            if (probeResponse.code !in 200..299) {
                return ProviderErrorClassifier.classifyHttpError(
                    provider = provider,
                    httpCode = probeResponse.code,
                    errorBody = probeResponse.body,
                    apiKey = trimmedKey,
                    testedModelId = probeModel,
                    retryAfterMillis = probeResponse.retryAfterMillis
                )
            }

            ProviderValidationResult(
                provider = provider,
                status = ValidationStatus.VALID,
                message = if (models.isNotEmpty()) {
                    "Conexión e inferencia verificadas en NVIDIA NIM (${models.size} modelo(s) disponibles)."
                } else {
                    "Conexión verificada en NVIDIA NIM."
                },
                httpCode = probeResponse.code,
                availableModels = models,
                testedModelId = probeModel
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
        val effectiveBase = customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl
        return OpenAiCompatibleSupport.fetchModels(effectiveBase, apiKey)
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
            imageMimeType = imageMimeType
        )
    }
}
