package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import kotlinx.coroutines.flow.Flow

data class AiProviderCapabilities(
    val supportsModelListing: Boolean,
    val supportsStreaming: Boolean,
    val supportsText: Boolean,
    val supportsMultimodal: Boolean,
    val requiresApiKey: Boolean = true,
    val supportsCustomBaseUrl: Boolean = false
)

/**
 * Modular contract for an independent AI provider client.
 * Each provider owns its authentication mechanism, real connection validation,
 * error handling, model discovery, and streaming completion logic.
 */
interface AiProviderClient {
    val provider: ModelProvider
    val capabilities: AiProviderCapabilities

    suspend fun validateApiKey(
        apiKey: String,
        customBaseUrl: String? = null,
        testModelId: String? = null
    ): ProviderValidationResult

    suspend fun fetchAvailableModels(
        apiKey: String,
        customBaseUrl: String? = null
    ): Result<List<String>>

    fun streamCompletion(
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        customBaseUrl: String? = null,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ): Flow<String>

    fun streamCompletionWithMetadata(
        apiKey: String,
        model: CloudAiModel,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        customBaseUrl: String? = null,
        imageBase64: String? = null,
        imageMimeType: String? = null,
        onResolvedModelId: ((String) -> Unit)? = null
    ): Flow<String> = streamCompletion(
        apiKey = apiKey,
        model = model,
        prompt = prompt,
        history = history,
        settings = settings,
        customBaseUrl = customBaseUrl,
        imageBase64 = imageBase64,
        imageMimeType = imageMimeType
    )
}
