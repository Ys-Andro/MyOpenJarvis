package com.example.jarvisai.data.ai

import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.RoutingFailureReason
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.RoutingStep
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRouterTierTest {

    private class TestSettingsRepository(
        private val apiKeys: Map<String, String> = emptyMap(),
        private val customEndpoint: String? = null,
        private val fallbackEnabled: Boolean = true,
        private val fallbackOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
        private val discoveredModels: Map<String, List<String>> = emptyMap()
    ) : ISettingsRepository {
        override fun getSettings(): Flow<GenerationSettings> = flowOf(GenerationSettings())
        override suspend fun updateSettings(settings: GenerationSettings) {}
        override fun getUserProfile(): Flow<UserProfile> = flowOf(UserProfile())
        override suspend fun updateUserProfile(profile: UserProfile) {}
        override fun getApiKey(): Flow<String?> = flowOf(null)
        override suspend fun updateApiKey(apiKey: String) {}
        override fun getProviderApiKey(providerId: String): Flow<String?> = flowOf(apiKeys[providerId])
        override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {}
        override fun getAllProviderApiKeys(): Flow<Map<String, String>> = flowOf(apiKeys)
        override fun getCustomOpenAiEndpoint(): Flow<String?> = flowOf(customEndpoint)
        override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {}
        override fun getSelectedGeminiModel(): Flow<String> = flowOf("gemini-3.6-flash")
        override suspend fun updateSelectedGeminiModel(model: String) {}
        override fun getAppTheme(): Flow<AppThemeMode> = flowOf(AppThemeMode.DARK_JARVIS)
        override suspend fun setAppTheme(theme: AppThemeMode) {}
        override fun getSelectedAgentId(): Flow<String> = flowOf("jarvis")
        override suspend fun setSelectedAgentId(agentId: String) {}
        override fun getHotwordSensitivity(): Flow<String> = flowOf("MEDIUM")
        override suspend fun setHotwordSensitivity(level: String) {}
        override fun getHotwordAutoLaunchApp(): Flow<Boolean> = flowOf(false)
        override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {}
        override fun getFallbackEnabled(): Flow<Boolean> = flowOf(fallbackEnabled)
        override fun getFallbackProviderOrder(): Flow<List<String>> = flowOf(fallbackOrder)
        override fun getDiscoveredModelsByProvider(): Flow<Map<String, List<String>>> = flowOf(discoveredModels)
        // Legacy manual routing tier suite — FREE-FIRST zero-cost enforcement is tested in FreeFirstOrchestrationTest
        override fun getFreeFirstEnabled(): Flow<Boolean> = flowOf(false)
        override fun getAutoSelectBestFreeModel(): Flow<Boolean> = flowOf(false)
    }

    @Test
    fun `determineTier assigns FAST to short instructions and routine commands`() {
        val router = ModelRouter(TestSettingsRepository())
        assertEquals(ModelRouter.RoutingTier.FAST, router.determineTier("enciende la linterna", hasImage = false))
        assertEquals(ModelRouter.RoutingTier.FAST, router.determineTier("¿qué hora es?", hasImage = false))
        assertEquals(ModelRouter.RoutingTier.FAST, router.determineTier("silencia el móvil", hasImage = false))
    }

    @Test
    fun `determineTier assigns ADVANCED to prompts over 400 chars, with image, or complex planning`() {
        val router = ModelRouter(TestSettingsRepository())
        assertEquals(ModelRouter.RoutingTier.ADVANCED, router.determineTier("describe esto", hasImage = true))
        val longPrompt = "A".repeat(405)
        assertEquals(ModelRouter.RoutingTier.ADVANCED, router.determineTier(longPrompt, hasImage = false))
        assertEquals(ModelRouter.RoutingTier.ADVANCED, router.determineTier("planifica paso a paso una estrategia", hasImage = false))
        assertEquals(ModelRouter.RoutingTier.ADVANCED, router.determineTier("resuelve este problema complejo de física", hasImage = false))
    }

    @Test
    fun `plan preserves exact openrouter auto model when configured and never silently substitutes`() = runBlocking {
        val router = ModelRouter(
            TestSettingsRepository(
                apiKeys = mapOf(
                    ModelProvider.OPENROUTER.id to "sk-or-test-key",
                    ModelProvider.NVIDIA.id to "nvapi-test-key"
                )
            )
        )
        val plan = router.plan(
            RoutingRequest(
                requestedModelId = "openrouter/auto",
                prompt = "hola",
                modalities = ModalityRequirement(requiresText = true, requiresImages = true)
            )
        )
        assertTrue(plan is RoutingPlan.Ready)
        val ready = plan as RoutingPlan.Ready
        assertEquals("openrouter/auto", ready.requestedModel.id)
        assertEquals("openrouter/auto", ready.candidates.first().model.id)
        assertEquals(ModelProvider.OPENROUTER, ready.candidates.first().model.provider)
        assertFalse(ready.candidates.first().isFallback)
    }

    @Test
    fun `plan rejects unknown model id without substituting catalog first model`() = runBlocking {
        val router = ModelRouter(
            TestSettingsRepository(
                apiKeys = mapOf(ModelProvider.GEMINI.id to "AIzaFakeKey1234567890")
            )
        )
        val plan = router.plan(RoutingRequest(requestedModelId = "modelo/inexistente-404"))
        assertTrue(plan is RoutingPlan.Rejected)
        val rejected = plan as RoutingPlan.Rejected
        assertEquals(RoutingStep.IDENTIFY_MODEL, rejected.failedStep)
        assertEquals(RoutingFailureReason.UNKNOWN_MODEL, rejected.reason)
        assertTrue(router.candidates(primaryId = "modelo/inexistente-404", prompt = "hola").isEmpty())
    }

    @Test
    fun `candidates selects only credentialed fallback and avoids duplicate primary`() = runBlocking {
        val router = ModelRouter(
            TestSettingsRepository(
                apiKeys = mapOf(
                    ModelProvider.GEMINI.id to "AIzaFakeKey1234567890",
                    ModelProvider.GROQ.id to "gsk-12345"
                )
            )
        )
        val candidates = router.candidates(primaryId = "gemini-3.6-flash", prompt = "hola")
        assertEquals(2, candidates.size)
        assertEquals("gemini-3.6-flash", candidates[0].id)
        assertEquals(ModelProvider.GROQ, candidates[1].provider)
        assertFalse(candidates.any { it.provider == ModelProvider.NVIDIA })
    }
}
