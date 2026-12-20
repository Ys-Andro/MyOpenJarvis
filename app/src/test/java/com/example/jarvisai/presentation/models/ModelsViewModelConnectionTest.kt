package com.example.jarvisai.presentation.models

import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.NvidiaNimProviderClient
import com.example.jarvisai.data.api.provider.OpenAiProviderClient
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderConfigStage
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.example.jarvisai.domain.repository.ITtsRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelsViewModelConnectionTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var server: HttpServer
    private var port: Int = 0
    private var responseMode: String = "VALID"

    private class FakeSettingsRepository : ISettingsRepository {
        val providerKeys = MutableStateFlow<Map<String, String>>(emptyMap())
        val geminiKey = MutableStateFlow<String?>(null)
        val customEndpoint = MutableStateFlow<String?>(null)
        val selectedModel = MutableStateFlow("gemini-3.6-flash")

        override fun getSettings(): Flow<GenerationSettings> = flowOf(GenerationSettings())
        override suspend fun updateSettings(settings: GenerationSettings) {}
        override fun getUserProfile(): Flow<UserProfile> = flowOf(UserProfile())
        override suspend fun updateUserProfile(profile: UserProfile) {}
        override fun getApiKey(): Flow<String?> = geminiKey
        override suspend fun updateApiKey(apiKey: String) {
            val trimmed = apiKey.trim()
            geminiKey.value = trimmed.ifBlank { null }
            val copy = providerKeys.value.toMutableMap()
            if (trimmed.isBlank()) copy.remove("gemini") else copy["gemini"] = trimmed
            providerKeys.value = copy
        }
        override fun getProviderApiKey(providerId: String): Flow<String?> =
            providerKeys.map { it[providerId.lowercase()] }
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
            val id = providerId.lowercase()
            val trimmed = apiKey.trim()
            if (id == "gemini") {
                updateApiKey(trimmed)
                return
            }
            val copy = providerKeys.value.toMutableMap()
            if (trimmed.isBlank()) copy.remove(id) else copy[id] = trimmed
            providerKeys.value = copy
        }
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = providerKeys
        override fun getCustomOpenAiEndpoint(): Flow<String?> = customEndpoint
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {
            customEndpoint.value = endpoint.trim().ifBlank { null }
        }
        override fun getSelectedGeminiModel(): Flow<String> = selectedModel
        override suspend fun updateSelectedGeminiModel(model: String) { selectedModel.value = model }
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = flowOf("jarvis_prime")
        override suspend fun setSelectedAgentId(agentId: String) {}
        override fun getHotwordSensitivity(): Flow<String> = flowOf("LOW")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(true)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
    }

    private val fakeTts = object : ITtsRepository {
        override val isSpeaking: Flow<Boolean> = flowOf(false)
        override suspend fun speak(text: String, pitch: Float, speed: Float, queueMode: Int) {}
        override suspend fun stop() {}
        override suspend fun release() {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.rawPath
            val (code, body) = when (responseMode) {
                "INVALID_KEY" -> 401 to """{"error":{"message":"Invalid key"}}"""
                "RATE_LIMIT" -> 429 to """{"error":{"message":"Too many requests","type":"rate_limit_error"}}"""
                else -> when {
                    path.endsWith("/models") -> 200 to """{"data":[{"id":"gpt-4o"},{"id":"nvidia/nemotron-3-super-120b"}]}"""
                    path.endsWith("/chat/completions") -> 200 to """{"choices":[{"message":{"content":"ok"}}]}"""
                    else -> 404 to "{}"
                }
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
        Dispatchers.resetMain()
    }

    private fun createViewModel(repo: FakeSettingsRepository): ModelsViewModel {
        val baseUrl = "http://127.0.0.1:$port"
        val registry = AiProviderClientRegistry(
            clientsOverride = mapOf(
                ModelProvider.OPENAI to OpenAiProviderClient(baseUrl = baseUrl),
                ModelProvider.NVIDIA to NvidiaNimProviderClient(baseUrl = baseUrl),
                ModelProvider.GEMINI to com.example.jarvisai.data.api.provider.GeminiProviderClient(baseUrl = baseUrl),
                ModelProvider.ANTHROPIC to com.example.jarvisai.data.api.provider.AnthropicProviderClient(baseUrl = baseUrl),
                ModelProvider.GROQ to com.example.jarvisai.data.api.provider.GroqProviderClient(baseUrl = baseUrl),
                ModelProvider.OPENROUTER to com.example.jarvisai.data.api.provider.OpenRouterProviderClient(baseUrl = baseUrl),
                ModelProvider.DEEPSEEK to com.example.jarvisai.data.api.provider.DeepSeekProviderClient(baseUrl = baseUrl),
                ModelProvider.CUSTOM_OPENAI to com.example.jarvisai.data.api.provider.CustomOpenAiProviderClient()
            )
        )
        return ModelsViewModel(
            settingsRepository = repo,
            ttsRepository = fakeTts,
            context = RuntimeEnvironment.getApplication(),
            providerClientRegistry = registry
        )
    }

    @Test
    fun fullCrudAndRealValidationLifecycle_updatesConnectionStateAutomatically() = runTest(testDispatcher) {
        val repo = FakeSettingsRepository()
        val vm = createViewModel(repo)
        advanceUntilIdle()

        // 1. Initial unconfigured state
        assertEquals(0, vm.uiState.value.configuredProvidersCount)
        assertEquals(0, vm.uiState.value.connectedProvidersCount)

        // 2. Save OpenAI key -> Configured (not yet Connected)
        vm.updateProviderApiKey("openai", "sk-real-test-key-123456")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.configuredProvidersCount)
        assertEquals(0, vm.uiState.value.connectedProvidersCount)
        assertEquals(
            ProviderConfigStage.CONFIGURED_UNVERIFIED,
            vm.uiState.value.providerConnectionStates["openai"]?.stage
        )

        // 3. Verify via real HTTP request -> Connected + models populated
        responseMode = "VALID"
        vm.verifyProviderConnection("openai")
        awaitValidation(vm, "openai")
        assertEquals(1, vm.uiState.value.connectedProvidersCount)
        assertEquals(
            ProviderConfigStage.CONNECTED,
            vm.uiState.value.providerConnectionStates["openai"]?.stage
        )
        assertEquals(
            ValidationStatus.VALID,
            vm.uiState.value.providerConnectionStates["openai"]?.lastValidation?.status
        )
        assertTrue(vm.uiState.value.providerAvailableModels["openai"].orEmpty().contains("gpt-4o"))

        // 4. Modify key -> Connected automatically clears back to Configured (Unverified)
        vm.updateProviderApiKey("openai", "sk-modified-test-key-789")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.configuredProvidersCount)
        assertEquals(0, vm.uiState.value.connectedProvidersCount)
        assertEquals(
            ProviderConfigStage.CONFIGURED_UNVERIFIED,
            vm.uiState.value.providerConnectionStates["openai"]?.stage
        )

        // 5. Verify failing HTTP response -> Error state
        responseMode = "INVALID_KEY"
        vm.verifyProviderConnection("openai")
        awaitValidation(vm, "openai")
        assertEquals(
            ProviderConfigStage.ERROR,
            vm.uiState.value.providerConnectionStates["openai"]?.stage
        )
        assertEquals(
            ValidationStatus.INVALID_KEY,
            vm.uiState.value.providerConnectionStates["openai"]?.lastValidation?.status
        )

        // 6. Delete key -> Not configured, validation cleared
        vm.deleteProviderApiKey("openai")
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.configuredProvidersCount)
        assertEquals(0, vm.uiState.value.connectedProvidersCount)
        assertNull(vm.uiState.value.providerConnectionStates["openai"]?.lastValidation)
        assertFalse(vm.uiState.value.isProviderConfigured("openai"))
    }

    @Test
    fun geminiKeyIsNotDoubleCountedInUiState() = runTest(testDispatcher) {
        val repo = FakeSettingsRepository()
        val vm = createViewModel(repo)
        advanceUntilIdle()

        vm.updateApiKey("AIzaTestKey1234567890123")
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.configuredProvidersCount)
        assertEquals("AIzaTestKey1234567890123", vm.uiState.value.effectiveProviderKeys()["gemini"])
    }

    private fun TestScope.awaitValidation(vm: ModelsViewModel, providerId: String) {
        advanceUntilIdle()
        val deadline = System.currentTimeMillis() + 5_000
        while (
            (vm.uiState.value.providerConnectionStates[providerId]?.isValidating == true ||
                vm.uiState.value.providerConnectionStates[providerId]?.lastValidation == null) &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(20)
            advanceUntilIdle()
        }
    }
}
