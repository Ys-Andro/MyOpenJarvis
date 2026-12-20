package com.example.jarvisai.presentation.chat

import com.example.jarvisai.data.action.ActionRequest
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.visual.LiveVisualState
import com.example.jarvisai.domain.voice.LiveVoiceSessionState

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
    val fallbackEnabled: Boolean = true,
    val fallbackProviderOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
    val isModelLoaded: Boolean = false,
    val activeExecutionInfo: ModelExecutionInfo? = null,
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
    val settings: GenerationSettings = GenerationSettings(),
    val userProfile: UserProfile = UserProfile(),
    val pendingActionConfirmation: ActionRequest? = null,
    val pendingActionJson: String? = null,
    val showLiveModeDialog: Boolean = false,
    val isLiveModeActive: Boolean = false,
    val liveVoiceState: LiveVoiceSessionState = LiveVoiceSessionState(),
    val liveVisualState: LiveVisualState = LiveVisualState.Off,
    val errorMessage: String? = null
) {
    val isGenerating: Boolean get() = inferenceStatus is ChatInferenceStatus.Generating

    val isVisualSupportedByCurrentModel: Boolean
        get() = CloudAiModel.findByIdOrNull(selectedModelId, discoveredModelsByProvider)?.supportsImages == true

    fun isProviderReady(provider: ModelProvider): Boolean =
        ChatProviderStatusHelper.isProviderConfigured(
            provider = provider,
            providerKeys = providerApiKeys,
            customEndpoint = customOpenAiEndpoint
        )
}

sealed interface ChatInferenceStatus {
    object Idle : ChatInferenceStatus
    data class Generating(val tokensPerSecond: Float = 0f) : ChatInferenceStatus
    data class Error(val message: String) : ChatInferenceStatus
}
