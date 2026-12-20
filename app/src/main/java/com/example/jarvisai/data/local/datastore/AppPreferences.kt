package com.example.jarvisai.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.jarvisai.data.security.SecureSecretStore
import com.example.jarvisai.domain.model.AddressingStyle
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.CredentialMigrationReport
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.PersonalityTone
import com.example.jarvisai.domain.model.ProviderAvailabilityState
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.ProviderPersistedState
import com.example.jarvisai.domain.model.SelectionProfile
import com.example.jarvisai.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

class AppPreferences(
    private val context: Context,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        const val CURRENT_CREDENTIAL_SCHEMA_VERSION = 2

        private val LEGACY_KEY_ALIASES: Map<String, String> = mapOf(
            "api_key" to "gemini",
            "gemini_key" to "gemini",
            "nvidia_key" to "nvidia",
            "openai_key" to "openai",
            "openrouter_key" to "openrouter",
            "groq_key" to "groq",
            "deepseek_key" to "deepseek",
            "anthropic_key" to "anthropic",
            "custom_key" to "custom"
        )
        private const val LEGACY_CUSTOM_ENDPOINT_KEY = "custom_endpoint"
    }

    private val dataStore: DataStore<Preferences> = context.jarvisDataStore

    private fun secret(value: String?): String? = SecureSecretStore.decrypt(value)

    private fun protectedValue(value: String): String = SecureSecretStore.encrypt(value.trim())

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val NVIDIA_API_KEY = stringPreferencesKey("nvidia_api_key")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val DEEPSEEK_API_KEY = stringPreferencesKey("deepseek_api_key")
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val ANTHROPIC_API_KEY = stringPreferencesKey("anthropic_api_key")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_OPENAI_ENDPOINT = stringPreferencesKey("custom_openai_endpoint")
        val SELECTED_GEMINI_MODEL = stringPreferencesKey("selected_gemini_model")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val TOP_P = floatPreferencesKey("top_p")
        val TOP_K = intPreferencesKey("top_k")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
        val CONTEXT_SIZE = intPreferencesKey("context_size")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val AUTO_TTS = booleanPreferencesKey("auto_tts")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val ANDROID_VOICE_NAME = stringPreferencesKey("android_voice_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_AGENT_ID = stringPreferencesKey("selected_agent_id")
        val HOTWORD_SENSITIVITY = stringPreferencesKey("hotword_sensitivity")
        val HOTWORD_AUTO_LAUNCH_APP = booleanPreferencesKey("hotword_auto_launch_app")
        val USER_NAME = stringPreferencesKey("user_profile_name")
        val USER_NICKNAME = stringPreferencesKey("user_profile_nickname")
        val USER_ADDRESSING_STYLE = stringPreferencesKey("user_profile_addressing_style")
        val USER_PERSONALITY_TONE = stringPreferencesKey("user_profile_personality_tone")
        val USER_PROFESSION = stringPreferencesKey("user_profile_profession")
        val USER_INTERESTS = stringPreferencesKey("user_profile_interests")
        val USER_CURRENT_GOALS = stringPreferencesKey("user_profile_current_goals")
        val USER_KEY_FACTS = stringPreferencesKey("user_profile_key_facts")
        val USER_CUSTOM_INSTRUCTIONS = stringPreferencesKey("user_profile_custom_instructions")
        val FALLBACK_ENABLED = booleanPreferencesKey("ai_fallback_enabled")
        val FALLBACK_PROVIDER_ORDER = stringPreferencesKey("ai_fallback_provider_order")
        val DISCOVERED_MODELS_JSON = stringPreferencesKey("ai_discovered_models_json")
        val PROVIDER_MODEL_CACHE_JSON = stringPreferencesKey("ai_provider_model_cache_json")
        val PROVIDER_STATES_JSON = stringPreferencesKey("ai_provider_states_json")
        val PROVIDER_CONFIG_FINGERPRINTS_JSON = stringPreferencesKey("ai_provider_config_fingerprints_json")
        val PROVIDER_BASE_URLS_JSON = stringPreferencesKey("ai_provider_base_urls_json")
        val CREDENTIAL_SCHEMA_VERSION = intPreferencesKey("credential_schema_version")
        val FREE_FIRST_ENABLED = booleanPreferencesKey("free_first_enabled")
        val AUTO_SELECT_BEST_FREE_MODEL = booleanPreferencesKey("auto_select_best_free_model")
        val SELECTION_PROFILE = stringPreferencesKey("free_first_selection_profile")
    }

    private fun keyForProvider(providerId: String): Preferences.Key<String>? =
        when (providerId.trim().lowercase()) {
            "gemini" -> Keys.GEMINI_API_KEY
            "nvidia" -> Keys.NVIDIA_API_KEY
            "openrouter" -> Keys.OPENROUTER_API_KEY
            "openai" -> Keys.OPENAI_API_KEY
            "deepseek" -> Keys.DEEPSEEK_API_KEY
            "groq" -> Keys.GROQ_API_KEY
            "anthropic" -> Keys.ANTHROPIC_API_KEY
            "custom" -> Keys.CUSTOM_API_KEY
            else -> null
        }

    private val allProviderKeyPairs: List<Pair<String, Preferences.Key<String>>> = listOf(
        "gemini" to Keys.GEMINI_API_KEY,
        "nvidia" to Keys.NVIDIA_API_KEY,
        "openrouter" to Keys.OPENROUTER_API_KEY,
        "openai" to Keys.OPENAI_API_KEY,
        "deepseek" to Keys.DEEPSEEK_API_KEY,
        "groq" to Keys.GROQ_API_KEY,
        "anthropic" to Keys.ANTHROPIC_API_KEY,
        "custom" to Keys.CUSTOM_API_KEY
    )

    private val safePreferences: Flow<Preferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val apiKey: Flow<String?> = safePreferences.map { preferences ->
        secret(preferences[Keys.GEMINI_API_KEY])
    }

    /**
     * Map of providerId -> safe user-facing recovery message for any stored credential
     * that cannot be decrypted. Never deletes corrupted data silently and never leaks key bytes.
     */
    val decryptionErrorProviders: Flow<Map<String, String>> = safePreferences.map { preferences ->
        computeDecryptionErrorProviders(preferences)
    }

    val keyDecryptionError: Flow<Boolean> = safePreferences.map { preferences ->
        computeDecryptionErrorProviders(preferences).isNotEmpty() || SecureSecretStore.decryptionErrorOccurred.value
    }

    private fun computeDecryptionErrorProviders(preferences: Preferences): Map<String, String> {
        return buildMap {
            for ((providerId, prefKey) in allProviderKeyPairs) {
                val raw = preferences[prefKey]
                if (raw.isNullOrBlank()) continue
                when (val res = SecureSecretStore.decryptWithResult(raw)) {
                    is SecureSecretStore.SecretDecryptResult.Empty,
                    is SecureSecretStore.SecretDecryptResult.Success -> Unit
                    is SecureSecretStore.SecretDecryptResult.CorruptedCiphertext -> {
                        val name = providerDisplayName(providerId)
                        put(providerId, "No se pudo recuperar la clave cifrada de $name. Ingrésala nuevamente.")
                    }
                    is SecureSecretStore.SecretDecryptResult.UnsupportedFormat -> {
                        val name = providerDisplayName(providerId)
                        put(providerId, "La clave de $name usa un formato no compatible o no cifrado. Ingrésala nuevamente.")
                    }
                }
            }
        }
    }

    private fun providerDisplayName(providerId: String): String {
        return ModelProvider.entries.firstOrNull { it.id.equals(providerId, ignoreCase = true) }?.displayName
            ?: providerId
    }

    private fun effectiveBaseUrl(providerId: String, preferences: Preferences): String? {
        val normalized = providerId.trim().lowercase()
        val overrides = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_BASE_URLS_JSON])
        return if (normalized == ModelProvider.CUSTOM_OPENAI.id) {
            (overrides[normalized] ?: preferences[Keys.CUSTOM_OPENAI_ENDPOINT])?.trim()?.trimEnd('/')?.ifBlank { null }
        } else {
            overrides[normalized]?.trim()?.trimEnd('/')?.ifBlank { null }
        }
    }

    private fun computeActiveFingerprint(providerId: String, preferences: Preferences): String? {
        val normalized = providerId.trim().lowercase()
        val prefKey = keyForProvider(normalized) ?: return null
        val decryptedKey = when (val res = SecureSecretStore.decryptWithResult(preferences[prefKey])) {
            is SecureSecretStore.SecretDecryptResult.Success -> res.plaintext.trim()
            else -> ""
        }
        val baseUrl = effectiveBaseUrl(normalized, preferences)
        val isConfigured = if (normalized == ModelProvider.CUSTOM_OPENAI.id) {
            !baseUrl.isNullOrBlank()
        } else {
            decryptedKey.isNotBlank()
        }
        return if (isConfigured) {
            ProviderConnectionState.fingerprintFor(normalized, decryptedKey, baseUrl)
        } else {
            null
        }
    }

    fun getProviderApiKey(providerId: String): Flow<String?> = safePreferences.map { preferences ->
        val key = keyForProvider(providerId) ?: return@map null
        secret(preferences[key])
    }

    val customOpenAiEndpoint: Flow<String?> = safePreferences.map { preferences ->
        effectiveBaseUrl(ModelProvider.CUSTOM_OPENAI.id, preferences)
    }

    val providerBaseUrls: Flow<Map<String, String>> = safePreferences.map { preferences ->
        val map = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_BASE_URLS_JSON])
        val legacyCustom = preferences[Keys.CUSTOM_OPENAI_ENDPOINT]?.trim()?.trimEnd('/')
        if (!legacyCustom.isNullOrBlank() && !map.containsKey(ModelProvider.CUSTOM_OPENAI.id)) {
            map[ModelProvider.CUSTOM_OPENAI.id] = legacyCustom
        }
        map.toMap()
    }

    val allProviderApiKeys: Flow<Map<String, String>> = safePreferences.map { preferences ->
        buildMap {
            for ((providerId, prefKey) in allProviderKeyPairs) {
                secret(preferences[prefKey])?.let { if (it.isNotBlank()) put(providerId, it) }
            }
        }
    }

    val selectedGeminiModel: Flow<String> = safePreferences.map { preferences ->
        preferences[Keys.SELECTED_GEMINI_MODEL] ?: "gemini-3.6-flash"
    }

    val fallbackEnabled: Flow<Boolean> = safePreferences.map { preferences ->
        preferences[Keys.FALLBACK_ENABLED] ?: true
    }

    val freeFirstEnabled: Flow<Boolean> = safePreferences.map { preferences ->
        preferences[Keys.FREE_FIRST_ENABLED] ?: true
    }

    val autoSelectBestFreeModel: Flow<Boolean> = safePreferences.map { preferences ->
        preferences[Keys.AUTO_SELECT_BEST_FREE_MODEL] ?: true
    }

    val selectionProfile: Flow<SelectionProfile> = safePreferences.map { preferences ->
        SelectionProfile.fromId(preferences[Keys.SELECTION_PROFILE])
    }

    val fallbackProviderOrder: Flow<List<String>> = safePreferences.map { preferences ->
        val raw = preferences[Keys.FALLBACK_PROVIDER_ORDER]
        when {
            raw == null -> ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER
            raw.isBlank() -> emptyList()
            else -> raw.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        }
    }

    val providerConfigFingerprints: Flow<Map<String, String>> = safePreferences.map { preferences ->
        ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON]).toMap()
    }

    val providerModelCaches: Flow<Map<String, ProviderModelCacheEntry>> = safePreferences.map { preferences ->
        val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
        // Surface legacy un-timestamped entries honestly as unverified/invalidated (never as fresh)
        val legacyDiscovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
        for ((provId, list) in legacyDiscovered) {
            if (!caches.containsKey(provId) && list.isNotEmpty()) {
                caches[provId] = ProviderModelCacheEntry(
                    providerId = provId,
                    models = list,
                    configFingerprint = null,
                    updatedAtMillis = 0L,
                    expiresAtMillis = 0L,
                    isInvalidated = true
                )
            }
        }
        caches.toMap()
    }

    /**
     * Emits ONLY discovered model lists verified against the active provider configuration fingerprint.
     * Models belonging to a previous API key, base URL, or invalidated cache are strictly excluded.
     */
    val discoveredModelsByProvider: Flow<Map<String, List<String>>> = safePreferences.map { preferences ->
        val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
        val storedFingerprints = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON])
        buildMap {
            for ((provId, entry) in caches) {
                val activeFp = computeActiveFingerprint(provId, preferences) ?: storedFingerprints[provId]
                val verified = entry.verifiedModelsFor(activeFp)
                if (verified.isNotEmpty()) {
                    put(provId, verified)
                }
            }
        }
    }

    val providerPersistedStates: Flow<Map<String, ProviderPersistedState>> = safePreferences.map { preferences ->
        val persisted = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
        val decryptErrors = computeDecryptionErrorProviders(preferences)
        val result = persisted.toMutableMap()
        for ((provId, errMsg) in decryptErrors) {
            val existing = result[provId] ?: ProviderPersistedState(providerId = provId)
            result[provId] = existing.copy(
                validationStatus = null,
                lastValidatedFingerprint = null,
                availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY,
                requiresKeyReentry = true,
                decryptionErrorMessage = errMsg,
                lastErrorMessage = errMsg
            )
        }
        // Clear stale validation state if persisted fingerprint doesn't match active config fingerprint
        for ((provId, state) in result.entries.toList()) {
            if (state.requiresKeyReentry) continue
            val activeFp = computeActiveFingerprint(provId, preferences)
            if (state.lastValidatedFingerprint != null && state.lastValidatedFingerprint != activeFp) {
                result[provId] = state.copy(
                    validationStatus = null,
                    lastValidatedAtMillis = null,
                    lastValidationMessage = null,
                    lastValidationHttpCode = null,
                    lastValidatedFingerprint = null,
                    availabilityState = if (activeFp == null) {
                        ProviderAvailabilityState.DISCONNECTED
                    } else {
                        ProviderAvailabilityState.UNKNOWN
                    }
                )
            }
        }
        result.toMap()
    }

    val generationSettings: Flow<GenerationSettings> = safePreferences.map { preferences ->
        GenerationSettings(
            temperature = preferences[Keys.TEMPERATURE] ?: 0.7f,
            topP = preferences[Keys.TOP_P] ?: 0.9f,
            topK = preferences[Keys.TOP_K] ?: 40,
            maxTokens = preferences[Keys.MAX_TOKENS] ?: 2048,
            contextWindow = preferences[Keys.CONTEXT_SIZE] ?: 128000,
            systemPrompt = preferences[Keys.SYSTEM_PROMPT]
                ?: GenerationSettings.DEFAULT_SYSTEM_PROMPT,
            autoTts = preferences[Keys.AUTO_TTS] ?: false,
            ttsSpeed = preferences[Keys.TTS_SPEED] ?: 1.0f,
            ttsPitch = preferences[Keys.TTS_PITCH] ?: 0.85f,
            androidVoiceName = preferences[Keys.ANDROID_VOICE_NAME] ?: ""
        )
    }

    val appThemeMode: Flow<AppThemeMode> = safePreferences.map { preferences ->
        val rawName = preferences[Keys.THEME_MODE] ?: AppThemeMode.DARK_JARVIS.name
        try {
            AppThemeMode.valueOf(rawName)
        } catch (_: IllegalArgumentException) {
            AppThemeMode.DARK_JARVIS
        }
    }

    val selectedAgentId: Flow<String> = safePreferences.map { preferences ->
        preferences[Keys.SELECTED_AGENT_ID] ?: "jarvis_prime"
    }

    suspend fun updateGenerationSettings(settings: GenerationSettings) {
        dataStore.edit { preferences ->
            preferences[Keys.TEMPERATURE] = settings.temperature
            preferences[Keys.TOP_P] = settings.topP
            preferences[Keys.TOP_K] = settings.topK
            preferences[Keys.MAX_TOKENS] = settings.maxTokens
            preferences[Keys.CONTEXT_SIZE] = settings.contextWindow
            preferences[Keys.SYSTEM_PROMPT] = settings.systemPrompt
            preferences[Keys.AUTO_TTS] = settings.autoTts
            preferences[Keys.TTS_SPEED] = settings.ttsSpeed
            preferences[Keys.TTS_PITCH] = settings.ttsPitch
            preferences[Keys.ANDROID_VOICE_NAME] = settings.androidVoiceName
        }
    }

    suspend fun updateTemperature(temperature: Float) {
        dataStore.edit { it[Keys.TEMPERATURE] = temperature }
    }

    suspend fun updateTopP(topP: Float) {
        dataStore.edit { it[Keys.TOP_P] = topP }
    }

    suspend fun updateTopK(topK: Int) {
        dataStore.edit { it[Keys.TOP_K] = topK }
    }

    suspend fun updateContextSize(contextSize: Int) {
        dataStore.edit { it[Keys.CONTEXT_SIZE] = contextSize }
    }

    suspend fun updateSystemPrompt(prompt: String) {
        dataStore.edit { it[Keys.SYSTEM_PROMPT] = prompt }
    }

    suspend fun updateApiKey(apiKey: String) {
        updateProviderApiKey(ModelProvider.GEMINI.id, apiKey)
    }

    suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
        val normalizedId = providerId.trim().lowercase()
        val key = keyForProvider(normalizedId)
            ?: throw IllegalArgumentException("Unknown AI provider: $providerId")
        val trimmed = apiKey.trim()
        var hasRemainingDecryptErrors = false

        dataStore.edit { preferences ->
            val fingerprints = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON])
            val oldFingerprint = fingerprints[normalizedId] ?: computeActiveFingerprint(normalizedId, preferences)

            if (trimmed.isBlank()) {
                preferences.remove(key)
            } else {
                preferences[key] = protectedValue(trimmed)
            }

            val baseUrl = effectiveBaseUrl(normalizedId, preferences)
            val isConfigured = if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                !baseUrl.isNullOrBlank()
            } else {
                trimmed.isNotBlank()
            }
            val newFingerprint = if (isConfigured) {
                ProviderConnectionState.fingerprintFor(normalizedId, trimmed, baseUrl)
            } else {
                null
            }

            if (newFingerprint == null) {
                fingerprints.remove(normalizedId)
            } else {
                fingerprints[normalizedId] = newFingerprint
            }
            preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON] = ProviderPreferencesCodec.encodeStringMap(fingerprints)

            // Atomically invalidate dependent cache & validation when credential fingerprint changed
            if (oldFingerprint != newFingerprint || trimmed.isBlank()) {
                invalidateDependentStateInPlace(
                    preferences = preferences,
                    providerId = normalizedId,
                    newAvailability = if (isConfigured) {
                        ProviderAvailabilityState.UNKNOWN
                    } else {
                        ProviderAvailabilityState.DISCONNECTED
                    },
                    clearReentryError = true
                )
            } else {
                clearReentryFlagInPlace(preferences, normalizedId)
            }

            hasRemainingDecryptErrors = computeDecryptionErrorProviders(preferences).isNotEmpty()
        }

        if (!hasRemainingDecryptErrors) {
            SecureSecretStore.clearDecryptionError()
        }
    }

    suspend fun updateCustomOpenAiEndpoint(endpoint: String) {
        updateProviderBaseUrl(ModelProvider.CUSTOM_OPENAI.id, endpoint)
    }

    suspend fun updateProviderBaseUrl(providerId: String, baseUrl: String) {
        val normalizedId = providerId.trim().lowercase()
        val trimmedUrl = baseUrl.trim().trimEnd('/')
        var hasRemainingDecryptErrors = false

        dataStore.edit { preferences ->
            val fingerprints = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON])
            val oldFingerprint = fingerprints[normalizedId] ?: computeActiveFingerprint(normalizedId, preferences)

            val baseUrls = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_BASE_URLS_JSON])
            if (trimmedUrl.isBlank()) {
                baseUrls.remove(normalizedId)
                if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                    preferences.remove(Keys.CUSTOM_OPENAI_ENDPOINT)
                }
            } else {
                baseUrls[normalizedId] = trimmedUrl
                if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                    preferences[Keys.CUSTOM_OPENAI_ENDPOINT] = trimmedUrl
                }
            }
            preferences[Keys.PROVIDER_BASE_URLS_JSON] = ProviderPreferencesCodec.encodeStringMap(baseUrls)

            val prefKey = keyForProvider(normalizedId)
            val currentKey = if (prefKey != null) {
                when (val res = SecureSecretStore.decryptWithResult(preferences[prefKey])) {
                    is SecureSecretStore.SecretDecryptResult.Success -> res.plaintext.trim()
                    else -> ""
                }
            } else {
                ""
            }
            val effectiveUrl = trimmedUrl.ifBlank { null }
            val isConfigured = if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                effectiveUrl != null
            } else {
                currentKey.isNotBlank()
            }
            val newFingerprint = if (isConfigured) {
                ProviderConnectionState.fingerprintFor(normalizedId, currentKey, effectiveUrl)
            } else {
                null
            }

            if (newFingerprint == null) {
                fingerprints.remove(normalizedId)
            } else {
                fingerprints[normalizedId] = newFingerprint
            }
            preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON] = ProviderPreferencesCodec.encodeStringMap(fingerprints)

            // Persist base URL override inside provider state too, and invalidate dependent cache if changed
            if (oldFingerprint != newFingerprint || effectiveUrl == null) {
                invalidateDependentStateInPlace(
                    preferences = preferences,
                    providerId = normalizedId,
                    newAvailability = if (isConfigured) {
                        ProviderAvailabilityState.UNKNOWN
                    } else {
                        ProviderAvailabilityState.DISCONNECTED
                    },
                    clearReentryError = false
                )
            }
            val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
            val current = states[normalizedId] ?: ProviderPersistedState(providerId = normalizedId)
            states[normalizedId] = current.copy(baseUrlOverride = effectiveUrl)
            preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)

            hasRemainingDecryptErrors = computeDecryptionErrorProviders(preferences).isNotEmpty()
        }

        if (!hasRemainingDecryptErrors) {
            SecureSecretStore.clearDecryptionError()
        }
    }

    private fun invalidateDependentStateInPlace(
        preferences: MutablePreferences,
        providerId: String,
        newAvailability: ProviderAvailabilityState,
        clearReentryError: Boolean
    ) {
        // 1. Remove raw legacy discovered models entry
        val discovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
        discovered.remove(providerId)
        preferences[Keys.DISCOVERED_MODELS_JSON] = ProviderPreferencesCodec.encodeDiscoveredLists(discovered)

        // 2. Mark structured model cache explicitly invalidated & clear models
        val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
        caches[providerId] = ProviderModelCacheEntry(
            providerId = providerId,
            models = emptyList(),
            configFingerprint = null,
            updatedAtMillis = clockMillis(),
            expiresAtMillis = 0L,
            isInvalidated = true
        )
        preferences[Keys.PROVIDER_MODEL_CACHE_JSON] = ProviderPreferencesCodec.encodeModelCaches(caches)

        // 3. Reset validation, last error, and availability; drop dynamic selected model if not in static catalog
        val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
        val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
        val preservedSelectedModel = prev.selectedModelId?.takeIf { modelId ->
            ModelRegistry.ALL_MODELS.any { it.id == modelId && it.provider.id == providerId }
        }
        states[providerId] = prev.copy(
            validationStatus = null,
            lastValidatedAtMillis = null,
            lastValidationMessage = null,
            lastValidationHttpCode = null,
            lastValidatedFingerprint = null,
            selectedModelId = preservedSelectedModel,
            lastErrorMessage = if (clearReentryError) null else prev.decryptionErrorMessage,
            availabilityState = if (!clearReentryError && prev.requiresKeyReentry) {
                ProviderAvailabilityState.REQUIRES_REENTRY
            } else {
                newAvailability
            },
            requiresKeyReentry = if (clearReentryError) false else prev.requiresKeyReentry,
            decryptionErrorMessage = if (clearReentryError) null else prev.decryptionErrorMessage
        )
        preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)
    }

    private fun clearReentryFlagInPlace(preferences: MutablePreferences, providerId: String) {
        val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
        val prev = states[providerId] ?: return
        if (prev.requiresKeyReentry || prev.decryptionErrorMessage != null) {
            states[providerId] = prev.copy(
                requiresKeyReentry = false,
                decryptionErrorMessage = null,
                lastErrorMessage = null,
                availabilityState = ProviderAvailabilityState.UNKNOWN
            )
            preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)
        }
    }

    /**
     * Atomically migrates legacy credential keys, pre-encryption plaintext entries (only when
     * schemaVersion < CURRENT_CREDENTIAL_SCHEMA_VERSION), and un-timestamped model caches.
     * Any entry that cannot be encrypted/recovered is preserved untouched (never silently deleted)
     * and flagged as `requiresKeyReentry = true`.
     */
    suspend fun migrateLegacyCredentialsIfNeeded(): CredentialMigrationReport {
        val migratedProviders = mutableListOf<String>()
        val failedProviders = mutableMapOf<String, String>()
        val migratedLegacyCacheProviders = mutableListOf<String>()

        dataStore.edit { preferences ->
            val currentVersion = preferences[Keys.CREDENTIAL_SCHEMA_VERSION] ?: 0
            if (currentVersion >= CURRENT_CREDENTIAL_SCHEMA_VERSION) {
                return@edit
            }

            val fingerprints = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON])
            val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
            val baseUrls = ProviderPreferencesCodec.parseStringMap(preferences[Keys.PROVIDER_BASE_URLS_JSON])

            // 1. Migrate legacy custom_endpoint alias
            val legacyEndpointKey = stringPreferencesKey(LEGACY_CUSTOM_ENDPOINT_KEY)
            val legacyEndpoint = preferences[legacyEndpointKey]?.trim()?.trimEnd('/')
            if (!legacyEndpoint.isNullOrBlank()) {
                if (preferences[Keys.CUSTOM_OPENAI_ENDPOINT].isNullOrBlank()) {
                    preferences[Keys.CUSTOM_OPENAI_ENDPOINT] = legacyEndpoint
                }
                if (!baseUrls.containsKey(ModelProvider.CUSTOM_OPENAI.id)) {
                    baseUrls[ModelProvider.CUSTOM_OPENAI.id] = legacyEndpoint
                }
                preferences.remove(legacyEndpointKey)
            }

            // 2. Migrate legacy provider alias keys atomically
            for ((legacyName, providerId) in LEGACY_KEY_ALIASES) {
                val legacyPrefKey = stringPreferencesKey(legacyName)
                val rawLegacy = preferences[legacyPrefKey] ?: continue
                val canonicalPrefKey = keyForProvider(providerId) ?: continue

                if (rawLegacy.isBlank()) {
                    preferences.remove(legacyPrefKey)
                    continue
                }

                // If canonical key already exists, drop redundant legacy alias safely
                if (!preferences[canonicalPrefKey].isNullOrBlank()) {
                    preferences.remove(legacyPrefKey)
                    continue
                }

                when {
                    SecureSecretStore.isEncryptedFormat(rawLegacy) -> {
                        val check = SecureSecretStore.decryptWithResult(rawLegacy)
                        if (check is SecureSecretStore.SecretDecryptResult.Success) {
                            preferences[canonicalPrefKey] = rawLegacy
                            preferences.remove(legacyPrefKey)
                            fingerprints[providerId] = ProviderConnectionState.fingerprintFor(
                                providerId,
                                check.plaintext,
                                effectiveBaseUrl(providerId, preferences)
                            )
                            migratedProviders += providerId
                        } else {
                            // Keep legacy entry untouched, do NOT delete or invent content
                            val err = "No se pudo migrar la clave heredada de ${providerDisplayName(providerId)}. Ingrésala nuevamente."
                            failedProviders[providerId] = err
                            val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                            states[providerId] = prev.copy(
                                requiresKeyReentry = true,
                                decryptionErrorMessage = err,
                                lastErrorMessage = err,
                                availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                            )
                        }
                    }
                    SecureSecretStore.isLegacyUnencryptedFormat(rawLegacy) -> {
                        val encrypted = SecureSecretStore.encryptOrNull(rawLegacy)
                        if (encrypted != null) {
                            preferences[canonicalPrefKey] = encrypted
                            preferences.remove(legacyPrefKey)
                            fingerprints[providerId] = ProviderConnectionState.fingerprintFor(
                                providerId,
                                rawLegacy.trim(),
                                effectiveBaseUrl(providerId, preferences)
                            )
                            migratedProviders += providerId
                        } else {
                            val err = "No se pudo cifrar la clave antigua de ${providerDisplayName(providerId)}. Ingrésala nuevamente."
                            failedProviders[providerId] = err
                            val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                            states[providerId] = prev.copy(
                                requiresKeyReentry = true,
                                decryptionErrorMessage = err,
                                lastErrorMessage = err,
                                availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                            )
                        }
                    }
                    else -> {
                        val err = "La clave de ${providerDisplayName(providerId)} usa un formato no compatible. Ingrésala nuevamente."
                        failedProviders[providerId] = err
                        val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                        states[providerId] = prev.copy(
                            requiresKeyReentry = true,
                            decryptionErrorMessage = err,
                            lastErrorMessage = err,
                            availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                        )
                    }
                }
            }

            // 3. Migrate pre-encryption canonical entries (schemaVersion == 0) atomically
            for ((providerId, prefKey) in allProviderKeyPairs) {
                val raw = preferences[prefKey] ?: continue
                if (raw.isBlank()) continue
                if (SecureSecretStore.isEncryptedFormat(raw)) {
                    when (val check = SecureSecretStore.decryptWithResult(raw)) {
                        is SecureSecretStore.SecretDecryptResult.Success -> {
                            if (!fingerprints.containsKey(providerId)) {
                                fingerprints[providerId] = ProviderConnectionState.fingerprintFor(
                                    providerId,
                                    check.plaintext,
                                    effectiveBaseUrl(providerId, preferences)
                                )
                            }
                        }
                        else -> {
                            val err = "No se pudo recuperar la clave cifrada de ${providerDisplayName(providerId)}. Ingrésala nuevamente."
                            failedProviders[providerId] = err
                            val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                            states[providerId] = prev.copy(
                                requiresKeyReentry = true,
                                decryptionErrorMessage = err,
                                lastErrorMessage = err,
                                availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                            )
                        }
                    }
                } else if (SecureSecretStore.isLegacyUnencryptedFormat(raw) && currentVersion == 0) {
                    val encrypted = SecureSecretStore.encryptOrNull(raw)
                    if (encrypted != null) {
                        preferences[prefKey] = encrypted
                        fingerprints[providerId] = ProviderConnectionState.fingerprintFor(
                            providerId,
                            raw.trim(),
                            effectiveBaseUrl(providerId, preferences)
                        )
                        if (providerId !in migratedProviders) migratedProviders += providerId
                    } else {
                        val err = "No se pudo migrar la clave sin cifrar de ${providerDisplayName(providerId)}. Ingrésala nuevamente."
                        failedProviders[providerId] = err
                        val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                        states[providerId] = prev.copy(
                            requiresKeyReentry = true,
                            decryptionErrorMessage = err,
                            lastErrorMessage = err,
                            availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                        )
                    }
                } else {
                    val err = "La clave de ${providerDisplayName(providerId)} usa un formato no compatible. Ingrésala nuevamente."
                    failedProviders[providerId] = err
                    val prev = states[providerId] ?: ProviderPersistedState(providerId = providerId)
                    states[providerId] = prev.copy(
                        requiresKeyReentry = true,
                        decryptionErrorMessage = err,
                        lastErrorMessage = err,
                        availabilityState = ProviderAvailabilityState.REQUIRES_REENTRY
                    )
                }
            }

            // 4. Mark legacy un-timestamped discovered models as unverified/invalidated caches
            val legacyDiscovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
            val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
            for ((provId, models) in legacyDiscovered) {
                if (!caches.containsKey(provId) && models.isNotEmpty()) {
                    caches[provId] = ProviderModelCacheEntry(
                        providerId = provId,
                        models = models,
                        configFingerprint = null,
                        updatedAtMillis = 0L,
                        expiresAtMillis = 0L,
                        isInvalidated = true
                    )
                    migratedLegacyCacheProviders += provId
                }
            }

            preferences[Keys.PROVIDER_BASE_URLS_JSON] = ProviderPreferencesCodec.encodeStringMap(baseUrls)
            preferences[Keys.PROVIDER_CONFIG_FINGERPRINTS_JSON] = ProviderPreferencesCodec.encodeStringMap(fingerprints)
            preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)
            preferences[Keys.PROVIDER_MODEL_CACHE_JSON] = ProviderPreferencesCodec.encodeModelCaches(caches)
            preferences[Keys.CREDENTIAL_SCHEMA_VERSION] = CURRENT_CREDENTIAL_SCHEMA_VERSION
        }

        if (failedProviders.isEmpty()) {
            SecureSecretStore.clearDecryptionError()
        }

        return CredentialMigrationReport(
            migratedProviders = migratedProviders.distinct(),
            failedProviders = failedProviders.toMap(),
            migratedLegacyCacheProviders = migratedLegacyCacheProviders.distinct(),
            schemaVersionAfter = CURRENT_CREDENTIAL_SCHEMA_VERSION
        )
    }

    suspend fun updateSelectedGeminiModel(model: String) {
        dataStore.edit { preferences ->
            preferences[Keys.SELECTED_GEMINI_MODEL] = model
            val provider = ModelRegistry.findByIdOrNull(model)?.provider
            if (provider != null) {
                val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
                val prev = states[provider.id] ?: ProviderPersistedState(providerId = provider.id)
                states[provider.id] = prev.copy(selectedModelId = model)
                preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)
            }
        }
    }

    suspend fun updateProviderPersistedState(state: ProviderPersistedState) {
        val normalizedId = state.providerId.trim().lowercase()
        dataStore.edit { preferences ->
            val states = ProviderPreferencesCodec.parseProviderStates(preferences[Keys.PROVIDER_STATES_JSON])
            states[normalizedId] = state.copy(providerId = normalizedId)
            preferences[Keys.PROVIDER_STATES_JSON] = ProviderPreferencesCodec.encodeProviderStates(states)
        }
    }

    suspend fun setFallbackEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FALLBACK_ENABLED] = enabled }
    }

    suspend fun setFreeFirstEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FREE_FIRST_ENABLED] = enabled }
    }

    suspend fun setAutoSelectBestFreeModel(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SELECT_BEST_FREE_MODEL] = enabled }
    }

    suspend fun setSelectionProfile(profile: SelectionProfile) {
        dataStore.edit { it[Keys.SELECTION_PROFILE] = profile.id }
    }

    suspend fun setFallbackProviderOrder(providerIds: List<String>) {
        dataStore.edit { preferences ->
            preferences[Keys.FALLBACK_PROVIDER_ORDER] =
                providerIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
        }
    }

    suspend fun updateDiscoveredModelsForProvider(providerId: String, models: List<String>) {
        val normalizedId = providerId.trim().lowercase()
        val cleaned = models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        dataStore.edit { preferences ->
            val activeFp = computeActiveFingerprint(normalizedId, preferences)
            val discovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
            val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
            if (cleaned.isEmpty()) {
                discovered.remove(normalizedId)
                caches[normalizedId] = ProviderModelCacheEntry(
                    providerId = normalizedId,
                    models = emptyList(),
                    configFingerprint = null,
                    updatedAtMillis = clockMillis(),
                    expiresAtMillis = 0L,
                    isInvalidated = true
                )
            } else {
                val now = clockMillis()
                discovered[normalizedId] = cleaned
                caches[normalizedId] = ProviderModelCacheEntry(
                    providerId = normalizedId,
                    models = cleaned,
                    configFingerprint = activeFp,
                    updatedAtMillis = now,
                    expiresAtMillis = now + ProviderModelCacheEntry.DEFAULT_TTL_MS,
                    isInvalidated = false
                )
            }
            preferences[Keys.DISCOVERED_MODELS_JSON] = ProviderPreferencesCodec.encodeDiscoveredLists(discovered)
            preferences[Keys.PROVIDER_MODEL_CACHE_JSON] = ProviderPreferencesCodec.encodeModelCaches(caches)
        }
    }

    suspend fun updateProviderModelCache(
        providerId: String,
        models: List<String>,
        configFingerprint: String?,
        updatedAtMillis: Long = clockMillis(),
        ttlMillis: Long = ProviderModelCacheEntry.DEFAULT_TTL_MS
    ) {
        val normalizedId = providerId.trim().lowercase()
        val cleaned = models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        dataStore.edit { preferences ->
            val discovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
            val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
            if (cleaned.isEmpty()) {
                discovered.remove(normalizedId)
                caches[normalizedId] = ProviderModelCacheEntry(
                    providerId = normalizedId,
                    models = emptyList(),
                    configFingerprint = null,
                    updatedAtMillis = updatedAtMillis,
                    expiresAtMillis = 0L,
                    isInvalidated = true
                )
            } else {
                discovered[normalizedId] = cleaned
                caches[normalizedId] = ProviderModelCacheEntry(
                    providerId = normalizedId,
                    models = cleaned,
                    configFingerprint = configFingerprint,
                    updatedAtMillis = updatedAtMillis,
                    expiresAtMillis = updatedAtMillis + ttlMillis.coerceAtLeast(0L),
                    isInvalidated = false
                )
            }
            preferences[Keys.DISCOVERED_MODELS_JSON] = ProviderPreferencesCodec.encodeDiscoveredLists(discovered)
            preferences[Keys.PROVIDER_MODEL_CACHE_JSON] = ProviderPreferencesCodec.encodeModelCaches(caches)
        }
    }

    suspend fun invalidateProviderCache(providerId: String) {
        val normalizedId = providerId.trim().lowercase()
        dataStore.edit { preferences ->
            val discovered = ProviderPreferencesCodec.parseDiscoveredLists(preferences[Keys.DISCOVERED_MODELS_JSON])
            discovered.remove(normalizedId)
            preferences[Keys.DISCOVERED_MODELS_JSON] = ProviderPreferencesCodec.encodeDiscoveredLists(discovered)

            val caches = ProviderPreferencesCodec.parseModelCaches(preferences[Keys.PROVIDER_MODEL_CACHE_JSON])
            caches[normalizedId] = ProviderModelCacheEntry(
                providerId = normalizedId,
                models = emptyList(),
                configFingerprint = null,
                updatedAtMillis = clockMillis(),
                expiresAtMillis = 0L,
                isInvalidated = true
            )
            preferences[Keys.PROVIDER_MODEL_CACHE_JSON] = ProviderPreferencesCodec.encodeModelCaches(caches)
        }
    }

    suspend fun setAppTheme(theme: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = theme.name }
    }

    suspend fun setSelectedAgentId(agentId: String) {
        dataStore.edit { it[Keys.SELECTED_AGENT_ID] = agentId }
    }

    val hotwordSensitivity: Flow<String> = safePreferences.map { preferences ->
        preferences[Keys.HOTWORD_SENSITIVITY] ?: "LOW"
    }

    suspend fun setHotwordSensitivity(level: String) {
        dataStore.edit { it[Keys.HOTWORD_SENSITIVITY] = level }
    }

    val hotwordAutoLaunchApp: Flow<Boolean> = safePreferences.map { preferences ->
        preferences[Keys.HOTWORD_AUTO_LAUNCH_APP] ?: true
    }

    suspend fun setHotwordAutoLaunchApp(enable: Boolean) {
        dataStore.edit { it[Keys.HOTWORD_AUTO_LAUNCH_APP] = enable }
    }

    val userProfile: Flow<UserProfile> = safePreferences.map { preferences ->
        val rawStyle = preferences[Keys.USER_ADDRESSING_STYLE] ?: AddressingStyle.SIR_JARVIS.id
        val rawTone = preferences[Keys.USER_PERSONALITY_TONE] ?: PersonalityTone.LOYAL_BUTLER.id
        UserProfile(
            name = preferences[Keys.USER_NAME] ?: "",
            nickname = preferences[Keys.USER_NICKNAME] ?: "",
            addressingStyle = AddressingStyle.fromId(rawStyle),
            personalityTone = PersonalityTone.fromId(rawTone),
            profession = preferences[Keys.USER_PROFESSION] ?: "",
            interests = preferences[Keys.USER_INTERESTS] ?: "",
            currentGoals = preferences[Keys.USER_CURRENT_GOALS] ?: "",
            keyFacts = preferences[Keys.USER_KEY_FACTS] ?: "",
            customInstructions = preferences[Keys.USER_CUSTOM_INSTRUCTIONS] ?: ""
        )
    }

    suspend fun updateUserProfile(profile: UserProfile) {
        dataStore.edit { preferences ->
            preferences[Keys.USER_NAME] = profile.name
            preferences[Keys.USER_NICKNAME] = profile.nickname
            preferences[Keys.USER_ADDRESSING_STYLE] = profile.addressingStyle.id
            preferences[Keys.USER_PERSONALITY_TONE] = profile.personalityTone.id
            preferences[Keys.USER_PROFESSION] = profile.profession
            preferences[Keys.USER_INTERESTS] = profile.interests
            preferences[Keys.USER_CURRENT_GOALS] = profile.currentGoals
            preferences[Keys.USER_KEY_FACTS] = profile.keyFacts
            preferences[Keys.USER_CUSTOM_INSTRUCTIONS] = profile.customInstructions
        }
    }
}
