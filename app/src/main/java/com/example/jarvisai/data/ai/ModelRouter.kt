package com.example.jarvisai.data.ai

import com.example.jarvisai.data.api.provider.AiProviderCapabilities
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.RoutingCandidate
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.RoutingStep
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

/**
 * Deterministic 9-step multi-model router.
 *
 * Guarantees:
 * 1. Never forces NVIDIA when another compatible provider/model (e.g. Gemini) is selected.
 * 2. Executes the exact model selected by the user without silent substitutions.
 * 3. Unknown model IDs are rejected explicitly instead of defaulting to ALL_MODELS.first().
 * 4. Fallback never uses uncredentialed providers or modality-incompatible models.
 * 5. Respects user fallback preferences, provider limits/errors, and reports every fallback to UI.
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
        private const val ERROR_THRESHOLD_FOR_COOLDOWN = 2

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
                    supportsMultimodal = false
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
        val lastErrorMessage: String? = null
    )

    private val providerHealthMap = ConcurrentHashMap<ModelProvider, ProviderHealth>()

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
        providerHealthMap.remove(provider)
    }

    fun isProviderInCooldown(provider: ModelProvider): Boolean {
        val health = providerHealthMap[provider] ?: return false
        return clockMillis() < health.cooldownUntilMs
    }

    /**
     * Kept for callers inspecting prompt complexity (e.g. thinking depth),
     * never used to override the user's selected model or provider.
     */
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
     * Executes Steps 1 to 4 of the deterministic routing pipeline.
     */
    suspend fun plan(request: RoutingRequest): RoutingPlan {
        val configuredKeys = settingsRepository.getAllProviderApiKeys().first()
        val generalGeminiKey = settingsRepository.getApiKey().first()
        val customEndpoint = settingsRepository.getCustomOpenAiEndpoint().first()
        val fallbackEnabled = settingsRepository.getFallbackEnabled().first()
        val fallbackOrder = settingsRepository.getFallbackProviderOrder().first()
        val rawDiscovered = settingsRepository.getDiscoveredModelsByProvider().first()

        val discoveredByProvider: Map<ModelProvider, List<String>> = buildMap {
            for ((provId, models) in rawDiscovered) {
                val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                if (provider != null && models.isNotEmpty()) {
                    put(provider, models)
                }
            }
        }

        // STEP 1: Identify requested model strictly (no silent default substitution)
        val primaryModel = ModelRegistry.findByIdOrNull(request.requestedModelId, discoveredByProvider)
            ?: return RoutingPlan.Rejected(
                requestedModelId = request.requestedModelId,
                resolvedModel = null,
                failedStep = RoutingStep.IDENTIFY_MODEL,
                reason = RoutingFailureReason.UNKNOWN_MODEL,
                userMessage = "El modelo '${request.requestedModelId}' no existe o no está registrado en Jarvis. Selecciona un modelo válido en Ajustes."
            )

        // STEP 2: Determine provider and client capabilities
        val primaryProvider = primaryModel.provider
        val warnings = mutableListOf<String>()
        if (primaryModel.availabilityStatus == ModelAvailabilityStatus.DEPRECATED) {
            val replacementHint = primaryModel.replacementModelId?.let { " Se recomienda actualizar a '$it'." }.orEmpty()
            warnings += "El modelo ${primaryModel.name} está marcado como obsoleto.$replacementHint"
        }

        val primaryHasCredentials = hasCredentialsFor(
            provider = primaryProvider,
            configuredKeys = configuredKeys,
            generalGeminiKey = generalGeminiKey,
            customEndpoint = customEndpoint
        )

        val primarySupportsModalities = supportsRequestModalities(primaryModel, request.modalities)
        val primaryInCooldown = isProviderInCooldown(primaryProvider)
        val primaryAvailableOnServer = ModelRegistry.isModelAvailableOnProvider(primaryModel, discoveredByProvider)

        val candidates = mutableListOf<RoutingCandidate>()
        var primaryRejectionStep: RoutingStep? = null
        var primaryRejectionReason: RoutingFailureReason? = null
        var primaryRejectionMessage: String? = null
        var fallbackTriggerReason: String? = null

        // STEP 3 & STEP 4 checks for the requested primary model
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
                primaryRejectionMessage = "El modelo ${primaryModel.name} (${primaryProvider.displayName}) no admite entrada de $missing. Selecciona un modelo compatible o configura un respaldo multimodal."
                fallbackTriggerReason = "${primaryModel.name} no admite $missing"
            }

            !primaryAvailableOnServer -> {
                primaryRejectionStep = RoutingStep.IDENTIFY_MODEL
                primaryRejectionReason = RoutingFailureReason.MODEL_UNAVAILABLE
                primaryRejectionMessage = "El modelo '${primaryModel.id}' no aparece disponible en la cuenta verificada de ${primaryProvider.displayName}."
                fallbackTriggerReason = "${primaryModel.id} no disponible en ${primaryProvider.displayName}"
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
                // Primary passed Steps 1-4: keep exact selected model as first candidate!
                candidates += RoutingCandidate(
                    model = primaryModel,
                    isFallback = false,
                    fallbackReason = null,
                    originalRequestedModelId = primaryModel.id
                )
            }
        }

        // Resolve user-controlled fallback candidates (never uncredentialed, never incompatible)
        if (fallbackEnabled) {
            val orderedProviders = fallbackOrder.mapNotNull { id ->
                ModelProvider.entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
            }.distinct()

            val fallbackReasonForAttempt = fallbackTriggerReason
                ?: "Fallo o límite de tasa en ${primaryModel.name}"

            for (fallbackProvider in orderedProviders) {
                if (fallbackProvider == primaryProvider) continue
                if (isProviderInCooldown(fallbackProvider)) continue

                val hasCreds = hasCredentialsFor(
                    provider = fallbackProvider,
                    configuredKeys = configuredKeys,
                    generalGeminiKey = generalGeminiKey,
                    customEndpoint = customEndpoint
                )
                if (!hasCreds) continue

                val discoveredForProvider = discoveredByProvider[fallbackProvider].orEmpty()
                val fallbackModel = ModelRegistry.bestFallbackModelForProvider(
                    provider = fallbackProvider,
                    requiredModalities = request.modalities,
                    discoveredIds = discoveredForProvider,
                    excludedModelIds = setOf(primaryModel.id)
                ) ?: continue

                if (!supportsRequestModalities(fallbackModel, request.modalities)) continue

                candidates += RoutingCandidate(
                    model = fallbackModel,
                    isFallback = true,
                    fallbackReason = fallbackReasonForAttempt,
                    originalRequestedModelId = primaryModel.id
                )
            }
        }

        if (candidates.isEmpty()) {
            return RoutingPlan.Rejected(
                requestedModelId = request.requestedModelId,
                resolvedModel = primaryModel,
                failedStep = primaryRejectionStep ?: RoutingStep.VERIFY_CREDENTIALS,
                reason = primaryRejectionReason ?: RoutingFailureReason.MISSING_CREDENTIALS,
                userMessage = primaryRejectionMessage
                    ?: "No hay modelos disponibles con credenciales válidas y soporte para esta solicitud."
            )
        }

        return RoutingPlan.Ready(
            requestedModel = primaryModel,
            candidates = candidates,
            warnings = warnings
        )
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
