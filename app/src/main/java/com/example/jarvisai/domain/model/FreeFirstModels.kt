package com.example.jarvisai.domain.model

/**
 * Strict cost classification for zero-cost enforcement.
 * Only [FREE] models are permitted in automatic FREE-FIRST routing.
 */
enum class ModelCostTier(val displayLabel: String) {
    FREE("GRATIS"),
    PAID("DE PAGO"),
    UNKNOWN("NO VERIFICADO"),
    UNAVAILABLE("NO DISPONIBLE");

    val isAllowedInFreeFirst: Boolean get() = this == FREE
}

/**
 * Task-specific automatic selection profiles for FREE-FIRST routing.
 */
enum class SelectionProfile(
    val id: String,
    val displayLabel: String,
    val shortLabel: String,
    val description: String
) {
    AUTO(
        id = "auto",
        displayLabel = "Automático (según tarea)",
        shortLabel = "AUTO",
        description = "Detecta si la solicitud es conversación, razonamiento, código, visión, agente, rápida o contexto largo."
    ),
    GENERAL(
        id = "general",
        displayLabel = "Conversación general",
        shortLabel = "General",
        description = "Prioriza inteligencia general, comprensión y calidad de respuesta."
    ),
    REASONING(
        id = "reasoning",
        displayLabel = "Razonamiento avanzado",
        shortLabel = "Razonamiento",
        description = "Prioriza modelos gratuitos con razonamiento profundo paso a paso."
    ),
    CODING(
        id = "coding",
        displayLabel = "Programación",
        shortLabel = "Código",
        description = "Prioriza generación, análisis y depuración de código."
    ),
    VISION(
        id = "vision",
        displayLabel = "Visión",
        shortLabel = "Visión",
        description = "Prioriza modelos gratuitos capaces de analizar imágenes y documentos visuales."
    ),
    AGENTS(
        id = "agents",
        displayLabel = "Agentes",
        shortLabel = "Agentes",
        description = "Prioriza tool calling, salida JSON estructurada y tareas multipaso."
    ),
    FAST(
        id = "fast",
        displayLabel = "Respuestas rápidas",
        shortLabel = "Rápida",
        description = "Prioriza velocidad y baja latencia para tareas sencillas."
    ),
    LONG_CONTEXT(
        id = "long_context",
        displayLabel = "Contextos extensos",
        shortLabel = "Contexto",
        description = "Prioriza modelos gratuitos con las mayores ventanas de contexto."
    );

    companion object {
        fun fromId(id: String?): SelectionProfile {
            return entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: AUTO
        }
    }
}

/**
 * Verified cost, quota, and rate-limit metadata for a model entry.
 */
data class ModelCostMetadata(
    val costTier: ModelCostTier = ModelCostTier.UNKNOWN,
    val inputCostPerMillionUsd: Double? = null,
    val outputCostPerMillionUsd: Double? = null,
    val freeAccessType: String = "No verificado",
    val quotaInfo: String = "Sin cuota gratuita confirmada",
    val rateLimitRpm: Int? = null,
    val rateLimitRpd: Int? = null,
    val lastVerifiedDate: String = "2026-12-20"
) {
    val isFreeVerified: Boolean get() = costTier == ModelCostTier.FREE
}

/**
 * Relative capability profile (0..100) used by the FREE-FIRST router so it picks
 * the most capable compatible free model instead of blind round-robin or cheapest-first.
 */
data class ModelCapabilityScores(
    val general: Int = 50,
    val reasoning: Int = 40,
    val coding: Int = 40,
    val vision: Int = 0,
    val agents: Int = 40,
    val speed: Int = 50,
    val longContext: Int = 40
) {
    fun scoreFor(profile: SelectionProfile): Int = when (profile) {
        SelectionProfile.AUTO, SelectionProfile.GENERAL -> general
        SelectionProfile.REASONING -> reasoning
        SelectionProfile.CODING -> coding
        SelectionProfile.VISION -> vision
        SelectionProfile.AGENTS -> agents
        SelectionProfile.FAST -> speed
        SelectionProfile.LONG_CONTEXT -> longContext
    }

    fun dominantLabel(): String {
        val ranked = listOf(
            "Razonamiento" to reasoning,
            "Código" to coding,
            "Visión" to vision,
            "Agentes" to agents,
            "Velocidad" to speed,
            "Contexto largo" to longContext,
            "General" to general
        ).maxByOrNull { it.second }
        return ranked?.first ?: "General"
    }
}

/**
 * Lightweight snapshot of a ranked free alternative for UI transparency.
 */
data class FreeAlternativeSummary(
    val modelId: String,
    val modelName: String,
    val provider: ModelProvider,
    val score: Int,
    val capabilityScore: Int,
    val contextLength: Int,
    val costTier: ModelCostTier,
    val availabilityStatus: ModelAvailabilityStatus,
    val quotaInfo: String,
    val isReady: Boolean,
    val unavailableReason: String? = null
)

/**
 * Decision produced by [com.example.jarvisai.data.ai.CostGuard] prior to any network call.
 */
sealed interface CostGuardDecision {
    data class Allowed(val model: CloudAiModel) : CostGuardDecision
    data class Blocked(
        val model: CloudAiModel,
        val reason: String
    ) : CostGuardDecision
}
