package com.example.jarvisai.presentation.chat

import com.example.BuildConfig
import com.example.jarvisai.domain.model.ModalityRequirement
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry

/**
 * Single source of truth for checking provider credential readiness
 * and multimodal fallback eligibility across ChatUiState and ChatViewModel.
 */
internal object ChatProviderStatusHelper {

    fun isProviderConfigured(
        provider: ModelProvider,
        providerKeys: Map<String, String>,
        generalApiKey: String? = null,
        customEndpoint: String? = null
    ): Boolean {
        if (provider == ModelProvider.GEMINI) {
            val provKey = providerKeys["gemini"]
            val buildKey = if (BuildConfig.DEBUG) {
                try {
                    BuildConfig.GEMINI_API_KEY
                } catch (_: Throwable) {
                    ""
                }
            } else {
                ""
            }
            return !provKey.isNullOrBlank() ||
                (!generalApiKey.isNullOrBlank() && generalApiKey != "DEFAULT_API_KEY") ||
                (buildKey.isNotBlank() && buildKey != "DEFAULT_API_KEY")
        }
        if (provider == ModelProvider.CUSTOM_OPENAI) {
            return !customEndpoint.isNullOrBlank()
        }
        val key = providerKeys[provider.id.lowercase()]
        return !key.isNullOrBlank()
    }

    fun hasConfiguredMultimodalFallback(
        state: ChatUiState,
        excludedProvider: ModelProvider
    ): Boolean {
        val requirement = ModalityRequirement(requiresText = true, requiresImages = true)
        return state.fallbackProviderOrder.any { provId ->
            val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                ?: return@any false
            if (provider == excludedProvider) return@any false
            if (!state.isProviderReady(provider)) return@any false
            val discovered = state.discoveredModelsByProvider[provider].orEmpty()
            ModelRegistry.bestFallbackModelForProvider(
                provider = provider,
                requiredModalities = requirement,
                discoveredIds = discovered
            ) != null
        }
    }
}
