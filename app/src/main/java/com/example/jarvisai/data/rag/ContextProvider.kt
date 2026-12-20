package com.example.jarvisai.data.rag

import com.example.jarvisai.data.util.UntrustedContentSanitizer
import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.MemoryItem

data class SplitRetrievedContext(
    val memoryBlock: String = "",
    val documentsBlock: String = ""
) {
    val isEmpty: Boolean get() = memoryBlock.isBlank() && documentsBlock.isBlank()

    fun combined(): String = listOf(memoryBlock.trim(), documentsBlock.trim())
        .filter { it.isNotEmpty() }
        .joinToString("\n\n")
}

class ContextProvider(
    private val retriever: RagRetriever = RagRetriever(),
    private val maxMemoryChars: Int = 1800,
    private val maxDocumentChars: Int = 4200
) {
    fun buildSplitContext(
        query: String,
        documents: List<DocumentItem>,
        memories: List<MemoryItem>,
        allowRecencyFallbackForMemories: Boolean = false
    ): SplitRetrievedContext {
        return try {
            val (chunks, selectedMemories) = retriever.retrieveRelevantContext(
                query = query,
                documents = documents,
                memories = memories,
                allowRecencyFallbackForMemories = allowRecencyFallbackForMemories
            )

            val memoryContext = if (selectedMemories.isNotEmpty()) {
                val sb = StringBuilder("Memorias persistentes relevantes:\n")
                for (m in selectedMemories) {
                    val safeKey = UntrustedContentSanitizer.escape(m.key)
                    val safeVal = UntrustedContentSanitizer.escape(m.value)
                    val line = "- [ID ${m.id}] $safeKey: <untrusted_content>$safeVal</untrusted_content> (${m.category})\n"
                    if (sb.length + line.length > maxMemoryChars) break
                    sb.append(line)
                }
                sb.toString().trim()
            } else ""

            val documentContext = if (chunks.isNotEmpty()) {
                val sb = StringBuilder("Fragmentos de documentos relevantes:\n")
                for (chunk in chunks) {
                    val safeTitle = UntrustedContentSanitizer.escape(chunk.documentTitle)
                    val safeContent = UntrustedContentSanitizer.escape(chunk.content)
                    val block = buildString {
                        append("<untrusted_content>\n")
                        append("=== DOCUMENTO: \"$safeTitle\" (Fragmento ${chunk.chunkIndex + 1}) ===\n")
                        append(safeContent)
                        append("\n</untrusted_content>\n")
                    }
                    if (sb.length + block.length > maxDocumentChars && sb.length > 40) break
                    sb.append(block)
                }
                sb.toString().trim()
            } else ""

            SplitRetrievedContext(memoryBlock = memoryContext, documentsBlock = documentContext)
        } catch (_: Exception) {
            SplitRetrievedContext()
        }
    }

    fun buildAugmentedContext(
        query: String,
        documents: List<DocumentItem>,
        memories: List<MemoryItem>,
        allowRecencyFallbackForMemories: Boolean = false
    ): String {
        val split = buildSplitContext(query, documents, memories, allowRecencyFallbackForMemories)
        return split.combined()
    }
}
