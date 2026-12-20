package com.example.jarvisai.data.repository

import com.example.jarvisai.data.local.datastore.AppPreferences
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.UserProfile
import com.example.jarvisai.domain.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow

class SettingsRepositoryImpl(
    private val appPreferences: AppPreferences
) : ISettingsRepository {

    override fun getSettings(): Flow<GenerationSettings> {
        return appPreferences.generationSettings
    }

    override suspend fun updateSettings(settings: GenerationSettings) {
        appPreferences.updateGenerationSettings(settings)
    }

    override fun getUserProfile(): Flow<UserProfile> {
        return appPreferences.userProfile
    }

    override suspend fun updateUserProfile(profile: UserProfile) {
        appPreferences.updateUserProfile(profile)
    }

    override fun getApiKey(): Flow<String?> {
        return appPreferences.apiKey
    }

    override suspend fun updateApiKey(apiKey: String) {
        appPreferences.updateApiKey(apiKey)
    }

    override fun getProviderApiKey(providerId: String): Flow<String?> {
        return appPreferences.getProviderApiKey(providerId)
    }

    override suspend fun updateProviderApiKey(providerId: String, apiKey: String) {
        appPreferences.updateProviderApiKey(providerId, apiKey)
    }

    override fun getAllProviderApiKeys(): Flow<Map<String, String>> {
        return appPreferences.allProviderApiKeys
    }

    override fun getCustomOpenAiEndpoint(): Flow<String?> {
        return appPreferences.customOpenAiEndpoint
    }

    override suspend fun updateCustomOpenAiEndpoint(endpoint: String) {
        appPreferences.updateCustomOpenAiEndpoint(endpoint)
    }

    override fun getSelectedGeminiModel(): Flow<String> {
        return appPreferences.selectedGeminiModel
    }

    override suspend fun updateSelectedGeminiModel(model: String) {
        appPreferences.updateSelectedGeminiModel(model)
    }

    override fun getAppTheme(): Flow<AppThemeMode> {
        return appPreferences.appThemeMode
    }

    override suspend fun setAppTheme(theme: AppThemeMode) {
        appPreferences.setAppTheme(theme)
    }

    override fun getSelectedAgentId(): Flow<String> {
        return appPreferences.selectedAgentId
    }

    override suspend fun setSelectedAgentId(agentId: String) {
        appPreferences.setSelectedAgentId(agentId)
    }

    override fun getHotwordSensitivity(): Flow<String> {
        return appPreferences.hotwordSensitivity
    }

    override suspend fun setHotwordSensitivity(level: String) {
        appPreferences.setHotwordSensitivity(level)
    }

    override fun getHotwordAutoLaunchApp(): Flow<Boolean> {
        return appPreferences.hotwordAutoLaunchApp
    }

    override suspend fun setHotwordAutoLaunchApp(enable: Boolean) {
        appPreferences.setHotwordAutoLaunchApp(enable)
    }

    override fun hasKeyDecryptionError(): Flow<Boolean> {
        return appPreferences.keyDecryptionError
    }

    override fun getDecryptionErrorProviders(): Flow<Map<String, String>> {
        return appPreferences.decryptionErrorProviders
    }

    override fun getFallbackEnabled(): Flow<Boolean> {
        return appPreferences.fallbackEnabled
    }

    override suspend fun setFallbackEnabled(enabled: Boolean) {
        appPreferences.setFallbackEnabled(enabled)
    }

    override fun getFallbackProviderOrder(): Flow<List<String>> {
        return appPreferences.fallbackProviderOrder
    }

    override suspend fun setFallbackProviderOrder(providerIds: List<String>) {
        appPreferences.setFallbackProviderOrder(providerIds)
    }

    override fun getDiscoveredModelsByProvider(): Flow<Map<String, List<String>>> {
        return appPreferences.discoveredModelsByProvider
    }

    override suspend fun updateDiscoveredModelsForProvider(providerId: String, models: List<String>) {
        appPreferences.updateDiscoveredModelsForProvider(providerId, models)
    }

    override fun getProviderModelCaches(): Flow<Map<String, com.example.jarvisai.domain.model.ProviderModelCacheEntry>> {
        return appPreferences.providerModelCaches
    }

    override suspend fun updateProviderModelCache(
        providerId: String,
        models: List<String>,
        configFingerprint: String?,
        updatedAtMillis: Long,
        ttlMillis: Long
    ) {
        appPreferences.updateProviderModelCache(providerId, models, configFingerprint, updatedAtMillis, ttlMillis)
    }

    override suspend fun invalidateProviderCache(providerId: String) {
        appPreferences.invalidateProviderCache(providerId)
    }

    override fun getProviderPersistedStates(): Flow<Map<String, com.example.jarvisai.domain.model.ProviderPersistedState>> {
        return appPreferences.providerPersistedStates
    }

    override suspend fun updateProviderPersistedState(state: com.example.jarvisai.domain.model.ProviderPersistedState) {
        appPreferences.updateProviderPersistedState(state)
    }

    override fun getProviderBaseUrls(): Flow<Map<String, String>> {
        return appPreferences.providerBaseUrls
    }

    override suspend fun updateProviderBaseUrl(providerId: String, baseUrl: String) {
        appPreferences.updateProviderBaseUrl(providerId, baseUrl)
    }

    override fun getProviderConfigFingerprints(): Flow<Map<String, String>> {
        return appPreferences.providerConfigFingerprints
    }

    override suspend fun migrateLegacyCredentialsIfNeeded(): com.example.jarvisai.domain.model.CredentialMigrationReport {
        return appPreferences.migrateLegacyCredentialsIfNeeded()
    }

    override fun getFreeFirstEnabled(): Flow<Boolean> {
        return appPreferences.freeFirstEnabled
    }

    override suspend fun setFreeFirstEnabled(enabled: Boolean) {
        appPreferences.setFreeFirstEnabled(enabled)
    }

    override fun getAutoSelectBestFreeModel(): Flow<Boolean> {
        return appPreferences.autoSelectBestFreeModel
    }

    override suspend fun setAutoSelectBestFreeModel(enabled: Boolean) {
        appPreferences.setAutoSelectBestFreeModel(enabled)
    }

    override fun getSelectionProfile(): Flow<com.example.jarvisai.domain.model.SelectionProfile> {
        return appPreferences.selectionProfile
    }

    override suspend fun setSelectionProfile(profile: com.example.jarvisai.domain.model.SelectionProfile) {
        appPreferences.setSelectionProfile(profile)
    }
}
