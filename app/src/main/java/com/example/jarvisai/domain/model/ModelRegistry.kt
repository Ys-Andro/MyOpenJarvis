package com.example.jarvisai.domain.model

/**
 * Single centralized registry of verified AI models across all supported providers.
 * Never invents models or silently substitutes an unknown ID with an unrelated default.
 */
object ModelRegistry {

    val DEFAULT_FALLBACK_PROVIDER_ORDER: List<String> = listOf(
        ModelProvider.GEMINI.id,
        ModelProvider.OPENAI.id,
        ModelProvider.ANTHROPIC.id,
        ModelProvider.NVIDIA.id,
        ModelProvider.OPENROUTER.id,
        ModelProvider.GROQ.id,
        ModelProvider.DEEPSEEK.id,
        ModelProvider.CUSTOM_OPENAI.id
    )

    val ALL_MODELS: List<CloudAiModel> = listOf(
        // ==========================================
        // Google Gemini
        // ==========================================
        CloudAiModel(
            id = "gemini-3.6-flash",
            provider = ModelProvider.GEMINI,
            name = "Gemini 3.6 Flash",
            description = "Recomendado: multimodal rápido, equilibrado y con ventana de 1M tokens",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 65_536
            )
        ),
        CloudAiModel(
            id = "gemini-helium",
            provider = ModelProvider.GEMINI,
            name = "Gemini Helium",
            description = "Máxima capacidad gratuita verificada en Google AI Studio: multimodal, razonamiento, código y 1M contexto",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 65_536
            ),
            knownRestrictions = listOf("Gratis solo en proyectos AI Studio sin facturación activada.")
        ),
        CloudAiModel(
            id = "gemini-3.8-flash",
            provider = ModelProvider.GEMINI,
            name = "Gemini 3.8 Flash",
            description = "Generación Flash reciente de Google con baja latencia y visión completa",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 65_536
            )
        ),
        CloudAiModel(
            id = "gemini-3.5-flash-lite",
            provider = ModelProvider.GEMINI,
            name = "Gemini 3.5 Flash-Lite",
            description = "Modelo ligero y económico para respuestas instantáneas y visión",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 65_536
            )
        ),
        CloudAiModel(
            id = "gemini-4-hydrogen",
            provider = ModelProvider.GEMINI,
            name = "Gemini 4 Hydrogen",
            description = "Modelo insignia de razonamiento avanzado, código y análisis multimodal",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 65_536
            )
        ),
        CloudAiModel(
            id = "gemini-2.0-flash",
            provider = ModelProvider.GEMINI,
            name = "Gemini 2.0 Flash (Legado)",
            description = "Modelo anterior de Google retirado; migrar a Gemini 3.6 Flash",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(
                supportsText = true,
                supportsImages = true,
                supportsAudio = true,
                supportsVideo = true
            ),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Modelo retirado por Google (junio 2026). Puede devolver error 404."),
            replacementModelId = "gemini-3.6-flash"
        ),

        // ==========================================
        // NVIDIA NIM
        // ==========================================
        CloudAiModel(
            id = "nvidia/nemotron-3-ultra-550b-a55b",
            provider = ModelProvider.NVIDIA,
            name = "Nemotron 3 Ultra 550B (NVIDIA)",
            description = "Cerebro principal MoE de NVIDIA: razonamiento profundo, agentes y planificación",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "nvidia/nemotron-3.5-super-vl-120b-a12b",
            provider = ModelProvider.NVIDIA,
            name = "Nemotron 3.5 Super VL 120B (NVIDIA)",
            description = "Modelo multimodal NVIDIA para capturas de pantalla, documentos visuales y agentes",
            defaultContextLength = 131_072,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Admite texto e imágenes; no admite audio ni vídeo.")
        ),
        CloudAiModel(
            id = "nvidia/nemotron-3.5-lightning-30b-a3b",
            provider = ModelProvider.NVIDIA,
            name = "Nemotron 3.5 Lightning 30B (NVIDIA)",
            description = "Modelo rápido NVIDIA NIM de baja latencia para conversación y comandos",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "moonshotai/kimi-k3.1-pro",
            provider = ModelProvider.NVIDIA,
            name = "Kimi K3.1 Pro (NVIDIA NIM)",
            description = "Contexto largo y razonamiento avanzado hospedado en NVIDIA NIM",
            defaultContextLength = 262_144,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "meta/llama-3.3-70b-instruct",
            provider = ModelProvider.NVIDIA,
            name = "Llama 3.3 70B Instruct (NVIDIA)",
            description = "Modelo abierto de propósito general acelerado en NVIDIA NIM",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "meta/llama-3.2-11b-vision-instruct",
            provider = ModelProvider.NVIDIA,
            name = "Llama 3.2 11B Vision (NVIDIA Legado)",
            description = "Endpoint anterior de visión en NVIDIA NIM; usar Nemotron 3.5 Super VL 120B",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = false,
                supportsReasoning = false,
                supportsStructuredOutput = false,
                maxOutputTokens = 4_096
            ),
            knownRestrictions = listOf("Endpoint gratuito de NVIDIA Build retirado; puede requerir despliegue propio."),
            replacementModelId = "nvidia/nemotron-3.5-super-vl-120b-a12b"
        ),

        // ==========================================
        // OpenAI
        // ==========================================
        CloudAiModel(
            id = "gpt-4.1",
            provider = ModelProvider.OPENAI,
            name = "GPT-4.1 (OpenAI)",
            description = "Modelo insignia OpenAI con ventana de 1M tokens, programación y visión",
            defaultContextLength = 1_000_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 32_768
            )
        ),
        CloudAiModel(
            id = "gpt-4.1-mini",
            provider = ModelProvider.OPENAI,
            name = "GPT-4.1 Mini (OpenAI)",
            description = "Rápido, económico, contexto 1M y análisis multimodal de imágenes",
            defaultContextLength = 1_000_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 32_768
            )
        ),
        CloudAiModel(
            id = "gpt-4o",
            provider = ModelProvider.OPENAI,
            name = "GPT-4o (OpenAI)",
            description = "Alta calidad de redacción y comprensión multimodal",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true, supportsAudio = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            )
        ),
        CloudAiModel(
            id = "gpt-4o-mini",
            provider = ModelProvider.OPENAI,
            name = "GPT-4o Mini (OpenAI)",
            description = "Rápido y práctico con soporte de imágenes",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            )
        ),

        // ==========================================
        // Anthropic Claude
        // ==========================================
        CloudAiModel(
            id = "claude-sonnet-5-5",
            provider = ModelProvider.ANTHROPIC,
            name = "Claude 5.5 Sonnet",
            description = "Equilibrio óptimo de Anthropic para redacción, código, agentes y visión",
            defaultContextLength = 1_000_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 32_768
            )
        ),
        CloudAiModel(
            id = "claude-haiku-5-5",
            provider = ModelProvider.ANTHROPIC,
            name = "Claude 5.5 Haiku",
            description = "Modelo Anthropic ultrarrápido con soporte de texto e imágenes",
            defaultContextLength = 200_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            )
        ),
        CloudAiModel(
            id = "claude-opus-5-5",
            provider = ModelProvider.ANTHROPIC,
            name = "Claude 5.5 Opus",
            description = "Máxima capacidad de razonamiento complejo y análisis visual de Anthropic",
            defaultContextLength = 1_000_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 32_768
            )
        ),
        CloudAiModel(
            id = "claude-3-5-sonnet-20241022",
            provider = ModelProvider.ANTHROPIC,
            name = "Claude 3.5 Sonnet (Legado)",
            description = "Versión anterior de Claude; se recomienda Claude 5.5 Sonnet",
            defaultContextLength = 200_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Modelo heredado de Anthropic. Recomendado actualizar a claude-sonnet-5-5."),
            replacementModelId = "claude-sonnet-5-5"
        ),

        // ==========================================
        // Groq
        // ==========================================
        CloudAiModel(
            id = "openai/gpt-oss-120b",
            provider = ModelProvider.GROQ,
            name = "GPT-OSS 120B (Groq)",
            description = "Respuestas completas y detalladas a gran velocidad (solo texto)",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "openai/gpt-oss-20b",
            provider = ModelProvider.GROQ,
            name = "GPT-OSS 20B (Groq)",
            description = "Conversación fluida y generación ultrarrápida (solo texto)",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "qwen/qwen3.8-27b",
            provider = ModelProvider.GROQ,
            name = "Qwen 3.8 27B (Groq)",
            description = "Modelo Groq multimodal actual (sucesor oficial de Qwen 3.6 27B) con soporte de texto e imágenes",
            defaultContextLength = 131_072,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Admite texto e imágenes (hasta 3 por solicitud); no admite audio ni vídeo.")
        ),
        CloudAiModel(
            id = "qwen/qwen3.6-27b",
            provider = ModelProvider.GROQ,
            name = "Qwen 3.6 27B (Groq Legado)",
            description = "Modelo Groq retirado; migrar a Qwen 3.8 27B",
            defaultContextLength = 131_072,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Retirado en Groq (septiembre 2026). Puede devolver error 400/404 model_decommissioned."),
            replacementModelId = "qwen/qwen3.8-27b"
        ),
        CloudAiModel(
            id = "llama-3.1-8b-instant",
            provider = ModelProvider.GROQ,
            name = "Llama 3.1 8B Instant (Groq Legado)",
            description = "Modelo Groq retirado; migrar a GPT-OSS 20B",
            defaultContextLength = 131_072,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Retirado en Groq (agosto 2026). Solo texto; puede devolver model_decommissioned."),
            replacementModelId = "openai/gpt-oss-20b"
        ),

        // ==========================================
        // DeepSeek
        // ==========================================
        CloudAiModel(
            id = "deepseek-v4-pro",
            provider = ModelProvider.DEEPSEEK,
            name = "DeepSeek V4 Pro",
            description = "Modelo insignia de DeepSeek para programación y razonamiento profundo",
            defaultContextLength = 128_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Solo texto: deepseek-v4-pro no admite imágenes, audio ni vídeo. Usa deepseek-flash para visión.")
        ),
        CloudAiModel(
            id = "deepseek-flash",
            provider = ModelProvider.DEEPSEEK,
            name = "DeepSeek Flash",
            description = "Conversación ágil, análisis de código y visión nativa en DeepSeek (V4.1 Flash)",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Admite texto e imágenes (JPEG, PNG, GIF, WebP); no admite audio ni vídeo.")
        ),
        CloudAiModel(
            id = "deepseek-chat",
            provider = ModelProvider.DEEPSEEK,
            name = "DeepSeek V3 (Legado)",
            description = "Identificador anterior de DeepSeek retirado; usar DeepSeek Flash",
            defaultContextLength = 64_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Retirado en julio 2026. Solo texto."),
            replacementModelId = "deepseek-flash"
        ),
        CloudAiModel(
            id = "deepseek-reasoner",
            provider = ModelProvider.DEEPSEEK,
            name = "DeepSeek R1 (Legado)",
            description = "Identificador anterior de DeepSeek retirado; usar DeepSeek V4 Pro",
            defaultContextLength = 64_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = false,
                supportsReasoning = true,
                supportsStructuredOutput = false,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Retirado en julio 2026. Solo texto."),
            replacementModelId = "deepseek-v4-pro"
        ),

        // ==========================================
        // OpenRouter
        // ==========================================
        CloudAiModel(
            id = "openrouter/free",
            provider = ModelProvider.OPENROUTER,
            name = "OpenRouter Free (Router dinámico)",
            description = "Selecciona automáticamente un modelo 100% gratuito compatible con la tarea y reporta el modelo real usado",
            defaultContextLength = 256_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("El modelo final varía según disponibilidad gratuita; Jarvis muestra el campo model real devuelto.")
        ),
        CloudAiModel(
            id = "nvidia/nemotron-3-ultra-550b-a55b:free",
            provider = ModelProvider.OPENROUTER,
            name = "Nemotron 3 Ultra 550B (Free)",
            description = "MoE frontera 550B gratuito en OpenRouter: razonamiento profundo, código, agentes y 1M contexto",
            defaultContextLength = 1_048_576,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes, audio ni vídeo.")
        ),
        CloudAiModel(
            id = "nvidia/nemotron-3.5-super-vl:free",
            provider = ModelProvider.OPENROUTER,
            name = "Nemotron 3.5 Super VL (Free)",
            description = "Multimodal gratuito en OpenRouter: visión, capturas, documentos, código y 1M contexto",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            ),
            knownRestrictions = listOf("Admite texto e imágenes; no admite audio ni vídeo.")
        ),
        CloudAiModel(
            id = "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free",
            provider = ModelProvider.OPENROUTER,
            name = "Nemotron 3 Nano Reasoning (Free)",
            description = "Razonamiento ligero y rápido gratuito en OpenRouter con soporte de herramientas",
            defaultContextLength = 262_144,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "openrouter/auto",
            provider = ModelProvider.OPENROUTER,
            name = "OpenRouter Automático",
            description = "Router inteligente oficial de OpenRouter entre proveedores",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = true,
                supportsStructuredOutput = true,
                maxOutputTokens = 16_384
            )
        ),
        CloudAiModel(
            id = "meta-llama/llama-3.3-70b-instruct",
            provider = ModelProvider.OPENROUTER,
            name = "Llama 3.3 70B (OpenRouter)",
            description = "Modelo abierto con sólido nivel de redacción (solo texto)",
            defaultContextLength = 128_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "anthropic/claude-3.5-sonnet",
            provider = ModelProvider.OPENROUTER,
            name = "Claude 3.5 Sonnet (OpenRouter)",
            description = "Redacción cuidada, código y visión vía OpenRouter",
            defaultContextLength = 200_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            )
        ),
        CloudAiModel(
            id = "deepseek/deepseek-r1",
            provider = ModelProvider.OPENROUTER,
            name = "DeepSeek R1 (OpenRouter)",
            description = "Análisis profundo y razonamiento paso a paso (solo texto)",
            defaultContextLength = 64_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = false,
                supportsReasoning = true,
                supportsStructuredOutput = false,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "deepseek/deepseek-chat",
            provider = ModelProvider.OPENROUTER,
            name = "DeepSeek V3 (OpenRouter)",
            description = "Conversación fluida y asistencia de código (solo texto)",
            defaultContextLength = 64_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "mistralai/mistral-large-2411",
            provider = ModelProvider.OPENROUTER,
            name = "Mistral Large (OpenRouter)",
            description = "Respuestas precisas con razonamiento avanzado (solo texto)",
            defaultContextLength = 128_000,
            supportsVision = false,
            availabilityStatus = ModelAvailabilityStatus.ACTIVE,
            modalities = ModelModalities(supportsText = true, supportsImages = false),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("Solo texto: no admite imágenes.")
        ),
        CloudAiModel(
            id = "google/gemini-2.0-flash-001",
            provider = ModelProvider.OPENROUTER,
            name = "Gemini 2.0 Flash (OpenRouter Legado)",
            description = "Ruta heredada hacia Gemini 2.0 Flash (retirado)",
            defaultContextLength = 1_048_576,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DEPRECATED,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("El modelo base Gemini 2.0 Flash fue retirado; usar openrouter/auto."),
            replacementModelId = "openrouter/auto"
        ),

        // ==========================================
        // Custom OpenAI-compatible Server
        // ==========================================
        CloudAiModel(
            id = "custom/default",
            provider = ModelProvider.CUSTOM_OPENAI,
            name = "Servidor Personalizado",
            description = "Usa tu propio endpoint compatible con OpenAI (Ollama, LM Studio, vLLM)",
            defaultContextLength = 128_000,
            supportsVision = true,
            availabilityStatus = ModelAvailabilityStatus.DYNAMIC,
            modalities = ModelModalities(supportsText = true, supportsImages = true),
            generationCapabilities = ModelGenerationCapabilities(
                supportsStreaming = true,
                supportsToolCalling = true,
                supportsReasoning = false,
                supportsStructuredOutput = true,
                maxOutputTokens = 8_192
            ),
            knownRestrictions = listOf("La compatibilidad multimodal depende del modelo cargado en tu servidor.")
        )
    ).map(ModelMetadataCatalog::enrich)

    private val byIdMap: Map<String, CloudAiModel> = ALL_MODELS.associateBy { it.id }

    /**
     * Returns all active catalog models with confirmed zero-cost FREE access.
     */
    fun freeModels(profile: SelectionProfile = SelectionProfile.GENERAL): List<CloudAiModel> {
        return ALL_MODELS
            .filter { it.costTier == ModelCostTier.FREE && it.availabilityStatus != ModelAvailabilityStatus.DEPRECATED }
            .sortedByDescending { it.capabilityScores.scoreFor(profile) }
    }

    /**
     * Exact lookup by ID. Unknown IDs return `null` unless they are `custom/...` or
     * explicitly discovered in [discoveredModelsByProvider]. Never substitutes an unrelated model.
     */
    fun findByIdOrNull(
        id: String,
        discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap()
    ): CloudAiModel? {
        val normalized = id.trim()
        if (normalized.isEmpty()) return null

        byIdMap[normalized]?.let { return it }

        if (normalized.startsWith("custom/") || normalized == "custom-openai-fallback") {
            return ModelMetadataCatalog.enrich(
                CloudAiModel(
                    id = normalized,
                    provider = ModelProvider.CUSTOM_OPENAI,
                    name = "Servidor Personalizado (${normalized.removePrefix("custom/")})",
                    description = "Modelo servido desde tu endpoint compatible con OpenAI",
                    defaultContextLength = 128_000,
                    supportsVision = true,
                    availabilityStatus = ModelAvailabilityStatus.DYNAMIC,
                    modalities = ModelModalities(supportsText = true, supportsImages = true),
                    knownRestrictions = listOf("La compatibilidad multimodal depende del servidor personalizado.")
                )
            )
        }

        // Check dynamically discovered models from provider /models responses
        for ((provider, modelIds) in discoveredModelsByProvider) {
            val matchedId = modelIds.firstOrNull { it == normalized } ?: continue
            val inferredVision = inferVisionSupport(provider, matchedId)
            return ModelMetadataCatalog.enrich(
                CloudAiModel(
                    id = matchedId,
                    provider = provider,
                    name = "$matchedId (${provider.displayName})",
                    description = "Modelo verificado dinámicamente desde /models de ${provider.displayName}",
                    defaultContextLength = 128_000,
                    supportsVision = inferredVision,
                    availabilityStatus = ModelAvailabilityStatus.DYNAMIC,
                    modalities = ModelModalities(
                        supportsText = true,
                        supportsImages = inferredVision,
                        supportsAudio = provider == ModelProvider.GEMINI || matchedId.contains("gpt-4o", ignoreCase = true),
                        supportsVideo = provider == ModelProvider.GEMINI
                    ),
                    knownRestrictions = listOf("Detectado vía catálogo en vivo del proveedor.")
                )
            )
        }

        return null
    }

    /**
     * Picks the highest-capability active model on [provider] satisfying [requiredModalities].
     * When [freeOnly] is true, strictly restricts to verified [ModelCostTier.FREE] models.
     */
    fun bestFallbackModelForProvider(
        provider: ModelProvider,
        requiredModalities: ModalityRequirement,
        discoveredIds: List<String> = emptyList(),
        excludedModelIds: Set<String> = emptySet(),
        freeOnly: Boolean = false,
        profile: SelectionProfile = SelectionProfile.GENERAL
    ): CloudAiModel? {
        val baseCandidates = ALL_MODELS.filter { candidate ->
            candidate.provider == provider &&
                candidate.id !in excludedModelIds &&
                candidate.availabilityStatus != ModelAvailabilityStatus.DEPRECATED &&
                candidate.modalities.supportsAll(requiredModalities) &&
                (!freeOnly || candidate.costTier == ModelCostTier.FREE)
        }
        val catalogCandidates = if (freeOnly) {
            baseCandidates.sortedByDescending { it.capabilityScores.scoreFor(profile) }
        } else {
            baseCandidates
        }

        if (discoveredIds.isNotEmpty() && provider != ModelProvider.CUSTOM_OPENAI) {
            val confirmed = catalogCandidates.firstOrNull { candidate ->
                candidate.id == "openrouter/auto" ||
                    candidate.id == "openrouter/free" ||
                    discoveredIds.any { it.equals(candidate.id, ignoreCase = true) }
            }
            if (confirmed != null) return confirmed

            // Check dynamic discovered models (honoring freeOnly strictly)
            val dynamicMatch = discoveredIds
                .filter { it !in excludedModelIds }
                .mapNotNull { findByIdOrNull(it, mapOf(provider to discoveredIds)) }
                .filter { candidate ->
                    candidate.modalities.supportsAll(requiredModalities) &&
                        (!freeOnly || candidate.costTier == ModelCostTier.FREE)
                }
                .maxByOrNull { it.capabilityScores.scoreFor(profile) }
            if (dynamicMatch != null) return dynamicMatch
            return null
        }

        return catalogCandidates.firstOrNull()
    }

    /**
     * Checks whether [model] is known to be available on its provider given optional live `/models` discovery.
     */
    fun isModelAvailableOnProvider(
        model: CloudAiModel,
        discoveredModelsByProvider: Map<ModelProvider, List<String>>
    ): Boolean {
        val discovered = discoveredModelsByProvider[model.provider].orEmpty()
        if (discovered.isEmpty()) return true
        if (model.provider == ModelProvider.CUSTOM_OPENAI ||
            model.id == "openrouter/auto" ||
            model.id == "openrouter/free"
        ) return true
        return discovered.any { it.equals(model.id, ignoreCase = true) }
    }

    private fun inferVisionSupport(provider: ModelProvider, modelId: String): Boolean {
        val lower = modelId.lowercase()
        return when (provider) {
            ModelProvider.GEMINI -> !lower.contains("embedding") && !lower.contains("embed") && !lower.contains("aqa") && !lower.contains("tts")
            ModelProvider.OPENAI -> lower.contains("gpt-4o") || lower.contains("gpt-4.1") || lower.contains("gpt-5") || lower.contains("vision") || lower.startsWith("o3") || lower.startsWith("o4")
            ModelProvider.ANTHROPIC -> lower.startsWith("claude-")
            ModelProvider.NVIDIA -> lower.contains("-vl") || lower.contains("vision")
            ModelProvider.GROQ -> !lower.contains("whisper") && !lower.contains("orpheus") && !lower.contains("guard") && (lower.contains("vision") || lower.contains("qwen3.8") || lower.contains("qwen3.6") || lower.contains("llama-4"))
            ModelProvider.DEEPSEEK -> lower == "deepseek-flash" || lower.contains("flash-vision") || lower.contains("vision") || lower.contains("-vl")
            ModelProvider.OPENROUTER -> lower == "openrouter/auto" || lower == "openrouter/free" || lower.contains("-vl") || lower.contains("vision") || lower.contains("claude") || lower.contains("gpt-4o") || lower.contains("gpt-4.1") || lower.contains("gemini") || lower.contains("deepseek-flash")
            ModelProvider.CUSTOM_OPENAI -> true
        }
    }
}
