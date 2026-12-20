package com.example.jarvisai.qa

import com.example.jarvisai.data.ai.ModelRouter
import com.example.jarvisai.data.ai.prompt.JarvisPromptBuilder
import com.example.jarvisai.data.ai.prompt.PromptRequestContext
import com.example.jarvisai.data.api.provider.HttpTransportHelper
import com.example.jarvisai.data.api.provider.OpenAiCompatibleSupport
import com.example.jarvisai.data.api.provider.ProviderErrorClassifier
import com.example.jarvisai.domain.model.AddressingStyle
import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelModalities
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.PersonalityTone
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinalQaAuditTest {

    private class FakeSettingsRepo(
        initialKeys: Map<String, String> = emptyMap(),
        initialFallbackEnabled: Boolean = true,
        initialFallbackOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
        initialCustomEndpoint: String? = null
    ) : ISettingsRepository {
        val keys = MutableStateFlow(initialKeys)
        val fallbackEnabled = MutableStateFlow(initialFallbackEnabled)
        val fallbackOrder = MutableStateFlow(initialFallbackOrder)
        val customEndpoint = MutableStateFlow(initialCustomEndpoint)
        val selectedModel = MutableStateFlow("gemini-3.6-flash")
        override fun getSettings(): Flow<GenerationSettings> = flowOf(GenerationSettings())
        override suspend fun updateSettings(settings: GenerationSettings) {}
        override fun getUserProfile(): Flow<UserProfile> = flowOf(UserProfile())
        override suspend fun updateUserProfile(profile: UserProfile) {}
        override fun getApiKey(): Flow<String?> = flowOf(keys.value["gemini"])
        override suspend fun updateApiKey(apiKey: String) {
            keys.value = keys.value.toMutableMap().apply {
                if (apiKey.isBlank()) remove("gemini") else put("gemini", apiKey)
            }
        }
        override fun getProviderApiKey(providerId: String): Flow<String?> = flowOf(keys.value[providerId])
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
            keys.value = keys.value.toMutableMap().apply {
                if (apiKey.isBlank()) remove(providerId) else put(providerId, apiKey)
            }
        }
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = keys
        override fun getCustomOpenAiEndpoint(): Flow<String?> = customEndpoint
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) { customEndpoint.value = endpoint }
        override fun getSelectedGeminiModel(): Flow<String> = selectedModel
        override suspend fun updateSelectedGeminiModel(model: String) { selectedModel.value = model }
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = flowOf("jarvis_prime")
        override suspend fun setSelectedAgentId(agentId: String) {}
        override fun getHotwordSensitivity(): Flow<String> = flowOf("LOW")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(true)
        // Legacy manual/paid routing suite — FREE-FIRST zero-cost enforcement is tested in FreeFirstOrchestrationTest
        override fun getFreeFirstEnabled(): Flow<Boolean> = flowOf(false)
        override fun getAutoSelectBestFreeModel(): Flow<Boolean> = flowOf(false)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
        override fun getFallbackEnabled(): Flow<Boolean> = fallbackEnabled
        override suspend fun setFallbackEnabled(enabled: Boolean) { fallbackEnabled.value = enabled }
        override fun getFallbackProviderOrder(): Flow<List<String>> = fallbackOrder
        override suspend fun setFallbackProviderOrder(providerIds: List<String>) { fallbackOrder.value = providerIds }
    }

    @Test
    fun modelRegistry_hasUniqueIdsConsistentVisionFlagsAndValidReplacements() {
        val all = ModelRegistry.ALL_MODELS
        assertTrue("El catálogo no debe estar vacío", all.isNotEmpty())

        val duplicateIds = all.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue("IDs duplicados en ModelRegistry: $duplicateIds", duplicateIds.isEmpty())

        for (model in all) {
            assertEquals(
                "Inconsistencia supportsVision vs modalities.supportsImages en ${model.id}",
                model.supportsVision,
                model.modalities.supportsImages
            )
            if (model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED && model.replacementModelId != null) {
                val replacement = ModelRegistry.findByIdOrNull(model.replacementModelId)
                assertNotNull(
                    "Reemplazo inexistente '${model.replacementModelId}' para ${model.id}",
                    replacement
                )
                assertTrue(
                    "El reemplazo '${model.replacementModelId}' de ${model.id} no debe estar obsoleto",
                    replacement!!.availabilityStatus != ModelAvailabilityStatus.DEPRECATED
                )
            }
        }
    }

    @Test
    fun cloudAiModel_supportsImagesHonorsModalitiesFlagEvenIfSupportsVisionFalse() {
        val model = CloudAiModel(
            id = "test-vision-via-modalities",
            provider = ModelProvider.OPENAI,
            name = "Vision via modalities",
            description = "Test model",
            supportsVision = false,
            modalities = ModelModalities(supportsText = true, supportsImages = true)
        )
        assertTrue(model.supportsImages)
    }

    @Test
    fun providerErrorClassifier_distinguishesAllStatusesAndRedactsSecrets() {
        val secretKey = "sk-ant-api03-TESTSECRETKEY123456789"
        val r401 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.ANTHROPIC, 401,
            """{"error":{"type":"authentication_error","message":"Invalid key $secretKey"}}""",
            apiKey = secretKey
        )
        assertEquals(ValidationStatus.INVALID_KEY, r401.status)
        assertFalse(r401.message.contains(secretKey))

        val r402 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.DEEPSEEK, 402,
            """{"error":{"message":"Insufficient Balance"}}"""
        )
        assertEquals(ValidationStatus.QUOTA_EXCEEDED, r402.status)

        val r403 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.OPENAI, 403,
            """{"error":{"message":"Permission denied"}}"""
        )
        assertEquals(ValidationStatus.INSUFFICIENT_PERMISSIONS, r403.status)

        val r429 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.GROQ, 429,
            """{"error":{"type":"rate_limit_error","message":"Rate limit reached"}}"""
        )
        assertEquals(ValidationStatus.RATE_LIMITED, r429.status)

        val r404Model = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.NVIDIA, 404,
            """{"error":{"message":"Model not found"}}""",
            testedModelId = "nvidia/unknown-model"
        )
        assertEquals(ValidationStatus.MODEL_UNAVAILABLE, r404Model.status)

        val r503 = ProviderErrorClassifier.classifyHttpError(
            ModelProvider.GEMINI, 503,
            """{"error":{"message":"Service temporarily unavailable"}}"""
        )
        assertEquals(ValidationStatus.CONNECTION_ERROR, r503.status)

        assertEquals(
            ValidationStatus.CONNECTION_ERROR,
            ProviderErrorClassifier.classifyException(ModelProvider.OPENAI, UnknownHostException("host")).status
        )
        assertEquals(
            ValidationStatus.CONNECTION_ERROR,
            ProviderErrorClassifier.classifyException(ModelProvider.OPENAI, SocketTimeoutException("timeout")).status
        )
        assertEquals(
            ValidationStatus.CONNECTION_ERROR,
            ProviderErrorClassifier.classifyException(ModelProvider.OPENAI, SSLException("cert")).status
        )
        assertEquals(
            ValidationStatus.CONNECTION_ERROR,
            ProviderErrorClassifier.classifyException(ModelProvider.OPENAI, ConnectException("refused")).status
        )

        val redacted = ProviderErrorClassifier.sanitizeErrorMessage(
            "Header Bearer nvapi-ABCDEF1234567890 & ?key=AIzaSyTESTKEY1234567890123",
            apiKey = null
        )
        assertFalse(redacted.contains("nvapi-ABCDEF"))
        assertFalse(redacted.contains("AIzaSyTESTKEY"))
    }

    @Test
    fun modelRouter_fallbackDisabled_rejectsExplicitlyInsteadOfSwitchingProvider() = runBlocking {
        val repo = FakeSettingsRepo(
            initialKeys = mapOf("gemini" to "gem-key", "nvidia" to "nv-key"),
            initialFallbackEnabled = false
        )
        val router = ModelRouter(settingsRepository = repo)

        // Text-only NVIDIA model with image request must reject when fallback is disabled
        val plan = router.plan(
            RoutingRequest(
                requestedModelId = "nvidia/nemotron-3.5-lightning-30b-a3b",
                prompt = "Describe esta imagen",
                modalities = ModalityRequirement(requiresText = true, requiresImages = true)
            )
        )
        assertTrue(plan is RoutingPlan.Rejected)
        assertEquals(
            RoutingFailureReason.UNSUPPORTED_MODALITY,
            (plan as RoutingPlan.Rejected).reason
        )
    }

    @Test
    fun modelRouter_coexistenceOfGeminiAndNvidiaKeys_routesStrictlyToSelectedModel() = runBlocking {
        var now = 1_000L
        val repo = FakeSettingsRepo(
            initialKeys = mapOf("gemini" to "gem-key", "nvidia" to "nv-key"),
            initialFallbackEnabled = true
        )
        val router = ModelRouter(settingsRepository = repo, clockMillis = { now })

        val geminiPlan = router.plan(
            RoutingRequest(
                requestedModelId = "gemini-3.6-flash",
                prompt = "Hola",
                modalities = ModalityRequirement(requiresText = true, requiresImages = true)
            )
        ) as RoutingPlan.Ready
        assertEquals(ModelProvider.GEMINI, geminiPlan.candidates.first().model.provider)
        assertFalse(geminiPlan.candidates.first().isFallback)

        val nvidiaPlan = router.plan(
            RoutingRequest(
                requestedModelId = "nvidia/nemotron-3.5-super-vl-120b-a12b",
                prompt = "Analiza captura",
                modalities = ModalityRequirement(requiresText = true, requiresImages = true)
            )
        ) as RoutingPlan.Ready
        assertEquals(ModelProvider.NVIDIA, nvidiaPlan.candidates.first().model.provider)
        assertFalse(nvidiaPlan.candidates.first().isFallback)

        // Simulate rate limit cooldown then recovery after expiration
        router.recordProviderRateLimit(ModelProvider.NVIDIA, "429")
        assertTrue(router.isProviderInCooldown(ModelProvider.NVIDIA))
        now += 61_000L
        assertFalse(router.isProviderInCooldown(ModelProvider.NVIDIA))
    }

    @Test
    fun httpTransportHelper_enforcesHttpsOutsideLocalhost() {
        assertEquals("https", HttpTransportHelper.validateEndpointUrl("https://api.example.com/v1").protocol)
        assertEquals("http", HttpTransportHelper.validateEndpointUrl("http://localhost:11434/v1").protocol)
        assertEquals("http", HttpTransportHelper.validateEndpointUrl("http://127.0.0.1:1234/v1").protocol)

        var threwRemoteHttp = false
        try {
            HttpTransportHelper.validateEndpointUrl("http://remote-server.example.com/v1")
        } catch (_: IllegalArgumentException) {
            threwRemoteHttp = true
        }
        assertTrue("Debe rechazar HTTP no cifrado en servidores remotos", threwRemoteHttp)
    }

    @Test
    fun cleanHistoryContent_removesActionTagsAndStatusLinesWithoutDroppingText() {
        val raw = """
            Claro, enciendo la linterna.
            [JARVIS_ACTION: {"action":"FLASHLIGHT","enable":true}]
            ✓ Linterna encendida
            ¿Necesitas algo más?
        """.trimIndent()
        val cleaned = OpenAiCompatibleSupport.cleanHistoryContent(raw)
        assertTrue(cleaned.contains("Claro, enciendo la linterna."))
        assertTrue(cleaned.contains("¿Necesitas algo más?"))
        assertFalse(cleaned.contains("JARVIS_ACTION"))
        assertFalse(cleaned.contains("✓"))
    }

    @Test
    fun promptBuilder_keepsAllSixModulesIndependentAndPreservesCustomPrompt() {
        val builder = JarvisPromptBuilder()
        val customPrompt = "Responde siempre con un máximo de 3 viñetas."
        val assembled = builder.build(
            PromptRequestContext(
                userPrompt = "Enciende la linterna y dime qué recuerdas de mi proyecto",
                settings = GenerationSettings(systemPrompt = customPrompt),
                userProfile = UserProfile(
                    name = "Luis",
                    addressingStyle = AddressingStyle.DIRECT_EXECUTIVE,
                    personalityTone = PersonalityTone.GENIUS_CONFIDANT,
                    customInstructions = "Usa términos técnicos precisos."
                ),
                selectedAgent = Agent.DEFAULT_AGENTS.first(),
                memoryBlock = "Proyecto activo: JarvisAI 3.0",
                earlierContextSummary = "Antes preguntaste por compilación."
            )
        )
        val rendered = assembled.render()
        assertTrue(assembled.usesCustomSystemPrompt)
        assertTrue(assembled.includesTools)
        assertTrue(rendered.contains("[IDENTIDAD]"))
        assertTrue(rendered.contains("[COMPORTAMIENTO]"))
        assertTrue(rendered.contains(customPrompt))
        assertTrue(rendered.contains("Luis"))
        assertTrue(rendered.contains("Usa términos técnicos precisos."))
        assertTrue(rendered.contains("[MEMORIA]"))
        assertTrue(rendered.contains("JarvisAI 3.0"))
        assertTrue(rendered.contains("[CONTEXTO DINÁMICO]"))
    }
}
