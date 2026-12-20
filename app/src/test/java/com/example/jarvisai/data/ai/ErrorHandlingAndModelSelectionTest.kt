package com.example.jarvisai.data.ai

import com.example.jarvisai.data.api.provider.ProviderErrorClassifier
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.presentation.chat.ChatUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorHandlingAndModelSelectionTest {

    @Test
    fun inferenceErrorMapper_mapsHttpErrorsAndSanitizesCredentials() {
        assertTrue(InferenceErrorMapper.friendly("HTTP 401 unauthorized key").contains("no es válida"))
        assertTrue(InferenceErrorMapper.friendly("HTTP 402 insufficient balance").contains("cuota o saldo"))
        assertTrue(InferenceErrorMapper.friendly("HTTP 403 forbidden").contains("permisos"))
        assertTrue(InferenceErrorMapper.friendly("HTTP 404 model not found").contains("no está disponible"))
        assertTrue(InferenceErrorMapper.friendly("Socket timeout exceeded").contains("tardó demasiado"))
        assertTrue(InferenceErrorMapper.friendly("HTTP 429 rate limit").contains("límite temporal"))
        assertTrue(InferenceErrorMapper.friendly("HTTP 503 overloaded").contains("temporalmente no disponible"))
        assertTrue(InferenceErrorMapper.friendly("UnknownHostException: api.example.com").contains("conectar"))
        assertEquals("No se pudo completar la generación.", InferenceErrorMapper.friendly(""))

        val leaked = "Error calling API with Bearer sk-proj-SUPERSECRET1234567890 and AIzaSyDummySecretKey12345678"
        val sanitized = InferenceErrorMapper.friendly(leaked)
        assertFalse(sanitized.contains("SUPERSECRET1234567890"))
        assertFalse(sanitized.contains("AIzaSyDummySecretKey12345678"))
        assertTrue(sanitized.contains("[CREDENCIAL_OCULTA]"))
    }

    @Test
    fun providerErrorClassifier_sanitizesExplicitKeyAndHeaders() {
        val secret = "nvapi-custom-secret-9876543210"
        val sanitized = ProviderErrorClassifier.sanitizeErrorMessage(
            rawMessage = "Rejected x-goog-api-key: $secret and ?key=$secret",
            apiKey = secret
        )
        assertFalse(sanitized.contains(secret))
        assertTrue(sanitized.contains("[CREDENCIAL_OCULTA]"))

        val quota = ProviderErrorClassifier.classifyHttpError(
            provider = ModelProvider.OPENAI,
            httpCode = 402,
            errorBody = """{"error":{"message":"insufficient_quota","type":"insufficient_quota"}}""",
            apiKey = "sk-proj-secret1234567890"
        )
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, quota.status)
    }

    @Test
    fun modelRegistry_hasUniqueIds_andValidDefaultFallbackProviders() {
        val ids = ModelRegistry.ALL_MODELS.map { it.id }
        assertEquals("ModelRegistry no debe contener IDs duplicados", ids.size, ids.toSet().size)
        val knownProviders = ModelProvider.entries.map { it.id.lowercase() }.toSet()
        ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER.forEach { providerId ->
            assertTrue(
                "Proveedor desconocido en DEFAULT_FALLBACK_PROVIDER_ORDER: $providerId",
                providerId.lowercase() in knownProviders
            )
        }
    }

    @Test
    fun cloudAiModel_resolvesCatalogAndDynamicModels_andInfersMultimodalFlags() {
        val catalogModel = CloudAiModel.findByIdOrNull("gemini-3.6-flash")
        assertNotNull(catalogModel)
        assertEquals(ModelProvider.GEMINI, catalogModel?.provider)

        assertNull(CloudAiModel.findByIdOrNull("nonexistent-model-xyz"))

        val discovered = mapOf(
            ModelProvider.OPENAI to listOf("gpt-custom-vision-preview"),
            ModelProvider.GROQ to listOf("text-embedding-3-small")
        )
        val dynamicVision = CloudAiModel.findByIdOrNull("gpt-custom-vision-preview", discovered)
        assertNotNull(dynamicVision)
        assertTrue("El heurístico dinámico marca modelos no-embedding como visión", dynamicVision!!.supportsImages)

        val dynamicEmbedding = CloudAiModel.findByIdOrNull("text-embedding-3-small", discovered)
        assertNotNull(dynamicEmbedding)
        assertFalse(dynamicEmbedding!!.supportsImages)

        val uiStateVision = ChatUiState(
            selectedModelId = "gpt-custom-vision-preview",
            discoveredModelsByProvider = discovered
        )
        assertTrue(uiStateVision.isVisualSupportedByCurrentModel)

        val uiStateNoVision = ChatUiState(
            selectedModelId = "text-embedding-3-small",
            discoveredModelsByProvider = discovered
        )
        assertFalse(uiStateNoVision.isVisualSupportedByCurrentModel)
    }
}
