package com.example.jarvisai.data.ai

import com.example.jarvisai.domain.model.SelectionProfile

/**
 * Deterministic, zero-cost local task classifier that resolves [SelectionProfile.AUTO]
 * into the optimal capability profile for the incoming prompt.
 */
object TaskProfileDetector {

    private val codingKeywords = listOf(
        "código", "codigo", "code", "kotlin", "python", "java", "javascript", "typescript",
        "sql", "html", "css", "regex", "bug", "error", "stacktrace", "compila", "gradle",
        "refactor", "función", "funcion", "clase", "api", "endpoint", "json schema", "algoritmo",
        "script", "bash", "shell", "git ", "debug", "depura", "test unitario", "pruebas unitarias"
    )

    private val reasoningKeywords = listOf(
        "analiza", "razona", "demuestra", "explica paso a paso", "por qué", "compara",
        "estrategia", "arquitectura", "pros y contras", "evalúa", "evalua", "audita",
        "auditoría", "auditoria", "matemátic", "matematic", "ecuación", "ecuacion",
        "lógica", "logica", "deduce", "planifica", "optimiza", "diagnóstico", "diagnostico"
    )

    private val agentKeywords = listOf(
        "agente", "herramienta", "tool", "ejecuta", "abre ", "llama a", "envía", "envia",
        "agenda", "crea un evento", "recordatorio", "alarma", "temporizador", "busca en",
        "flujo de trabajo", "automatiza", "pasos para ejecutar", "json estructurado",
        "formato json", "esquema", "invoca"
    )

    // Use word-boundary matching so substrings inside normal words (e.g. "océaNO", "astroNOmía")
    // NEVER misclassify a GENERAL prompt as FAST and downgrade model capability!
    private val fastPhraseKeywords = listOf(
        "buenos días", "buenas tardes", "buenas noches", "resumen corto", "en una frase"
    )
    private val fastWordRegex = Regex(
        """(?<![\p{L}\p{N}])(hola|gracias|ok|vale|sí|si|no|traduce|rápido|rapido)(?![\p{L}\p{N}])"""
    )

    fun resolveProfile(
        requested: SelectionProfile,
        prompt: String,
        hasImage: Boolean = false,
        estimatedChars: Int = prompt.length,
        hasAttachedDocument: Boolean = false
    ): SelectionProfile {
        if (requested != SelectionProfile.AUTO) {
            // If user picked a text-only profile but attached an image, VISION takes precedence.
            return if (hasImage) SelectionProfile.VISION else requested
        }

        if (hasImage) return SelectionProfile.VISION
        if (estimatedChars >= 18_000 || (hasAttachedDocument && estimatedChars >= 4_000)) {
            return SelectionProfile.LONG_CONTEXT
        }

        val normalized = prompt.trim().lowercase()
        if (normalized.isEmpty()) return SelectionProfile.GENERAL

        if (containsAny(normalized, codingKeywords) || normalized.contains("```")) {
            return SelectionProfile.CODING
        }
        if (containsAny(normalized, agentKeywords)) {
            return SelectionProfile.AGENTS
        }
        if (containsAny(normalized, reasoningKeywords) || normalized.length >= 420) {
            return SelectionProfile.REASONING
        }
        if (normalized.length <= 65 && (containsAny(normalized, fastPhraseKeywords) || fastWordRegex.containsMatchIn(normalized))) {
            return SelectionProfile.FAST
        }

        return SelectionProfile.GENERAL
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean {
        return keywords.any { text.contains(it) }
    }
}
