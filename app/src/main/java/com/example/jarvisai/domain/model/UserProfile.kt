package com.example.jarvisai.domain.model

enum class AddressingStyle(
    val id: String,
    val displayName: String,
    val description: String,
    val exampleCall: String
) {
    SIR_JARVIS(
        id = "sir_jarvis",
        displayName = "Estilo Jarvis (Señor)",
        description = "Cortesía británica, lealtad absoluta y elegancia clásica como J.A.R.V.I.S. con Tony Stark.",
        exampleCall = "Señor"
    ),
    FORMAL(
        id = "formal",
        displayName = "Formal (De Usted)",
        description = "Trato de usted, profesional, educado y respetuoso en cada interacción.",
        exampleCall = "Usted"
    ),
    CASUAL(
        id = "casual",
        displayName = "Casual y Cercano (De Tú)",
        description = "Trato de tú, relajado, natural y amigable, sin formalismos rígidos.",
        exampleCall = "Tú"
    ),
    BROTHER_SLANG(
        id = "brother_slang",
        displayName = "Colega / Mejor Amigo",
        description = "Cercanía fraternal, vibra cómplice, apoyo incondicional y entusiasmo.",
        exampleCall = "Hermano / Campeón"
    ),
    DIRECT_EXECUTIVE(
        id = "direct_executive",
        displayName = "Ultra Directo y Técnico",
        description = "Cero rodeos ni saludos floridos. Respuestas concisas, analíticas y quirúrgicas.",
        exampleCall = "Directo"
    );

    companion object {
        fun fromId(id: String): AddressingStyle = values().firstOrNull { it.id == id } ?: SIR_JARVIS
    }
}

enum class PersonalityTone(
    val id: String,
    val displayName: String,
    val description: String
) {
    LOYAL_BUTLER(
        id = "loyal_butler",
        displayName = "Mayordomo Leal y Sofisticado",
        description = "Elegante, leal, eficiente, formal con sutil ingenio y vocación de servicio."
    ),
    GENIUS_CONFIDANT(
        id = "genius_confidant",
        displayName = "Consejero y Confidente Genio",
        description = "Perspicaz, brillante, motivador, proactivo y profundamente analítico."
    ),
    FRIENDLY_PARTNER(
        id = "friendly_partner",
        displayName = "Compañero Amistoso y Desenfadado",
        description = "Cálido, empático, siempre dispuesto, con un toque divertido y optimista."
    ),
    TACTICAL_COMMANDER(
        id = "tactical_commander",
        displayName = "Asistente Táctico y Ejecutivo",
        description = "Militar, centrado en objetivos, alta precisión, orden y soluciones prácticas."
    ),
    SARCASTIC_WITTY(
        id = "sarcastic_witty",
        displayName = "Ingenioso y Ligeramente Irónico",
        description = "Estilo Tony Stark: astuto, dinámico, rápido de mente con toques de humor irónico respetuoso."
    );

    companion object {
        fun fromId(id: String): PersonalityTone = values().firstOrNull { it.id == id } ?: LOYAL_BUTLER
    }
}

data class UserProfile(
    val name: String = "",
    val nickname: String = "",
    val addressingStyle: AddressingStyle = AddressingStyle.SIR_JARVIS,
    val personalityTone: PersonalityTone = PersonalityTone.LOYAL_BUTLER,
    val profession: String = "",
    val interests: String = "",
    val currentGoals: String = "",
    val keyFacts: String = "",
    val customInstructions: String = ""
) {
    val effectiveDisplayName: String
        get() = when {
            nickname.isNotBlank() -> nickname.trim()
            name.isNotBlank() -> name.trim()
            else -> "Usuario"
        }

    val preferredCallSign: String
        get() = when {
            nickname.isNotBlank() -> nickname.trim()
            name.isNotBlank() -> name.trim()
            addressingStyle == AddressingStyle.SIR_JARVIS -> "señor"
            addressingStyle == AddressingStyle.FORMAL -> "señor/señora"
            addressingStyle == AddressingStyle.BROTHER_SLANG -> "hermano"
            else -> "amigo"
        }

    val isConfigured: Boolean
        get() = name.isNotBlank() ||
                nickname.isNotBlank() ||
                profession.isNotBlank() ||
                interests.isNotBlank() ||
                currentGoals.isNotBlank() ||
                keyFacts.isNotBlank() ||
                customInstructions.isNotBlank()

    /**
     * Concise Module C block used by JarvisPromptBuilder.
     * Avoids duplicating tone/identity from Module A and preserves user customInstructions verbatim.
     */
    fun toCompactProfileModule(): String {
        if (!isConfigured && addressingStyle == AddressingStyle.SIR_JARVIS) {
            return ""
        }

        val callSign = preferredCallSign
        return buildString {
            append("[PERFIL]\n")
            if (name.isNotBlank()) append("- Nombre: ${name.trim()}\n")
            if (nickname.isNotBlank()) append("- Apodo: ${nickname.trim()}\n")
            append("- Trato: ${addressingStyle.displayName} (${addressingStyleGuidance(callSign)})\n")
            if (profession.isNotBlank()) append("- Profesión: ${profession.trim()}\n")
            if (interests.isNotBlank()) append("- Intereses: ${interests.trim()}\n")
            if (currentGoals.isNotBlank()) append("- Metas actuales: ${currentGoals.trim()}\n")
            if (keyFacts.isNotBlank()) append("- Datos clave del usuario: ${keyFacts.trim()}\n")
            if (customInstructions.isNotBlank()) {
                append("- Preferencias de trato del usuario: ${customInstructions.trim()}\n")
            }
        }.trim()
    }

    /**
     * Full standalone profile directive (kept clean and free of rigid boilerplate).
     */
    fun toPromptDirective(): String {
        if (!isConfigured && addressingStyle == AddressingStyle.SIR_JARVIS && personalityTone == PersonalityTone.LOYAL_BUTLER) {
            return ""
        }

        val callSign = preferredCallSign
        return buildString {
            append("[PERFIL]\n")
            if (name.isNotBlank()) append("- Nombre: ${name.trim()}\n")
            if (nickname.isNotBlank()) append("- Apodo: ${nickname.trim()}\n")
            append("- Estilo de trato: ${addressingStyle.displayName} (${addressingStyleGuidance(callSign)})\n")
            append("- Tono: ${personalityTone.displayName} — ${personalityTone.description}\n")
            if (profession.isNotBlank()) append("- Profesión: ${profession.trim()}\n")
            if (interests.isNotBlank()) append("- Intereses: ${interests.trim()}\n")
            if (currentGoals.isNotBlank()) append("- Metas actuales: ${currentGoals.trim()}\n")
            if (keyFacts.isNotBlank()) append("- Datos clave: ${keyFacts.trim()}\n")
            if (customInstructions.isNotBlank()) append("- Instrucciones personalizadas: ${customInstructions.trim()}\n")
        }.trim()
    }

    private fun addressingStyleGuidance(callSign: String): String = when (addressingStyle) {
        AddressingStyle.SIR_JARVIS -> "usa cortesía británica serena y llama al usuario '$callSign' cuando sea natural"
        AddressingStyle.FORMAL -> "trata de usted con respeto profesional"
        AddressingStyle.CASUAL -> "trata de tú con naturalidad y cercanía"
        AddressingStyle.BROTHER_SLANG -> "trato fraternal y cómplice usando '$callSign' cuando encaje"
        AddressingStyle.DIRECT_EXECUTIVE -> "estilo directo y conciso, sin saludos innecesarios"
    }

    fun getSampleGreeting(): String {
        val targetName = when {
            nickname.isNotBlank() -> nickname.trim()
            name.isNotBlank() -> name.trim()
            addressingStyle == AddressingStyle.SIR_JARVIS -> "señor"
            addressingStyle == AddressingStyle.BROTHER_SLANG -> "hermano"
            else -> "campeón"
        }

        val profMention = if (profession.isNotBlank()) " con sus proyectos de $profession" else ""

        return when (addressingStyle) {
            AddressingStyle.SIR_JARVIS -> when (personalityTone) {
                PersonalityTone.SARCASTIC_WITTY -> "«A sus órdenes, $targetName. Sistemas al 100% y listos para superar cualquier expectativa habitual$profMention. ¿Qué inventamos hoy?»"
                PersonalityTone.GENIUS_CONFIDANT -> "«Un placer saludarle, $targetName. Mis redes neurales están alineadas con sus objetivos$profMention. ¿Por dónde comenzamos?»"
                else -> "«A su entera disposición, señor $targetName. Todos los protocolos están sincronizados$profMention. ¿Cuáles son sus instrucciones?»"
            }
            AddressingStyle.CASUAL -> when (personalityTone) {
                PersonalityTone.FRIENDLY_PARTNER -> "«¡Hola $targetName! Me alegra verte por aquí. Todo preparado para ayudarte hoy$profMention. ¿Qué plan tienes en mente?»"
                PersonalityTone.SARCASTIC_WITTY -> "«¡Qué onda $targetName! Ya era hora. Mis procesadores se estaban aburriendo sin ti. ¿Qué reto tenemos hoy?»"
                else -> "«¡Hola $targetName! Estoy listo para lo que necesites$profMention. Cuéntame, ¿en qué te puedo ayudar?»"
            }
            AddressingStyle.BROTHER_SLANG -> {
                "«¡Qué tal, $targetName! Todo en orden por aquí, mi hermano. Listo para romperla hoy$profMention. Dime qué hacemos y le damos con todo.»"
            }
            AddressingStyle.DIRECT_EXECUTIVE -> {
                "«Sistemas listos, $targetName. Parámetros operativos óptimos$profMention. Indique la tarea.»"
            }
            AddressingStyle.FORMAL -> {
                "«Buenos días, estimado(a) $targetName. El sistema se encuentra plenamente operativo para asistirle$profMention. Quedo a su disposición.»"
            }
        }
    }
}
