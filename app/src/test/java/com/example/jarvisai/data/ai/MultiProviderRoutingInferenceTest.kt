package com.example.jarvisai.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.multi.UniversalAiApiClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.AnthropicProviderClient
import com.example.jarvisai.data.api.provider.CustomOpenAiProviderClient
import com.example.jarvisai.data.api.provider.DeepSeekProviderClient
import com.example.jarvisai.data.api.provider.GeminiProviderClient
import com.example.jarvisai.data.api.provider.GroqProviderClient
import com.example.jarvisai.data.api.provider.NvidiaNimProviderClient
import com.example.jarvisai.data.api.provider.OpenAiProviderClient
import com.example.jarvisai.data.api.provider.OpenRouterProviderClient
import com.example.jarvisai.data.repository.GeminiInferenceRepository
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.Conversation
import com.example.jarvisai.domain.model.DocumentItem
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.InferenceState
import com.example.jarvisai.domain.model.MemoryItem
import com.example.jarvisai.domain.model.Message
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelExecutionInfo
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.RoutingStep
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.repository.IConversationRepository
import com.example.jarvisai.domain.repository.IDocumentRepository
import com.example.jarvisai.domain.repository.IMemoryRepository
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiProviderRoutingInferenceTest {

    data class RecordedRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String
    ) {
        fun providerSegment(): String = path.trimStart('/').substringBefore('/')
    }

    private lateinit var server: HttpServer
    private var port: Int = 0
    private val recordedRequests = Collections.synchronizedList(mutableListOf<RecordedRequest>())
    private var handler: ((RecordedRequest) -> Pair<Int, String>)? = null

    @Before
    fun setUp() {
        recordedRequests.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.rawPath + (exchange.requestURI.rawQuery?.let { "?$it" } ?: "")
            val method = exchange.requestMethod
            val headers = exchange.requestHeaders.entries.associate { (k, v) ->
                k.lowercase() to v.firstOrNull().orEmpty()
            }
            val body = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val req = RecordedRequest(method, path, headers, body)
            recordedRequests.add(req)

            val (code, respBody) = handler?.invoke(req) ?: defaultMockResponse(req)
            val bytes = respBody.toByteArray(Charsets.UTF_8)
            val contentType = if (respBody.startsWith("data:")) "text/event-stream" else "application/json"
            exchange.responseHeaders.set("Content-Type", contentType)
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun baseUrl(prefix: String): String = "http://127.0.0.1:$port$prefix"

    private fun defaultMockResponse(req: RecordedRequest): Pair<Int, String> {
        return when (req.providerSegment()) {
            "gemini" -> 200 to """data: {"candidates":[{"content":{"parts":[{"text":"OK desde GEMINI"}]}}]}""" + "\n\n"
            "anthropic" -> 200 to """data: {"type":"content_block_delta","delta":{"text":"OK desde ANTHROPIC"}}""" + "\n\n"
            "openai" -> 200 to sseOpenAiChunk("OK desde OPENAI")
            "groq" -> 200 to sseOpenAiChunk("OK desde GROQ")
            "openrouter" -> 200 to sseOpenAiChunk("OK desde OPENROUTER")
            "deepseek" -> 200 to sseOpenAiChunk("OK desde DEEPSEEK")
            "nvidia" -> 200 to sseOpenAiChunk("OK desde NVIDIA")
            else -> 404 to """{"error":{"message":"Unknown provider route: ${req.path}"}}"""
        }
    }

    private fun sseOpenAiChunk(text: String): String {
        val escaped = JSONObject.quote(text)
        return "data: {\"choices\":[{\"delta\":{\"content\":$escaped}}]}\n\ndata: [DONE]\n\n"
    }

    private class FakeSettingsRepository(
        initialSelectedModel: String = "gemini-3.6-flash",
        initialApiKeys: Map<String, String> = emptyMap(),
        initialFallbackEnabled: Boolean = true,
        initialFallbackOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
        initialDiscoveredModels: Map<String, List<String>> = emptyMap(),
        initialCustomEndpoint: String? = null
    ) : ISettingsRepository {
        val selectedModelFlow = MutableStateFlow(initialSelectedModel)
        val apiKeysFlow = MutableStateFlow(initialApiKeys)
        val fallbackEnabledFlow = MutableStateFlow(initialFallbackEnabled)
        val fallbackOrderFlow = MutableStateFlow(initialFallbackOrder)
        val discoveredModelsFlow = MutableStateFlow(initialDiscoveredModels)
        val customEndpointFlow = MutableStateFlow(initialCustomEndpoint)

        override fun getSettings(): Flow<GenerationSettings> = flowOf(GenerationSettings())
        override suspend fun updateSettings(settings: GenerationSettings) {}
        override fun getUserProfile(): Flow<UserProfile> = flowOf(UserProfile())
        override suspend fun updateUserProfile(profile: UserProfile) {}
        override fun getApiKey(): Flow<String?> = flowOf(null)
        override suspend fun updateApiKey(apiKey: String) {}
        override fun getProviderApiKey(providerId: String): Flow<String?> =
            flowOf(apiKeysFlow.value[providerId])
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
            apiKeysFlow.value = apiKeysFlow.value + (providerId to apiKey)
        }
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = apiKeysFlow
        override fun getCustomOpenAiEndpoint(): Flow<String?> = customEndpointFlow
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {
            customEndpointFlow.value = endpoint
        }
        override fun getSelectedGeminiModel(): Flow<String> = selectedModelFlow
        override suspend fun updateSelectedGeminiModel(model: String) {
            selectedModelFlow.value = model
        }
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = flowOf("jarvis")
        override suspend fun setSelectedAgentId(agentId: String) {}
        override fun getHotwordSensitivity(): Flow<String> = flowOf("MEDIUM")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(false)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
        override fun getFallbackEnabled(): Flow<Boolean> = fallbackEnabledFlow
        override suspend fun setFallbackEnabled(enabled: Boolean) {
            fallbackEnabledFlow.value = enabled
        }
        // Legacy manual/paid routing suite — FREE-FIRST zero-cost enforcement is tested in FreeFirstOrchestrationTest
        override fun getFreeFirstEnabled(): Flow<Boolean> = flowOf(false)
        override fun getAutoSelectBestFreeModel(): Flow<Boolean> = flowOf(false)
        override fun getFallbackProviderOrder(): Flow<List<String>> = fallbackOrderFlow
        override suspend fun setFallbackProviderOrder(providerIds: List<String>) {
            fallbackOrderFlow.value = providerIds
        }
        override fun getDiscoveredModelsByProvider(): Flow<Map<String, List<String>>> = discoveredModelsFlow
        override suspend fun updateDiscoveredModelsForProvider(providerId: String, models: List<String>) {
            discoveredModelsFlow.value = discoveredModelsFlow.value + (providerId to models)
        }
    }

    private class FakeMemoryRepository : IMemoryRepository {
        override fun getAllMemories(): Flow<List<MemoryItem>> = flowOf(emptyList())
        override suspend fun saveMemory(key: String, value: String, category: String) {}
        override suspend fun deleteMemory(id: Long) {}
    }

    private class FakeDocumentRepository : IDocumentRepository {
        override fun getAllDocuments(): Flow<List<DocumentItem>> = flowOf(emptyList())
        override suspend fun getDocumentById(id: Long): DocumentItem? = null
        override suspend fun saveDocument(title: String, fileType: String, content: String, uriString: String?): Long = 1L
        override suspend fun deleteDocument(id: Long) {}
    }

    private class FakeConversationRepository : IConversationRepository {
        override fun getAllConversations(): Flow<List<Conversation>> = flowOf(emptyList())
        override fun getConversationById(conversationId: String): Flow<Conversation?> = flowOf(null)
        override suspend fun createConversation(title: String, modelId: String?, customId: String?): String = "conv-1"
        override suspend fun updateConversationTitle(conversationId: String, newTitle: String) {}
        override suspend fun deleteConversation(conversationId: String) {}
        override suspend fun clearAllConversations() {}
        override fun getMessagesForConversation(conversationId: String): Flow<List<Message>> = flowOf(emptyList())
        override suspend fun insertMessage(message: Message) {}
        override suspend fun updateMessageContent(messageId: String, content: String, tokensPerSec: Float, durationMs: Long) {}
        override suspend fun deleteMessage(messageId: String) {}
    }

    private data class Harness(
        val settingsRepo: FakeSettingsRepository,
        val modelRouter: ModelRouter,
        val repository: GeminiInferenceRepository
    )

    private fun createHarness(
        selectedModel: String = "gemini-3.6-flash",
        apiKeys: Map<String, String> = allCloudKeys(),
        fallbackEnabled: Boolean = true,
        fallbackOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
        discoveredModels: Map<String, List<String>> = emptyMap(),
        isOnline: Boolean = true
    ): Harness {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val geminiApiClient = GeminiApiClient(baseUrl = "${baseUrl("/gemini")}/models")
        val registry = AiProviderClientRegistry(
            geminiApiClient = geminiApiClient,
            clientsOverride = mapOf(
                ModelProvider.GEMINI to GeminiProviderClient(geminiApiClient = geminiApiClient, baseUrl = baseUrl("/gemini")),
                ModelProvider.OPENAI to OpenAiProviderClient(baseUrl = baseUrl("/openai")),
                ModelProvider.ANTHROPIC to AnthropicProviderClient(baseUrl = baseUrl("/anthropic")),
                ModelProvider.GROQ to GroqProviderClient(baseUrl = baseUrl("/groq")),
                ModelProvider.OPENROUTER to OpenRouterProviderClient(baseUrl = baseUrl("/openrouter")),
                ModelProvider.DEEPSEEK to DeepSeekProviderClient(baseUrl = baseUrl("/deepseek")),
                ModelProvider.NVIDIA to NvidiaNimProviderClient(baseUrl = baseUrl("/nvidia")),
                ModelProvider.CUSTOM_OPENAI to CustomOpenAiProviderClient()
            )
        )
        val settingsRepo = FakeSettingsRepository(
            initialSelectedModel = selectedModel,
            initialApiKeys = apiKeys,
            initialFallbackEnabled = fallbackEnabled,
            initialFallbackOrder = fallbackOrder,
            initialDiscoveredModels = discoveredModels
        )
        val router = ModelRouter(
            settingsRepository = settingsRepo,
            providerClientRegistry = registry
        )
        val repo = GeminiInferenceRepository(
            context = context,
            geminiApiClient = geminiApiClient,
            universalApiClient = UniversalAiApiClient(geminiApiClient, registry),
            settingsRepository = settingsRepo,
            memoryRepository = FakeMemoryRepository(),
            documentRepository = FakeDocumentRepository(),
            conversationRepository = FakeConversationRepository(),
            dispatcher = Dispatchers.Unconfined,
            providerClientRegistry = registry,
            modelRouterOverride = router,
            networkOnlineCheckOverride = { isOnline }
        )
        return Harness(settingsRepo, router, repo)
    }

    private fun allCloudKeys(): Map<String, String> = mapOf(
        ModelProvider.GEMINI.id to "AIzaUnitTestGeminiKey1234",
        ModelProvider.OPENAI.id to "sk-openai-unittest-key",
        ModelProvider.ANTHROPIC.id to "sk-ant-unittest-key",
        ModelProvider.GROQ.id to "gsk_unittest_key",
        ModelProvider.OPENROUTER.id to "sk-or-unittest-key",
        ModelProvider.DEEPSEEK.id to "sk-deepseek-unittest-key",
        ModelProvider.NVIDIA.id to "nvapi-unittest-key"
    )

    private suspend fun executeAndCollectStates(
        repo: GeminiInferenceRepository,
        prompt: String = "Hola Jarvis",
        imageBase64: String? = null
    ): Pair<String, List<InferenceState>> {
        val states = Collections.synchronizedList(mutableListOf<InferenceState>())
        var output = ""
        kotlinx.coroutines.coroutineScope {
            val stateCollector = launch(Dispatchers.Unconfined) {
                repo.inferenceState.collect { states.add(it) }
            }
            output = repo.generateCompletionStream(
                prompt = prompt,
                conversationHistory = emptyList(),
                settings = GenerationSettings(),
                imageBase64 = imageBase64,
                imageMimeType = if (imageBase64 != null) "image/png" else null
            ).toList().joinToString("")
            stateCollector.cancel()
        }
        return output to states
    }

    private fun latestExecutionInfoFrom(states: List<InferenceState>): ModelExecutionInfo? {
        return states.mapNotNull { state ->
            when (state) {
                is InferenceState.Generating -> state.executionInfo
                is InferenceState.Error -> state.executionInfo
                else -> null
            }
        }.lastOrNull()
    }

    @Test
    fun textRequests_executeExactSelectedModelAndProvider_acrossAll7CloudProviders() = runBlocking {
        val cases = listOf(
            "gemini-3.6-flash" to ModelProvider.GEMINI,
            "gpt-4.1" to ModelProvider.OPENAI,
            "claude-sonnet-5-5" to ModelProvider.ANTHROPIC,
            "openai/gpt-oss-120b" to ModelProvider.GROQ,
            "openrouter/auto" to ModelProvider.OPENROUTER,
            "deepseek-v4-pro" to ModelProvider.DEEPSEEK,
            "nvidia/nemotron-3.5-lightning-30b-a3b" to ModelProvider.NVIDIA
        )

        val harness = createHarness(apiKeys = allCloudKeys())

        for ((modelId, expectedProvider) in cases) {
            recordedRequests.clear()
            harness.settingsRepo.updateSelectedGeminiModel(modelId)

            val (output, states) = executeAndCollectStates(harness.repository, prompt = "Explica qué es HTTP en una frase")

            assertEquals("OK desde ${expectedProvider.name}", output)
            assertEquals("Debe ejecutarse exactamente 1 solicitud HTTP para $modelId", 1, recordedRequests.size)
            val req = recordedRequests.single()
            assertEquals(expectedProvider.id, req.providerSegment())

            if (expectedProvider == ModelProvider.GEMINI) {
                assertTrue(
                    "Gemini URL debe incluir el modelo exacto $modelId, fue: ${req.path}",
                    req.path.contains("/models/$modelId:streamGenerateContent")
                )
            } else {
                val payloadModel = JSONObject(req.body).getString("model")
                assertEquals("El modelo en el payload debe coincidir exactamente con la UI", modelId, payloadModel)
            }

            val execInfo = latestExecutionInfoFrom(states)
            assertNotNull(execInfo)
            assertEquals(modelId, execInfo?.requestedModelId)
            assertEquals(modelId, execInfo?.actualModelId)
            assertEquals(expectedProvider, execInfo?.actualProvider)
            assertFalse(execInfo?.isFallbackUsed == true)
        }
    }

    @Test
    fun imageRequests_neverForceNvidia_whenGeminiOrAnotherMultimodalProviderIsSelected() = runBlocking {
        val multimodalCases = listOf(
            "gemini-3.6-flash" to ModelProvider.GEMINI,
            "gpt-4.1" to ModelProvider.OPENAI,
            "claude-sonnet-5-5" to ModelProvider.ANTHROPIC,
            "qwen/qwen3.8-27b" to ModelProvider.GROQ,
            "deepseek-flash" to ModelProvider.DEEPSEEK,
            "openrouter/auto" to ModelProvider.OPENROUTER,
            "nvidia/nemotron-3.5-super-vl-120b-a12b" to ModelProvider.NVIDIA
        )

        // All keys configured simultaneously including NVIDIA key — must NEVER hijack Gemini/OpenAI/Claude/Groq/OpenRouter!
        val harness = createHarness(apiKeys = allCloudKeys())

        for ((modelId, expectedProvider) in multimodalCases) {
            recordedRequests.clear()
            harness.settingsRepo.updateSelectedGeminiModel(modelId)

            val (output, states) = executeAndCollectStates(
                repo = harness.repository,
                prompt = "Describe esta imagen",
                imageBase64 = "ZmFrZUltYWdlQmFzZTY0"
            )

            assertEquals("OK desde ${expectedProvider.name}", output)
            assertEquals("Solo 1 solicitud para $modelId", 1, recordedRequests.size)
            val req = recordedRequests.single()
            assertEquals(expectedProvider.id, req.providerSegment())
            if (expectedProvider != ModelProvider.NVIDIA) {
                assertFalse(
                    "Enviar imagen con $modelId NO debe ir a NVIDIA",
                    recordedRequests.any { it.providerSegment() == "nvidia" }
                )
            }

            // Verify image payload is present
            assertTrue(
                "El payload de $modelId debe incluir la imagen base64",
                req.body.contains("ZmFrZUltYWdlQmFzZTY0")
            )

            val execInfo = latestExecutionInfoFrom(states)
            assertNotNull(execInfo)
            assertEquals(modelId, execInfo?.actualModelId)
            assertEquals(expectedProvider, execInfo?.actualProvider)
            assertFalse(execInfo?.isFallbackUsed == true)
        }
    }

    @Test
    fun textOnlyModels_neverReceiveImageRequests_andRejectOrFallbackPredictably() = runBlocking {
        val textOnlyModels = listOf(
            "deepseek-v4-pro",
            "openai/gpt-oss-120b",
            "nvidia/nemotron-3.5-lightning-30b-a3b"
        )

        // Part A: Fallback disabled -> zero HTTP calls and explicit rejection at VERIFY_CAPABILITIES
        val noFallbackHarness = createHarness(
            apiKeys = allCloudKeys(),
            fallbackEnabled = false
        )
        for (modelId in textOnlyModels) {
            recordedRequests.clear()
            noFallbackHarness.settingsRepo.updateSelectedGeminiModel(modelId)

            val plan = noFallbackHarness.modelRouter.plan(
                RoutingRequest(
                    requestedModelId = modelId,
                    prompt = "Analiza esta foto",
                    modalities = ModalityRequirement(requiresText = true, requiresImages = true)
                )
            )
            assertTrue(plan is RoutingPlan.Rejected)
            val rejected = plan as RoutingPlan.Rejected
            assertEquals(RoutingStep.VERIFY_CAPABILITIES, rejected.failedStep)
            assertEquals(RoutingFailureReason.UNSUPPORTED_MODALITY, rejected.reason)

            val (output, states) = executeAndCollectStates(
                repo = noFallbackHarness.repository,
                prompt = "Analiza esta foto",
                imageBase64 = "ZmFrZUltYWdlQmFzZTY0"
            )
            assertTrue("No debe enviarse ninguna solicitud HTTP a un modelo solo texto con imagen", recordedRequests.isEmpty())
            assertTrue(output.contains("no admite", ignoreCase = true))
            assertTrue(states.any { it is InferenceState.Error })
        }

        // Part B: Fallback enabled with Gemini credentialed -> routes to Gemini multimodal, NEVER calls DeepSeek/Groq/NVIDIA text-only
        val fallbackHarness = createHarness(
            apiKeys = mapOf(
                ModelProvider.DEEPSEEK.id to "sk-deepseek-unittest-key",
                ModelProvider.GROQ.id to "gsk_unittest_key",
                ModelProvider.NVIDIA.id to "nvapi-unittest-key",
                ModelProvider.GEMINI.id to "AIzaUnitTestGeminiKey1234"
            ),
            fallbackEnabled = true,
            fallbackOrder = listOf(ModelProvider.GEMINI.id)
        )
        for (modelId in textOnlyModels) {
            recordedRequests.clear()
            fallbackHarness.settingsRepo.updateSelectedGeminiModel(modelId)

            val (output, states) = executeAndCollectStates(
                repo = fallbackHarness.repository,
                prompt = "Analiza esta foto",
                imageBase64 = "ZmFrZUltYWdlQmFzZTY0"
            )
            assertEquals("OK desde GEMINI", output)
            assertEquals(1, recordedRequests.size)
            assertEquals("gemini", recordedRequests.single().providerSegment())
            assertTrue(recordedRequests.single().body.contains("ZmFrZUltYWdlQmFzZTY0"))

            val execInfo = latestExecutionInfoFrom(states)
            assertNotNull(execInfo)
            assertEquals(modelId, execInfo?.requestedModelId)
            assertEquals("gemini-3.6-flash", execInfo?.actualModelId)
            assertEquals(ModelProvider.GEMINI, execInfo?.actualProvider)
            assertTrue(execInfo?.isFallbackUsed == true)
            assertFalse(execInfo?.fallbackReason.isNullOrBlank())
        }
    }

    @Test
    fun unknownModelId_neverSubstitutesFirstModel_andMakesZeroNetworkCalls() = runBlocking {
        assertNull(CloudAiModel.findByIdOrNull("modelo-fantasma/v99"))

        val harness = createHarness(
            selectedModel = "modelo-fantasma/v99",
            apiKeys = allCloudKeys()
        )
        val (output, states) = executeAndCollectStates(harness.repository, prompt = "Hola")

        assertTrue("Un identificador desconocido no debe disparar llamadas HTTP", recordedRequests.isEmpty())
        assertTrue(output.contains("no existe", ignoreCase = true))
        assertTrue(states.any { it is InferenceState.Error })
    }

    @Test
    fun fallback_neverUsesUncredentialedProviders_andActivatesOn429RateLimitWithTransparentUiInfo() = runBlocking {
        // Only GEMINI and OPENAI have keys; NVIDIA and ANTHROPIC appear earlier in order WITHOUT keys!
        val harness = createHarness(
            selectedModel = "gemini-3.6-flash",
            apiKeys = mapOf(
                ModelProvider.GEMINI.id to "AIzaUnitTestGeminiKey1234",
                ModelProvider.OPENAI.id to "sk-openai-unittest-key"
            ),
            fallbackEnabled = true,
            fallbackOrder = listOf(
                ModelProvider.NVIDIA.id,     // No key -> MUST be skipped
                ModelProvider.ANTHROPIC.id,  // No key -> MUST be skipped
                ModelProvider.OPENAI.id,     // Has key -> MUST be used on Gemini 429
                ModelProvider.GROQ.id        // No key -> skipped
            )
        )

        handler = { req ->
            when (req.providerSegment()) {
                "gemini" -> 429 to """{"error":{"code":429,"message":"Rate limit exceeded on Gemini"}}"""
                "openai" -> 200 to sseOpenAiChunk("Respaldo exitoso desde OpenAI")
                else -> 500 to """{"error":{"message":"Uncredentialed provider ${req.providerSegment()} should NEVER be called"}}"""
            }
        }

        val (output, states) = executeAndCollectStates(harness.repository, prompt = "Hola Jarvis")

        assertEquals("Respaldo exitoso desde OpenAI", output)
        // Gemini retries temporary 429 up to MAX_RETRY_ATTEMPTS (1 initial + 2 retries = 3), then falls back to OpenAI
        val geminiAttempts = recordedRequests.count { it.providerSegment() == "gemini" }
        val openAiAttempts = recordedRequests.count { it.providerSegment() == "openai" }
        assertEquals(3, geminiAttempts)
        assertEquals(1, openAiAttempts)
        assertEquals(4, recordedRequests.size)
        assertEquals("openai", recordedRequests.last().providerSegment())
        assertEquals("gpt-4.1", JSONObject(recordedRequests.last().body).getString("model"))
        assertFalse(recordedRequests.any { it.providerSegment() == "nvidia" || it.providerSegment() == "anthropic" })

        assertTrue(harness.modelRouter.isProviderInCooldown(ModelProvider.GEMINI))
        assertFalse(harness.modelRouter.isProviderInCooldown(ModelProvider.OPENAI))

        val execInfo = latestExecutionInfoFrom(states)
        assertNotNull(execInfo)
        assertEquals("gemini-3.6-flash", execInfo?.requestedModelId)
        assertEquals("gpt-4.1", execInfo?.actualModelId)
        assertEquals(ModelProvider.OPENAI, execInfo?.actualProvider)
        assertTrue(execInfo?.isFallbackUsed == true)
        assertFalse(execInfo?.fallbackReason.isNullOrBlank())
    }
}
