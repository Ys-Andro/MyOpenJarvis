package com.example.jarvisai.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.multi.UniversalAiApiClient
import com.example.jarvisai.data.ai.CostGuard
import com.example.jarvisai.data.ai.InferenceErrorMapper
import com.example.jarvisai.data.ai.ModelRouter
import com.example.jarvisai.data.ai.prompt.JarvisPromptBuilder
import com.example.jarvisai.data.ai.prompt.PromptRequestContext
import com.example.jarvisai.data.ai.prompt.ToolCapabilityDetector
import com.example.jarvisai.data.agent.AgentContextManager
import com.example.jarvisai.data.util.DeviceController
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.CostGuardDecision
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.InferenceState
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.RoutingStep
import com.example.jarvisai.domain.repository.IInferenceRepository
import com.example.jarvisai.domain.repository.IMemoryRepository
import com.example.jarvisai.domain.repository.IDocumentRepository
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Pure Cloud-based Multi-Model AI Inference Repository.
 * Uses deterministic 9-step [ModelRouter] planning so every request executes
 * strictly on the requested compatible model and reports any controlled fallback transparently.
 */
class GeminiInferenceRepository(
    private val context: Context,
    private val geminiApiClient: GeminiApiClient,
    private val universalApiClient: UniversalAiApiClient,
    private val settingsRepository: ISettingsRepository,
    private val memoryRepository: IMemoryRepository,
    private val documentRepository: IDocumentRepository,
    private val conversationRepository: com.example.jarvisai.domain.repository.IConversationRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val providerClientRegistry: AiProviderClientRegistry? = null,
    private val modelRouterOverride: ModelRouter? = null,
    private val networkOnlineCheckOverride: (() -> Boolean)? = null,
    private val promptBuilder: JarvisPromptBuilder = JarvisPromptBuilder()
) : IInferenceRepository {

    companion object {
        private const val TAG = "UniversalInferenceRepo"
        const val DEFAULT_MODEL = "gemini-3.6-flash"
    }

    private val _inferenceState = MutableStateFlow<InferenceState>(InferenceState.Idle)
    override val inferenceState: Flow<InferenceState> = _inferenceState.asStateFlow()

    private var currentStreamJob: Job? = null

    private val modelRouter: ModelRouter by lazy {
        modelRouterOverride ?: ModelRouter(
            settingsRepository = settingsRepository,
            providerCapabilitiesLookup = { provider ->
                (providerClientRegistry ?: AiProviderClientRegistry(geminiApiClient)).capabilitiesFor(provider)
            },
            debugGeminiApiKeyProvider = {
                if (BuildConfig.DEBUG) {
                    try {
                        val k = BuildConfig.GEMINI_API_KEY
                        if (k.isNotBlank() && k != "DEFAULT_API_KEY") k.trim() else ""
                    } catch (_: Throwable) {
                        ""
                    }
                } else {
                    ""
                }
            }
        )
    }

    private val contextManager by lazy {
        AgentContextManager(conversationRepository, memoryRepository, documentRepository)
    }

    private val networkMonitor by lazy {
        com.example.jarvisai.data.util.NetworkMonitor(context)
    }

    private fun isNetworkOnline(): Boolean = networkOnlineCheckOverride?.invoke() ?: networkMonitor.isCurrentlyOnline

    /**
     * Resolves the active API key for the given provider:
     * 1. Provider-specific key in App Settings (saved encrypted with SecureSecretStore)
     * 2. For GEMINI: fallback to general getApiKey() (saved encrypted with SecureSecretStore)
     * In release builds, BuildConfig.GEMINI_API_KEY is NOT used; only user keys via SecureSecretStore are accepted.
     * BuildConfig.GEMINI_API_KEY is left strictly for debug.
     */
    suspend fun resolveApiKeyForProvider(provider: ModelProvider): String {
        val providerKey = settingsRepository.getProviderApiKey(provider.id).first()
        if (!providerKey.isNullOrBlank()) {
            return providerKey.trim()
        }

        if (provider == ModelProvider.GEMINI) {
            val generalKey = settingsRepository.getApiKey().first()
            if (!generalKey.isNullOrBlank() && generalKey != "DEFAULT_API_KEY") {
                return generalKey.trim()
            }
            if (BuildConfig.DEBUG) {
                return try {
                    val buildConfigKey = BuildConfig.GEMINI_API_KEY
                    if (buildConfigKey.isNotBlank() && buildConfigKey != "DEFAULT_API_KEY") {
                        buildConfigKey.trim()
                    } else {
                        ""
                    }
                } catch (_: Throwable) {
                    ""
                }
            } else {
                return ""
            }
        }

        return ""
    }

    override fun generateCompletionStream(
        prompt: String,
        conversationHistory: List<Message>,
        settings: GenerationSettings,
        imageBase64: String?,
        imageMimeType: String?
    ): Flow<String> = flow {
        currentStreamJob = currentCoroutineContext()[Job]
        if (_inferenceState.value is InferenceState.Error) {
            _inferenceState.value = InferenceState.Idle
        }
        var latestExecutionInfo: ModelExecutionInfo? = null

        val selectedModelId = settingsRepository.getSelectedGeminiModel().first()
        val hasImage = !imageBase64.isNullOrBlank()

        val hasAttachedDocument = prompt.contains("[DOCUMENTO ADJUNTO:")
        val estimatedPromptChars = prompt.length + conversationHistory.sumOf { it.content.length }

        // Steps 1-4: Identify model, enforce FREE-FIRST CostGuard, verify credentials & modalities
        val plan = modelRouter.plan(
            RoutingRequest(
                requestedModelId = selectedModelId,
                prompt = prompt,
                modalities = ModalityRequirement(
                    requiresText = true,
                    requiresImages = hasImage
                ),
                estimatedPromptChars = estimatedPromptChars,
                hasAttachedDocument = hasAttachedDocument
            )
        )

        if (plan is RoutingPlan.Rejected) {
            val errInfo = plan.resolvedModel?.let { resolved ->
                ModelExecutionInfo(
                    requestedModelId = plan.requestedModelId,
                    requestedModelName = resolved.name,
                    actualModelId = resolved.id,
                    actualModelName = resolved.name,
                    actualProvider = resolved.provider,
                    isFallbackUsed = false,
                    fallbackReason = plan.userMessage,
                    currentStep = plan.failedStep,
                    costTier = resolved.costTier,
                    freeFirstActive = plan.freeFirstEnforced,
                    selectionProfile = plan.effectiveProfile,
                    capabilityScore = resolved.capabilityScores.scoreFor(plan.effectiveProfile)
                )
            }
            _inferenceState.value = InferenceState.Error(plan.userMessage, errInfo)
            emit(plan.userMessage)
            return@flow
        }

        val readyPlan = plan as RoutingPlan.Ready
        val primaryModel = readyPlan.requestedModel
        val isLocalQwen = primaryModel.id == "local-qwen-hf"

        if (!isLocalQwen && !isNetworkOnline()) {
            val noConnectionMsg = "No hay conexión a internet. Revisa tu conexión Wi-Fi o datos móviles para conversar con el asistente."
            _inferenceState.value = InferenceState.Error(noConnectionMsg)
            emit(noConnectionMsg)
            return@flow
        }

        // Separate recent conversation history cleanly from persistent memory (Module D)
        val cleanHistory = conversationHistory.filter { it.content.isNotBlank() }
        val maxRecentTurns = 12
        val boundedHistory = cleanHistory.takeLast(maxRecentTurns)
        val earlierTurns = if (cleanHistory.size > maxRecentTurns) {
            cleanHistory.dropLast(maxRecentTurns).takeLast(6)
        } else {
            emptyList()
        }
        val earlierContextSummary = if (earlierTurns.isNotEmpty()) {
            earlierTurns.joinToString("\n") { msg ->
                val speaker = if (msg.role == com.example.jarvisai.domain.model.Role.USER) "Usuario" else "Jarvis"
                "- $speaker: ${msg.content.replace(Regex("\\s+"), " ").take(180)}"
            }
        } else {
            ""
        }

        // Decouple persistent memory retrieval from document existence
        val isPureGreeting = ToolCapabilityDetector.isPureGreetingOrFiller(prompt)
        val explicitMemoryRecall = ToolCapabilityDetector.isExplicitMemoryRecall(prompt)
        val docs = documentRepository.getAllDocuments().first()
        val memories = memoryRepository.getAllMemories().first()

        val shouldRetrieveMemories = memories.isNotEmpty() && (!isPureGreeting || explicitMemoryRecall)
        val shouldRetrieveDocs = docs.isNotEmpty() && (!isPureGreeting || explicitMemoryRecall)

        val agentContext = if (shouldRetrieveMemories || shouldRetrieveDocs) {
            contextManager.build(
                goal = prompt,
                suppliedHistory = boundedHistory,
                allowMemoryRetrieval = shouldRetrieveMemories,
                allowDocumentRetrieval = shouldRetrieveDocs,
                allowRecencyFallbackForMemories = explicitMemoryRecall
            )
        } else {
            com.example.jarvisai.data.agent.AgentContextSnapshot(
                goal = prompt,
                conversation = boundedHistory,
                relevantKnowledge = "",
                observations = emptyList(),
                taskState = emptyList()
            )
        }

        val agentId = settingsRepository.getSelectedAgentId().first()
        val selectedAgent = com.example.jarvisai.domain.model.Agent.findById(agentId)
        val userProfile = settingsRepository.getUserProfile().first()

        // Step 5: Assemble modular prompt (A. Identidad, B. Comportamiento + user prompt, C. Perfil, D. Memoria, E. Contexto dinámico, F. Herramientas solo si se necesitan)
        val assembledPrompt = promptBuilder.build(
            PromptRequestContext(
                userPrompt = prompt,
                settings = settings,
                userProfile = userProfile,
                selectedAgent = selectedAgent,
                memoryBlock = agentContext.memoryBlock,
                documentsBlock = agentContext.documentsBlock,
                conversationHistory = boundedHistory,
                earlierContextSummary = earlierContextSummary,
                hasImage = hasImage,
                hasAttachedDocument = prompt.contains("[DOCUMENTO ADJUNTO:"),
                isLiveVisionActive = prompt.contains("[MODO LIVE VISION ACTIVO:")
            )
        )

        val effectiveSettings = settings.copy(
            systemPrompt = assembledPrompt.render(),
            maxTokens = if (isLocalQwen) minOf(settings.maxTokens, 512) else settings.maxTokens,
            temperature = if (isLocalQwen) 0.45f else settings.temperature
        )

        val startTime = System.currentTimeMillis()
        var generatedTokens = 0
        val accumulatedText = StringBuilder()
        var emittedAnyContent = false
        var lastFailure: Throwable? = null
        var runtimeFailureReason: String? = null

        val actionExecutor = com.example.jarvisai.data.action.ActionExecutor(context, memoryRepository)
        val actionParser = com.example.jarvisai.data.action.ActionParser()
        val executedActionBlocks = mutableSetOf<String>()
        var actionExecutionCount = 0
        val actionRegex = Regex("\\[JARVIS_ACTION:\\s*(\\{[\\s\\S]*?\\})\\]")

        val hasExternalContent = assembledPrompt.hasExternalContent || agentContext.hasExternalContent

        val firstCandidate = readyPlan.candidates.first()
        latestExecutionInfo = ModelExecutionInfo(
            requestedModelId = primaryModel.id,
            requestedModelName = primaryModel.name,
            actualModelId = firstCandidate.model.id,
            actualModelName = firstCandidate.model.name,
            actualProvider = firstCandidate.model.provider,
            isFallbackUsed = firstCandidate.isFallback,
            fallbackReason = firstCandidate.fallbackReason,
            currentStep = RoutingStep.BUILD_REQUEST,
            costTier = firstCandidate.model.costTier,
            freeFirstActive = readyPlan.freeFirstEnforced,
            selectionProfile = readyPlan.effectiveProfile,
            capabilityScore = firstCandidate.model.capabilityScores.scoreFor(readyPlan.effectiveProfile)
        )
        _inferenceState.value = InferenceState.Generating(
            partialText = "",
            tokensPerSecond = 0f,
            executionInfo = latestExecutionInfo
        )

        for (candidate in readyPlan.candidates) {
            val candidateModel = candidate.model
            val candidateIsLocal = candidateModel.id == "local-qwen-hf"
            if (!candidateIsLocal && !isNetworkOnline()) continue

            // Hard second-line CostGuard defense immediately prior to any HTTP dispatch
            val guardDecision = CostGuard.evaluate(candidateModel, freeFirstEnabled = readyPlan.freeFirstEnforced)
            if (guardDecision is CostGuardDecision.Blocked) {
                lastFailure = IllegalStateException(guardDecision.reason)
                runtimeFailureReason = guardDecision.reason
                continue
            }

            val apiKey = resolveApiKeyForProvider(candidateModel.provider)
            val customBaseUrl = if (candidateModel.provider == ModelProvider.CUSTOM_OPENAI && !candidateIsLocal) {
                settingsRepository.getCustomOpenAiEndpoint().first()
            } else null

            val hasProviderCredentials = when {
                candidateIsLocal -> true
                candidateModel.provider == ModelProvider.CUSTOM_OPENAI -> !customBaseUrl.isNullOrBlank()
                else -> apiKey.isNotBlank()
            }
            if (!hasProviderCredentials) continue

            // Double-check modality safety before building HTTP request
            if (hasImage && !candidateModel.supportsImages) {
                continue
            }

            val resolvedFallbackReason = if (candidate.isFallback) {
                runtimeFailureReason ?: candidate.fallbackReason
            } else null

            val reportedRouterModelId = java.util.concurrent.atomic.AtomicReference<String?>(null)
            var candidateExecInfo = ModelExecutionInfo(
                requestedModelId = primaryModel.id,
                requestedModelName = primaryModel.name,
                actualModelId = candidateModel.id,
                actualModelName = candidateModel.name,
                actualProvider = candidateModel.provider,
                isFallbackUsed = candidate.isFallback,
                fallbackReason = resolvedFallbackReason,
                currentStep = RoutingStep.EXECUTE_REQUEST,
                costTier = candidateModel.costTier,
                freeFirstActive = readyPlan.freeFirstEnforced,
                selectionProfile = readyPlan.effectiveProfile,
                resolvedRouterModelId = null,
                capabilityScore = candidateModel.capabilityScores.scoreFor(readyPlan.effectiveProfile)
            )
            latestExecutionInfo = candidateExecInfo
            _inferenceState.value = InferenceState.Generating(
                partialText = accumulatedText.toString(),
                tokensPerSecond = 0f,
                executionInfo = candidateExecInfo
            )

            val candidateStartTime = System.currentTimeMillis()
            try {
                modelRouter.recordRequestAttempt(candidateModel.provider)

                // Step 6: Execute request on the candidate model with candidate-scoped first-token timeout
                val completionFlow = universalApiClient.streamCompletion(
                    apiKey = apiKey,
                    model = candidateModel,
                    prompt = prompt,
                    history = boundedHistory,
                    settings = effectiveSettings.copy(
                        maxTokens = if (candidateIsLocal) minOf(effectiveSettings.maxTokens, 512) else effectiveSettings.maxTokens,
                        temperature = if (candidateIsLocal) 0.45f else effectiveSettings.temperature
                    ),
                    customBaseUrl = customBaseUrl,
                    imageBase64 = imageBase64,
                    imageMimeType = imageMimeType,
                    onResolvedModelId = { actualRouterModel ->
                        if (actualRouterModel.isNotBlank() && !actualRouterModel.equals("null", ignoreCase = true)) {
                            reportedRouterModelId.set(actualRouterModel)
                        }
                    }
                )

                var receivedFirstToken = false
                coroutineScope {
                    val chunkChannel = Channel<String>(Channel.BUFFERED)
                    val collectorJob = launch {
                        try {
                            completionFlow.collect { chunk ->
                                chunkChannel.send(chunk)
                            }
                            chunkChannel.close()
                        } catch (t: Throwable) {
                            chunkChannel.close(t)
                        }
                    }
                    val timeoutJob = launch {
                        delay(8000L)
                        if (!receivedFirstToken) {
                            collectorJob.cancel(
                                CancellationException("Tiempo de espera agotado para ${candidateModel.name}")
                            )
                        }
                    }

                    try {
                        for (tokenChunk in chunkChannel) {
                            val currentRouterModel = reportedRouterModelId.get()
                            if (!receivedFirstToken) {
                                receivedFirstToken = true
                                timeoutJob.cancel()
                                val firstTokenLatencyMs = (System.currentTimeMillis() - candidateStartTime).coerceAtLeast(1L)
                                modelRouter.recordProviderSuccess(candidateModel.provider)
                                modelRouter.recordProviderLatency(candidateModel.provider, firstTokenLatencyMs)
                                candidateExecInfo = candidateExecInfo.copy(
                                    currentStep = RoutingStep.PROCESS_RESPONSE,
                                    resolvedRouterModelId = currentRouterModel
                                )
                                latestExecutionInfo = candidateExecInfo
                            } else if (currentRouterModel != null && candidateExecInfo.resolvedRouterModelId != currentRouterModel) {
                                candidateExecInfo = candidateExecInfo.copy(resolvedRouterModelId = currentRouterModel)
                                latestExecutionInfo = candidateExecInfo
                            }
                            if (tokenChunk.isNotEmpty()) emittedAnyContent = true
                            generatedTokens++
                            accumulatedText.append(tokenChunk)

                            val elapsedSec = (System.currentTimeMillis() - startTime).coerceAtLeast(1L) / 1000.0f
                            val tokPerSec = if (elapsedSec > 0f) generatedTokens / elapsedSec else 0f
                            _inferenceState.value = InferenceState.Generating(
                                partialText = accumulatedText.toString(),
                                tokensPerSecond = tokPerSec,
                                executionInfo = candidateExecInfo
                            )
                            emit(tokenChunk)

                            // Incremental early execution of [JARVIS_ACTION] blocks
                            val currentText = accumulatedText.toString()
                            if (actionExecutionCount < 3 && currentText.contains("[JARVIS_ACTION:")) {
                                val matches = actionRegex.findAll(currentText).toList()
                                for (match in matches) {
                                    if (actionExecutionCount >= 3) break
                                    val fullBlock = match.value
                                    if (executedActionBlocks.contains(fullBlock)) continue

                                    val blockStart = match.range.first
                                    val untrustedStart = currentText.lastIndexOf("<untrusted_content>", blockStart)
                                    val untrustedEnd = currentText.lastIndexOf("</untrusted_content>", blockStart)
                                    val isInsideUntrusted = untrustedStart != -1 && (untrustedEnd == -1 || untrustedEnd < untrustedStart)

                                    if (isInsideUntrusted) continue

                                    executedActionBlocks.add(fullBlock)
                                    actionExecutionCount++

                                    val jsonPayload = match.groupValues[1]
                                    val actionName = try {
                                        JSONObject(jsonPayload).optString("action", "").uppercase()
                                    } catch (_: Exception) { "" }

                                    if (actionParser.isActionRelevantToPrompt(actionName, jsonPayload, prompt)) {
                                        val execResult = actionExecutor.executeActionJson(
                                            jsonString = jsonPayload,
                                            skipConfirmation = false,
                                            hasExternalContent = hasExternalContent
                                        )
                                        when (execResult) {
                                            is com.example.jarvisai.data.action.ActionExecutionResult.Success -> {
                                                emit("\n\n✓ ${execResult.message}")
                                            }
                                            is com.example.jarvisai.data.action.ActionExecutionResult.Error -> {
                                                emit("\n\n⚠️ ${execResult.reason}")
                                            }
                                            is com.example.jarvisai.data.action.ActionExecutionResult.Denied -> {
                                                emit("\n\n🚫 Acción denegada: ${execResult.reason}")
                                            }
                                            is com.example.jarvisai.data.action.ActionExecutionResult.RequiresConfirmation -> {
                                                emit("\n\n🔒 Requiere confirmación: ${execResult.prompt}")
                                                com.example.jarvisai.data.action.ActionParser.onConfirmationRequested?.invoke(
                                                    execResult.action, jsonPayload
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        timeoutJob.cancel()
                        collectorJob.cancel()
                    }
                }

                lastFailure = null
                break
            } catch (t: Throwable) {
                // Propagate explicit user/downstream cancellation immediately
                currentCoroutineContext().ensureActive()

                lastFailure = t
                val msgLower = t.message.orEmpty().lowercase()
                when {
                    msgLower.contains("404") ||
                        msgLower.contains("decommissioned") ||
                        msgLower.contains("retirado") ||
                        msgLower.contains("not found") ||
                        msgLower.contains("no está disponible") -> {
                        modelRouter.recordModelUnavailable(candidateModel.id)
                    }
                    msgLower.contains("429") ||
                        msgLower.contains("rate limit") ||
                        msgLower.contains("límite") ||
                        msgLower.contains("quota") ||
                        msgLower.contains("cuota") -> {
                        modelRouter.recordProviderRateLimit(candidateModel.provider, t.message)
                    }
                    else -> {
                        modelRouter.recordProviderFailure(candidateModel.provider, t.message)
                    }
                }

                if (emittedAnyContent) throw t
                val shortCause = t.message?.take(90) ?: "error de conexión"
                runtimeFailureReason = "Fallo en ${candidateModel.name}: $shortCause"
                _inferenceState.value = InferenceState.Generating(
                    partialText = "",
                    tokensPerSecond = 0f,
                    executionInfo = candidateExecInfo.copy(currentStep = RoutingStep.HANDLE_ERROR)
                )
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Model ${candidateModel.id} failed before output; trying next candidate: ${t.message}")
                }
            }
        }

        if (lastFailure != null && accumulatedText.isEmpty()) throw lastFailure

        val finalResponse = accumulatedText.toString()
            .trim()
            .replace(Regex("^(?i:null\\s*)+"), "")
            .trim()

        if (actionExecutionCount < 3 && finalResponse.contains("[JARVIS_ACTION:")) {
            val remainingMatches = actionRegex.findAll(finalResponse).toList()
            for (match in remainingMatches) {
                if (actionExecutionCount >= 3) break
                val fullBlock = match.value
                if (executedActionBlocks.contains(fullBlock)) continue
                executedActionBlocks.add(fullBlock)
                actionExecutionCount++
                val jsonPayload = match.groupValues[1]
                val actionName = try { JSONObject(jsonPayload).optString("action", "").uppercase() } catch (_: Exception) { "" }
                if (actionParser.isActionRelevantToPrompt(actionName, jsonPayload, prompt)) {
                    val execResult = actionExecutor.executeActionJson(
                        jsonString = jsonPayload,
                        skipConfirmation = false,
                        hasExternalContent = hasExternalContent
                    )
                    when (execResult) {
                        is com.example.jarvisai.data.action.ActionExecutionResult.Success -> emit("\n\n✓ ${execResult.message}")
                        is com.example.jarvisai.data.action.ActionExecutionResult.Error -> emit("\n\n⚠️ ${execResult.reason}")
                        is com.example.jarvisai.data.action.ActionExecutionResult.Denied -> emit("\n\n🚫 Acción denegada: ${execResult.reason}")
                        is com.example.jarvisai.data.action.ActionExecutionResult.RequiresConfirmation -> {
                            emit("\n\n🔒 Requiere confirmación: ${execResult.prompt}")
                            com.example.jarvisai.data.action.ActionParser.onConfirmationRequested?.invoke(
                                execResult.action, jsonPayload
                            )
                        }
                    }
                }
            }
        }
    }
        .onStart {
            if (BuildConfig.DEBUG) {
                Log.i(TAG, "Starting deterministic multi-model cloud completion stream.")
            }
        }
        .onCompletion { cause ->
            currentStreamJob = null
            if (cause != null) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "AI stream ended with error: ${cause.message}")
                }
                val prevInfo = (_inferenceState.value as? InferenceState.Generating)?.executionInfo
                    ?: (_inferenceState.value as? InferenceState.Error)?.executionInfo
                _inferenceState.value = InferenceState.Error(
                    cause.message ?: "Generación interrumpida",
                    prevInfo?.copy(currentStep = RoutingStep.HANDLE_ERROR)
                )
            } else if (_inferenceState.value !is InferenceState.Error) {
                _inferenceState.value = InferenceState.Idle
                if (BuildConfig.DEBUG) {
                    Log.i(TAG, "AI stream completed successfully.")
                }
            }
        }
        .catch { e ->
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "AI stream issue: ${e.message}")
            }
            val friendlyMsg = InferenceErrorMapper.friendly(e.message)
            val prevInfo = (_inferenceState.value as? InferenceState.Generating)?.executionInfo
                ?: (_inferenceState.value as? InferenceState.Error)?.executionInfo
            _inferenceState.value = InferenceState.Error(friendlyMsg, prevInfo?.copy(currentStep = RoutingStep.HANDLE_ERROR))
            emit(friendlyMsg)
        }
        .flowOn(dispatcher)

    override suspend fun stopGeneration() {
        withContext(dispatcher) {
            currentStreamJob?.cancel()
            currentStreamJob = null
            _inferenceState.value = InferenceState.Idle
        }
    }
}
