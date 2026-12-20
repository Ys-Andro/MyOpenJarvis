package com.example.jarvisai.data.rag

import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.MemoryItem
import kotlin.math.ln

/**
 * Lightweight hybrid retriever: exact terms + phrase overlap + title weight +
 * recency boost applied ONLY on matched items (or when explicitly recalling
 * general memories). Prevents unrelated documents/memories from saturating prompts.
 */
class RagRetriever(
    private val topKDocs: Int = 4,
    private val topKMemories: Int = 5
) {
    private val chunker = DocumentChunker()

    fun retrieveRelevantContext(
        query: String,
        documents: List<DocumentItem>,
        memories: List<MemoryItem>,
        allowRecencyFallbackForMemories: Boolean = false,
        allowFallbackForDocs: Boolean = false
    ): Pair<List<DocumentChunk>, List<MemoryItem>> {
        val normalizedQuery = normalize(query)
        val tokens = tokenize(normalizedQuery)
        val phrases = tokens.windowed(2, 1).map { it.joinToString(" ") }.toSet()

        val selectedChunks = if (documents.isNotEmpty() && tokens.isNotEmpty()) {
            val chunks = chunker.chunkDocuments(documents)
            val scoredChunks = chunks.map { chunk ->
                val title = normalize(chunk.documentTitle)
                val content = normalize(chunk.content)
                var score = 0.0

                tokens.forEach { token ->
                    if (title.contains(token)) score += 4.0
                    val occurrences = countOccurrences(content, token)
                    score += minOf(occurrences, 6) * 1.15
                }
                phrases.forEach { phrase ->
                    if (content.contains(phrase)) score += 2.5
                    if (title.contains(phrase)) score += 2.0
                }

                chunk.copy(score = score.toFloat())
            }.sortedByDescending { it.score }

            scoredChunks
                .filter { it.score > 0f }
                .distinctBy { "${it.documentId}:${it.chunkIndex}" }
                .take(topKDocs)
                .let { matched ->
                    if (matched.isEmpty() && allowFallbackForDocs) chunks.take(2) else matched
                }
        } else {
            emptyList()
        }

        val selectedMemories = if (memories.isNotEmpty()) {
            val scoredMemories = memories.map { memory ->
                val text = normalize("${memory.key} ${memory.value} ${memory.category}")
                var lexicalScore = 0.0
                tokens.forEach { token ->
                    if (text.contains(token)) lexicalScore += 2.0
                }
                phrases.forEach { phrase ->
                    if (text.contains(phrase)) lexicalScore += 1.5
                }
                val ageDays = ((System.currentTimeMillis() - memory.updatedAt).coerceAtLeast(0L) / 86_400_000L)
                val recencyBoost = 1.0 / ln((ageDays + 2).toDouble())
                Triple(memory, lexicalScore, lexicalScore + recencyBoost)
            }

            val matched = scoredMemories
                .filter { it.second > 0.0 }
                .sortedByDescending { it.third }
                .map { it.first }
                .take(topKMemories)

            if (matched.isEmpty() && allowRecencyFallbackForMemories) {
                memories.sortedByDescending { it.updatedAt }.take(minOf(topKMemories, 4))
            } else {
                matched
            }
        } else {
            emptyList()
        }

        return selectedChunks to selectedMemories
    }

    private fun tokenize(value: String): List<String> =
        value.split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
            .take(48)

    private fun normalize(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun countOccurrences(text: String, token: String): Int {
        var count = 0
        var index = 0
        while (true) {
            val found = text.indexOf(token, index)
            if (found < 0) return count
            count++
            index = found + token.length
        }
    }

    companion object {
        private val STOP_WORDS = setOf(
            "que", "con", "por", "para", "como", "pero", "mas", "este", "esta", "estos", "estas",
            "ese", "esa", "esos", "esas", "del", "las", "los", "una", "uno", "unos", "unas",
            "sobre", "entre", "desde", "hasta", "sin", "nos", "les", "sus", "muy", "hay", "fue",
            "son", "ser", "esta", "tengo", "puede", "puedes", "haz", "dime", "quiero", "favor",
            "the", "and", "for", "with", "that", "this", "from", "you", "your", "are", "have"
        )
    }
}
