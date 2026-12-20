package com.example.jarvisai.data.ai

import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.multi.UniversalAiApiClient
import com.example.jarvisai.data.api.provider.AiProviderCapabilities
import com.example.jarvisai.data.api.provider.AiProviderClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.OpenRouterProviderClient
import com.example.jarvisai.data.repository.GeminiInferenceRepository
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.CostGuardDecision
import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.InferenceState
import com.example.jarvisai.domain.model.MemoryItem
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelCostTier
import com.example.jarvisai.domain.model.ModelMetadataCatalog
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.SelectionProfile
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.domain.repository.IConversationRepository
import com.example.jarvisai.domain.repository.IDocumentRepository
import com.example.jarvisai.domain.repository.IMemoryRepository
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

/**
 * Comprehensive FREE-FIRST zero-cost orchestration test suite.
 * NOTE: HTTP/streaming tests use a local mocked [HttpServer] (NOT live external provider APIs).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreeFirstOrchestrationTest {

    // ------------------------------------------------------------------
    // 1. Catalog Integrity & Cost Classification Honesty
    // ------------------------------------------------------------------

    @Test
    fun catalog_classifiesPaidUnknownUnavailableAndFreeHonestly() {
        assertTrue(ModelRegistry.ALL_MODELS.isNotEmpty())

        // Every model must have a verification date
        for (model in ModelRegistry.ALL_MODELS) {
            assertEquals(
                "Missing/stale lastVerifiedDate for ${model.id}",
                ModelMetadataCatalog.LAST_VERIFIED_DATE,
                model.costMetadata.lastVerifiedDate
            )
            assertTrue("general score out of range for ${model.id}", model.capabilityScores.general in 0..100)
        }

        // OpenAI, Anthropic, DeepSeek, and openrouter/auto must NEVER be FREE
        val paidIds = listOf(
            "gpt-4.1", "gpt-4.1-mini", "gpt-4o", "gpt-4o-mini",
            "claude-sonnet-5-5", "claude-haiku-5-5", "claude-opus-5-5",
            "deepseek-v4-pro", "deepseek-flash",
            "openrouter/auto", "meta-llama/llama-3.3-70b-instruct",
            "anthropic/claude-3.5-sonnet", "deepseek/deepseek-r1", "deepseek/deepseek-chat"
        )
        for (id in paidIds) {
            val model = ModelRegistry.findByIdOrNull(id)!!
            assertEquals("$id must be PAID", ModelCostTier.PAID, model.costTier)
            assertFalse("$id must NOT pass CostGuard", CostGuard.isAllowed(model, freeFirstEnabled = true))
        }

        // Unconfirmed models must be UNKNOWN (never FREE)
        for (id in listOf("gemini-4-hydrogen", "custom/default")) {
            val model = ModelRegistry.findByIdOrNull(id)!!
            assertEquals("$id must be UNKNOWN", ModelCostTier.UNKNOWN, model.costTier)
            assertFalse("$id must NOT pass CostGuard", CostGuard.isAllowed(model, freeFirstEnabled = true))
        }

        // Retired models must be UNAVAILABLE
        for (id in listOf(
            "gemini-2.0-flash",
            "qwen/qwen3.6-27b",
            "llama-3.1-8b-instant",
            "deepseek-chat",
            "deepseek-reasoner",
            "claude-3-5-sonnet-20241022",
            "meta/llama-3.2-11b-vision-instruct",
            "google/gemini-2.0-flash-001"
        )) {
            val model = ModelRegistry.findByIdOrNull(id)!!
            assertEquals("$id must be UNAVAILABLE", ModelCostTier.UNAVAILABLE, model.costTier)
            assertFalse("$id must NOT pass CostGuard", CostGuard.isAllowed(model, freeFirstEnabled = true))
        }

        // Confirmed free models must be FREE
        for (id in listOf(
            "gemini-helium",
            "gemini-3.8-flash",
            "gemini-3.5-flash-lite",
            "openrouter/free",
            "nvidia/nemotron-3-ultra-550b-a55b:free",
            "nvidia/nemotron-3.5-super-vl:free",
            "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free",
            "qwen/qwen3.8-27b",
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b",
            "nvidia/nemotron-3-ultra-550b-a55b",
            "nvidia/nemotron-3.5-super-vl-120b-a12b"
        )) {
            val model = ModelRegistry.findByIdOrNull(id)!!
            assertEquals("$id must be FREE", ModelCostTier.FREE, model.costTier)
            assertTrue("$id must pass CostGuard", CostGuard.isAllowed(model, freeFirstEnabled = true))
        }
    }

    @Test
    fun dynamicDiscovery_onlyOpenRouterFreeSuffixBecomesFree() {
        val discoveredFree = ModelRegistry.findByIdOrNull(
            id = "some-lab/experimental-model:free",
            discoveredModelsByProvider = mapOf(ModelProvider.OPENROUTER to listOf("some-lab/experimental-model:free"))
        )!!
        assertEquals(ModelCostTier.FREE, discoveredFree.costTier)

        val discoveredPaid = ModelRegistry.findByIdOrNull(
            id = "some-lab/commercial-model",
            discoveredModelsByProvider = mapOf(ModelProvider.OPENROUTER to listOf("some-lab/commercial-model"))
        )!!
        assertEquals(ModelCostTier.UNKNOWN, discoveredPaid.costTier)

        val customModel = ModelRegistry.findByIdOrNull("custom/my-local-model")!!
        assertEquals(ModelCostTier.UNKNOWN, customModel.costTier)
    }

    // ------------------------------------------------------------------
    // 2. Hard CostGuard Enforcement (Zero Paid/Unknown Requests)
    // ------------------------------------------------------------------

    @Test
    fun costGuard_blocksAllPaidAndUnknownEvenWhenKeysAreConfigured() = runTest {
        val repo = FakeSettingsRepo(
            selectedModel = "gpt-4.1",
            keys = mapOf(
                "openai" to "sk-paid-openai",
                "anthropic" to "sk-paid-anthropic",
                "deepseek" to "sk-paid-deepseek"
            ),
            customEndpoint = "http://127.0.0.1:9999/v1",
            freeFirstEnabled = true,
            autoSelectBestFree = true
        )
        val router = ModelRouter(repo)

        // Auto mode with ONLY paid/unknown providers connected -> NO_FREE_MODEL_AVAILABLE
        val autoPlan = router.plan(RoutingRequest(requestedModelId = "gpt-4.1", prompt = "Hola"))
        assertTrue(autoPlan is RoutingPlan.Rejected)
        assertEquals(RoutingFailureReason.NO_FREE_MODEL_AVAILABLE, (autoPlan as RoutingPlan.Rejected).reason)

        // Manual mode requesting PAID or UNKNOWN directly -> COST_GUARD_BLOCKED (no fallback!)
        repo.setAutoSelectBestFreeModel(false)
        for (blockedId in listOf("gpt-4.1", "claude-sonnet-5-5", "deepseek-v4-pro", "openrouter/auto", "gemini-4-hydrogen", "custom/default")) {
            val plan = router.plan(RoutingRequest(requestedModelId = blockedId, prompt = "Hola"))
            assertTrue("Expected $blockedId to be rejected", plan is RoutingPlan.Rejected)
            assertEquals(
                "Expected COST_GUARD_BLOCKED for $blockedId",
                RoutingFailureReason.COST_GUARD_BLOCKED,
                (plan as RoutingPlan.Rejected).reason
            )
        }
    }

    @Test
    fun inferenceRepository_neverCallsHttpForPaidOrUnknownWhenFreeFirstActive() = runTest {
        val httpCalls = AtomicInteger(0)
        val fakePaidClient = object : AiProviderClient {
            override val provider = ModelProvider.OPENAI
            override val capabilities = AiProviderCapabilities(true, true, true, true)
            override suspend fun validateApiKey(apiKey: String, customBaseUrl: String?, testModelId: String?) =
                ProviderValidationResult(provider, ValidationStatus.VALID, "ok")
            override suspend fun fetchAvailableModels(apiKey: String, customBaseUrl: String?) =
                Result.success(listOf("gpt-4.1"))
            override fun streamCompletion(
                apiKey: String, model: CloudAiModel, prompt: String, history: List<Message>,
                settings: GenerationSettings, customBaseUrl: String?, imageBase64: String?, imageMimeType: String?
            ): Flow<String> = flow {
                httpCalls.incrementAndGet()
                emit("SHOULD NEVER EXECUTE")
            }
        }
        val registry = AiProviderClientRegistry(
            clientsOverride = ModelProvider.entries.associateWith { prov ->
                if (prov == ModelProvider.OPENAI) fakePaidClient else object : AiProviderClient {
                    override val provider = prov
                    override val capabilities = AiProviderCapabilities(true, true, true, true)
                    override suspend fun validateApiKey(apiKey: String, customBaseUrl: String?, testModelId: String?) =
                        ProviderValidationResult(prov, ValidationStatus.VALID, "ok")
                    override suspend fun fetchAvailableModels(apiKey: String, customBaseUrl: String?): Result<List<String>> = Result.success(emptyList())
                    override fun streamCompletion(
                        apiKey: String, model: CloudAiModel, prompt: String, history: List<Message>,
                        settings: GenerationSettings, customBaseUrl: String?, imageBase64: String?, imageMimeType: String?
                    ): Flow<String> = flow {
                        httpCalls.incrementAndGet()
                        emit("SHOULD NEVER EXECUTE")
                    }
                }
            }
        )
        val settingsRepo = FakeSettingsRepo(
            selectedModel = "gpt-4.1",
            keys = mapOf("openai" to "sk-paid-key", "anthropic" to "sk-ant-key"),
            freeFirstEnabled = true,
            autoSelectBestFree = false
        )
        val repo = GeminiInferenceRepository(
            context = RuntimeEnvironment.getApplication(),
            geminiApiClient = GeminiApiClient(),
            universalApiClient = UniversalAiApiClient(GeminiApiClient(), registry),
            settingsRepository = settingsRepo,
            memoryRepository = EmptyMemoryRepo(),
            documentRepository = EmptyDocumentRepo(),
            conversationRepository = EmptyConversationRepo(),
            providerClientRegistry = registry,
            networkOnlineCheckOverride = { true }
        )

        val output = repo.generateCompletionStream("Test", emptyList(), GenerationSettings()).toList().joinToString("")
        assertEquals("No HTTP request may reach a PAID provider under FREE-FIRST", 0, httpCalls.get())
        assertTrue(output.contains("FREE-FIRST") || output.contains("DE PAGO"))
        assertTrue(repo.inferenceState.first() is InferenceState.Error)
    }

    // ------------------------------------------------------------------
    // 3. Capability-First Selection & TaskProfileDetector
    // ------------------------------------------------------------------

    @Test
    fun taskProfileDetector_classifiesAllProfilesAccurately() {
        assertEquals(SelectionProfile.VISION, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Describe esto", hasImage = true))
        assertEquals(SelectionProfile.LONG_CONTEXT, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Resume", estimatedChars = 25_000))
        assertEquals(SelectionProfile.CODING, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Corrige este bug en Kotlin"))
        assertEquals(SelectionProfile.AGENTS, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Ejecuta una herramienta y agenda una alarma"))
        assertEquals(SelectionProfile.REASONING, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Analiza y demuestra paso a paso por qué ocurre esto"))
        assertEquals(SelectionProfile.FAST, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Hola"))
        assertEquals(SelectionProfile.GENERAL, TaskProfileDetector.resolveProfile(SelectionProfile.AUTO, "Cuéntame una historia sobre faros antiguos"))
    }

    @Test
    fun router_selectsStrongestCompatibleFreeModelByProfile_notRoundRobin() = runTest {
        val repo = FakeSettingsRepo(
            selectedModel = "gemini-3.5-flash-lite", // weaker model selected previously
            keys = mapOf(
                "gemini" to "gem-key",
                "openrouter" to "or-key",
                "groq" to "groq-key",
                "nvidia" to "nv-key",
                "openai" to "sk-paid-ignored"
            ),
            freeFirstEnabled = true,
            autoSelectBestFree = true,
            selectionProfile = SelectionProfile.AUTO
        )
        val router = ModelRouter(repo)

        // Repeated GENERAL calls must consistently pick the strongest free model (gemini-helium), NEVER round-robin
        val picks = (1..4).map {
            (router.plan(RoutingRequest(requestedModelId = "gemini-3.5-flash-lite", prompt = "Cuéntame una historia sobre el océano")) as RoutingPlan.Ready)
                .candidates.first().model.id
        }
        assertEquals(listOf("gemini-helium", "gemini-helium", "gemini-helium", "gemini-helium"), picks)

        // REASONING profile picks Nemotron 3 Ultra 550B :free (highest reasoning free model)
        val reasoningPlan = router.plan(
            RoutingRequest(
                requestedModelId = "gemini-3.5-flash-lite",
                prompt = "Demuestra paso a paso",
                selectionProfile = SelectionProfile.REASONING
            )
        ) as RoutingPlan.Ready
        assertEquals("nvidia/nemotron-3-ultra-550b-a55b:free", reasoningPlan.candidates.first().model.id)
        assertTrue(reasoningPlan.candidates.all { it.model.costTier == ModelCostTier.FREE })

        // FAST profile picks gpt-oss-20b (98 speed!)
        val fastPlan = router.plan(
            RoutingRequest(
                requestedModelId = "gemini-helium",
                prompt = "Hola",
                selectionProfile = SelectionProfile.FAST
            )
        ) as RoutingPlan.Ready
        assertEquals("openai/gpt-oss-20b", fastPlan.candidates.first().model.id)

        // VISION strictly excludes text-only free models
        val visionPlan = router.plan(
            RoutingRequest(
                requestedModelId = "gemini-helium",
                prompt = "Qué hay en la imagen",
                modalities = ModalityRequirement(requiresText = true, requiresImages = true)
            )
        ) as RoutingPlan.Ready
        assertEquals("gemini-helium", visionPlan.candidates.first().model.id)
        assertTrue("All vision candidates must support images", visionPlan.candidates.all { it.model.supportsImages })
        assertTrue("All vision candidates must be FREE", visionPlan.candidates.all { it.model.costTier == ModelCostTier.FREE })
    }

    // ------------------------------------------------------------------
    // 4. Multi-Provider Failover: 429, Exhausted Quota, Retired Model
    // ------------------------------------------------------------------

    @Test
    fun router_failsOverOnlyToFreeModelsOn429ExhaustedQuotaAndRetiredModel() = runTest {
        var fakeTime = 1_000_000L
        val repo = FakeSettingsRepo(
            selectedModel = "gemini-helium",
            keys = mapOf(
                "gemini" to "gem-key",
                "openrouter" to "or-key",
                "groq" to "groq-key",
                "openai" to "sk-paid-must-never-be-used",
                "anthropic" to "sk-ant-must-never-be-used"
            ),
            freeFirstEnabled = true,
            autoSelectBestFree = true
        )
        val router = ModelRouter(repo, clockMillis = { fakeTime })

        // Simulate HTTP 429 on Gemini
        router.recordProviderRateLimit(ModelProvider.GEMINI, "HTTP 429")
        val after429 = router.plan(RoutingRequest(requestedModelId = "gemini-helium", prompt = "Cuéntame sobre astronomía")) as RoutingPlan.Ready
        assertNotEquals(ModelProvider.GEMINI, after429.candidates.first().model.provider)
        assertTrue(after429.candidates.all { it.model.costTier == ModelCostTier.FREE })

        // Simulate exhausted quota on OpenRouter
        router.recordProviderQuotaRemaining(ModelProvider.OPENROUTER, 0)
        val afterQuota = router.plan(RoutingRequest(requestedModelId = "gemini-helium", prompt = "Cuéntame sobre astronomía")) as RoutingPlan.Ready
        assertEquals(ModelProvider.GROQ, afterQuota.candidates.first().model.provider)
        assertTrue(afterQuota.candidates.all { it.model.costTier == ModelCostTier.FREE })

        // Simulate retired/404 model on Groq without disabling healthy siblings
        router.recordModelUnavailable("openai/gpt-oss-120b")
        val afterModel404 = router.plan(RoutingRequest(requestedModelId = "gemini-helium", prompt = "Cuéntame sobre astronomía")) as RoutingPlan.Ready
        assertTrue(afterModel404.candidates.none { it.model.id == "openai/gpt-oss-120b" })
        assertEquals("qwen/qwen3.8-27b", afterModel404.candidates.first().model.id)

        // Exhaust Groq too -> MUST reject with NO_FREE_MODEL_AVAILABLE, NEVER fall back to OpenAI/Anthropic!
        router.recordProviderRateLimit(ModelProvider.GROQ, "HTTP 429")
        val allExhausted = router.plan(RoutingRequest(requestedModelId = "gemini-helium", prompt = "Hola"))
        assertTrue(allExhausted is RoutingPlan.Rejected)
        assertEquals(RoutingFailureReason.NO_FREE_MODEL_AVAILABLE, (allExhausted as RoutingPlan.Rejected).reason)
    }

    // ------------------------------------------------------------------
    // 5. OpenRouter `openrouter/free` Actual Model Capture (Mocked HttpServer)
    // ------------------------------------------------------------------

    @Test
    fun openRouterFree_capturesActualResolvedModelFromSse_andNeverInventsWhenAbsent() = runTest {
        var includeModelField = true
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/chat/completions") { exchange ->
            val modelJson = if (includeModelField) """"model":"nvidia/nemotron-3.5-super-vl:free",""" else ""
            val sse = buildString {
                append("data: {$modelJson\"choices\":[{\"delta\":{\"content\":\"Hola \"}}]}\n\n")
                append("data: {$modelJson\"choices\":[{\"delta\":{\"content\":\"gratis\"}}]}\n\n")
                append("data: [DONE]\n\n")
            }.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, sse.size.toLong())
            exchange.responseBody.use { it.write(sse) }
        }
        server.start()
        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/api/v1"
            val client = OpenRouterProviderClient(baseUrl = baseUrl)
            val model = ModelRegistry.findByIdOrNull("openrouter/free")!!

            // Case A: SSE contains actual model field
            val captured = mutableListOf<String>()
            val textA = client.streamCompletionWithMetadata(
                apiKey = "or-test-key",
                model = model,
                prompt = "Hola",
                history = emptyList(),
                settings = GenerationSettings(),
                onResolvedModelId = { captured += it }
            ).toList().joinToString("")

            assertEquals("Hola gratis", textA)
            assertEquals(listOf("nvidia/nemotron-3.5-super-vl:free"), captured)

            // Case B: SSE omits model field -> callback must NEVER be invoked (never invent!)
            includeModelField = false
            val capturedAbsent = mutableListOf<String>()
            val textB = client.streamCompletionWithMetadata(
                apiKey = "or-test-key",
                model = model,
                prompt = "Hola",
                history = emptyList(),
                settings = GenerationSettings(),
                onResolvedModelId = { capturedAbsent += it }
            ).toList().joinToString("")

            assertEquals("Hola gratis", textB)
            assertTrue("Must not invent resolved model when absent", capturedAbsent.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    // ------------------------------------------------------------------
    // Fakes
    // ------------------------------------------------------------------

    private class FakeSettingsRepo(
        private var selectedModel: String = "gemini-3.6-flash",
        private val keys: Map<String, String> = emptyMap(),
        private val customEndpoint: String? = null,
        private var freeFirstEnabled: Boolean = true,
        private var autoSelectBestFree: Boolean = true,
        private var selectionProfile: SelectionProfile = SelectionProfile.AUTO
    ) : ISettingsRepository {
        override fun getSettings(): Flow<GenerationSettings> = flowOf(GenerationSettings())
        override suspend fun updateSettings(settings: GenerationSettings) {}
        override fun getUserProfile(): Flow<UserProfile> = flowOf(UserProfile())
        override suspend fun updateUserProfile(profile: UserProfile) {}
        override fun getApiKey(): Flow<String?> = flowOf(keys["gemini"])
        override suspend fun updateApiKey(apiKey: String) {}
        override fun getProviderApiKey(providerId: String): Flow<String?> = flowOf(keys[providerId.lowercase()])
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {}
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = flowOf(keys)
        override fun getCustomOpenAiEndpoint(): Flow<String?> = flowOf(customEndpoint)
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {}
        override fun getSelectedGeminiModel(): Flow<String> = flowOf(selectedModel)
        override suspend fun updateSelectedGeminiModel(model: String) { selectedModel = model }
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = flowOf("jarvis_prime")
        override suspend fun setSelectedAgentId(agentId: String) {}
        override fun getHotwordSensitivity(): Flow<String> = flowOf("LOW")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(false)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
        override fun getFreeFirstEnabled(): Flow<Boolean> = flowOf(freeFirstEnabled)
        override suspend fun setFreeFirstEnabled(enabled: Boolean) { freeFirstEnabled = enabled }
        override fun getAutoSelectBestFreeModel(): Flow<Boolean> = flowOf(autoSelectBestFree)
        override suspend fun setAutoSelectBestFreeModel(enabled: Boolean) { autoSelectBestFree = enabled }
        override fun getSelectionProfile(): Flow<SelectionProfile> = flowOf(selectionProfile)
        override suspend fun setSelectionProfile(profile: SelectionProfile) { selectionProfile = profile }
    }

    private class EmptyMemoryRepo : IMemoryRepository {
        override fun getAllMemories(): Flow<List<MemoryItem>> = flowOf(emptyList())
        override suspend fun saveMemory(key: String, value: String, category: String) {}
        override suspend fun deleteMemory(id: Long) {}
    }

    private class EmptyDocumentRepo : IDocumentRepository {
        override fun getAllDocuments(): Flow<List<DocumentItem>> = flowOf(emptyList())
        override suspend fun getDocumentById(id: Long): DocumentItem? = null
        override suspend fun saveDocument(title: String, fileType: String, content: String, uriString: String?): Long = 1L
        override suspend fun deleteDocument(id: Long) {}
    }

    private class EmptyConversationRepo : IConversationRepository {
        override fun getAllConversations(): Flow<List<Conversation>> = flowOf(emptyList())
        override fun getConversationById(conversationId: String): Flow<Conversation?> = flowOf(null)
        override suspend fun createConversation(title: String, modelId: String?, customId: String?): String = customId ?: "c"
        override suspend fun updateConversationTitle(conversationId: String, newTitle: String) {}
        override suspend fun deleteConversation(conversationId: String) {}
        override suspend fun clearAllConversations() {}
        override fun getMessagesForConversation(conversationId: String): Flow<List<Message>> = flowOf(emptyList())
        override suspend fun insertMessage(message: Message) {}
        override suspend fun updateMessageContent(messageId: String, content: String, tokensPerSec: Float, durationMs: Long) {}
        override suspend fun deleteMessage(messageId: String) {}
    }
}
