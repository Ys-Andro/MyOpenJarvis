package com.example.jarvisai.presentation.chat

import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.Role
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure formatting and sanitization helpers for chat messages and exports.
 */
internal object ChatMessageFormatter {

    private val JARVIS_ACTION_REGEX = Regex("\\[JARVIS_ACTION:\\s*\\{[\\s\\S]*?\\}\\]")
    private val JSON_ACTION_BLOCK_REGEX = Regex("```(?:json)?\\s*\\{[\\s\\S]*?\"action\"[\\s\\S]*?\\}\\s*```")
    private val MULTI_NEWLINE_REGEX = Regex("\\n{3,}")

    fun buildCleanConversationHistory(
        messages: List<Message>,
        excludeIds: Set<String>
    ): List<Message> = messages.filter { msg ->
        msg.id !in excludeIds && msg.content.isNotBlank() && !msg.isStreaming
    }

    fun sanitizeAssistantResponse(text: String): String = text
        .replace(JARVIS_ACTION_REGEX, "")
        .replace(JSON_ACTION_BLOCK_REGEX, "")
        .replace(MULTI_NEWLINE_REGEX, "\n\n")
        .trim()

    fun wrapDocumentPrompt(
        prompt: String,
        docTitle: String?,
        docType: String?,
        docContent: String?
    ): String = if (!docContent.isNullOrBlank()) {
        buildString {
            append("[DOCUMENTO ADJUNTO: $docTitle ($docType)]\n$docContent\n\n")
            append("Pregunta o instrucción sobre el documento: $prompt")
        }
    } else {
        prompt
    }

    fun formatConversationExport(conversation: Conversation?, messages: List<Message>): String {
        val sb = StringBuilder()
        sb.append("=== CONVERSACIÓN: ${conversation?.title ?: "Jarvis AI Chat"} ===\n")
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        sb.append("Fecha: $dateStr\n\n")

        for (msg in messages) {
            val roleName = if (msg.role == Role.USER) "USUARIO" else "JARVIS"
            sb.append("[$roleName]\n")
            if (msg.imageUri != null) {
                sb.append("(Imagen adjunta)\n")
            }
            sb.append("${msg.content}\n\n")
        }
        return sb.toString()
    }
}
