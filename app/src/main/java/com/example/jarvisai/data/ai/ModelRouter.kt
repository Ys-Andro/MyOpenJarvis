package com.example.jarvisai.data.ai

import com.example.jarvisai.data.api.provider.AiProviderCapabilities
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.CostGuardDecision
import com.example.jarvisai.domain.model.FreeAlternativeSummary
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelCostTier
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.RoutingCandidate
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.RoutingStep
import com.example.jarvisai.domain.model.SelectionProfile
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Deterministic multi-model router with hard FREE-FIRST zero-cost enforcement.
 *
 * Guarantees:
 * 1. When FREE-FIRST is enabled (default ON), ONLY verified [ModelCostTier.FREE] models
 *    pass [CostGuard]. PAID, UNKNOWN, and UNAVAILABLE models are blocked before any HTTP call.
 * 2. In automatic FREE-FIRST mode, selects the highest-capability compatible FREE model across
 *    all connected providers (never blind round-robin, never weakest-first).
 * 3. Every fallback in FREE-FIRST mode is strictly another verified FREE model. If none are
 *    available, rejects cleanly with [RoutingFailureReason.NO_FREE_MODEL_AVAILABLE].
 * 4. When manual mode is used with FREE-FIRST disabled, executes the exact model requested and
 *    respects the user's configured fallback provider order.
 */
class ModelRouter(
    private val settingsRepository: ISettingsRepository,
    private val providerCapabilitiesLookup: (ModelProvider) -> AiProviderCapabilities = DEFAULT_CAPABILITIES_LOOKUP,
    private val debugGeminiApiKeyProvider: () -> String = { "" },
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    constructor(
        settingsRepository: ISettingsRepository,
        providerClientRegistry: AiProviderClientRegistry,
        debugGeminiApiKeyProvider: () -> String = { "" },
        clockMillis: () -> Long = { System.currentTimeMillis() }
    ) : this(
        settingsRepository = settingsRepository,
        providerCapabilitiesLookup = { provider -> providerClientRegistry.capabilitiesFor(provider) },
        debugGeminiApiKeyProvider = debugGeminiApiKeyProvider,
        clockMillis = clockMillis
    )

    companion object {
        private const val RATE_LIMIT_COOLDOWN_MS = 60_000L
        private const val TRANSIENT_ERROR_COOLDOWN_MS = 20_000L
        private const val MODEL_UNAVAILABLE_COOLDOWN_MS = 15 * 60_000L
        private const val RATE_WINDOW_MS = 60_000L
        private const val ERROR_THRESHOLD_FOR_COOLDOWN = 2
        private const val LATENCY_EMA_ALPHA = 0.35

        val DEFAULT_CAPABILITIES_LOOKUP: (ModelProvider) -> AiProviderCapabilities = { provider ->
            when (provider) {
                ModelProvider.GEMINI -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.OPENAI -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.ANTHROPIC -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.NVIDIA -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.OPENROUTER -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.GROQ -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.DEEPSEEK -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true
                )
                ModelProvider.CUSTOM_OPENAI -> AiProviderCapabilities(
                    supportsModelListing = true,
                    supportsStreaming = true,
                    supportsText = true,
                    supportsMultimodal = true,
                    requiresApiKey = false,
                    supportsCustomBaseUrl = true
                )
            }
        }
    }

    enum class RoutingTier {
        FAST,
        ADVANCED
    }

    private data class ProviderHealth(
        val consecutiveFailures: Int = 0,
        val cooldownUntilMs: Long = 0L,
        val lastErrorMessage: String? = null,
        val latencyEmaMs: Double? = null,
        val quotaRemaining: Int? = null
    )

    private val providerHealthMap = ConcurrentHashMap<ModelProvider, ProviderHealth>()
    private val unavailableModelsUntilMs = ConcurrentHashMap<String, Long>()
    private val requestTimestampsByProvider = ConcurrentHashMap<ModelProvider, ConcurrentLinkedQueue<Long>>()
    private val lastObservedFingerprintByProvider = ConcurrentHashMap<ModelProvider, String>()

    /**
     * Clears stale health, cooldowns, quota counters, and per-model temporary blocks for [provider]
     * whenever its API key, base URL, or account configuration changes.
     */
    fun onProviderConfigChanged(provider: ModelProvider) {
        providerHealthMap.remove(provider)
        requestTimestampsByProvider.remove(provider)
        lastObservedFingerprintByProvider.remove(provider)
        val staticIdsForProvider = ModelRegistry.ALL_MODELS
            .filter { it.provider == provider }
            .map { it.id }
            .toSet()
        unavailableModelsUntilMs.keys.removeAll { modelId ->
            modelId in staticIdsForProvider ||
                (provider == ModelProvider.CUSTOM_OPENAI && modelId.startsWith("custom/"))
        }
    }

    private fun syncObservedFingerprints(
        configuredKeys: Map<String, String>,
        generalGeminiKey: String?,
        customEndpoint: String?,
        baseUrls: Map<String, String>
    ): Map<ModelProvider, String> {
        return buildMap {
            for (provider in ModelProvider.entries) {
                val effectiveKey = when (provider) {
                    ModelProvider.GEMINI -> configuredKeys[provider.id]?.trim()
                        ?.ifBlank { null }
                        ?: generalGeminiKey?.trim()?.takeIf { it != "DEFAULT_API_KEY" }
                        ?: ""
                    else -> configuredKeys[provider.id]?.trim().orEmpty()
                }
                val effectiveUrl = if (provider == ModelProvider.CUSTOM_OPENAI) {
                    (baseUrls[provider.id] ?: customEndpoint)?.trim()?.trimEnd('/')?.ifBlank { null }
                } else {
                    baseUrls[provider.id]?.trim()?.trimEnd('/')?.ifBlank { null }
                }
                val fp = if (
                    (provider == ModelProvider.CUSTOM_OPENAI && effectiveUrl != null) ||
                    (provider != ModelProvider.CUSTOM_OPENAI && effectiveKey.isNotBlank())
                ) {
                    ProviderConnectionState.fingerprintFor(provider.id, effectiveKey, effectiveUrl)
                } else {
                    null
                }
                val prev = lastObservedFingerprintByProvider[provider]
                if (prev != null && prev != fp) {
                    onProviderConfigChanged(provider)
                }
                if (fp != null) {
                    lastObservedFingerprintByProvider[provider] = fp
                    put(provider, fp)
                } else {
                    lastObservedFingerprintByProvider.remove(provider)
                }
            }
        }
    }

    private fun filterVerifiedDiscovered(
        rawDiscovered: Map<String, List<String>>,
        caches: Map<String, ProviderModelCacheEntry>,
        activeFingerprints: Map<ModelProvider, String>,
        nowMillis: Long
    ): Map<ModelProvider, List<String>> {
        if (caches.isEmpty()) {
            return parseDiscovered(rawDiscovered)
        }
        return buildMap {
            for (provider in ModelProvider.entries) {
                val cache = caches[provider.id]
                if (cache != null) {
                    val activeFp = activeFingerprints[provider]
                    // Never trust invalidated or mismatched caches; never reject static models on expired TTL
                    if (cache.matchesConfig(activeFp) && !cache.isExpired(nowMillis) && cache.models.isNotEmpty()) {
                        put(provider, cache.models)
                    }
                } else {
                    val legacy = rawDiscovered[provider.id].orEmpty()
                    if (legacy.isNotEmpty()) {
                        put(provider, legacy)
                    }
                }
            }
        }
    }

    fun recordProviderRateLimit(provider: ModelProvider, reason: String? = null) {
        val now = clockMillis()
        val current = providerHealthMap[provider] ?: ProviderHealth()
        providerHealthMap[provider] = current.copy(
            consecutiveFailures = current.consecutiveFailures + 1,
            cooldownUntilMs = now + RATE_LIMIT_COOLDOWN_MS,
            lastErrorMessage = reason ?: "Límite de solicitudes alcanzado"
        )
    }

    fun recordProviderFailure(provider: ModelProvider, reason: String? = null) {
        val now = clockMillis()
        val current = providerHealthMap[provider] ?: ProviderHealth()
        val failures = current.consecutiveFailures + 1
        val cooldownUntil = if (failures >= ERROR_THRESHOLD_FOR_COOLDOWN) {
            now + TRANSIENT_ERROR_COOLDOWN_MS
        } else {
            current.cooldownUntilMs
        }
        providerHealthMap[provider] = current.copy(
            consecutiveFailures = failures,
            cooldownUntilMs = cooldownUntil,
            lastErrorMessage = reason
        )
    }

    fun recordProviderSuccess(provider: ModelProvider) {
        val current = providerHealthMap[provider] ?: return
        providerHealthMap[provider] = current.copy(
            consecutiveFailures = 0,
            cooldownUntilMs = 0L,
            lastErrorMessage = null
        )
    }

    fun recordProviderLatency(provider: ModelProvider, latencyMs: Long) {
        if (latencyMs <= 0L) return
        val current = providerHealthMap[provider] ?: ProviderHealth()
        val newEma = if (current.latencyEmaMs == null) {
            latencyMs.toDouble()
        } else {
            (LATENCY_EMA_ALPHA * latencyMs) + ((1.0 - LATENCY_EMA_ALPHA) * current.latencyEmaMs)
        }
        providerHealthMap[provider] = current.copy(latencyEmaMs = newEma)
    }

    fun recordProviderQuotaRemaining(provider: ModelProvider, remaining: Int?) {
        val current = providerHealthMap[provider] ?: ProviderHealth()
        providerHealthMap[provider] = current.copy(quotaRemaining = remaining)
    }

    fun recordRequestAttempt(provider: ModelProvider) {
        val now = clockMillis()
        val queue = requestTimestampsByProvider.computeIfAbsent(provider) { ConcurrentLinkedQueue() }
        queue.add(now)
        pruneOldTimestamps(queue, now)
    }

    fun recordModelUnavailable(modelId: String, cooldownMs: Long = MODEL_UNAVAILABLE_COOLDOWN_MS) {
        unavailableModelsUntilMs[modelId] = clockMillis() + cooldownMs
    }

    fun isModelTemporarilyUnavailable(modelId: String): Boolean {
        val until = unavailableModelsUntilMs[modelId] ?: return false
        if (clockMillis() >= until) {
            unavailableModelsUntilMs.remove(modelId)
            return false
        }
        return true
    }

    fun isProviderInCooldown(provider: ModelProvider): Boolean {
        val health = providerHealthMap[provider] ?: return false
        return clockMillis() < health.cooldownUntilMs
    }

    fun recentRequestsInLastMinute(provider: ModelProvider): Int {
        val queue = requestTimestampsByProvider[provider] ?: return 0
        pruneOldTimestamps(queue, clockMillis())
        return queue.size
    }

    private fun pruneOldTimestamps(queue: ConcurrentLinkedQueue<Long>, now: Long) {
        while (true) {
            val head = queue.peek() ?: break
            if (now - head > RATE_WINDOW_MS) {
                queue.poll()
            } else {
                break
            }
        }
    }

    fun determineTier(prompt: String, hasImage: Boolean): RoutingTier {
        if (hasImage) return RoutingTier.ADVANCED
        if (prompt.length > 400) return RoutingTier.ADVANCED
        val lower = prompt.lowercase()
        val complexSignals = listOf(
            "planifica", "crea un plan", "organiza paso a paso", "analisis detallado",
            "compara en detalle", "escribe un ensayo", "explica a fondo", "algoritmo",
            "programa en", "resuelve este problema complejo", "investiga y compara"
        )
        if (complexSignals.any { lower.contains(it) }) {
            return RoutingTier.ADVANCED
        }
        return RoutingTier.FAST
    }

    /**
     * Executes the deterministic routing pipeline with hard zero-cost enforcement
     * when FREE-FIRST is active.
     */
    suspend fun plan(request: RoutingRequest): RoutingPlan {
        val configuredKeys = settingsRepository.getAllProviderApiKeys().first()
        val generalGeminiKey = settingsRepository.getApiKey().first()
        val customEndpoint = settingsRepository.getCustomOpenAiEndpoint().first()
        val baseUrls = settingsRepository.getProviderBaseUrls().first()
        val decryptionErrors = settingsRepository.getDecryptionErrorProviders().first()
        val fallbackEnabled = settingsRepository.getFallbackEnabled().first()
        val fallbackOrder = settingsRepository.getFallbackProviderOrder().first()
        val rawDiscovered = settingsRepository.getDiscoveredModelsByProvider().first()
        val modelCaches = settingsRepository.getProviderModelCaches().first()

        val activeFingerprints = syncObservedFingerprints(configuredKeys, generalGeminiKey, customEndpoint, baseUrls)
        val sanitisedKeys = configuredKeys.filterKeys { it !in decryptionErrors }
        val sanitizedGeminiKey = if ("gemini" in decryptionErrors) null else generalGeminiKey

        val freeFirstEnabled = request.freeFirstEnabled ?: settingsRepository.getFreeFirstEnabled().first()
        val autoSelectBestFree = (request.autoSelectBestFreeModel
            ?: settingsRepository.getAutoSelectBestFreeModel().first()) && freeFirstEnabled
        val requestedProfile = request.selectionProfile ?: settingsRepository.getSelectionProfile().first()
        val effectiveProfile = TaskProfileDetector.resolveProfile(
            requested = requestedProfile,
            prompt = request.prompt,
            hasImage = request.modalities.requiresImages,
            estimatedChars = request.estimatedPromptChars,
            hasAttachedDocument = request.hasAttachedDocument
        )

        val discoveredByProvider = filterVerifiedDiscovered(rawDiscovered, modelCaches, activeFingerprints, clockMillis())

        // ============================================================
        // BRANCH A: Automatic capability-first FREE-FIRST orchestration
        // ============================================================
        if (freeFirstEnabled && autoSelectBestFree) {
            return planAutoFreeFirst(
                request = request,
                effectiveProfile = effectiveProfile,
                configuredKeys = sanitisedKeys,
                generalGeminiKey = sanitizedGeminiKey,
                customEndpoint = customEndpoint,
                fallbackEnabled = fallbackEnabled,
                discoveredByProvider = discoveredByProvider
            )
        }

        // ============================================================
        // BRANCH B: Exact requested model (+ hard CostGuard if FREE-FIRST)
        // ============================================================
        val primaryModel = ModelRegistry.findByIdOrNull(request.requestedModelId, discoveredByProvider)
            ?: return RoutingPlan.Rejected(
                requestedModelId = request.requestedModelId,
                resolvedModel = null,
                failedStep = RoutingStep.IDENTIFY_MODEL,
                reason = RoutingFailureReason.UNKNOWN_MODEL,
                userMessage = "El modelo '${request.requestedModelId}' no existe o no está registrado en Jarvis. Selecciona un modelo válido en Ajustes.",
                effectiveProfile = effectiveProfile,
                freeFirstEnforced = freeFirstEnabled
            )

        // Hard zero-cost gate: NEVER bypass or silently fall back when user selected a PAID/UNKNOWN model under FREE-FIRST
        if (freeFirstEnabled) {
            val guardDecision = CostGuard.evaluate(primaryModel, freeFirstEnabled = true)
            if (guardDecision is CostGuardDecision.Blocked) {
                return RoutingPlan.Rejected(
                    requestedModelId = request.requestedModelId,
                    resolvedModel = primaryModel,
                    failedStep = RoutingStep.VERIFY_CAPABILITIES,
                    reason = RoutingFailureReason.COST_GUARD_BLOCKED,
                    userMessage = guardDecision.reason,
                    effectiveProfile = effectiveProfile,
                    freeFirstEnforced = true
                )
            }
        }

        val primaryProvider = primaryModel.provider
        val warnings = mutableListOf<String>()
        if (primaryModel.availabilityStatus == ModelAvailabilityStatus.DEPRECATED) {
            val replacementHint = primaryModel.replacementModelId?.let { " Se recomienda actualizar a '$it'." }.orEmpty()
            warnings += "El modelo ${primaryModel.name} está marcado como obsoleto.$replacementHint"
        }

        val primaryHasCredentials = hasCredentialsFor(primaryProvider, sanitisedKeys, sanitizedGeminiKey, customEndpoint)
        val primarySupportsModalities = supportsRequestModalities(primaryModel, request.modalities)
        val primaryInCooldown = isProviderInCooldown(primaryProvider)
        val primaryQuotaExhausted = isQuotaExhausted(primaryProvider)
        val primaryTempUnavailable = isModelTemporarilyUnavailable(primaryModel.id)
        val primaryAvailableOnServer = ModelRegistry.isModelAvailableOnProvider(primaryModel, discoveredByProvider)

        val candidates = mutableListOf<RoutingCandidate>()
        var primaryRejectionStep: RoutingStep? = null
        var primaryRejectionReason: RoutingFailureReason? = null
        var primaryRejectionMessage: String? = null
        var fallbackTriggerReason: String? = null

        when {
            !primaryHasCredentials -> {
                primaryRejectionStep = RoutingStep.VERIFY_CREDENTIALS
                primaryRejectionReason = RoutingFailureReason.MISSING_CREDENTIALS
                primaryRejectionMessage = if (primaryProvider == ModelProvider.CUSTOM_OPENAI) {
                    "Falta configurar la URL del servidor personalizado para usar ${primaryModel.name}."
                } else {
                    "Falta configurar la clave API de ${primaryProvider.displayName} para usar ${primaryModel.name}."
                }
                fallbackTriggerReason = "${primaryProvider.displayName} sin credenciales configuradas"
            }

            !primarySupportsModalities -> {
                val missing = missingModalityDescription(primaryModel, request.modalities)
                primaryRejectionStep = RoutingStep.VERIFY_CAPABILITIES
                primaryRejectionReason = RoutingFailureReason.UNSUPPORTED_MODALITY
                primaryRejectionMessage = "El modelo ${primaryModel.name} (${primaryProvider.displayName}) no admite entrada de $missing. Selecciona un modelo compatible o activa la selección automática."
                fallbackTriggerReason = "${primaryModel.name} no admite $missing"
            }

            !primaryAvailableOnServer || primaryTempUnavailable -> {
                primaryRejectionStep = RoutingStep.IDENTIFY_MODEL
                primaryRejectionReason = RoutingFailureReason.MODEL_UNAVAILABLE
                primaryRejectionMessage = "El modelo '${primaryModel.id}' no está disponible en ${primaryProvider.displayName}."
                fallbackTriggerReason = "${primaryModel.id} no disponible en ${primaryProvider.displayName}"
            }

            primaryQuotaExhausted -> {
                primaryRejectionStep = RoutingStep.HANDLE_ERROR
                primaryRejectionReason = RoutingFailureReason.PROVIDER_RATE_OR_ERROR_LIMIT
                primaryRejectionMessage = "La cuota gratuita conocida de ${primaryProvider.displayName} está agotada temporalmente."
                fallbackTriggerReason = "Cuota agotada en ${primaryProvider.displayName}"
            }

            primaryInCooldown -> {
                val reasonMsg = providerHealthMap[primaryProvider]?.lastErrorMessage
                    ?: "límite temporal o errores recientes en ${primaryProvider.displayName}"
                primaryRejectionStep = RoutingStep.HANDLE_ERROR
                primaryRejectionReason = RoutingFailureReason.PROVIDER_RATE_OR_ERROR_LIMIT
                primaryRejectionMessage = "El proveedor ${primaryProvider.displayName} está temporalmente limitado: $reasonMsg."
                fallbackTriggerReason = reasonMsg
            }

            else -> {
                candidates += RoutingCandidate(
                    model = primaryModel,
                    isFallback = false,
                    fallbackReason = null,
                    originalRequestedModelId = primaryModel.id,
                    selectionScore = computeModelScore(primaryModel, effectiveProfile, request.estimatedPromptChars)
                )
            }
        }

        if (fallbackEnabled) {
            val fallbackReasonForAttempt = fallbackTriggerReason
                ?: "Fallo o límite de tasa en ${primaryModel.name}"

            if (freeFirstEnabled) {
                // Under FREE-FIRST, ALL fallbacks MUST be verified FREE models ranked by capability!
                val rankedFree = collectEligibleFreeModels(
                    modalities = request.modalities,
                    effectiveProfile = effectiveProfile,
                    estimatedPromptChars = request.estimatedPromptChars,
                    configuredKeys = sanitisedKeys,
                    generalGeminiKey = sanitizedGeminiKey,
                    customEndpoint = customEndpoint,
                    discoveredByProvider = discoveredByProvider,
                    excludedModelIds = setOf(primaryModel.id)
                )
                for ((freeModel, score) in rankedFree) {
                    candidates += RoutingCandidate(
                        model = freeModel,
                        isFallback = true,
                        fallbackReason = fallbackReasonForAttempt,
                        originalRequestedModelId = primaryModel.id,
                        selectionScore = score
                    )
                }
            } else {
                val orderedProviders = fallbackOrder.mapNotNull { id ->
                    ModelProvider.entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
                }.distinct()

                for (fallbackProvider in orderedProviders) {
                    if (fallbackProvider == primaryProvider) continue
                    if (isProviderInCooldown(fallbackProvider)) continue
                    if (!hasCredentialsFor(fallbackProvider, sanitisedKeys, sanitizedGeminiKey, customEndpoint)) continue

                    val discoveredForProvider = discoveredByProvider[fallbackProvider].orEmpty()
                    val fallbackModel = ModelRegistry.bestFallbackModelForProvider(
                        provider = fallbackProvider,
                        requiredModalities = request.modalities,
                        discoveredIds = discoveredForProvider,
                        excludedModelIds = setOf(primaryModel.id),
                        freeOnly = false,
                        profile = effectiveProfile
                    ) ?: continue

                    if (!supportsRequestModalities(fallbackModel, request.modalities)) continue

                    candidates += RoutingCandidate(
                        model = fallbackModel,
                        isFallback = true,
                        fallbackReason = fallbackReasonForAttempt,
                        originalRequestedModelId = primaryModel.id,
                        selectionScore = computeModelScore(fallbackModel, effectiveProfile, request.estimatedPromptChars)
                    )
                }
            }
        }

        if (candidates.isEmpty()) {
            val noFree = freeFirstEnabled &&
                (primaryRejectionReason == RoutingFailureReason.MODEL_UNAVAILABLE ||
                    primaryRejectionReason == RoutingFailureReason.PROVIDER_RATE_OR_ERROR_LIMIT ||
                    primaryRejectionReason == RoutingFailureReason.MISSING_CREDENTIALS)
            return RoutingPlan.Rejected(
                requestedModelId = request.requestedModelId,
                resolvedModel = primaryModel,
                failedStep = primaryRejectionStep ?: RoutingStep.VERIFY_CREDENTIALS,
                reason = if (noFree) RoutingFailureReason.NO_FREE_MODEL_AVAILABLE else (primaryRejectionReason ?: RoutingFailureReason.MISSING_CREDENTIALS),
                userMessage = if (noFree) {
                    "${primaryRejectionMessage ?: "Sin acceso al modelo gratuito solicitado."} Ningún modelo de pago fue utilizado."
                } else {
                    primaryRejectionMessage ?: "No hay modelos disponibles con credenciales válidas y soporte para esta solicitud."
                },
                effectiveProfile = effectiveProfile,
                freeFirstEnforced = freeFirstEnabled
            )
        }

        return RoutingPlan.Ready(
            requestedModel = primaryModel,
            candidates = candidates,
            warnings = warnings,
            effectiveProfile = effectiveProfile,
            freeFirstEnforced = freeFirstEnabled
        )
    }

    private fun planAutoFreeFirst(
        request: RoutingRequest,
        effectiveProfile: SelectionProfile,
        configuredKeys: Map<String, String>,
        generalGeminiKey: String?,
        customEndpoint: String?,
        fallbackEnabled: Boolean,
        discoveredByProvider: Map<ModelProvider, List<String>>
    ): RoutingPlan {
        val rankedFree = collectEligibleFreeModels(
            modalities = request.modalities,
            effectiveProfile = effectiveProfile,
            estimatedPromptChars = request.estimatedPromptChars,
            configuredKeys = configuredKeys,
            generalGeminiKey = generalGeminiKey,
            customEndpoint = customEndpoint,
            discoveredByProvider = discoveredByProvider,
            excludedModelIds = emptySet()
        )

        if (rankedFree.isEmpty()) {
            val modalityHint = if (request.modalities.requiresImages) " con soporte de visión" else ""
            return RoutingPlan.Rejected(
                requestedModelId = request.requestedModelId,
                resolvedModel = null,
                failedStep = RoutingStep.VERIFY_CAPABILITIES,
                reason = RoutingFailureReason.NO_FREE_MODEL_AVAILABLE,
                userMessage = "FREE-FIRST activo: no hay modelos gratuitos$modalityHint disponibles o conectados ahora mismo. Ningún modelo de pago fue utilizado. Verifica tus claves gratuitas (Gemini, OpenRouter, Groq o NVIDIA NIM) o espera a que se restablezca la cuota.",
                effectiveProfile = effectiveProfile,
                freeFirstEnforced = true
            )
        }

        val selectedPair = rankedFree.first()
        val finalList = if (fallbackEnabled) rankedFree else listOf(selectedPair)
        val candidates = finalList.mapIndexed { index, (model, score) ->
            RoutingCandidate(
                model = model,
                isFallback = index > 0,
                fallbackReason = if (index > 0) {
                    "Respaldo gratuito tras fallo o límite en ${selectedPair.first.name}"
                } else null,
                originalRequestedModelId = selectedPair.first.id,
                selectionScore = score
            )
        }

        return RoutingPlan.Ready(
            requestedModel = selectedPair.first,
            candidates = candidates,
            warnings = emptyList(),
            effectiveProfile = effectiveProfile,
            freeFirstEnforced = true
        )
    }

    /**
     * Returns all verified FREE models ranked by suitability for the given [profile] and [modalities],
     * including availability reason when not currently ready (for transparent UI inspection).
     */
    suspend fun getRankedFreeAlternatives(
        prompt: String = "",
        hasImage: Boolean = false,
        profile: SelectionProfile = SelectionProfile.AUTO,
        estimatedPromptChars: Int = prompt.length
    ): List<FreeAlternativeSummary> {
        val rawConfiguredKeys = settingsRepository.getAllProviderApiKeys().first()
        val rawGeneralGeminiKey = settingsRepository.getApiKey().first()
        val customEndpoint = settingsRepository.getCustomOpenAiEndpoint().first()
        val baseUrls = settingsRepository.getProviderBaseUrls().first()
        val decryptionErrors = settingsRepository.getDecryptionErrorProviders().first()
        val rawDiscovered = settingsRepository.getDiscoveredModelsByProvider().first()
        val modelCaches = settingsRepository.getProviderModelCaches().first()
        val activeFingerprints = syncObservedFingerprints(rawConfiguredKeys, rawGeneralGeminiKey, customEndpoint, baseUrls)
        val configuredKeys = rawConfiguredKeys.filterKeys { it !in decryptionErrors }
        val generalGeminiKey = if ("gemini" in decryptionErrors) null else rawGeneralGeminiKey
        val discoveredByProvider = filterVerifiedDiscovered(rawDiscovered, modelCaches, activeFingerprints, clockMillis())
        val effectiveProfile = TaskProfileDetector.resolveProfile(
            requested = profile,
            prompt = prompt,
            hasImage = hasImage,
            estimatedChars = estimatedPromptChars
        )
        val reqModalities = ModalityRequirement(requiresText = true, requiresImages = hasImage)

        val catalogFree = ModelRegistry.ALL_MODELS
            .filter { it.costTier == ModelCostTier.FREE && it.availabilityStatus != ModelAvailabilityStatus.DEPRECATED }
            .toMutableList()

        // Include any dynamically discovered OpenRouter :free models not in static catalog
        val knownIds = catalogFree.map { it.id }.toSet()
        discoveredByProvider[ModelProvider.OPENROUTER].orEmpty()
            .filter { it.endsWith(":free", ignoreCase = true) && it !in knownIds }
            .mapNotNull { ModelRegistry.findByIdOrNull(it, discoveredByProvider) }
            .filter { CostGuard.isAllowed(it, freeFirstEnabled = true) }
            .forEach { catalogFree += it }

        return catalogFree.map { model ->
            val hasCreds = hasCredentialsFor(model.provider, configuredKeys, generalGeminiKey, customEndpoint)
            val compatible = supportsRequestModalities(model, reqModalities)
            val onServer = ModelRegistry.isModelAvailableOnProvider(model, discoveredByProvider)
            val tempUnavailable = isModelTemporarilyUnavailable(model.id)
            val inCooldown = isProviderInCooldown(model.provider)
            val quotaOut = isQuotaExhausted(model.provider)

            val reason = when {
                !hasCreds -> "Sin clave de ${model.provider.displayName}"
                !compatible -> "No admite ${missingModalityDescription(model, reqModalities)}"
                !onServer || tempUnavailable -> "No disponible temporalmente"
                quotaOut -> "Cuota gratuita agotada"
                inCooldown -> "En pausa (HTTP 429 / límite)"
                else -> null
            }
            val score = computeModelScore(model, effectiveProfile, estimatedPromptChars)
            FreeAlternativeSummary(
                modelId = model.id,
                modelName = model.name,
                provider = model.provider,
                score = score,
                capabilityScore = model.capabilityScores.scoreFor(effectiveProfile),
                contextLength = model.defaultContextLength,
                costTier = model.costTier,
                availabilityStatus = model.availabilityStatus,
                quotaInfo = model.costMetadata.quotaInfo,
                isReady = reason == null,
                unavailableReason = reason
            )
        }.sortedWith(compareByDescending<FreeAlternativeSummary> { it.isReady }.thenByDescending { it.score })
    }

    private fun collectEligibleFreeModels(
        modalities: ModalityRequirement,
        effectiveProfile: SelectionProfile,
        estimatedPromptChars: Int,
        configuredKeys: Map<String, String>,
        generalGeminiKey: String?,
        customEndpoint: String?,
        discoveredByProvider: Map<ModelProvider, List<String>>,
        excludedModelIds: Set<String>
    ): List<Pair<CloudAiModel, Int>> {
        val pool = ModelRegistry.ALL_MODELS.toMutableList()
        val existingIds = pool.map { it.id }.toSet()

        // Dynamically add verified OpenRouter `:free` models discovered from `/models`
        discoveredByProvider[ModelProvider.OPENROUTER].orEmpty()
            .filter { it.endsWith(":free", ignoreCase = true) && it !in existingIds }
            .mapNotNull { ModelRegistry.findByIdOrNull(it, discoveredByProvider) }
            .forEach { pool += it }

        return pool
            .asSequence()
            .filter { it.id !in excludedModelIds }
            .filter { CostGuard.isAllowed(it, freeFirstEnabled = true) }
            .filter { hasCredentialsFor(it.provider, configuredKeys, generalGeminiKey, customEndpoint) }
            .filter { !isProviderInCooldown(it.provider) }
            .filter { !isQuotaExhausted(it.provider) }
            .filter { !isModelTemporarilyUnavailable(it.id) }
            .filter { ModelRegistry.isModelAvailableOnProvider(it, discoveredByProvider) }
            .filter { supportsRequestModalities(it, modalities) }
            .map { model -> model to computeModelScore(model, effectiveProfile, estimatedPromptChars) }
            .sortedByDescending { it.second }
            .toList()
    }

    /**
     * Capability-first scoring formula:
     * 1. Capability score for [effectiveProfile] dominates (x10, 0..1000).
     * 2. Context window fit rewards long-context compatibility and penalizes overflow.
     * 3. Recent failures, latency EMA, and rate-limit headroom adjust ranking without
     *    overriding major capability advantages.
     * 4. `openrouter/free` receives a small tie-breaker offset (-15) so direct higher-capability
     *    free models are tried first, while it shines when direct providers fail or rate-limit.
     */
    internal fun computeModelScore(
        model: CloudAiModel,
        effectiveProfile: SelectionProfile,
        estimatedPromptChars: Int
    ): Int {
        val capabilityBase = model.capabilityScores.scoreFor(effectiveProfile) * 10
        var score = capabilityBase

        // Context fit adjustment (rough 4 chars/token estimate)
        val estimatedTokens = (estimatedPromptChars / 4).coerceAtLeast(1)
        if (estimatedTokens > (model.defaultContextLength * 0.90).toInt()) {
            score -= 500
        } else if (effectiveProfile == SelectionProfile.LONG_CONTEXT) {
            score += when {
                model.defaultContextLength >= 1_000_000 -> 45
                model.defaultContextLength >= 256_000 -> 20
                else -> -25
            }
        }

        // Provider reliability, latency EMA, and rate-limit headroom
        val health = providerHealthMap[model.provider]
        if (health != null) {
            score -= (health.consecutiveFailures * 40).coerceAtMost(200)
            val latency = health.latencyEmaMs
            if (latency != null) {
                score += when {
                    latency < 800.0 -> if (effectiveProfile == SelectionProfile.FAST) 40 else 20
                    latency < 1_800.0 -> 10
                    latency > 5_000.0 -> -25
                    else -> 0
                }
            }
            val remaining = health.quotaRemaining
            if (remaining != null && remaining <= 2) {
                score -= 120
            }
        }

        val rpmLimit = model.costMetadata.rateLimitRpm
        if (rpmLimit != null) {
            val used = recentRequestsInLastMinute(model.provider)
            if (used >= rpmLimit) {
                score -= 180
            } else if (used >= (rpmLimit * 0.8).toInt()) {
                score -= 40
            }
        }

        // Prefer explicit known-capability free models over opaque dynamic router on close ties
        if (model.id == "openrouter/free") {
            score -= 15
        }

        return score
    }

    private fun isQuotaExhausted(provider: ModelProvider): Boolean {
        val remaining = providerHealthMap[provider]?.quotaRemaining ?: return false
        return remaining <= 0
    }

    private fun parseDiscovered(rawDiscovered: Map<String, List<String>>): Map<ModelProvider, List<String>> {
        return buildMap {
            for ((provId, models) in rawDiscovered) {
                val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                if (provider != null && models.isNotEmpty()) {
                    put(provider, models)
                }
            }
        }
    }

    /**
     * Convenience wrapper returning the ordered list of execution-ready [CloudAiModel]s
     * from [plan]. Returns empty list if rejected.
     */
    suspend fun candidates(
        primaryId: String,
        prompt: String = "",
        hasImage: Boolean = false
    ): List<CloudAiModel> {
        val result = plan(
            RoutingRequest(
                requestedModelId = primaryId,
                prompt = prompt,
                modalities = ModalityRequirement(
                    requiresText = true,
                    requiresImages = hasImage
                )
            )
        )
        return when (result) {
            is RoutingPlan.Ready -> result.candidates.map { it.model }
            is RoutingPlan.Rejected -> emptyList()
        }
    }

    private fun supportsRequestModalities(
        model: CloudAiModel,
        required: ModalityRequirement
    ): Boolean {
        if (!model.modalities.supportsAll(required)) return false
        val clientCaps = providerCapabilitiesLookup(model.provider)
        if (required.requiresText && !clientCaps.supportsText) return false
        if ((required.requiresImages || required.requiresAudio || required.requiresVideo) && !clientCaps.supportsMultimodal) {
            return false
        }
        return true
    }

    private fun missingModalityDescription(
        model: CloudAiModel,
        required: ModalityRequirement
    ): String {
        val missing = model.modalities.missingModalitiesLabels(required).toMutableList()
        val clientCaps = providerCapabilitiesLookup(model.provider)
        if ((required.requiresImages || required.requiresAudio || required.requiresVideo) && !clientCaps.supportsMultimodal && missing.isEmpty()) {
            missing += "contenido multimedia"
        }
        return if (missing.isEmpty()) "esa modalidad" else missing.joinToString(", ")
    }

    private fun hasCredentialsFor(
        provider: ModelProvider,
        configuredKeys: Map<String, String>,
        generalGeminiKey: String?,
        customEndpoint: String?
    ): Boolean {
        return when (provider) {
            ModelProvider.CUSTOM_OPENAI -> !customEndpoint.isNullOrBlank()
            ModelProvider.GEMINI -> {
                val provKey = configuredKeys[ModelProvider.GEMINI.id]
                val debugKey = debugGeminiApiKeyProvider()
                !provKey.isNullOrBlank() ||
                    (!generalGeminiKey.isNullOrBlank() && generalGeminiKey != "DEFAULT_API_KEY") ||
                    (debugKey.isNotBlank() && debugKey != "DEFAULT_API_KEY")
            }
            else -> !configuredKeys[provider.id].isNullOrBlank()
        }
    }
}
