package com.example.jarvisai.domain.model

enum class ModelProvider(
    val id: String,
    val displayName: String,
    val defaultEndpoint: String
) {
    GEMINI("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta"),
    NVIDIA("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1"),
    OPENROUTER("openrouter", "OpenRouter", "https://openrouter.ai/api/v1"),
    OPENAI("openai", "OpenAI / ChatGPT", "https://api.openai.com/v1"),
    DEEPSEEK("deepseek", "DeepSeek", "https://api.deepseek.com"),
    GROQ("groq", "Groq (Rápido)", "https://api.groq.com/openai/v1"),
    ANTHROPIC("anthropic", "Anthropic Claude", "https://api.anthropic.com/v1"),
    CUSTOM_OPENAI("custom", "Servidor Personalizado (OpenAI compatible)", "")
}

data class CloudAiModel(
    val id: String,
    val provider: ModelProvider,
    val name: String,
    val description: String,
    val defaultContextLength: Int = 128000,
    val supportsVision: Boolean = false,
    val availabilityStatus: ModelAvailabilityStatus = ModelAvailabilityStatus.ACTIVE,
    val modalities: ModelModalities = ModelModalities(
        supportsText = true,
        supportsImages = supportsVision
    ),
    val generationCapabilities: ModelGenerationCapabilities = ModelGenerationCapabilities(),
    val knownRestrictions: List<String> = emptyList(),
    val replacementModelId: String? = null,
    val costMetadata: ModelCostMetadata = ModelCostMetadata(
        costTier = if (availabilityStatus == ModelAvailabilityStatus.DEPRECATED) {
            ModelCostTier.UNAVAILABLE
        } else {
            ModelCostTier.UNKNOWN
        }
    ),
    val capabilityScores: ModelCapabilityScores = ModelCapabilityScores()
) {
    val supportsText: Boolean get() = modalities.supportsText
    val supportsImages: Boolean get() = modalities.supportsImages || supportsVision
    val supportsAudio: Boolean get() = modalities.supportsAudio
    val supportsVideo: Boolean get() = modalities.supportsVideo
    val isDeprecated: Boolean get() = availabilityStatus == ModelAvailabilityStatus.DEPRECATED
    val costTier: ModelCostTier get() = costMetadata.costTier
    val isFreeVerified: Boolean get() = costMetadata.isFreeVerified

    companion object {
        val ALL_MODELS: List<CloudAiModel>
            get() = ModelRegistry.ALL_MODELS

        /**
         * Resolves an exact model by ID without silent fallback.
         * Returns `null` when [id] is not registered or unknown.
         */
        fun findByIdOrNull(
            id: String,
            discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap()
        ): CloudAiModel? = ModelRegistry.findByIdOrNull(id, discoveredModelsByProvider)

        /**
         * Strict lookup by exact ID. Throws [IllegalArgumentException] if unknown
         * instead of silently returning an unrelated catalog model.
         */
        fun findById(id: String): CloudAiModel {
            return findByIdOrNull(id)
                ?: throw IllegalArgumentException("Modelo desconocido o no registrado: '$id'")
        }

        fun supportsVision(id: String): Boolean {
            return findByIdOrNull(id)?.supportsImages == true
        }
    }
}
