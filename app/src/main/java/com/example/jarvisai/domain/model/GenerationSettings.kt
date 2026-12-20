package com.example.jarvisai.domain.model

data class GenerationSettings(
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f,
    val topK: Int = 40,
    val maxTokens: Int = 2048,
    val contextWindow: Int = 128000,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val autoTts: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 0.85f,
    val androidVoiceName: String = ""
) {
    val hasCustomSystemPrompt: Boolean
        get() = systemPrompt.isNotBlank() && !isDefaultSystemPrompt(systemPrompt)

    companion object {
        const val LEGACY_DEFAULT_SYSTEM_PROMPT =
            "You are Jarvis, an intelligent, helpful, and concise AI assistant."
        const val DEFAULT_SYSTEM_PROMPT =
            "Sé claro, útil, natural y directo, adaptando la profundidad a cada consulta."

        fun isDefaultSystemPrompt(prompt: String): Boolean {
            val normalized = prompt.trim()
            return normalized.isEmpty() ||
                normalized.equals(DEFAULT_SYSTEM_PROMPT, ignoreCase = true) ||
                normalized.equals(LEGACY_DEFAULT_SYSTEM_PROMPT, ignoreCase = true)
        }
    }
}
