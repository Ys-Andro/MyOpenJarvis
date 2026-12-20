package com.example.jarvisai.data.api.provider

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.flow.Flow

/**
 * Central registry routing validation, model discovery, and streaming completion
 * to each independent provider client implementation.
 */
class AiProviderClientRegistry(
    geminiApiClient: GeminiApiClient = GeminiApiClient(),
    clientsOverride: Map<ModelProvider, AiProviderClient>? = null
) {
    private val clients: Map<ModelProvider, AiProviderClient> = clientsOverride ?: mapOf(
        ModelProvider.GEMINI to GeminiProviderClient(geminiApiClient),
        ModelProvider.OPENAI to OpenAiProviderClient(),
        ModelProvider.ANTHROPIC to AnthropicProviderClient(),
        ModelProvider.GROQ to GroqProviderClient(),
        ModelProvider.OPENROUTER to OpenRouterProviderClient(),
        ModelProvider.DEEPSEEK to DeepSeekProviderClient(),
        ModelProvider.NVIDIA to NvidiaNimProviderClient(),
        ModelProvider.CUSTOM_OPENAI to CustomOpenAiProviderClient()
    )

    fun clientFor(provider: ModelProvider): AiProviderClient {
        return clients[provider]
            ?: throw IllegalArgumentException("Proveedor no soportado: ${provider.id}")
    }

    fun capabilitiesFor(provider: ModelProvider): AiProviderCapabilities {
        return clientFor(provider).capabilities
    }

    fun clientFor(providerId: String): AiProviderClient {
        val provider = resolveProvider(providerId)
            ?: throw IllegalArgumentException("Proveedor desconocido: $providerId")
        return clientFor(provider)
    }

    fun resolveProvider(providerId: String): ModelProvider? {
        return ModelProvider.entries.firstOrNull { it.id.equals(providerId.trim(), ignoreCase = true) }
    }

    suspend fun validateProvider(
        providerId: String,
        apiKey: String,
        customBaseUrl: String? = null,
        testModelId: String? = null
    ): ProviderValidationResult {
        val provider = resolveProvider(providerId)
            ?: return ProviderValidationResult(
                provider = ModelProvider.CUSTOM_OPENAI,
                status = ValidationStatus.UNKNOWN_ERROR,
                message = "Proveedor desconocido: $providerId"
            )
        return clientFor(provider).validateApiKey(
            apiKey = apiKey,
            customBaseUrl = customBaseUrl,
            testModelId = testModelId
        )
    }

    suspend fun fetchModels(
        providerId: String,
        apiKey: String,
        customBaseUrl: String? = null
    ): Result<List<String>> {
        val provider = resolveProvider(providerId)
            ?: return Result.failure(IllegalArgumentException("Proveedor desconocido: $providerId"))
        return clientFor(provider).fetchAvailableModels(apiKey, customBaseUrl)
    }

    fun streamCompletion(
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        customBaseUrl: String? = null,
        imageBase64: String? = null,
        imageMimeType: String? = null,
        onResolvedModelId: ((String) -> Unit)? = null
    ): Flow<String> {
        return clientFor(model.provider).streamCompletionWithMetadata(
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            history = history,
            settings = settings,
            customBaseUrl = customBaseUrl,
            imageBase64 = imageBase64,
            imageMimeType = imageMimeType,
            onResolvedModelId = onResolvedModelId
        )
    }
}
