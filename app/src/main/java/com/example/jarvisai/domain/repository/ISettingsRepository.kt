package com.example.jarvisai.domain.repository

import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface ISettingsRepository {
    fun getSettings(): Flow<GenerationSettings>
    suspend fun updateSettings(settings: GenerationSettings)
    fun getUserProfile(): Flow<UserProfile>
    suspend fun updateUserProfile(profile: UserProfile)
    fun getApiKey(): Flow<String?>
    suspend fun updateApiKey(apiKey: String)
    fun getProviderApiKey(providerId: String): Flow<String?>
    suspend fun updateProviderApiKey(providerId: String, apiKey: String)
    fun getAllProviderApiKeys(): Flow<Map<String, String>>
    fun getCustomOpenAiEndpoint(): Flow<String?>
    suspend fun updateCustomOpenAiEndpoint(endpoint: String)
    fun getSelectedGeminiModel(): Flow<String>
    suspend fun updateSelectedGeminiModel(model: String)
    fun getAppTheme(): Flow<AppThemeMode>
    suspend fun setAppTheme(theme: AppThemeMode)
    fun getSelectedAgentId(): Flow<String>
    suspend fun setSelectedAgentId(agentId: String)
    fun getHotwordSensitivity(): Flow<String>
    suspend fun setHotwordSensitivity(level: String)
    fun getHotwordAutoLaunchApp(): Flow<Boolean>
    suspend fun setHotwordAutoLaunchApp(enable: Boolean)
    fun hasKeyDecryptionError(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
    fun getDecryptionErrorProviders(): Flow<Map<String, String>> = kotlinx.coroutines.flow.flowOf(emptyMap())
    fun getFallbackEnabled(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)
    suspend fun setFallbackEnabled(enabled: Boolean) {}
    fun getFallbackProviderOrder(): Flow<List<String>> = kotlinx.coroutines.flow.flowOf(
        com.example.jarvisai.domain.model.ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER
    )
    suspend fun setFallbackProviderOrder(providerIds: List<String>) {}
    fun getDiscoveredModelsByProvider(): Flow<Map<String, List<String>>> = kotlinx.coroutines.flow.flowOf(emptyMap())
    suspend fun updateDiscoveredModelsForProvider(providerId: String, models: List<String>) {}
    fun getProviderModelCaches(): Flow<Map<String, com.example.jarvisai.domain.model.ProviderModelCacheEntry>> =
        kotlinx.coroutines.flow.flowOf(emptyMap())
    suspend fun updateProviderModelCache(
        providerId: String,
        models: List<String>,
        configFingerprint: String?,
        updatedAtMillis: Long = System.currentTimeMillis(),
        ttlMillis: Long = com.example.jarvisai.domain.model.ProviderModelCacheEntry.DEFAULT_TTL_MS
    ) {
        updateDiscoveredModelsForProvider(providerId, models)
    }
    suspend fun invalidateProviderCache(providerId: String) {
        updateDiscoveredModelsForProvider(providerId, emptyList())
    }
    fun getProviderPersistedStates(): Flow<Map<String, com.example.jarvisai.domain.model.ProviderPersistedState>> =
        kotlinx.coroutines.flow.flowOf(emptyMap())
    suspend fun updateProviderPersistedState(state: com.example.jarvisai.domain.model.ProviderPersistedState) {}
    fun getProviderBaseUrls(): Flow<Map<String, String>> = kotlinx.coroutines.flow.flowOf(emptyMap())
    suspend fun updateProviderBaseUrl(providerId: String, baseUrl: String) {
        if (providerId.equals("custom", ignoreCase = true)) {
            updateCustomOpenAiEndpoint(baseUrl)
        }
    }
    fun getProviderConfigFingerprints(): Flow<Map<String, String>> = kotlinx.coroutines.flow.flowOf(emptyMap())
    suspend fun migrateLegacyCredentialsIfNeeded(): com.example.jarvisai.domain.model.CredentialMigrationReport =
        com.example.jarvisai.domain.model.CredentialMigrationReport()
    fun getFreeFirstEnabled(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)
    suspend fun setFreeFirstEnabled(enabled: Boolean) {}
    fun getAutoSelectBestFreeModel(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)
    suspend fun setAutoSelectBestFreeModel(enabled: Boolean) {}
    fun getSelectionProfile(): Flow<com.example.jarvisai.domain.model.SelectionProfile> =
        kotlinx.coroutines.flow.flowOf(com.example.jarvisai.domain.model.SelectionProfile.AUTO)
    suspend fun setSelectionProfile(profile: com.example.jarvisai.domain.model.SelectionProfile) {}
}
