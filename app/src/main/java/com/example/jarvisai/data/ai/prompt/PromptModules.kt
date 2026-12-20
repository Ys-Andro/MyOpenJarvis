package com.example.jarvisai.data.ai.prompt

import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.UserProfile

/**
 * Structured inputs for building the modular system prompt (Modules A-F).
 * Persistent memory is kept strictly separate from recent conversation history.
 */
data class PromptRequestContext(
    val userPrompt: String,
    val settings: GenerationSettings,
    val userProfile: UserProfile,
    val selectedAgent: Agent,
    val memoryBlock: String = "",
    val documentsBlock: String = "",
    val conversationHistory: List<Message> = emptyList(),
    val earlierContextSummary: String = "",
    val hasImage: Boolean = false,
    val hasAttachedDocument: Boolean = false,
    val isLiveVisionActive: Boolean = false,
    val observations: List<String> = emptyList(),
    val includeToolsOverride: Boolean? = null
)

/**
 * Result of assembling the 6 independent prompt modules:
 * A. IDENTIDAD
 * B. COMPORTAMIENTO
 * C. PERFIL
 * D. MEMORIA (persistent memories & relevant document fragments)
 * E. CONTEXTO DINÁMICO (current conversation state & turn metadata)
 * F. HERRAMIENTAS (device action capabilities, injected only when needed)
 */
data class AssembledSystemPrompt(
    val identity: String,
    val behavior: String,
    val profile: String,
    val memory: String,
    val dynamicContext: String,
    val tools: String,
    val securityNotice: String = "",
    val hasExternalContent: Boolean = false,
    val includesTools: Boolean = false,
    val usesCustomSystemPrompt: Boolean = false
) {
    /**
     * Joins all non-blank modules in deterministic order with clean separation
     * and zero duplication.
     */
    fun render(): String = listOf(
        identity,
        behavior,
        profile,
        memory,
        dynamicContext,
        tools,
        securityNotice
    )
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n\n")
}
