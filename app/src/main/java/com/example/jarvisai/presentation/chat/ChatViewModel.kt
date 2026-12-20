package com.example.jarvisai.presentation.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvisai.data.action.ActionExecutionResult
import com.example.jarvisai.data.action.ActionExecutor
import com.example.jarvisai.data.action.ActionParser
import com.example.jarvisai.data.action.ActionRequest
import com.example.jarvisai.data.agent.AgentOrchestrator
import com.example.jarvisai.data.service.JarvisLiveVoiceService
import com.example.jarvisai.data.session.SessionManager
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.InferenceState
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.Role
import com.example.jarvisai.domain.repository.IConversationRepository
import com.example.jarvisai.domain.repository.IDocumentRepository
import com.example.jarvisai.domain.repository.IInferenceRepository
import com.example.jarvisai.domain.repository.IMemoryRepository
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.example.jarvisai.domain.repository.ITtsRepository
import com.example.jarvisai.domain.visual.ILiveVisualContextProvider
import com.example.jarvisai.domain.voice.ILiveVoiceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(
    private val conversationRepository: IConversationRepository,
    private val inferenceRepository: IInferenceRepository,
    private val settingsRepository: ISettingsRepository,
    private val ttsRepository: ITtsRepository,
    private val documentRepository: IDocumentRepository,
    private val memoryRepository: IMemoryRepository,
    val liveVoiceEngine: ILiveVoiceEngine,
    val visualContextProvider: ILiveVisualContextProvider,
    private val agentOrchestrator: AgentOrchestrator,
    private val actionExecutor: ActionExecutor? = null,
    private val sessionManager: SessionManager = SessionManager.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var currentConversationId: String? = null
    private var generationJob: Job? = null
    private var messagesObservationJob: Job? = null

    var liveVisionFrameProvider: (() -> String?)? = null

    init {
        observeInferenceState()
        observeTtsState()
        observeModelAndApiKeys()
        observeSettings()
        observeKnowledgeAndMemories()
        observeVisualContextState()
        initSessionConversation()
        setupLiveVoiceEngine()
        setupActionConfirmationListener()
    }

    private fun setupActionConfirmationListener() {
        ActionParser.onConfirmationRequested = { request, jsonPayload ->
            triggerActionConfirmation(request, jsonPayload)
        }
    }

    private fun observeKnowledgeAndMemories() {
        viewModelScope.launch {
            documentRepository.getAllDocuments().collect { docs ->
                _uiState.update { it.copy(totalDocumentsLearned = docs.size) }
            }
        }
        viewModelScope.launch {
            memoryRepository.getAllMemories().collect { mems ->
                _uiState.update { it.copy(totalMemoriesCount = mems.size) }
            }
        }
    }

    fun onQuickActionClick(actionPrompt: String, isDirectExecution: Boolean = true) {
        _uiState.update { it.copy(inputPrompt = actionPrompt) }
        if (isDirectExecution) {
            sendMessage()
        }
    }

    private fun setupLiveVoiceEngine() {
        liveVoiceEngine.setResponseProvider { query ->
            generateDirectAnswer(query)
        }
        viewModelScope.launch {
            liveVoiceEngine.isLiveModeActive.collect { active ->
                _uiState.update { it.copy(isLiveModeActive = active) }
            }
        }
        viewModelScope.launch {
            liveVoiceEngine.sessionState.collect { voiceState ->
                _uiState.update { it.copy(liveVoiceState = voiceState) }
            }
        }
    }

    fun openLiveMode() {
        _uiState.update { it.copy(showLiveModeDialog = true) }
    }

    fun dismissLiveModeDialog() {
        _uiState.update { it.copy(showLiveModeDialog = false) }
        liveVisionFrameProvider = null
    }

    fun startLiveMode(context: Context) {
        _uiState.update { it.copy(showLiveModeDialog = true) }
        liveVoiceEngine.startLiveMode()
        JarvisLiveVoiceService.start(context)
    }

    private fun observeVisualContextState() {
        viewModelScope.launch {
            visualContextProvider.visualState.collect { vState ->
                _uiState.update { it.copy(liveVisualState = vState) }
            }
        }
    }

    fun toggleVisualContext(onRequestConsent: () -> Unit) {
        if (visualContextProvider.isVisualActive) {
            visualContextProvider.disableVisualContext()
        } else {
            val modelId = _uiState.value.selectedModelId
            val modelSupportsVision = CloudAiModel.findByIdOrNull(modelId, _uiState.value.discoveredModelsByProvider)?.supportsImages == true
            if (!modelSupportsVision) {
                _uiState.update {
                    it.copy(errorMessage = "El modelo actual ($modelId) no admite visión. Selecciona Gemini 3.6 Flash o GPT-4.1 para contexto visual.")
                }
                return
            }
            visualContextProvider.requestVisualContext(onRequestConsent)
        }
    }

    fun disableVisualContext() {
        visualContextProvider.disableVisualContext()
    }

    fun stopLiveMode(context: Context) {
        _uiState.update { it.copy(showLiveModeDialog = false) }
        liveVisionFrameProvider = null
        visualContextProvider.disableVisualContext()
        liveVoiceEngine.stopLiveMode()
        JarvisLiveVoiceService.stop(context)
    }

    fun toggleLiveVoiceMute() {
        liveVoiceEngine.setMuted(!liveVoiceEngine.sessionState.value.isMuted)
    }

    private suspend fun generateDirectAnswer(query: String): String {
        var activeAssistantMsgId: String? = null
        return try {
            val convId = ensureActiveConversationId()

            val userMsg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = Role.USER,
                content = query,
                timestamp = System.currentTimeMillis()
            )
            conversationRepository.insertMessage(userMsg)

            val assistantMsgId = UUID.randomUUID().toString()
            activeAssistantMsgId = assistantMsgId
            conversationRepository.insertMessage(
                Message(
                    id = assistantMsgId,
                    conversationId = convId,
                    role = Role.ASSISTANT,
                    content = "",
                    timestamp = System.currentTimeMillis() + 1
                )
            )

            val settings = settingsRepository.getSettings().first()
            val history = ChatMessageFormatter.buildCleanConversationHistory(
                messages = _uiState.value.messages,
                excludeIds = setOf(userMsg.id, assistantMsgId)
            )

            val currentModelId = _uiState.value.selectedModelId
            val modelSupportsVision = CloudAiModel.findByIdOrNull(
                currentModelId,
                _uiState.value.discoveredModelsByProvider
            )?.supportsImages == true

            val capturedFrame = if (modelSupportsVision) {
                val projectionFrame = if (visualContextProvider.isVisualActive) {
                    visualContextProvider.captureFrameBase64()
                } else null
                projectionFrame ?: liveVisionFrameProvider?.invoke()
            } else null

            val effectivePrompt = when {
                capturedFrame != null ->
                    "[MODO LIVE VISION ACTIVO: El usuario te ha compartido una captura de pantalla en tiempo real de su dispositivo. Analiza cuidadosamente los elementos visuales de la pantalla junto con la consulta del usuario]\n$query"
                visualContextProvider.isVisualActive && modelSupportsVision ->
                    "[Aviso del sistema: La captura de pantalla autorizada no estuvo disponible en esta solicitud. No afirmes haber visto la pantalla; explica brevemente que no se pudo capturar y sugiere volver a intentarlo.]\n$query"
                visualContextProvider.isVisualActive && !modelSupportsVision ->
                    "[Aviso del sistema: El usuario tiene el contexto visual activado para ver su pantalla, pero el modelo activo ($currentModelId) no soporta visión multimodal. Indica brevemente que para responder viendo la pantalla debe cambiar a un modelo compatible con visión como Gemini 3.6 Flash o GPT-4o]\n$query"
                else -> query
            }

            val responseBuilder = StringBuilder()
            val startTime = System.currentTimeMillis()
            var tokenCount = 0

            inferenceRepository.generateCompletionStream(
                prompt = effectivePrompt,
                conversationHistory = history,
                settings = settings,
                imageBase64 = capturedFrame,
                imageMimeType = if (capturedFrame != null) "image/jpeg" else null
            ).collect { chunk ->
                tokenCount++
                responseBuilder.append(chunk)
            }

            val sanitizedResult = ChatMessageFormatter.sanitizeAssistantResponse(responseBuilder.toString())
            val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            val tokPerSec = tokenCount.toFloat() / (elapsedMs.toFloat() / 1000f)

            conversationRepository.updateMessageContent(
                messageId = assistantMsgId,
                content = sanitizedResult,
                tokensPerSec = tokPerSec,
                durationMs = elapsedMs
            )

            sanitizedResult.ifBlank { "Procesado correctamente." }
        } catch (e: Exception) {
            val fallbackMessage = "Disculpa, hubo un inconveniente al procesar la respuesta: ${e.localizedMessage ?: "error de conexión"}. Por favor intenta de nuevo."
            activeAssistantMsgId?.let { msgId ->
                try {
                    conversationRepository.updateMessageContent(msgId, fallbackMessage, 0f, 0L)
                } catch (_: Exception) {}
            }
            fallbackMessage
        }
    }

    private suspend fun ensureActiveConversationId(): String = currentConversationId ?: run {
        val sessionId = sessionManager.getOrCreateSessionId()
        val existing = conversationRepository.getConversationById(sessionId).first()
        if (existing == null) {
            conversationRepository.createConversation(
                title = "Jarvis Session",
                modelId = _uiState.value.selectedModelId,
                customId = sessionId
            )
        }
        currentConversationId = sessionId
        sessionId
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.getSettings().collect { currentSettings ->
                _uiState.update { it.copy(settings = currentSettings) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getUserProfile().collect { profile ->
                _uiState.update { it.copy(userProfile = profile) }
            }
        }
    }

    private fun observeModelAndApiKeys() {
        viewModelScope.launch {
            settingsRepository.getFallbackEnabled().collect { enabled ->
                _uiState.update { it.copy(fallbackEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getFallbackProviderOrder().collect { order ->
                _uiState.update { it.copy(fallbackProviderOrder = order) }
            }
        }
        viewModelScope.launch {
            combine(
                settingsRepository.getSelectedGeminiModel(),
                settingsRepository.getAllProviderApiKeys(),
                settingsRepository.getApiKey(),
                settingsRepository.getCustomOpenAiEndpoint(),
                settingsRepository.getDiscoveredModelsByProvider()
            ) { selectedModelId, providerKeys, generalApiKey, customEndpoint, rawDiscovered ->
                val discoveredTyped = buildMap<ModelProvider, List<String>> {
                    for ((provId, models) in rawDiscovered) {
                        val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                        if (provider != null && models.isNotEmpty()) {
                            put(provider, models)
                        }
                    }
                }
                val modelDef = CloudAiModel.findByIdOrNull(selectedModelId, discoveredTyped)
                val isReady = modelDef != null && ChatProviderStatusHelper.isProviderConfigured(
                    provider = modelDef.provider,
                    providerKeys = providerKeys,
                    generalApiKey = generalApiKey,
                    customEndpoint = customEndpoint
                )
                ModelObservationSnapshot(selectedModelId, providerKeys, customEndpoint, discoveredTyped, isReady)
            }.collect { snap ->
                _uiState.update {
                    it.copy(
                        selectedModelId = snap.selectedModelId,
                        providerApiKeys = snap.providerKeys,
                        customOpenAiEndpoint = snap.customEndpoint,
                        discoveredModelsByProvider = snap.discoveredModels,
                        isModelLoaded = snap.isReady
                    )
                }
            }
        }
    }

    private data class ModelObservationSnapshot(
        val selectedModelId: String,
        val providerKeys: Map<String, String>,
        val customEndpoint: String?,
        val discoveredModels: Map<ModelProvider, List<String>>,
        val isReady: Boolean
    )

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            val modelDef = CloudAiModel.findByIdOrNull(modelId, _uiState.value.discoveredModelsByProvider)
            if (modelDef == null) {
                _uiState.update {
                    it.copy(errorMessage = "El modelo '$modelId' no está registrado en el catálogo.")
                }
                return@launch
            }
            settingsRepository.updateSelectedGeminiModel(modelDef.id)
            val providerKeys = _uiState.value.providerApiKeys
            val genKey = settingsRepository.getApiKey().first()
            val customEndpoint = settingsRepository.getCustomOpenAiEndpoint().first()
            val isReady = ChatProviderStatusHelper.isProviderConfigured(
                provider = modelDef.provider,
                providerKeys = providerKeys,
                generalApiKey = genKey,
                customEndpoint = customEndpoint
            )
            _uiState.update {
                it.copy(
                    selectedModelId = modelDef.id,
                    customOpenAiEndpoint = customEndpoint,
                    isModelLoaded = isReady,
                    errorMessage = if (!isReady) {
                        if (modelDef.provider == ModelProvider.CUSTOM_OPENAI) {
                            "Falta configurar la URL del servidor personalizado en Ajustes."
                        } else {
                            "Falta configurar la clave de ${modelDef.provider.displayName}. Puedes ingresarla en Ajustes."
                        }
                    } else null
                )
            }
        }
    }

    fun attachImage(uriString: String?, base64: String?, mimeType: String?) {
        _uiState.update {
            it.copy(
                attachedImageUri = uriString,
                attachedImageBase64 = base64,
                attachedImageMimeType = mimeType
            )
        }
    }

    fun clearAttachedImage() {
        _uiState.update {
            it.copy(
                attachedImageUri = null,
                attachedImageBase64 = null,
                attachedImageMimeType = null
            )
        }
    }

    fun attachDocument(
        title: String,
        fileType: String,
        content: String,
        uriString: String? = null,
        imageBase64: String? = null
    ) {
        viewModelScope.launch {
            documentRepository.saveDocument(title, fileType, content, uriString)
            _uiState.update {
                it.copy(
                    attachedDocumentTitle = title,
                    attachedDocumentType = fileType,
                    attachedDocumentContent = content,
                    attachedImageBase64 = it.attachedImageBase64 ?: imageBase64,
                    attachedImageMimeType = if (imageBase64 != null && it.attachedImageMimeType == null) "image/jpeg" else it.attachedImageMimeType
                )
            }
        }
    }

    fun removeAttachedDocument() {
        _uiState.update {
            it.copy(
                attachedDocumentTitle = null,
                attachedDocumentType = null,
                attachedDocumentContent = null
            )
        }
    }

    fun getConversationExportText(): String =
        ChatMessageFormatter.formatConversationExport(_uiState.value.conversation, _uiState.value.messages)

    private fun observeInferenceState() {
        viewModelScope.launch {
            inferenceRepository.inferenceState.collect { state ->
                when (state) {
                    is InferenceState.Idle -> _uiState.update {
                        it.copy(
                            inferenceStatus = ChatInferenceStatus.Idle,
                            activeExecutionInfo = null,
                            errorMessage = null
                        )
                    }
                    is InferenceState.Generating -> _uiState.update { current ->
                        val execInfo = state.executionInfo
                        val updatedMap = if (execInfo != null && current.streamingMessageId != null) {
                            current.messageExecutionMap + (current.streamingMessageId to execInfo)
                        } else current.messageExecutionMap
                        current.copy(
                            inferenceStatus = ChatInferenceStatus.Generating(state.tokensPerSecond),
                            tokensPerSecond = state.tokensPerSecond,
                            activeExecutionInfo = execInfo,
                            messageExecutionMap = updatedMap,
                            fallbackNoticeBanner = if (execInfo?.isFallbackUsed == true) execInfo else current.fallbackNoticeBanner
                        )
                    }
                    is InferenceState.Error -> _uiState.update { current ->
                        val execInfo = state.executionInfo
                        val updatedMap = if (execInfo != null && current.streamingMessageId != null) {
                            current.messageExecutionMap + (current.streamingMessageId to execInfo)
                        } else current.messageExecutionMap
                        current.copy(
                            inferenceStatus = ChatInferenceStatus.Error(state.message),
                            activeExecutionInfo = execInfo,
                            messageExecutionMap = updatedMap,
                            errorMessage = state.message
                        )
                    }
                }
            }
        }
    }

    private fun observeTtsState() {
        viewModelScope.launch {
            ttsRepository.isSpeaking.collect { isSpeaking ->
                _uiState.update {
                    it.copy(
                        isSpeakingTts = isSpeaking,
                        speakingMessageId = if (isSpeaking) it.speakingMessageId else null
                    )
                }
            }
        }
    }

    private fun initSessionConversation() {
        viewModelScope.launch {
            val sessionId = sessionManager.getOrCreateSessionId()
            _uiState.update { it.copy(sessionId = sessionId) }
            val existing = conversationRepository.getConversationById(sessionId).first()
            if (existing == null) {
                conversationRepository.createConversation(
                    title = "Jarvis Session",
                    modelId = _uiState.value.selectedModelId,
                    customId = sessionId
                )
            }
            selectConversation(sessionId)
        }
    }

    fun endSession() {
        sessionManager.endSession()
    }

    fun selectConversation(conversationId: String) {
        currentConversationId = conversationId
        messagesObservationJob?.cancel()

        viewModelScope.launch {
            conversationRepository.getConversationById(conversationId).collect { conversation ->
                _uiState.update { it.copy(conversation = conversation) }
            }
        }

        messagesObservationJob = viewModelScope.launch {
            conversationRepository.getMessagesForConversation(conversationId).collect { messages ->
                _uiState.update { it.copy(messages = messages) }
            }
        }
    }

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputPrompt = text) }
    }

    fun sendMessage() {
        val snapshot = _uiState.value
        val rawPrompt = snapshot.inputPrompt.trim()
        val hasDoc = !snapshot.attachedDocumentTitle.isNullOrBlank()
        val hasImage = !snapshot.attachedImageUri.isNullOrBlank() || !snapshot.attachedImageBase64.isNullOrBlank()

        if (rawPrompt.isEmpty() && !hasDoc && !hasImage) return

        val prompt = rawPrompt.ifEmpty {
            when {
                hasDoc -> "Por favor analiza en profundidad este documento adjunto, resume sus puntos principales, conclusiones clave y datos más relevantes."
                hasImage -> "Analiza y describe detalladamente esta imagen."
                else -> ""
            }
        }

        val currentModel = CloudAiModel.findByIdOrNull(snapshot.selectedModelId, snapshot.discoveredModelsByProvider)
        if (currentModel == null) {
            _uiState.update {
                it.copy(errorMessage = "El modelo '${snapshot.selectedModelId}' no está registrado en Jarvis. Selecciona un modelo válido.")
            }
            return
        }
        if (!snapshot.isModelLoaded) {
            _uiState.update {
                it.copy(errorMessage = "Falta configurar las credenciales de ${currentModel.provider.displayName}. Ingrésalas en Ajustes o elige otro modelo configurado.")
            }
            return
        }
        if (hasImage && !currentModel.supportsImages) {
            val hasFallback = snapshot.fallbackEnabled &&
                ChatProviderStatusHelper.hasConfiguredMultimodalFallback(snapshot, currentModel.provider)
            if (!hasFallback) {
                _uiState.update {
                    it.copy(errorMessage = "El modelo ${currentModel.name} solo admite texto y no puede procesar imágenes. Selecciona un modelo multimodal o habilita un respaldo compatible.")
                }
                return
            }
        }

        val conversationId = currentConversationId ?: return
        val effectivePrompt = ChatMessageFormatter.wrapDocumentPrompt(
            prompt = prompt,
            docTitle = snapshot.attachedDocumentTitle,
            docType = snapshot.attachedDocumentType,
            docContent = snapshot.attachedDocumentContent
        )

        _uiState.update {
            it.copy(
                inputPrompt = "",
                attachedImageUri = null,
                attachedImageBase64 = null,
                attachedImageMimeType = null,
                attachedDocumentTitle = null,
                attachedDocumentType = null,
                attachedDocumentContent = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val userMsg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = Role.USER,
                content = if (snapshot.attachedDocumentTitle != null) "📄 [Documento: ${snapshot.attachedDocumentTitle}]\n$prompt" else prompt,
                timestamp = System.currentTimeMillis(),
                imageUri = snapshot.attachedImageUri
            )
            conversationRepository.insertMessage(userMsg)

            val currentConv = _uiState.value.conversation
            if (currentConv != null && currentConv.messageCount == 0) {
                val autoTitle = if (prompt.length > 28) prompt.take(28) + "..." else prompt
                conversationRepository.updateConversationTitle(conversationId, autoTitle)
            }

            val assistantMsgId = UUID.randomUUID().toString()
            conversationRepository.insertMessage(
                Message(
                    id = assistantMsgId,
                    conversationId = conversationId,
                    role = Role.ASSISTANT,
                    content = "",
                    timestamp = System.currentTimeMillis() + 1,
                    isStreaming = true
                )
            )
            _uiState.update { it.copy(streamingMessageId = assistantMsgId) }

            val settings = settingsRepository.getSettings().first()
            val history = ChatMessageFormatter.buildCleanConversationHistory(
                messages = _uiState.value.messages,
                excludeIds = setOf(userMsg.id, assistantMsgId)
            )

            if (ChatActionCoordinator.shouldUseAgent(effectivePrompt)) {
                executeAgentGoal(assistantMsgId, effectivePrompt, history, settings, snapshot.attachedImageBase64, snapshot.attachedImageMimeType)
            } else {
                executeInferenceStream(assistantMsgId, effectivePrompt, history, settings, snapshot.attachedImageBase64, snapshot.attachedImageMimeType)
            }
        }
    }

    private fun executeAgentGoal(
        assistantMsgId: String,
        goal: String,
        history: List<Message>,
        settings: GenerationSettings,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            try {
                val startTime = System.currentTimeMillis()
                val result = agentOrchestrator.runGoal(
                    goal = goal,
                    conversationId = currentConversationId,
                    conversationHistory = history,
                    imageBase64 = imageBase64,
                    imageMimeType = imageMimeType
                )
                val sanitized = ChatMessageFormatter.sanitizeAssistantResponse(result)
                conversationRepository.updateMessageContent(assistantMsgId, sanitized, 0f, System.currentTimeMillis() - startTime)
                _uiState.update { it.copy(streamingMessageId = null, tokensPerSecond = 0f) }
                checkAndTriggerPendingAction(result)
                if (settings.autoTts && sanitized.isNotBlank()) speakText(sanitized)
            } catch (e: Exception) {
                val message = "No pude completar la tarea agéntica: ${e.message ?: "error desconocido"}"
                conversationRepository.updateMessageContent(assistantMsgId, message, 0f, 0L)
                _uiState.update { it.copy(streamingMessageId = null, errorMessage = message, inferenceStatus = ChatInferenceStatus.Error(message)) }
            }
        }
    }

    private fun executeInferenceStream(
        assistantMsgId: String,
        prompt: String,
        history: List<Message>,
        settings: GenerationSettings,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val responseBuilder = StringBuilder()
            val startTime = System.currentTimeMillis()
            var tokenCount = 0
            var lastPersistTime = 0L
            val spokenSentences = mutableSetOf<String>()
            var sentenceBuffer = StringBuilder()

            try {
                inferenceRepository.generateCompletionStream(
                    prompt = prompt,
                    conversationHistory = history,
                    settings = settings,
                    imageBase64 = imageBase64,
                    imageMimeType = imageMimeType
                )
                    .catch { error ->
                        _uiState.update {
                            it.copy(errorMessage = error.message, streamingMessageId = null)
                        }
                    }
                    .collect { tokenPiece ->
                        tokenCount++
                        responseBuilder.append(tokenPiece)
                        sentenceBuffer.append(tokenPiece)

                        val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                        val tokPerSec = tokenCount.toFloat() / (elapsedMs.toFloat() / 1000f)
                        val currentText = responseBuilder.toString()

                        _uiState.update { state ->
                            val updated = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) msg.copy(content = currentText, tokensPerSecond = tokPerSec) else msg
                            }
                            state.copy(messages = updated, tokensPerSecond = tokPerSec)
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastPersistTime >= 150) {
                            lastPersistTime = now
                            conversationRepository.updateMessageContent(assistantMsgId, currentText, tokPerSec, elapsedMs)
                        }

                        if (settings.autoTts) {
                            sentenceBuffer = streamTtsSentences(sentenceBuffer, spokenSentences, settings)
                        }
                    }
            } finally {
                val finalElapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                val finalTokPerSec = tokenCount.toFloat() / (finalElapsedMs.toFloat() / 1000f)
                val rawFinalResponse = responseBuilder.toString()
                val finalResponse = ChatMessageFormatter.sanitizeAssistantResponse(rawFinalResponse)

                conversationRepository.updateMessageContent(
                    messageId = assistantMsgId,
                    content = finalResponse.ifBlank { rawFinalResponse },
                    tokensPerSec = finalTokPerSec,
                    durationMs = finalElapsedMs
                )

                _uiState.update { it.copy(streamingMessageId = null, tokensPerSecond = finalTokPerSec) }
                checkAndTriggerPendingAction(rawFinalResponse)

                if (settings.autoTts && spokenSentences.isEmpty() && finalResponse.isNotBlank()) {
                    speakText(finalResponse)
                }
            }
        }
    }

    private suspend fun streamTtsSentences(
        buffer: StringBuilder,
        spokenSentences: MutableSet<String>,
        settings: GenerationSettings
    ): StringBuilder {
        val bufferText = buffer.toString()
        val sentenceMatch = Regex("([^.!?\\n]+[.!?\\n])").findAll(bufferText).toList()
        for (m in sentenceMatch) {
            val s = m.value.trim()
            if (s.length > 3 && spokenSentences.add(s) && !s.startsWith("[JARVIS_ACTION")) {
                val cleanSentence = ChatMessageFormatter.sanitizeAssistantResponse(s)
                if (cleanSentence.isNotBlank()) {
                    ttsRepository.speak(
                        text = cleanSentence,
                        pitch = settings.ttsPitch,
                        speed = settings.ttsSpeed,
                        queueMode = 1
                    )
                }
            }
        }
        val lastIdx = bufferText.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'))
        return when {
            lastIdx != -1 && lastIdx < bufferText.length - 1 -> StringBuilder(bufferText.substring(lastIdx + 1))
            lastIdx != -1 -> StringBuilder()
            else -> buffer
        }
    }

    fun triggerActionConfirmation(request: ActionRequest, jsonPayload: String? = null) {
        _uiState.update {
            it.copy(pendingActionConfirmation = request, pendingActionJson = jsonPayload)
        }
    }

    fun confirmPendingAction() {
        val request = _uiState.value.pendingActionConfirmation ?: return
        val jsonPayload = _uiState.value.pendingActionJson
        val conversationId = currentConversationId
        _uiState.update { it.copy(pendingActionConfirmation = null, pendingActionJson = null) }

        viewModelScope.launch {
            val executor = actionExecutor
            val result = if (executor != null) {
                if (!jsonPayload.isNullOrBlank()) executor.executeActionJson(jsonPayload, skipConfirmation = true)
                else executor.executeConfirmed(request)
            } else {
                ActionExecutionResult.Error("Ejecutor de acciones no disponible.")
            }

            if (conversationId != null) {
                conversationRepository.insertMessage(
                    Message(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        role = Role.ASSISTANT,
                        content = ChatActionCoordinator.formatExecutionResult(request.action, result),
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun cancelPendingAction() {
        val request = _uiState.value.pendingActionConfirmation
        val conversationId = currentConversationId
        _uiState.update { it.copy(pendingActionConfirmation = null, pendingActionJson = null) }
        if (request != null && conversationId != null) {
            viewModelScope.launch {
                conversationRepository.insertMessage(
                    Message(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        role = Role.ASSISTANT,
                        content = "🚫 Acción ${request.action} cancelada por el usuario. No se ha ejecutado ninguna operación.",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun checkAndTriggerPendingAction(text: String) {
        if (_uiState.value.pendingActionConfirmation != null) return
        val detected = ChatActionCoordinator.detectActionRequiringConfirmation(text) ?: return
        triggerActionConfirmation(detected.first, detected.second)
    }

    fun stopGeneration() {
        viewModelScope.launch {
            generationJob?.cancel()
            inferenceRepository.stopGeneration()
            _uiState.update { it.copy(streamingMessageId = null) }
        }
    }

    fun sendMessageDirect(promptText: String, onResponseComplete: (String) -> Unit = {}) {
        val prompt = promptText.trim()
        if (prompt.isEmpty()) return

        val currentModel = CloudAiModel.findByIdOrNull(_uiState.value.selectedModelId, _uiState.value.discoveredModelsByProvider)
        if (currentModel == null) {
            _uiState.update { it.copy(errorMessage = "El modelo '${_uiState.value.selectedModelId}' no está registrado.") }
            return
        }
        if (!_uiState.value.isModelLoaded) {
            _uiState.update { it.copy(errorMessage = "Falta la API Key de ${currentModel.provider.displayName}.") }
            return
        }

        val conversationId = currentConversationId ?: return

        viewModelScope.launch {
            val userMsg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = Role.USER,
                content = prompt,
                timestamp = System.currentTimeMillis()
            )
            conversationRepository.insertMessage(userMsg)

            val assistantMsgId = UUID.randomUUID().toString()
            conversationRepository.insertMessage(
                Message(
                    id = assistantMsgId,
                    conversationId = conversationId,
                    role = Role.ASSISTANT,
                    content = "",
                    timestamp = System.currentTimeMillis() + 1,
                    isStreaming = true
                )
            )
            _uiState.update { it.copy(streamingMessageId = assistantMsgId) }

            val settings = settingsRepository.getSettings().first()
            val history = ChatMessageFormatter.buildCleanConversationHistory(
                messages = _uiState.value.messages,
                excludeIds = setOf(userMsg.id, assistantMsgId)
            )

            generationJob?.cancel()
            generationJob = viewModelScope.launch {
                val responseBuilder = StringBuilder()
                val startTime = System.currentTimeMillis()
                var tokenCount = 0

                inferenceRepository.generateCompletionStream(prompt, history, settings)
                    .catch { error ->
                        _uiState.update { it.copy(errorMessage = error.message, streamingMessageId = null) }
                    }
                    .collect { tokenPiece ->
                        tokenCount++
                        responseBuilder.append(tokenPiece)
                        val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                        val tokPerSec = tokenCount.toFloat() / (elapsedMs.toFloat() / 1000f)
                        conversationRepository.updateMessageContent(assistantMsgId, responseBuilder.toString(), tokPerSec, elapsedMs)
                    }

                _uiState.update { it.copy(streamingMessageId = null) }
                val finalResponse = responseBuilder.toString()
                speakText(finalResponse)
                onResponseComplete(finalResponse)
            }
        }
    }

    fun speakText(text: String) {
        viewModelScope.launch {
            val settings = settingsRepository.getSettings().first()
            ttsRepository.speak(text = text, pitch = settings.ttsPitch, speed = settings.ttsSpeed)
        }
    }

    fun stopTts() {
        viewModelScope.launch { ttsRepository.stop() }
    }

    fun updateVoiceSettings(pitch: Float, speed: Float, voiceName: String) {
        viewModelScope.launch {
            val current = settingsRepository.getSettings().first()
            settingsRepository.updateSettings(current.copy(ttsPitch = pitch, ttsSpeed = speed, androidVoiceName = voiceName))
        }
    }

    fun testLiveVoice(pitch: Float, speed: Float, voiceName: String) {
        viewModelScope.launch {
            val userProfile = settingsRepository.getUserProfile().first()
            val textToSpeak = if (userProfile.preferredCallSign.isNotBlank()) {
                "Hola ${userProfile.preferredCallSign}, soy Jarvis. Tu sistema de inteligencia artificial en tiempo real."
            } else {
                "Hola, soy Jarvis. Tu sistema de inteligencia artificial en tiempo real."
            }
            ttsRepository.speak(text = textToSpeak, pitch = pitch, speed = speed)
        }
    }

    fun dismissFallbackNotice() {
        _uiState.update { it.copy(fallbackNoticeBanner = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        if (!liveVoiceEngine.isLiveModeActive.value) {
            sessionManager.endSession()
            liveVoiceEngine.release()
            viewModelScope.launch { ttsRepository.stop() }
        }
        ActionParser.onConfirmationRequested = null
        generationJob?.cancel()
    }
}
