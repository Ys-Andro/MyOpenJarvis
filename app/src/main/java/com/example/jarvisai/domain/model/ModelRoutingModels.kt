package com.example.jarvisai.domain.model

/**
 * Availability lifecycle state of an AI model in the central registry.
 */
enum class ModelAvailabilityStatus(val displayLabel: String) {
    ACTIVE("Disponible"),
    PREVIEW("Preview"),
    DEPRECATED("Obsoleto"),
    DYNAMIC("Detectado")
}

/**
 * Input modalities supported by a model.
 */
data class ModelModalities(
    val supportsText: Boolean = true,
    val supportsImages: Boolean = false,
    val supportsAudio: Boolean = false,
    val supportsVideo: Boolean = false
) {
    fun supportsAll(required: ModalityRequirement): Boolean {
        if (required.requiresText && !supportsText) return false
        if (required.requiresImages && !supportsImages) return false
        if (required.requiresAudio && !supportsAudio) return false
        if (required.requiresVideo && !supportsVideo) return false
        return true
    }

    fun missingModalitiesLabels(required: ModalityRequirement): List<String> = buildList {
        if (required.requiresText && !supportsText) add("texto")
        if (required.requiresImages && !supportsImages) add("imágenes")
        if (required.requiresAudio && !supportsAudio) add("audio")
        if (required.requiresVideo && !supportsVideo) add("vídeo")
    }
}

/**
 * Output and reasoning capabilities of a model.
 */
data class ModelGenerationCapabilities(
    val supportsStreaming: Boolean = true,
    val supportsToolCalling: Boolean = true,
    val supportsReasoning: Boolean = false,
    val supportsStructuredOutput: Boolean = true,
    val maxOutputTokens: Int = 8192
)

/**
 * Modalities required by a specific inference request.
 */
data class ModalityRequirement(
    val requiresText: Boolean = true,
    val requiresImages: Boolean = false,
    val requiresAudio: Boolean = false,
    val requiresVideo: Boolean = false
)

/**
 * Deterministic 9-step routing lifecycle stages.
 */
enum class RoutingStep(val stepNumber: Int, val label: String) {
    IDENTIFY_MODEL(1, "Identificar modelo solicitado"),
    DETERMINE_PROVIDER(2, "Determinar proveedor"),
    VERIFY_CREDENTIALS(3, "Verificar autenticación"),
    VERIFY_CAPABILITIES(4, "Verificar capacidades y modalidades"),
    BUILD_REQUEST(5, "Construir solicitud"),
    EXECUTE_REQUEST(6, "Ejecutar solicitud"),
    PROCESS_RESPONSE(7, "Procesar respuesta"),
    HANDLE_ERROR(8, "Gestionar errores"),
    UPDATE_UI_STATE(9, "Actualizar estado de interfaz")
}

enum class RoutingFailureReason {
    UNKNOWN_MODEL,
    MODEL_UNAVAILABLE,
    MISSING_CREDENTIALS,
    UNSUPPORTED_MODALITY,
    PROVIDER_RATE_OR_ERROR_LIMIT,
    COST_GUARD_BLOCKED,
    NO_FREE_MODEL_AVAILABLE
}

/**
 * Request input to the deterministic routing pipeline.
 */
data class RoutingRequest(
    val requestedModelId: String,
    val prompt: String = "",
    val modalities: ModalityRequirement = ModalityRequirement(),
    val freeFirstEnabled: Boolean? = null,
    val autoSelectBestFreeModel: Boolean? = null,
    val selectionProfile: SelectionProfile? = null,
    val estimatedPromptChars: Int = prompt.length,
    val hasAttachedDocument: Boolean = false
)

/**
 * Execution candidate produced by [com.example.jarvisai.data.ai.ModelRouter].
 */
data class RoutingCandidate(
    val model: CloudAiModel,
    val isFallback: Boolean,
    val fallbackReason: String? = null,
    val originalRequestedModelId: String = model.id,
    val selectionScore: Int = 0
)

/**
 * Result of steps 1-4 of the routing pipeline before HTTP execution.
 */
sealed interface RoutingPlan {
    data class Ready(
        val requestedModel: CloudAiModel,
        val candidates: List<RoutingCandidate>,
        val warnings: List<String> = emptyList(),
        val effectiveProfile: SelectionProfile = SelectionProfile.GENERAL,
        val freeFirstEnforced: Boolean = false
    ) : RoutingPlan

    data class Rejected(
        val requestedModelId: String,
        val resolvedModel: CloudAiModel?,
        val failedStep: RoutingStep,
        val reason: RoutingFailureReason,
        val userMessage: String,
        val effectiveProfile: SelectionProfile = SelectionProfile.GENERAL,
        val freeFirstEnforced: Boolean = false
    ) : RoutingPlan
}

/**
 * Transparent runtime execution metadata exposed to the UI so the user always sees
 * the exact model/provider executed, whether a controlled fallback occurred,
 * its cost tier, and the concrete model reported by OpenRouter (when available).
 */
data class ModelExecutionInfo(
    val requestedModelId: String,
    val requestedModelName: String,
    val actualModelId: String,
    val actualModelName: String,
    val actualProvider: ModelProvider,
    val isFallbackUsed: Boolean = false,
    val fallbackReason: String? = null,
    val currentStep: RoutingStep = RoutingStep.EXECUTE_REQUEST,
    val costTier: ModelCostTier = ModelCostTier.UNKNOWN,
    val freeFirstActive: Boolean = false,
    val selectionProfile: SelectionProfile = SelectionProfile.GENERAL,
    val resolvedRouterModelId: String? = null,
    val capabilityScore: Int = 0
)
