package com.example.jarvisai.data.rag

import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.MemoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RagRetrieverAndMemoryTest {

    @Test
    fun documentChunker_splitsLongTextWithOverlap_andSkipsBlankDocuments() {
        val chunker = DocumentChunker(maxChunkChars = 100, overlapChars = 20)
        val longText = (1..26).joinToString(" ") { "palabra$it" } // > 200 chars
        val docs = listOf(
            DocumentItem(id = 1L, title = "Guía", content = longText, fileType = "txt", createdAt = 1L),
            DocumentItem(id = 2L, title = "Vacío", content = "   \n  ", fileType = "txt", createdAt = 2L)
        )

        val chunks = chunker.chunkDocuments(docs)

        assertTrue("Se esperaban múltiples fragmentos", chunks.size >= 3)
        assertTrue("Los documentos vacíos no deben generar fragmentos", chunks.none { it.documentId == 2L })
        assertEquals(listOf(0, 1, 2), chunks.take(3).map { it.chunkIndex })
        // Verify overlap between chunk 0 tail and chunk 1 head
        val tail = chunks[0].content.takeLast(12)
        assertTrue("El siguiente fragmento debe contener solapamiento con el anterior", chunks[1].content.contains(tail))
    }

    @Test
    fun ragRetriever_matchesDocumentsAndMemories_withAccentNormalizationAndTitleBoost() {
        val retriever = RagRetriever(topKDocs = 2, topKMemories = 2)
        val now = System.currentTimeMillis()
        val docs = listOf(
            DocumentItem(id = 10L, title = "Configuración Kotlin", content = "Arquitectura MVVM y corrutinas para Android.", fileType = "md", createdAt = now),
            DocumentItem(id = 20L, title = "Receta Pasta", content = "Cocinar pasta con tomate y albahaca fresca.", fileType = "txt", createdAt = now)
        )
        val memories = listOf(
            MemoryItem(id = 1L, key = "proyecto_actual", value = "Desarrollando JarvisAI en Kotlin", category = "PROYECTO", updatedAt = now),
            MemoryItem(id = 2L, key = "comida_favorita", value = "Pizza margarita", category = "PERSONAL", updatedAt = now - 86_400_000L)
        )

        val (chunks, matchedMemories) = retriever.retrieveRelevantContext(
            query = "Como va la configuracion de kotlin?",
            documents = docs,
            memories = memories
        )

        assertEquals(1, chunks.size)
        assertEquals(10L, chunks.first().documentId)
        assertEquals(1, matchedMemories.size)
        assertEquals("proyecto_actual", matchedMemories.first().key)
    }

    @Test
    fun ragRetriever_ignoresStopWordsAndAppliesRecencyFallbackOnlyWhenAllowed() {
        val retriever = RagRetriever(topKDocs = 4, topKMemories = 2)
        val now = System.currentTimeMillis()
        val memories = listOf(
            MemoryItem(id = 1L, key = "antigua", value = "dato viejo", category = "GENERAL", updatedAt = now - 10 * 86_400_000L),
            MemoryItem(id = 2L, key = "reciente", value = "dato nuevo", category = "GENERAL", updatedAt = now),
            MemoryItem(id = 3L, key = "intermedia", value = "dato medio", category = "GENERAL", updatedAt = now - 2 * 86_400_000L)
        )

        val (_, noFallback) = retriever.retrieveRelevantContext(
            query = "que para con por favor",
            documents = emptyList(),
            memories = memories,
            allowRecencyFallbackForMemories = false
        )
        assertTrue("Sin fallback de recencia no debe devolver memorias irrelevantes", noFallback.isEmpty())

        val (_, withFallback) = retriever.retrieveRelevantContext(
            query = "que para con por favor",
            documents = emptyList(),
            memories = memories,
            allowRecencyFallbackForMemories = true
        )
        assertEquals(listOf("reciente", "intermedia"), withFallback.map { it.key })
    }
}
