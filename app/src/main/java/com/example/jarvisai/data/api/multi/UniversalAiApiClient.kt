package com.example.jarvisai.data.api.multi

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.OpenAiCompatibleSupport
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import kotlinx.coroutines.flow.Flow

/**
 * Facade delegating streaming completions to the independent per-provider clients
 * registered in [AiProviderClientRegistry].
 */
class UniversalAiApiClient(
    private val geminiApiClient: GeminiApiClient,
    private val registry: AiProviderClientRegistry = AiProviderClientRegistry(geminiApiClient)
) {
    companion object {
        fun cleanHistoryContent(content: String): String {
            return OpenAiCompatibleSupport.cleanHistoryContent(content)
        }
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
        return registry.streamCompletion(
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
