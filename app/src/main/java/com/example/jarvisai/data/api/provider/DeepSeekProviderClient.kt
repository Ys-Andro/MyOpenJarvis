package com.example.jarvisai.data.api.provider

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderValidationResult
import kotlinx.coroutines.flow.Flow

class DeepSeekProviderClient(
    private val baseUrl: String = ModelProvider.DEEPSEEK.defaultEndpoint
) : AiProviderClient {

    override val provider: ModelProvider = ModelProvider.DEEPSEEK

    override val capabilities = AiProviderCapabilities(
        supportsModelListing = true,
        supportsStreaming = true,
        supportsText = true,
        supportsMultimodal = false,
        requiresApiKey = true,
        supportsCustomBaseUrl = false
    )

    override suspend fun validateApiKey(
        apiKey: String,
        customBaseUrl: String?,
        testModelId: String?
    ): ProviderValidationResult {
        val effectiveBase = customBaseUrl?.takeIf { it.isNotBlank() } ?: baseUrl
        return OpenAiCompatibleSupport.validateViaModelsEndpoint(
            provider = provider,
            baseUrl = effectiveBase,
            apiKey = apiKey,
            testModelId = testModelId
        )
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
