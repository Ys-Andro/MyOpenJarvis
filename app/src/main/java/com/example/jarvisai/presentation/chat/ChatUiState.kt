package com.example.jarvisai.presentation.chat

import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.FreeAlternativeSummary
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelCostTier
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.SelectionProfile

/**
 * UI State for ChatScreen.
 */
data class ChatUiState(
    val sessionId: String? = null,
    val conversation: Conversation? = null,
    val messages: List<Message> = emptyList(),
    val selectedModelId: String = "gemini-3.6-flash",
    val providerApiKeys: Map<String, String> = emptyMap(),
    val customOpenAiEndpoint: String? = null,
    val discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap(),
    val providerModelCaches: Map<ModelProvider, com.example.jarvisai.domain.model.ProviderModelCacheEntry> = emptyMap(),
    val providerCacheStatuses: Map<ModelProvider, com.example.jarvisai.domain.model.ModelCacheStatus> = emptyMap(),
    val decryptionErrorProviders: Map<String, String> = emptyMap(),
    val fallbackEnabled: Boolean = true,
    val fallbackProviderOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
    val freeFirstEnabled: Boolean = true,
    val autoSelectBestFreeModel: Boolean = true,
    val selectionProfile: SelectionProfile = SelectionProfile.AUTO,
    val freeAlternatives: List<FreeAlternativeSummary> = emptyList(),
    val isModelLoaded: Boolean = false,
    val activeExecutionInfo: ModelExecutionInfo? = null,
    val lastExecutionInfo: ModelExecutionInfo? = null,
    val messageExecutionMap: Map<String, ModelExecutionInfo> = emptyMap(),
    val fallbackNoticeBanner: ModelExecutionInfo? = null,
    val inputPrompt: String = "",
    val attachedImageUri: String? = null,
    val attachedImageBase64: String? = null,
    val attachedImageMimeType: String? = null,
    val attachedDocumentTitle: String? = null,
    val attachedDocumentType: String? = null,
    val attachedDocumentContent: String? = null,
    val inferenceStatus: ChatInferenceStatus = ChatInferenceStatus.Idle,
    val isSpeakingTts: Boolean = false,
    val speakingMessageId: String? = null,
    val streamingMessageId: String? = null,
    val tokensPerSecond: Float = 0f,
    val totalDocumentsLearned: Int = 0,
    val totalMemoriesCount: Int = 0,
    val settings: com.example.jarvisai.domain.model.GenerationSettings = com.example.jarvisai.domain.model.GenerationSettings(),
    val userProfile: com.example.jarvisai.domain.model.UserProfile = com.example.jarvisai.domain.model.UserProfile(),
    val pendingActionConfirmation: com.example.jarvisai.data.action.ActionRequest? = null,
    val pendingActionJson: String? = null,
    val showLiveModeDialog: Boolean = false,
    val isLiveModeActive: Boolean = false,
    val liveVoiceState: com.example.jarvisai.domain.voice.LiveVoiceSessionState = com.example.jarvisai.domain.voice.LiveVoiceSessionState(),
    val liveVisualState: com.example.jarvisai.domain.visual.LiveVisualState = com.example.jarvisai.domain.visual.LiveVisualState.Off,
    val errorMessage: String? = null
) {
    val isGenerating: Boolean get() = inferenceStatus is ChatInferenceStatus.Generating

    val isVisualSupportedByCurrentModel: Boolean
        get() = if (freeFirstEnabled && autoSelectBestFreeModel) {
            ModelRegistry.freeModels(SelectionProfile.VISION).any {
                it.supportsImages && isProviderReady(it.provider)
            } || CloudAiModel.findByIdOrNull(selectedModelId, discoveredModelsByProvider)?.supportsImages == true
        } else {
            CloudAiModel.findByIdOrNull(selectedModelId, discoveredModelsByProvider)?.supportsImages == true
        }

    fun hasAnyReadyFreeModel(): Boolean {
        return ModelRegistry.ALL_MODELS.any {
            it.costTier == ModelCostTier.FREE && !it.isDeprecated && isProviderReady(it.provider)
        }
    }

    val isReadyToSend: Boolean
        get() = if (freeFirstEnabled && autoSelectBestFreeModel) {
            hasAnyReadyFreeModel() || isModelLoaded
        } else {
            isModelLoaded
        }

    fun isProviderReady(provider: ModelProvider): Boolean {
        if (decryptionErrorProviders.containsKey(provider.id.lowercase())) {
            return false
        }
        if (provider == ModelProvider.GEMINI) {
            val provKey = providerApiKeys["gemini"]
            val buildKey = if (com.example.BuildConfig.DEBUG) {
                try {
                    com.example.BuildConfig.GEMINI_API_KEY
                } catch (_: Throwable) {
                    ""
                }
            } else {
                ""
            }
            return !provKey.isNullOrBlank() || (buildKey.isNotBlank() && buildKey != "DEFAULT_API_KEY")
        }
        if (provider == ModelProvider.CUSTOM_OPENAI) {
            return !customOpenAiEndpoint.isNullOrBlank()
        }
        val key = providerApiKeys[provider.id.lowercase()]
        return !key.isNullOrBlank()
    }
}

sealed interface ChatInferenceStatus {
    object Idle : ChatInferenceStatus
    data class Generating(val tokensPerSecond: Float = 0f) : ChatInferenceStatus
    data class Error(val message: String) : ChatInferenceStatus
}
