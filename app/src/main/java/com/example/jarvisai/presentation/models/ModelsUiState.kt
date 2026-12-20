package com.example.jarvisai.presentation.models

import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.UserProfile

data class ModelsUiState(
    val apiKey: String? = null,
    val providerApiKeys: Map<String, String> = emptyMap(),
    val providerBaseUrls: Map<String, String> = emptyMap(),
    val customOpenAiEndpoint: String? = null,
    val selectedGeminiModel: String = "gemini-3.6-flash",
    val selectedAgentId: String = "jarvis_prime",
    val isValidatingApiKey: Boolean = false,
    val refreshingModelProviderIds: Set<String> = emptySet(),
    val providerConnectionStates: Map<String, ProviderConnectionState> = emptyMap(),
    val providerAvailableModels: Map<String, List<String>> = emptyMap(),
    val discoveredModelsByProvider: Map<ModelProvider, List<String>> = emptyMap(),
    val providerModelCaches: Map<String, ProviderModelCacheEntry> = emptyMap(),
    val fallbackEnabled: Boolean = true,
    val fallbackProviderOrder: List<String> = ModelRegistry.DEFAULT_FALLBACK_PROVIDER_ORDER,
    val settings: GenerationSettings = GenerationSettings(),
    val userProfile: UserProfile = UserProfile(),
    val appTheme: AppThemeMode = AppThemeMode.DARK_JARVIS,
    val hotwordSensitivity: String = "LOW",
    val hotwordAutoLaunchApp: Boolean = true,
    val keyDecryptionError: Boolean = false,
    val decryptionErrorProviders: Map<String, String> = emptyMap(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    /**
     * Merges legacy [apiKey] and [providerApiKeys] without double-counting Gemini.
     */
    fun effectiveProviderKeys(): Map<String, String> {
        val merged = providerApiKeys.filterValues { it.isNotBlank() }.toMutableMap()
        val gemini = apiKey?.trim()
        if (!gemini.isNullOrBlank()) {
            merged["gemini"] = gemini
        }
        return merged
    }

    fun isProviderConfigured(providerId: String): Boolean {
        val id = providerId.lowercase()
        val state = providerConnectionStates[id]
        if (state != null) return state.isConfigured && !state.requiresKeyReentry
        if (decryptionErrorProviders.containsKey(id)) return false
        return if (id == ModelProvider.CUSTOM_OPENAI.id) {
            !(providerBaseUrls[id] ?: customOpenAiEndpoint).isNullOrBlank()
        } else {
            !effectiveProviderKeys()[id].isNullOrBlank()
        }
    }

    fun isProviderConnected(providerId: String): Boolean {
        return providerConnectionStates[providerId.lowercase()]?.isConnected == true
    }

    val configuredProvidersCount: Int
        get() = ModelProvider.entries.count { isProviderConfigured(it.id) }

    val connectedProvidersCount: Int
        get() = ModelProvider.entries.count { isProviderConnected(it.id) }
}
