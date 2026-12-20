package com.example.jarvisai.domain.model

/**
 * Verified cost, quota, rate-limit, and capability scoring metadata for the FREE-FIRST engine.
 * Last verified against official provider docs on 2026-12-20.
 *
 * Honesty rules:
 * - Only models with a confirmed no-card / zero-auto-billing free tier are [ModelCostTier.FREE].
 * - OpenAI, Anthropic, DeepSeek, and `openrouter/auto` are ALWAYS [ModelCostTier.PAID].
 * - Unconfirmed models (e.g., `gemini-4-hydrogen`, custom endpoints) are [ModelCostTier.UNKNOWN].
 * - Retired/deprecated models are [ModelCostTier.UNAVAILABLE].
 */
object ModelMetadataCatalog {

    const val LAST_VERIFIED_DATE = "2026-12-20"

    private val costById: Map<String, ModelCostMetadata> = mapOf(
        // ==========================================
        // Google Gemini (AI Studio Free Tier)
        // ==========================================
        "gemini-helium" to ModelCostMetadata(
            costTier = ModelCostTier.FREE,
            inputCostPerMillionUsd = 0.0,
            outputCostPerMillionUsd = 0.0,
            freeAccessType = "Google AI Studio (nivel gratuito sin facturación automática; tarifa de pago ref. $1.50/$7.50 si se activa facturación)",
            quotaInfo = "Cuota gratuita diaria/por minuto de AI Studio (sin tarjeta)",
            rateLimitRpm = null,
            rateLimitRpd = null,
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "gemini-3.8-flash" to ModelCostMetadata(
            costTier = ModelCostTier.FREE,
            inputCostPerMillionUsd = 0.0,
            outputCostPerMillionUsd = 0.0,
            freeAccessType = "Google AI Studio (nivel gratuito; tarifa promo ref. $0.75/$3.75 si se activa facturación)",
            quotaInfo = "Cuota gratuita de AI Studio (sin tarjeta)",
            rateLimitRpm = null,
            rateLimitRpd = null,
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "gemini-3.6-flash" to ModelCostMetadata(
            costTier = ModelCostTier.FREE,
            inputCostPerMillionUsd = 0.0,
            outputCostPerMillionUsd = 0.0,
            freeAccessType = "Google AI Studio (nivel gratuito; en transición para apps nuevas)",
            quotaInfo = "Cuota gratuita de AI Studio (sin tarjeta)",
            rateLimitRpm = null,
            rateLimitRpd = null,
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "gemini-3.5-flash-lite" to ModelCostMetadata(
            costTier = ModelCostTier.FREE,
            inputCostPerMillionUsd = 0.0,
            outputCostPerMillionUsd = 0.0,
            freeAccessType = "Google AI Studio (nivel gratuito de mayor cuota diaria; ref. pago $0.30/$2.50)",
            quotaInfo = "Mayor límite diario gratuito en AI Studio",
            rateLimitRpm = null,
            rateLimitRpd = null,
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "gemini-4-hydrogen" to ModelCostMetadata(
            costTier = ModelCostTier.UNKNOWN,
            inputCostPerMillionUsd = null,
            outputCostPerMillionUsd = null,
            freeAccessType = "No confirmado en nivel gratuito",
            quotaInfo = "Acceso gratuito no verificado; bloqueado en modo FREE-FIRST",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "gemini-2.0-flash" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado (junio 2026)",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // NVIDIA NIM (build.nvidia.com Free Prototyping Tier)
        // ==========================================
        "nvidia/nemotron-3-ultra-550b-a55b" to nvidiaFreeMeta("Prototipado gratuito NVIDIA Build (~40 RPM, sin tarjeta)"),
        "nvidia/nemotron-3.5-super-vl-120b-a12b" to nvidiaFreeMeta("Prototipado gratuito NVIDIA Build (~40 RPM, visión, sin tarjeta)"),
        "nvidia/nemotron-3.5-lightning-30b-a3b" to nvidiaFreeMeta("Prototipado gratuito NVIDIA Build (~40 RPM, rápido, sin tarjeta)"),
        "moonshotai/kimi-k3.1-pro" to nvidiaFreeMeta("Prototipado gratuito NVIDIA Build (~40 RPM, 262K contexto, sin tarjeta)"),
        "meta/llama-3.3-70b-instruct" to nvidiaFreeMeta("Prototipado gratuito NVIDIA Build (~40 RPM, sin tarjeta)"),
        "meta/llama-3.2-11b-vision-instruct" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Endpoint gratuito retirado",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // Groq (Free Tier — 10 RPM / 100 RPD)
        // ==========================================
        "qwen/qwen3.8-27b" to groqFreeMeta(),
        "openai/gpt-oss-120b" to groqFreeMeta(),
        "openai/gpt-oss-20b" to groqFreeMeta(),
        "qwen/qwen3.6-27b" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado en Groq (septiembre 2026)",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "llama-3.1-8b-instant" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado en Groq (agosto 2026)",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // OpenRouter (Free Models + Router + Paid Models)
        // ==========================================
        "openrouter/free" to openRouterFreeMeta("Router dinámico gratuito OpenRouter (elige modelo $0 compatible)"),
        "nvidia/nemotron-3-ultra-550b-a55b:free" to openRouterFreeMeta("Endpoint :free de OpenRouter (1M contexto, MoE 550B)"),
        "nvidia/nemotron-3.5-super-vl:free" to openRouterFreeMeta("Endpoint :free de OpenRouter (1M contexto, visión + código)"),
        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free" to openRouterFreeMeta("Endpoint :free de OpenRouter (256K, razonamiento rápido)"),
        "openrouter/auto" to ModelCostMetadata(
            costTier = ModelCostTier.PAID,
            inputCostPerMillionUsd = null,
            outputCostPerMillionUsd = null,
            freeAccessType = "Router mixto (puede seleccionar modelos de pago)",
            quotaInfo = "Bloqueado en FREE-FIRST: usar openrouter/free",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "meta-llama/llama-3.3-70b-instruct" to paidMeta(0.10, 0.32, "OpenRouter de pago"),
        "anthropic/claude-3.5-sonnet" to paidMeta(3.00, 15.00, "OpenRouter de pago"),
        "deepseek/deepseek-r1" to paidMeta(0.55, 2.19, "OpenRouter de pago"),
        "deepseek/deepseek-chat" to paidMeta(0.27, 1.10, "OpenRouter de pago"),
        "mistralai/mistral-large-2411" to paidMeta(2.00, 6.00, "OpenRouter de pago"),
        "google/gemini-2.0-flash-001" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // OpenAI (ALWAYS PAID)
        // ==========================================
        "gpt-4.1" to paidMeta(2.00, 8.00, "API comercial de pago (OpenAI)"),
        "gpt-4.1-mini" to paidMeta(0.40, 1.60, "API comercial de pago (OpenAI)"),
        "gpt-4o" to paidMeta(2.50, 10.00, "API comercial de pago (OpenAI)"),
        "gpt-4o-mini" to paidMeta(0.15, 0.60, "API comercial de pago (OpenAI)"),

        // ==========================================
        // Anthropic (ALWAYS PAID)
        // ==========================================
        "claude-sonnet-5-5" to paidMeta(3.00, 15.00, "API comercial de pago (Anthropic)"),
        "claude-haiku-5-5" to paidMeta(0.80, 4.00, "API comercial de pago (Anthropic)"),
        "claude-opus-5-5" to paidMeta(15.00, 75.00, "API comercial de pago (Anthropic)"),
        "claude-3-5-sonnet-20241022" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Legado / retirado",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // DeepSeek (ALWAYS PAID)
        // ==========================================
        "deepseek-v4-pro" to paidMeta(0.55, 2.19, "API comercial de pago (DeepSeek)"),
        "deepseek-flash" to paidMeta(0.14, 0.56, "API comercial de pago (DeepSeek)"),
        "deepseek-chat" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado en DeepSeek (julio 2026)",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),
        "deepseek-reasoner" to ModelCostMetadata(
            costTier = ModelCostTier.UNAVAILABLE,
            freeAccessType = "Retirado en DeepSeek (julio 2026)",
            quotaInfo = "No disponible",
            lastVerifiedDate = LAST_VERIFIED_DATE
        ),

        // ==========================================
        // Custom OpenAI-compatible Server (UNKNOWN)
        // ==========================================
        "custom/default" to ModelCostMetadata(
            costTier = ModelCostTier.UNKNOWN,
            freeAccessType = "Depende de tu servidor externo",
            quotaInfo = "Costo no verificable automáticamente",
            lastVerifiedDate = LAST_VERIFIED_DATE
        )
    )

    private val scoresById: Map<String, ModelCapabilityScores> = mapOf(
        // Google Gemini
        "gemini-helium" to ModelCapabilityScores(
            general = 95, reasoning = 95, coding = 94, vision = 95, agents = 94, speed = 78, longContext = 97
        ),
        "gemini-3.8-flash" to ModelCapabilityScores(
            general = 91, reasoning = 88, coding = 89, vision = 92, agents = 89, speed = 90, longContext = 95
        ),
        "gemini-3.6-flash" to ModelCapabilityScores(
            general = 86, reasoning = 82, coding = 83, vision = 87, agents = 84, speed = 88, longContext = 92
        ),
        "gemini-3.5-flash-lite" to ModelCapabilityScores(
            general = 76, reasoning = 60, coding = 70, vision = 79, agents = 72, speed = 96, longContext = 88
        ),
        "gemini-4-hydrogen" to ModelCapabilityScores(
            general = 97, reasoning = 98, coding = 96, vision = 96, agents = 95, speed = 70, longContext = 98
        ),
        "gemini-2.0-flash" to ModelCapabilityScores(
            general = 40, reasoning = 30, coding = 35, vision = 40, agents = 35, speed = 40, longContext = 40
        ),

        // OpenRouter FREE models
        "nvidia/nemotron-3-ultra-550b-a55b:free" to ModelCapabilityScores(
            general = 93, reasoning = 96, coding = 94, vision = 0, agents = 93, speed = 64, longContext = 96
        ),
        "nvidia/nemotron-3.5-super-vl:free" to ModelCapabilityScores(
            general = 90, reasoning = 89, coding = 88, vision = 93, agents = 89, speed = 74, longContext = 94
        ),
        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free" to ModelCapabilityScores(
            general = 78, reasoning = 81, coding = 75, vision = 0, agents = 78, speed = 91, longContext = 80
        ),
        "openrouter/free" to ModelCapabilityScores(
            general = 82, reasoning = 79, coding = 78, vision = 80, agents = 80, speed = 76, longContext = 82
        ),

        // NVIDIA NIM direct
        "nvidia/nemotron-3-ultra-550b-a55b" to ModelCapabilityScores(
            general = 92, reasoning = 95, coding = 93, vision = 0, agents = 92, speed = 62, longContext = 74
        ),
        "nvidia/nemotron-3.5-super-vl-120b-a12b" to ModelCapabilityScores(
            general = 89, reasoning = 87, coding = 86, vision = 92, agents = 88, speed = 72, longContext = 74
        ),
        "nvidia/nemotron-3.5-lightning-30b-a3b" to ModelCapabilityScores(
            general = 77, reasoning = 64, coding = 72, vision = 0, agents = 73, speed = 93, longContext = 70
        ),
        "moonshotai/kimi-k3.1-pro" to ModelCapabilityScores(
            general = 88, reasoning = 90, coding = 89, vision = 0, agents = 86, speed = 66, longContext = 86
        ),
        "meta/llama-3.3-70b-instruct" to ModelCapabilityScores(
            general = 80, reasoning = 70, coding = 76, vision = 0, agents = 76, speed = 78, longContext = 70
        ),

        // Groq FREE models
        "qwen/qwen3.8-27b" to ModelCapabilityScores(
            general = 85, reasoning = 84, coding = 85, vision = 86, agents = 83, speed = 95, longContext = 72
        ),
        "openai/gpt-oss-120b" to ModelCapabilityScores(
            general = 87, reasoning = 88, coding = 87, vision = 0, agents = 85, speed = 92, longContext = 72
        ),
        "openai/gpt-oss-20b" to ModelCapabilityScores(
            general = 74, reasoning = 65, coding = 70, vision = 0, agents = 72, speed = 98, longContext = 70
        ),

        // Paid reference models (still scored for display & explicit non-FREE-FIRST mode)
        "gpt-4.1" to ModelCapabilityScores(general = 94, reasoning = 92, coding = 95, vision = 93, agents = 94, speed = 75, longContext = 96),
        "gpt-4.1-mini" to ModelCapabilityScores(general = 86, reasoning = 78, coding = 84, vision = 86, agents = 84, speed = 89, longContext = 94),
        "gpt-4o" to ModelCapabilityScores(general = 91, reasoning = 85, coding = 89, vision = 92, agents = 90, speed = 82, longContext = 74),
        "gpt-4o-mini" to ModelCapabilityScores(general = 80, reasoning = 68, coding = 77, vision = 82, agents = 78, speed = 92, longContext = 72),
        "claude-sonnet-5-5" to ModelCapabilityScores(general = 96, reasoning = 95, coding = 97, vision = 94, agents = 96, speed = 78, longContext = 96),
        "claude-haiku-5-5" to ModelCapabilityScores(general = 85, reasoning = 76, coding = 84, vision = 85, agents = 84, speed = 94, longContext = 82),
        "claude-opus-5-5" to ModelCapabilityScores(general = 98, reasoning = 98, coding = 98, vision = 95, agents = 98, speed = 62, longContext = 97),
        "deepseek-v4-pro" to ModelCapabilityScores(general = 92, reasoning = 95, coding = 95, vision = 0, agents = 89, speed = 70, longContext = 74),
        "deepseek-flash" to ModelCapabilityScores(general = 86, reasoning = 78, coding = 85, vision = 85, agents = 82, speed = 90, longContext = 74),
        "openrouter/auto" to ModelCapabilityScores(general = 88, reasoning = 86, coding = 86, vision = 86, agents = 86, speed = 78, longContext = 80),
        "meta-llama/llama-3.3-70b-instruct" to ModelCapabilityScores(general = 80, reasoning = 70, coding = 76, vision = 0, agents = 76, speed = 76, longContext = 70),
        "anthropic/claude-3.5-sonnet" to ModelCapabilityScores(general = 90, reasoning = 86, coding = 92, vision = 89, agents = 89, speed = 75, longContext = 80),
        "deepseek/deepseek-r1" to ModelCapabilityScores(general = 88, reasoning = 93, coding = 90, vision = 0, agents = 70, speed = 62, longContext = 62),
        "deepseek/deepseek-chat" to ModelCapabilityScores(general = 84, reasoning = 76, coding = 83, vision = 0, agents = 80, speed = 80, longContext = 62),
        "mistralai/mistral-large-2411" to ModelCapabilityScores(general = 84, reasoning = 76, coding = 81, vision = 0, agents = 80, speed = 76, longContext = 72)
    )

    fun enrich(model: CloudAiModel): CloudAiModel {
        val meta = costById[model.id] ?: defaultCostFor(model)
        val scores = scoresById[model.id] ?: defaultScoresFor(model)
        return model.copy(
            costMetadata = meta,
            capabilityScores = scores
        )
    }

    fun defaultCostFor(model: CloudAiModel): ModelCostMetadata {
        if (model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED) {
            return ModelCostMetadata(
                costTier = ModelCostTier.UNAVAILABLE,
                freeAccessType = "Retirado / no disponible",
                quotaInfo = "No disponible",
                lastVerifiedDate = LAST_VERIFIED_DATE
            )
        }
        // Only OpenRouter explicit `:free` suffix or `openrouter/free` router are auto-classified as FREE.
        if (model.provider == ModelProvider.OPENROUTER &&
            (model.id == "openrouter/free" || model.id.endsWith(":free", ignoreCase = true))
        ) {
            return openRouterFreeMeta("Endpoint :free detectado dinámicamente en OpenRouter")
        }
        // Paid-only providers are never treated as UNKNOWN-possibly-free; mark explicitly PAID.
        if (model.provider == ModelProvider.OPENAI ||
            model.provider == ModelProvider.ANTHROPIC ||
            model.provider == ModelProvider.DEEPSEEK
        ) {
            return paidMeta(null, null, "Proveedor comercial de pago (${model.provider.displayName})")
        }
        return ModelCostMetadata(
            costTier = ModelCostTier.UNKNOWN,
            freeAccessType = "No verificado",
            quotaInfo = "Costo no confirmado; bloqueado automáticamente en FREE-FIRST",
            lastVerifiedDate = LAST_VERIFIED_DATE
        )
    }

    fun defaultScoresFor(model: CloudAiModel): ModelCapabilityScores {
        val hasVision = model.supportsImages
        val hasReasoning = model.generationCapabilities.supportsReasoning
        val hasTools = model.generationCapabilities.supportsToolCalling
        return ModelCapabilityScores(
            general = 60,
            reasoning = if (hasReasoning) 72 else 45,
            coding = 58,
            vision = if (hasVision) 68 else 0,
            agents = if (hasTools) 62 else 40,
            speed = 65,
            longContext = if (model.defaultContextLength >= 500_000) 85 else 60
        )
    }

    private fun openRouterFreeMeta(accessType: String) = ModelCostMetadata(
        costTier = ModelCostTier.FREE,
        inputCostPerMillionUsd = 0.0,
        outputCostPerMillionUsd = 0.0,
        freeAccessType = accessType,
        quotaInfo = "~20 RPM · ~50 req/día (hasta ~1000/día con historial ≥$10)",
        rateLimitRpm = 20,
        rateLimitRpd = 50,
        lastVerifiedDate = LAST_VERIFIED_DATE
    )

    private fun groqFreeMeta() = ModelCostMetadata(
        costTier = ModelCostTier.FREE,
        inputCostPerMillionUsd = 0.0,
        outputCostPerMillionUsd = 0.0,
        freeAccessType = "Groq nivel gratuito por organización (sin facturación automática)",
        quotaInfo = "10 RPM · 100 RPD · 8K TPM · 200K TPD",
        rateLimitRpm = 10,
        rateLimitRpd = 100,
        lastVerifiedDate = LAST_VERIFIED_DATE
    )

    private fun nvidiaFreeMeta(accessType: String) = ModelCostMetadata(
        costTier = ModelCostTier.FREE,
        inputCostPerMillionUsd = 0.0,
        outputCostPerMillionUsd = 0.0,
        freeAccessType = accessType,
        quotaInfo = "~40 RPM (sin tarjeta; devuelve HTTP 429 al exceder límite)",
        rateLimitRpm = 40,
        rateLimitRpd = null,
        lastVerifiedDate = LAST_VERIFIED_DATE
    )

    private fun paidMeta(
        inputUsd: Double?,
        outputUsd: Double?,
        accessType: String
    ) = ModelCostMetadata(
        costTier = ModelCostTier.PAID,
        inputCostPerMillionUsd = inputUsd,
        outputCostPerMillionUsd = outputUsd,
        freeAccessType = accessType,
        quotaInfo = "Requiere saldo o facturación activa (excluido de FREE-FIRST)",
        lastVerifiedDate = LAST_VERIFIED_DATE
    )
}
