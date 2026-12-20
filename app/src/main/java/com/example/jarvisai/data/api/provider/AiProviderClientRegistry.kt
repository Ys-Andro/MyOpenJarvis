package com.example.jarvisai.data.api.provider

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Central registry routing validation, model discovery, and streaming completion
 * to each independent provider client implementation.
 * Tracks non-reversible SHA-256 config fingerprints per provider to notify listeners
 * immediately when credentials or endpoints change.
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

    private val activeFingerprintByProvider = ConcurrentHashMap<ModelProvider, String>()
    private val invalidationListeners = CopyOnWriteArraySet<(ModelProvider) -> Unit>()

    fun addConfigInvalidationListener(listener: (ModelProvider) -> Unit) {
        invalidationListeners.add(listener)
    }

    fun removeConfigInvalidationListener(listener: (ModelProvider) -> Unit) {
        invalidationListeners.remove(listener)
    }

    fun effectiveBaseUrl(provider: ModelProvider, customBaseUrl: String? = null): String {
        val cleaned = customBaseUrl?.trim()?.trimEnd('/')
        return if (!cleaned.isNullOrBlank()) cleaned else provider.defaultEndpoint
    }

    fun configFingerprint(provider: ModelProvider, apiKey: String, customBaseUrl: String? = null): String {
        return ProviderConnectionState.fingerprintFor(
            providerId = provider.id,
            apiKey = apiKey,
            baseUrl = customBaseUrl?.trim()?.trimEnd('/')?.ifBlank { null }
        )
    }

    /**
     * Records the active configuration fingerprint (SHA-256 only, never plaintext) and
     * fires invalidation listeners if it changed from the previously active fingerprint.
     */
    fun syncProviderConfig(providerId: String, fingerprint: String?) {
        val provider = resolveProvider(providerId) ?: return
        val prev = if (fingerprint.isNullOrBlank()) {
            activeFingerprintByProvider.remove(provider)
        } else {
            activeFingerprintByProvider.put(provider, fingerprint)
        }
        if (prev != fingerprint) {
            invalidationListeners.forEach { it(provider) }
        }
    }

    fun invalidateProviderConfig(providerId: String) {
        val provider = resolveProvider(providerId) ?: return
        activeFingerprintByProvider.remove(provider)
        invalidationListeners.forEach { it(provider) }
    }

    fun lastKnownFingerprint(provider: ModelProvider): String? = activeFingerprintByProvider[provider]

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
        syncProviderConfig(provider.id, configFingerprint(provider, apiKey, customBaseUrl))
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
        syncProviderConfig(provider.id, configFingerprint(provider, apiKey, customBaseUrl))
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
        syncProviderConfig(model.provider.id, configFingerprint(model.provider, apiKey, customBaseUrl))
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
