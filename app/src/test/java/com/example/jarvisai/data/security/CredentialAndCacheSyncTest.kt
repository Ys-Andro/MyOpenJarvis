package com.example.jarvisai.data.security

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.jarvisai.data.ai.ModelRouter
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.CustomOpenAiProviderClient
import com.example.jarvisai.data.api.provider.OpenAiProviderClient
import com.example.jarvisai.data.local.datastore.AppPreferences
import com.example.jarvisai.data.local.datastore.jarvisDataStore
import com.example.jarvisai.data.repository.SettingsRepositoryImpl
import com.example.jarvisai.domain.model.ModelCacheStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderAvailabilityState
import com.example.jarvisai.domain.model.ProviderConfigStage
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.ProviderPersistedState
import com.example.jarvisai.domain.model.RoutingPlan
import com.example.jarvisai.domain.model.RoutingRequest
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.domain.repository.ITtsRepository
import com.example.jarvisai.presentation.models.ModelsViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.KeyGenerator

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CredentialAndCacheSyncTest {

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val viewModelStores = mutableListOf<ViewModelStore>()
    private lateinit var server: HttpServer
    private var port: Int = 0
    private var openAiModelsPayload: String = """{"data":[{"id":"gpt-4o"},{"id":"gpt-old-account"}]}"""
    private var customModelsPayload: String = """{"data":[{"id":"local-llama-server-a"}]}"""
    private val modelsFetchCount = AtomicInteger(0)
    private val clock = AtomicLong(1_700_000_000_000L)

    private val fakeTts = object : ITtsRepository {
        override val isSpeaking: Flow<Boolean> = flowOf(false)
        override suspend fun speak(text: String, pitch: Float, speed: Float, queueMode: Int) {}
        override suspend fun stop() {}
        override suspend fun release() {}
    }

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(mainDispatcher)
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        SecureSecretStore.keyProvider = { key }
        SecureSecretStore.clearDecryptionError()
        clock.set(1_700_000_000_000L)
        modelsFetchCount.set(0)
        openAiModelsPayload = """{"data":[{"id":"gpt-4o"},{"id":"gpt-old-account"}]}"""
        customModelsPayload = """{"data":[{"id":"local-llama-server-a"}]}"""

        val context = RuntimeEnvironment.getApplication()
        context.jarvisDataStore.edit { it.clear() }

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        port = server.address.port
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.rawPath
            val (code, body) = when {
                path.contains("/openai/models") || (path.endsWith("/models") && !path.contains("/custom")) -> {
                    modelsFetchCount.incrementAndGet()
                    200 to openAiModelsPayload
                }
                path.contains("/custom") && path.endsWith("/models") -> {
                    modelsFetchCount.incrementAndGet()
                    200 to customModelsPayload
                }
                path.endsWith("/chat/completions") -> 200 to """{"choices":[{"message":{"content":"ok"}}]}"""
                else -> 404 to "{}"
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        if (::server.isInitialized) server.stop(0)
        runBlocking {
            RuntimeEnvironment.getApplication().jarvisDataStore.edit { it.clear() }
        }
        SecureSecretStore.resetKeyProviderForTesting()
        SecureSecretStore.clearDecryptionError()
        Dispatchers.resetMain()
    }

    private fun buildRegistry(): AiProviderClientRegistry {
        val baseUrl = "http://127.0.0.1:$port"
        return AiProviderClientRegistry(
            clientsOverride = mapOf(
                ModelProvider.OPENAI to OpenAiProviderClient(baseUrl = "$baseUrl/openai"),
                ModelProvider.CUSTOM_OPENAI to CustomOpenAiProviderClient()
            )
        )
    }

    private fun createManagedViewModel(
        prefs: AppPreferences,
        registry: AiProviderClientRegistry,
        router: ModelRouter? = null
    ): ModelsViewModel {
        val context = RuntimeEnvironment.getApplication()
        val repo = SettingsRepositoryImpl(prefs)
        val store = ViewModelStore()
        viewModelStores += store
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ModelsViewModel(
                    settingsRepository = repo,
                    ttsRepository = fakeTts,
                    context = context,
                    providerClientRegistry = registry,
                    modelRouter = router,
                    clockMillis = { clock.get() }
                ) as T
            }
        }
        return ViewModelProvider(store, factory)[ModelsViewModel::class.java]
    }

    private suspend fun waitUntil(timeoutMs: Long = 5_000L, predicate: suspend () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!predicate()) {
                delay(20L)
            }
        }
    }

    @Test
    fun saveModifyDeleteKey_encryptsAtRest_invalidatesCacheAndResetsRouterHealth() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context, clockMillis = { clock.get() })
        val repo = SettingsRepositoryImpl(prefs)
        val registry = buildRegistry()
        val router = ModelRouter(repo)
        registry.addConfigInvalidationListener { provider -> router.onProviderConfigChanged(provider) }

        val keyA = "sk-account-alpha-11111"
        val keyB = "sk-account-bravo-22222"
        prefs.updateProviderApiKey("openai", keyA)

        // Verify encrypted at rest and never plaintext
        val rawBefore = context.jarvisDataStore.data.first()
        val rawKeyA = rawBefore[stringPreferencesKey("openai_api_key")].orEmpty()
        assertTrue(rawKeyA.startsWith("enc:v1:"))
        assertFalse(rawKeyA.contains(keyA))

        val fpA = rawBefore[stringPreferencesKey("ai_provider_config_fingerprints_json")].orEmpty()
        assertTrue(fpA.contains("sha256:v1:"))
        assertFalse(fpA.contains(keyA))

        // Populate verified cache & persisted state for keyA
        val verifiedFpA = registry.configFingerprint(ModelProvider.OPENAI, keyA, null)
        prefs.updateProviderModelCache(
            providerId = "openai",
            models = listOf("gpt-4o", "gpt-old-account"),
            configFingerprint = verifiedFpA,
            updatedAtMillis = clock.get()
        )
        prefs.updateProviderPersistedState(
            ProviderPersistedState(
                providerId = "openai",
                validationStatus = ValidationStatus.VALID,
                lastValidatedAtMillis = clock.get(),
                lastValidatedFingerprint = verifiedFpA,
                selectedModelId = "custom/old-model",
                availabilityState = ProviderAvailabilityState.AVAILABLE
            )
        )
        assertEquals(listOf("gpt-4o", "gpt-old-account"), prefs.discoveredModelsByProvider.first()["openai"])

        // Simulate router failure cooldown on old key
        router.recordProviderFailure(ModelProvider.OPENAI, "rate limit on alpha")

        // Modify key to a NEW non-blank keyB -> cache, validation, and dynamic selection MUST invalidate
        prefs.updateProviderApiKey("openai", keyB)
        registry.invalidateProviderConfig("openai")

        val afterModify = context.jarvisDataStore.data.first()
        val fpB = afterModify[stringPreferencesKey("ai_provider_config_fingerprints_json")].orEmpty()
        assertNotEquals(fpA, fpB)
        assertFalse(fpB.contains(keyB))

        assertNull("Old credential models must not leak after key change", prefs.discoveredModelsByProvider.first()["openai"])
        val cacheAfterModify = prefs.providerModelCaches.first()["openai"]
        assertNotNull(cacheAfterModify)
        assertTrue(cacheAfterModify!!.isInvalidated)

        val stateAfterModify = prefs.providerPersistedStates.first()["openai"]
        assertNull(stateAfterModify?.validationStatus)
        assertNull(stateAfterModify?.lastValidatedFingerprint)
        assertEquals(ProviderAvailabilityState.UNKNOWN, stateAfterModify?.availabilityState)

        // Verify router cooldown was cleared on key change
        val verifiedAfter = router.plan(
            RoutingRequest(
                requestedModelId = "gpt-4o",
                freeFirstEnabled = false
            )
        )
        assertTrue(verifiedAfter is RoutingPlan.Ready)

        // Delete key -> clears key, fingerprint, and keeps cache invalidated
        prefs.updateProviderApiKey("openai", "")
        assertNull(prefs.getProviderApiKey("openai").first())
        assertNull(prefs.discoveredModelsByProvider.first()["openai"])
        assertEquals(
            ProviderAvailabilityState.DISCONNECTED,
            prefs.providerPersistedStates.first()["openai"]?.availabilityState
        )
    }

    @Test
    fun corruptedAndPlaintextCredentials_areFlaggedPerProvider_withoutSilentDeletionOrCrossClearing() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context, clockMillis = { clock.get() })

        // Seed schema v2 so plaintext is rejected instead of auto-migrated
        context.jarvisDataStore.edit { editable ->
            editable[intPreferencesKey("credential_schema_version")] = AppPreferences.CURRENT_CREDENTIAL_SCHEMA_VERSION
            editable[stringPreferencesKey("openai_api_key")] = "enc:v1:corrupted-payload-openai"
            editable[stringPreferencesKey("groq_api_key")] = "gsk_unencrypted_legacy_plaintext"
        }
        prefs.updateProviderApiKey("nvidia", "nvapi-valid-key-77777")

        val errors = prefs.decryptionErrorProviders.first()
        assertTrue(errors.containsKey("openai"))
        assertTrue(errors.containsKey("groq"))
        assertFalse(errors.containsKey("nvidia"))

        // Corrupted raw values must NOT be silently deleted
        val raw = context.jarvisDataStore.data.first()
        assertEquals("enc:v1:corrupted-payload-openai", raw[stringPreferencesKey("openai_api_key")])
        assertEquals("gsk_unencrypted_legacy_plaintext", raw[stringPreferencesKey("groq_api_key")])

        // Affected providers flagged REQUIRES_REENTRY, never marked valid
        assertTrue(prefs.providerPersistedStates.first()["openai"]?.requiresKeyReentry == true)
        assertTrue(prefs.providerPersistedStates.first()["groq"]?.requiresKeyReentry == true)
        assertFalse(prefs.providerPersistedStates.first()["nvidia"]?.requiresKeyReentry == true)

        // Router refuses to route to corrupted provider
        val repo = SettingsRepositoryImpl(prefs)
        val router = ModelRouter(repo)
        val planWithFallback = router.plan(RoutingRequest(requestedModelId = "gpt-4o", freeFirstEnabled = false))
        when (planWithFallback) {
            is RoutingPlan.Rejected -> Unit
            is RoutingPlan.Ready -> assertTrue(
                "Corrupted openai must never be selected as a routing candidate",
                planWithFallback.candidates.none { it.model.provider == ModelProvider.OPENAI }
            )
        }
        prefs.setFallbackEnabled(false)
        val planNoFallback = router.plan(RoutingRequest(requestedModelId = "gpt-4o", freeFirstEnabled = false))
        assertTrue(planNoFallback is RoutingPlan.Rejected)

        // Recovering ONLY openai clears openai's error while keeping groq flagged
        prefs.updateProviderApiKey("openai", "sk-recovered-openai-55555")
        val errorsAfterRecovery = prefs.decryptionErrorProviders.first()
        assertFalse(errorsAfterRecovery.containsKey("openai"))
        assertTrue(errorsAfterRecovery.containsKey("groq"))
        assertTrue(prefs.keyDecryptionError.first())
    }

    @Test
    fun legacyMigration_migratesPlaintextAndAliasesAtomically_invalidatesUntimestampedCache_andPreservesUnrecoverable() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context, clockMillis = { clock.get() })

        // Simulate legacy v0 store with aliases, plaintext canonical key, custom endpoint,
        // unrecoverable encrypted entry, and untimestamped discovered models
        context.jarvisDataStore.edit { editable ->
            editable[stringPreferencesKey("api_key")] = "AIzaLegacyAliasGeminiKey"
            editable[stringPreferencesKey("openai_key")] = "sk-legacy-alias-openai"
            editable[stringPreferencesKey("groq_api_key")] = "gsk_v0_plaintext_canonical"
            editable[stringPreferencesKey("deepseek_api_key")] = "enc:v1:unrecoverable-legacy-cipher"
            editable[stringPreferencesKey("custom_endpoint")] = "http://127.0.0.1:$port/custom"
            editable[stringPreferencesKey("ai_discovered_models_json")] =
                """{"openai":["stale-legacy-model"]}"""
        }

        val report = prefs.migrateLegacyCredentialsIfNeeded()
        assertEquals(AppPreferences.CURRENT_CREDENTIAL_SCHEMA_VERSION, report.schemaVersionAfter)
        assertTrue(report.migratedProviders.contains("gemini"))
        assertTrue(report.migratedProviders.contains("openai"))
        assertTrue(report.migratedProviders.contains("groq"))
        assertTrue(report.failedProviders.containsKey("deepseek"))
        assertTrue(report.hasFailures)

        // Verify migrated keys are encrypted at rest and decrypted cleanly
        val raw = context.jarvisDataStore.data.first()
        assertTrue(raw[stringPreferencesKey("gemini_api_key")].orEmpty().startsWith("enc:v1:"))
        assertTrue(raw[stringPreferencesKey("openai_api_key")].orEmpty().startsWith("enc:v1:"))
        assertTrue(raw[stringPreferencesKey("groq_api_key")].orEmpty().startsWith("enc:v1:"))
        assertEquals("enc:v1:unrecoverable-legacy-cipher", raw[stringPreferencesKey("deepseek_api_key")])
        assertEquals("AIzaLegacyAliasGeminiKey", prefs.getProviderApiKey("gemini").first())
        assertEquals("sk-legacy-alias-openai", prefs.getProviderApiKey("openai").first())
        assertEquals("gsk_v0_plaintext_canonical", prefs.getProviderApiKey("groq").first())
        assertEquals("http://127.0.0.1:$port/custom", prefs.customOpenAiEndpoint.first())

        // Untimestamped legacy discovered models must be invalidated (not trusted as verified)
        assertNull(prefs.discoveredModelsByProvider.first()["openai"])
        assertTrue(prefs.providerModelCaches.first()["openai"]?.isInvalidated == true)

        // Unrecoverable deepseek entry flagged for re-entry without deleting ciphertext
        assertTrue(prefs.providerPersistedStates.first()["deepseek"]?.requiresKeyReentry == true)
    }

    @Test
    fun cacheTtl_manualRefresh_controlledAutoRefresh_andCustomEndpointInvalidation() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = AppPreferences(context, clockMillis = { clock.get() })
        val registry = buildRegistry()
        val router = ModelRouter(SettingsRepositoryImpl(prefs))
        val vm = createManagedViewModel(prefs, registry, router)

        // Save key & verify -> cache is FRESH
        vm.updateProviderApiKey("openai", "sk-live-test-12345")
        waitUntil { vm.uiState.value.isProviderConfigured("openai") }
        vm.verifyProviderConnection("openai")
        waitUntil { vm.uiState.value.providerConnectionStates["openai"]?.stage == ProviderConfigStage.CONNECTED }

        val connFresh = vm.uiState.value.providerConnectionStates["openai"]!!
        assertEquals(ModelCacheStatus.FRESH, connFresh.cacheStatus)
        assertEquals(listOf("gpt-4o", "gpt-old-account"), connFresh.availableModels)

        // Advance clock past TTL (6h + 1s) -> cache becomes STALE and controlled auto-refresh triggers once
        clock.addAndGet(ProviderModelCacheEntry.DEFAULT_TTL_MS + 1_000L)
        val fpOpenAi = registry.configFingerprint(ModelProvider.OPENAI, "sk-live-test-12345", null)
        assertEquals(
            ModelCacheStatus.STALE,
            vm.uiState.value.providerModelCaches["openai"]!!.cacheStatus(fpOpenAi, clock.get())
        )

        // Controlled auto-refresh fetches new models once, then does not re-fetch fresh cache
        openAiModelsPayload = """{"data":[{"id":"gpt-4o"},{"id":"gpt-refreshed"}]}"""
        val beforeAuto = modelsFetchCount.get()
        vm.autoRefreshStaleProvidersIfNeeded()
        waitUntil {
            modelsFetchCount.get() == beforeAuto + 1 &&
                vm.uiState.value.providerConnectionStates["openai"]?.cacheStatus == ModelCacheStatus.FRESH &&
                vm.uiState.value.providerConnectionStates["openai"]?.availableModels == listOf("gpt-4o", "gpt-refreshed")
        }

        val afterFirstAuto = modelsFetchCount.get()
        vm.autoRefreshStaleProvidersIfNeeded()
        delay(80L)
        assertEquals("Auto-refresh should not re-fetch fresh cache", afterFirstAuto, modelsFetchCount.get())

        // Manual refresh (force = true) always runs immediately
        vm.refreshProviderModels("openai", force = true)
        waitUntil { modelsFetchCount.get() == afterFirstAuto + 1 }

        // Changing custom OpenAI server URL MUST invalidate custom discovered models
        vm.updateCustomOpenAiEndpoint("http://127.0.0.1:$port/custom")
        vm.updateProviderApiKey("custom", "local-token-a")
        waitUntil {
            prefs.customOpenAiEndpoint.first() == "http://127.0.0.1:$port/custom" &&
                prefs.getProviderApiKey("custom").first() == "local-token-a"
        }
        val customFpA = registry.configFingerprint(ModelProvider.CUSTOM_OPENAI, "local-token-a", "http://127.0.0.1:$port/custom")
        prefs.updateProviderModelCache(
            providerId = "custom",
            models = listOf("local-llama-server-a"),
            configFingerprint = customFpA,
            updatedAtMillis = clock.get()
        )
        waitUntil { prefs.discoveredModelsByProvider.first()["custom"] == listOf("local-llama-server-a") }

        vm.updateCustomOpenAiEndpoint("http://127.0.0.1:$port/custom-b")
        waitUntil {
            prefs.discoveredModelsByProvider.first()["custom"] == null &&
                prefs.providerModelCaches.first()["custom"]?.isInvalidated == true
        }
    }

    @Test
    fun appRestart_restoresPersistedProviderState_andKeepsInvalidatedCacheEmpty() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs1 = AppPreferences(context, clockMillis = { clock.get() })
        val registry1 = buildRegistry()
        val vm1 = createManagedViewModel(prefs1, registry1)

        // Configure & verify OpenAI
        vm1.updateProviderApiKey("openai", "sk-persist-restart-key")
        waitUntil { vm1.uiState.value.isProviderConfigured("openai") }
        vm1.verifyProviderConnection("openai")
        waitUntil { vm1.uiState.value.providerConnectionStates["openai"]?.stage == ProviderConfigStage.CONNECTED }
        val validatedAt = vm1.uiState.value.providerConnectionStates["openai"]!!.lastValidatedAtMillis
        assertNotNull(validatedAt)

        // Corrupt Groq before restart
        context.jarvisDataStore.edit { editable ->
            editable[stringPreferencesKey("groq_api_key")] = "enc:v1:corrupted-before-restart"
        }

        // Simulate full app restart: clear old ViewModelStore and create brand new instances over the same DataStore
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()

        val prefs2 = AppPreferences(context, clockMillis = { clock.get() })
        val registry2 = buildRegistry()
        val vm2 = createManagedViewModel(prefs2, registry2)

        waitUntil {
            vm2.uiState.value.providerConnectionStates["openai"]?.stage == ProviderConfigStage.CONNECTED &&
                vm2.uiState.value.providerConnectionStates["groq"]?.stage == ProviderConfigStage.REQUIRES_REENTRY
        }

        val restoredOpenAi = vm2.uiState.value.providerConnectionStates["openai"]!!
        assertEquals(validatedAt, restoredOpenAi.lastValidatedAtMillis)
        assertEquals(listOf("gpt-4o", "gpt-old-account"), restoredOpenAi.availableModels)
        assertEquals(ModelCacheStatus.FRESH, restoredOpenAi.cacheStatus)

        val restoredGroq = vm2.uiState.value.providerConnectionStates["groq"]!!
        assertTrue(restoredGroq.requiresKeyReentry)
        assertFalse(restoredGroq.isConnected)
    }
}
