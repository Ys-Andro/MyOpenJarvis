package com.example.jarvisai.presentation.models

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvisai.data.ai.ModelRouter
import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.ProviderErrorClassifier
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelCacheStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderAvailabilityState
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderModelCacheEntry
import com.example.jarvisai.domain.model.ProviderPersistedState
import com.example.jarvisai.domain.model.ProviderValidationResult
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.domain.repository.ISettingsRepository
import com.example.jarvisai.domain.repository.ITtsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ModelsViewModel(
    private val settingsRepository: ISettingsRepository,
    private val ttsRepository: ITtsRepository,
    private val context: Context,
    private val backupManager: com.example.jarvisai.data.backup.JarvisBackupManager? = null,
    private val providerClientRegistry: AiProviderClientRegistry = AiProviderClientRegistry(GeminiApiClient()),
    private val modelRouter: ModelRouter? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    companion object {
        private const val TAG = "ModelsViewModel"
    }

    private val _uiState = MutableStateFlow(ModelsUiState())
    val uiState: StateFlow<ModelsUiState> = _uiState.asStateFlow()

    val isHotwordEnabled = MutableStateFlow(com.example.jarvisai.data.service.JarvisHotwordService.isServiceRunning)
    val isMorningBriefingEnabled = MutableStateFlow(false)

    private val validatingProviderIds = mutableSetOf<String>()
    private val refreshingModelProviderIds = mutableSetOf<String>()
    private val lastAutoRefreshAttemptByProvider = mutableMapOf<String, Long>()
    private val lastValidationByProvider = mutableMapOf<String, ProviderValidationResult>()
    private val validatedFingerprintByProvider = mutableMapOf<String, String>()
    private val persistedStateByProvider = mutableMapOf<String, ProviderPersistedState>()
    private val modelCacheByProvider = mutableMapOf<String, ProviderModelCacheEntry>()
    private val availableModelsByProvider = mutableMapOf<String, List<String>>()

    fun toggleHotword(enable: Boolean) {
        if (enable) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                isHotwordEnabled.value = false
                _uiState.update { it.copy(statusMessage = "Concede primero el permiso de Micrófono para activar la escucha de 'Oye Jarvis'.") }
                return
            }
            try {
                com.example.jarvisai.data.service.JarvisHotwordService.start(context)
                isHotwordEnabled.value = true
                _uiState.update { it.copy(statusMessage = "Detección de 'Oye Jarvis' activada en segundo plano.") }
            } catch (e: Exception) {
                isHotwordEnabled.value = false
                _uiState.update { it.copy(statusMessage = "No se pudo iniciar el servicio de voz: ${e.message}") }
            }
        } else {
            try {
                com.example.jarvisai.data.service.JarvisHotwordService.stop(context)
            } catch (_: Exception) {}
            isHotwordEnabled.value = false
            _uiState.update { it.copy(statusMessage = "Detección de 'Oye Jarvis' desactivada.") }
        }
    }

    fun toggleMorningBriefing(enable: Boolean) {
        isMorningBriefingEnabled.value = enable
        com.example.jarvisai.data.worker.JarvisMorningBriefingWorker.scheduleDailyBriefing(context, enable)
        _uiState.update {
            it.copy(statusMessage = if (enable) "Resumen matutino diario activado para las 8:00 AM." else "Resumen matutino diario desactivado.")
        }
    }

    fun exportBackup(onResult: (com.example.jarvisai.data.backup.BackupExportResult?) -> Unit) {
        viewModelScope.launch {
            try {
                val res = backupManager?.createBackupJson()
                _uiState.update { it.copy(statusMessage = "Copia generada: ${res?.conversationCount} conversaciones y ${res?.memoryCount} recuerdos.") }
                onResult(res)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Error al exportar: ${e.message}") }
                onResult(null)
            }
        }
    }

    fun restoreBackup(uri: android.net.Uri, onResult: (com.example.jarvisai.data.backup.BackupImportResult) -> Unit) {
        viewModelScope.launch {
            try {
                val res = backupManager?.restoreBackupFromUri(uri)
                    ?: com.example.jarvisai.data.backup.BackupImportResult(false, 0, 0, 0, "No se encontró el administrador de respaldo")
                if (res.success) {
                    _uiState.update { it.copy(statusMessage = "Restauradas ${res.importedConversations} conversaciones y ${res.importedMemories} recuerdos.") }
                } else {
                    _uiState.update { it.copy(errorMessage = res.error ?: "Error al restaurar.") }
                }
                onResult(res)
            } catch (e: Exception) {
                val fail = com.example.jarvisai.data.backup.BackupImportResult(false, 0, 0, 0, e.message)
                _uiState.update { it.copy(errorMessage = "Fallo al restaurar: ${e.message}") }
                onResult(fail)
            }
        }
    }

    init {
        runLegacyMigrationIfNeeded()
        observeSettings()
        observeTheme()
        observeApiKey()
        observeGeminiModel()
        observeProviderApiKeys()
        observeSelectedAgent()
        observeHotwordSettings()
        observeUserProfile()
        observeKeyDecryptionError()
        observeFallbackPreferences()
        observeProviderPersistedStates()
        observeDiscoveredModels()
        observeProviderModelCaches()
        syncConnectionStates()
    }

    private fun runLegacyMigrationIfNeeded() {
        viewModelScope.launch {
            try {
                val report = settingsRepository.migrateLegacyCredentialsIfNeeded()
                if (report.hasFailures) {
                    val names = report.failedProviders.keys.joinToString(", ") { id ->
                        providerClientRegistry.resolveProvider(id)?.displayName ?: id
                    }
                    _uiState.update {
                        it.copy(
                            errorMessage = "Algunas credenciales no se pudieron recuperar ($names). Ingrésalas nuevamente."
                        )
                    }
                } else if (report.migratedProviders.isNotEmpty()) {
                    _uiState.update {
                        it.copy(statusMessage = "Credenciales antiguas migradas al almacenamiento cifrado.")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error durante migración de credenciales", e)
            }
        }
    }

    private fun observeFallbackPreferences() {
        viewModelScope.launch {
            settingsRepository.getFallbackEnabled().collect { enabled ->
                _uiState.update { it.copy(fallbackEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getFallbackProviderOrder().collect { order ->
                _uiState.update { it.copy(fallbackProviderOrder = order) }
            }
        }
    }

    private fun observeProviderPersistedStates() {
        viewModelScope.launch {
            settingsRepository.getProviderPersistedStates().collect { persistedMap ->
                persistedStateByProvider.clear()
                persistedStateByProvider.putAll(persistedMap)
                for ((provId, persisted) in persistedMap) {
                    if (persisted.requiresKeyReentry) {
                        lastValidationByProvider.remove(provId)
                        validatedFingerprintByProvider.remove(provId)
                        continue
                    }
                    val provider = providerClientRegistry.resolveProvider(provId) ?: continue
                    // Hydrate validation metadata only when not already replaced by a newer in-memory result
                    if (!lastValidationByProvider.containsKey(provId) &&
                        persisted.validationStatus != null &&
                        persisted.lastValidatedFingerprint != null
                    ) {
                        lastValidationByProvider[provId] = ProviderValidationResult(
                            provider = provider,
                            status = persisted.validationStatus,
                            message = persisted.lastValidationMessage ?: persisted.lastErrorMessage ?: persisted.validationStatus.displayLabel,
                            httpCode = persisted.lastValidationHttpCode,
                            validatedAtMillis = persisted.lastValidatedAtMillis ?: 0L
                        )
                        validatedFingerprintByProvider[provId] = persisted.lastValidatedFingerprint
                    }
                }
                syncConnectionStates()
            }
        }
    }

    private fun observeProviderModelCaches() {
        viewModelScope.launch {
            settingsRepository.getProviderModelCaches().collect { cacheMap ->
                modelCacheByProvider.clear()
                modelCacheByProvider.putAll(cacheMap)
                _uiState.update { it.copy(providerModelCaches = cacheMap) }
                syncConnectionStates()
            }
        }
    }

    private fun observeDiscoveredModels() {
        viewModelScope.launch {
            settingsRepository.getDiscoveredModelsByProvider().collect { rawMap ->
                availableModelsByProvider.clear()
                availableModelsByProvider.putAll(rawMap)
                syncConnectionStates()
            }
        }
    }

    private fun observeKeyDecryptionError() {
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(
                settingsRepository.hasKeyDecryptionError(),
                settingsRepository.getDecryptionErrorProviders()
            ) { hasError, errorMap ->
                hasError to errorMap
            }.collect { (hasError, errorMap) ->
                _uiState.update {
                    it.copy(
                        decryptionErrorProviders = errorMap,
                        keyDecryptionError = hasError || errorMap.isNotEmpty()
                    )
                }
                syncConnectionStates()
            }
        }
    }

    private fun observeUserProfile() {
        viewModelScope.launch {
            settingsRepository.getUserProfile().collect { profile ->
                _uiState.update { it.copy(userProfile = profile) }
            }
        }
    }

    fun updateUserProfile(profile: com.example.jarvisai.domain.model.UserProfile) {
        viewModelScope.launch {
            try {
                settingsRepository.updateUserProfile(profile)
                _uiState.update {
                    it.copy(
                        userProfile = profile,
                        statusMessage = "Perfil personal sincronizado. Jarvis adaptará su trato a ti."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Error al guardar perfil: ${e.message}") }
            }
        }
    }

    private fun observeHotwordSettings() {
        viewModelScope.launch {
            settingsRepository.getHotwordSensitivity().collect { sensitivity ->
                _uiState.update { it.copy(hotwordSensitivity = sensitivity) }
            }
        }
        viewModelScope.launch {
            settingsRepository.getHotwordAutoLaunchApp().collect { autoLaunch ->
                _uiState.update { it.copy(hotwordAutoLaunchApp = autoLaunch) }
            }
        }
    }

    fun setHotwordSensitivity(level: String) {
        viewModelScope.launch {
            settingsRepository.setHotwordSensitivity(level)
            val desc = when (level) {
                "LOW" -> "Baja (Muy precisa: requiere 'Oye Jarvis' claro para evitar accidentes)"
                "MEDIUM" -> "Media (Equilibrada)"
                else -> "Alta (Sensible)"
            }
            _uiState.update { it.copy(statusMessage = "Sensibilidad de activación: $desc") }
        }
    }

    fun setHotwordAutoLaunchApp(enable: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHotwordAutoLaunchApp(enable)
            _uiState.update {
                it.copy(
                    statusMessage = if (enable)
                        "La app se abrirá al decir 'Oye Jarvis'."
                    else
                        "Modo no intrusivo: respuesta en segundo plano sin saltar a pantalla completa."
                )
            }
        }
    }

    private fun observeSelectedAgent() {
        viewModelScope.launch {
            settingsRepository.getSelectedAgentId().collect { agentId ->
                _uiState.update { it.copy(selectedAgentId = agentId) }
            }
        }
    }

    private fun observeProviderApiKeys() {
        viewModelScope.launch {
            settingsRepository.getAllProviderApiKeys().collect { keysMap ->
                _uiState.update { state ->
                    val geminiFromMap = keysMap["gemini"]
                    state.copy(
                        providerApiKeys = keysMap,
                        apiKey = geminiFromMap
                    )
                }
                syncConnectionStates()
            }
        }
        viewModelScope.launch {
            settingsRepository.getCustomOpenAiEndpoint().collect { endpoint ->
                _uiState.update { it.copy(customOpenAiEndpoint = endpoint) }
                syncConnectionStates()
            }
        }
        viewModelScope.launch {
            settingsRepository.getProviderBaseUrls().collect { urls ->
                _uiState.update { it.copy(providerBaseUrls = urls) }
                syncConnectionStates()
            }
        }
    }

    private fun observeApiKey() {
        viewModelScope.launch {
            settingsRepository.getApiKey().collect { key ->
                _uiState.update { it.copy(apiKey = key) }
                syncConnectionStates()
            }
        }
    }

    private fun observeGeminiModel() {
        viewModelScope.launch {
            settingsRepository.getSelectedGeminiModel().collect { model ->
                _uiState.update { it.copy(selectedGeminiModel = model) }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.getSettings().collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    private fun observeTheme() {
        viewModelScope.launch {
            settingsRepository.getAppTheme().collect { theme ->
                _uiState.update { it.copy(appTheme = theme) }
            }
        }
    }

    fun updateSettings(newSettings: GenerationSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(newSettings)
            _uiState.update { it.copy(settings = newSettings) }
        }
    }

    fun updateTemperature(temp: Float) {
        val current = _uiState.value.settings
        updateSettings(current.copy(temperature = temp))
    }

    fun updateTopP(topP: Float) {
        val current = _uiState.value.settings
        updateSettings(current.copy(topP = topP))
    }

    fun updateTopK(topK: Int) {
        val current = _uiState.value.settings
        updateSettings(current.copy(topK = topK))
    }

    fun updateContextWindow(contextWindow: Int) {
        val current = _uiState.value.settings
        updateSettings(current.copy(contextWindow = contextWindow))
    }

    fun updateSystemPrompt(prompt: String) {
        val current = _uiState.value.settings
        updateSettings(current.copy(systemPrompt = prompt))
    }

    fun resetSystemPrompt() {
        val current = _uiState.value.settings
        updateSettings(current.copy(systemPrompt = GenerationSettings.DEFAULT_SYSTEM_PROMPT))
    }

    /**
     * Resets only sampling parameters without overwriting the user's custom
     * instructions or voice/TTS configuration.
     */
    fun resetGenerationParameters() {
        val defaults = GenerationSettings()
        val current = _uiState.value.settings
        updateSettings(
            current.copy(
                temperature = defaults.temperature,
                topP = defaults.topP,
                topK = defaults.topK,
                maxTokens = defaults.maxTokens,
                contextWindow = defaults.contextWindow
            )
        )
    }

    fun updateAutoTts(enabled: Boolean) {
        val current = _uiState.value.settings
        updateSettings(current.copy(autoTts = enabled))
    }

    fun updateTtsSpeed(speed: Float) {
        val current = _uiState.value.settings
        updateSettings(current.copy(ttsSpeed = speed))
    }

    fun updateTtsPitch(pitch: Float) {
        val current = _uiState.value.settings
        updateSettings(current.copy(ttsPitch = pitch))
    }

    fun updateAndroidVoiceName(voiceName: String) {
        val current = _uiState.value.settings
        updateSettings(current.copy(androidVoiceName = voiceName))
    }

    fun setAppTheme(theme: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setAppTheme(theme)
            _uiState.update { it.copy(appTheme = theme) }
        }
    }

    /**
     * Performs a real HTTP validation request against the selected provider using its independent client.
     */
    fun verifyProviderConnection(
        providerId: String,
        apiKeyInput: String? = null,
        customEndpointInput: String? = null,
        testModelId: String? = null
    ) {
        val normalizedId = providerId.lowercase()
        val stateSnapshot = _uiState.value
        val savedKeys = stateSnapshot.effectiveProviderKeys()
        val effectiveKey = (apiKeyInput ?: savedKeys[normalizedId] ?: "").trim()
        val effectiveEndpoint = effectiveBaseUrlFor(normalizedId, stateSnapshot, customEndpointInput)
        val requestFingerprint = ProviderConnectionState.fingerprintFor(normalizedId, effectiveKey, effectiveEndpoint)

        validatingProviderIds.add(normalizedId)
        syncConnectionStates()

        viewModelScope.launch {
            try {
                val result = providerClientRegistry.validateProvider(
                    providerId = normalizedId,
                    apiKey = effectiveKey,
                    customBaseUrl = effectiveEndpoint,
                    testModelId = testModelId
                )
                val now = clockMillis()
                val safeError = if (!result.isValid) {
                    ProviderErrorClassifier.sanitizeErrorMessage(result.message, effectiveKey)
                } else {
                    null
                }
                val safeResult = result.copy(
                    message = ProviderErrorClassifier.sanitizeErrorMessage(result.message, effectiveKey),
                    validatedAtMillis = now
                )
                lastValidationByProvider[normalizedId] = safeResult
                validatedFingerprintByProvider[normalizedId] = requestFingerprint

                val existingPersisted = persistedStateByProvider[normalizedId] ?: ProviderPersistedState(providerId = normalizedId)
                val newAvailability = when {
                    safeResult.isValid -> ProviderAvailabilityState.AVAILABLE
                    safeResult.status == ValidationStatus.RATE_LIMITED || safeResult.status == ValidationStatus.QUOTA_EXCEEDED ->
                        ProviderAvailabilityState.DEGRADED
                    else -> ProviderAvailabilityState.UNAVAILABLE
                }
                val updatedPersisted = existingPersisted.copy(
                    validationStatus = safeResult.status,
                    lastValidatedAtMillis = now,
                    lastValidationMessage = safeResult.message,
                    lastValidationHttpCode = safeResult.httpCode,
                    lastValidatedFingerprint = requestFingerprint,
                    lastErrorMessage = safeError,
                    availabilityState = newAvailability,
                    requiresKeyReentry = false,
                    decryptionErrorMessage = null
                )
                persistedStateByProvider[normalizedId] = updatedPersisted
                settingsRepository.updateProviderPersistedState(updatedPersisted)

                if (safeResult.availableModels.isNotEmpty()) {
                    val cleaned = safeResult.availableModels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    availableModelsByProvider[normalizedId] = cleaned
                    modelCacheByProvider[normalizedId] = ProviderModelCacheEntry(
                        providerId = normalizedId,
                        models = cleaned,
                        configFingerprint = requestFingerprint,
                        updatedAtMillis = now,
                        expiresAtMillis = now + ProviderModelCacheEntry.DEFAULT_TTL_MS,
                        isInvalidated = false
                    )
                    settingsRepository.updateProviderModelCache(
                        providerId = normalizedId,
                        models = cleaned,
                        configFingerprint = requestFingerprint,
                        updatedAtMillis = now
                    )
                } else if (!safeResult.isValid && (
                        safeResult.status == ValidationStatus.INVALID_KEY ||
                            safeResult.status == ValidationStatus.INSUFFICIENT_PERMISSIONS
                        )
                ) {
                    availableModelsByProvider.remove(normalizedId)
                    modelCacheByProvider[normalizedId] = ProviderModelCacheEntry(
                        providerId = normalizedId,
                        models = emptyList(),
                        configFingerprint = null,
                        updatedAtMillis = now,
                        expiresAtMillis = 0L,
                        isInvalidated = true
                    )
                    settingsRepository.invalidateProviderCache(normalizedId)
                }

                validatingProviderIds.remove(normalizedId)
                syncConnectionStates()

                val retryHint = if (!safeResult.isValid && safeResult.isRetryable) {
                    " (error temporal; puedes reintentar)"
                } else {
                    ""
                }
                val safeMessage = ProviderErrorClassifier.sanitizeErrorMessage(
                    "${safeResult.provider.displayName}: ${safeResult.status.displayLabel} — ${safeResult.message}$retryHint",
                    effectiveKey
                )
                _uiState.update {
                    if (safeResult.isValid) {
                        it.copy(statusMessage = safeMessage, errorMessage = null)
                    } else {
                        it.copy(errorMessage = safeMessage, statusMessage = null)
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) {
                    validatingProviderIds.remove(normalizedId)
                    syncConnectionStates()
                    throw t
                }
                validatingProviderIds.remove(normalizedId)
                val now = clockMillis()
                val provider = providerClientRegistry.resolveProvider(normalizedId) ?: ModelProvider.CUSTOM_OPENAI
                val classified = ProviderErrorClassifier.classifyException(provider, t, effectiveKey, testModelId)
                    .copy(validatedAtMillis = now)
                lastValidationByProvider[normalizedId] = classified
                validatedFingerprintByProvider[normalizedId] = requestFingerprint
                val existingPersisted = persistedStateByProvider[normalizedId] ?: ProviderPersistedState(providerId = normalizedId)
                val updatedPersisted = existingPersisted.copy(
                    validationStatus = classified.status,
                    lastValidatedAtMillis = now,
                    lastValidationMessage = classified.message,
                    lastValidationHttpCode = classified.httpCode,
                    lastValidatedFingerprint = requestFingerprint,
                    lastErrorMessage = classified.message,
                    availabilityState = ProviderAvailabilityState.UNAVAILABLE
                )
                persistedStateByProvider[normalizedId] = updatedPersisted
                settingsRepository.updateProviderPersistedState(updatedPersisted)
                syncConnectionStates()
                val safeErr = ProviderErrorClassifier.sanitizeErrorMessage(
                    "${provider.displayName}: ${classified.status.displayLabel} — ${classified.message}",
                    effectiveKey
                )
                _uiState.update {
                    it.copy(
                        errorMessage = safeErr,
                        statusMessage = null
                    )
                }
            }
        }
    }

    /**
     * Refreshes the discovered model catalog for a single provider.
     * When [force] is false (controlled auto-refresh), respects [ProviderModelCacheEntry.AUTO_REFRESH_MIN_INTERVAL_MS].
     * Discards results if the provider configuration fingerprint changed while the HTTP call was in flight.
     */
    fun refreshProviderModels(providerId: String, force: Boolean = true) {
        val normalizedId = providerId.trim().lowercase()
        val stateSnapshot = _uiState.value
        val provider = providerClientRegistry.resolveProvider(normalizedId) ?: return
        if (!stateSnapshot.isProviderConfigured(normalizedId) || normalizedId in refreshingModelProviderIds) return

        val now = clockMillis()
        if (!force) {
            val lastAttempt = lastAutoRefreshAttemptByProvider[normalizedId] ?: 0L
            if (now - lastAttempt < ProviderModelCacheEntry.AUTO_REFRESH_MIN_INTERVAL_MS) return
        }

        val savedKeys = stateSnapshot.effectiveProviderKeys()
        val effectiveKey = savedKeys[normalizedId].orEmpty().trim()
        val effectiveEndpoint = effectiveBaseUrlFor(normalizedId, stateSnapshot)
        val fingerprintAtStart = ProviderConnectionState.fingerprintFor(normalizedId, effectiveKey, effectiveEndpoint)

        lastAutoRefreshAttemptByProvider[normalizedId] = now
        refreshingModelProviderIds.add(normalizedId)
        syncConnectionStates()

        viewModelScope.launch {
            try {
                val result = providerClientRegistry.fetchModels(
                    providerId = normalizedId,
                    apiKey = effectiveKey,
                    customBaseUrl = effectiveEndpoint
                )
                // Guard against race condition if key/URL changed while fetching
                val currentSnapshot = _uiState.value
                val currentFp = ProviderConnectionState.fingerprintFor(
                    normalizedId,
                    currentSnapshot.effectiveProviderKeys()[normalizedId].orEmpty().trim(),
                    effectiveBaseUrlFor(normalizedId, currentSnapshot)
                )
                if (currentFp != fingerprintAtStart) {
                    return@launch
                }

                result.onSuccess { models ->
                    val cleaned = models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val finishedAt = clockMillis()
                    if (cleaned.isNotEmpty()) {
                        availableModelsByProvider[normalizedId] = cleaned
                        modelCacheByProvider[normalizedId] = ProviderModelCacheEntry(
                            providerId = normalizedId,
                            models = cleaned,
                            configFingerprint = fingerprintAtStart,
                            updatedAtMillis = finishedAt,
                            expiresAtMillis = finishedAt + ProviderModelCacheEntry.DEFAULT_TTL_MS,
                            isInvalidated = false
                        )
                        settingsRepository.updateProviderModelCache(
                            providerId = normalizedId,
                            models = cleaned,
                            configFingerprint = fingerprintAtStart,
                            updatedAtMillis = finishedAt
                        )
                        if (force) {
                            _uiState.update {
                                it.copy(
                                    statusMessage = "${provider.displayName}: ${cleaned.size} modelos actualizados.",
                                    errorMessage = null
                                )
                            }
                        }
                    } else if (force) {
                        _uiState.update {
                            it.copy(statusMessage = "${provider.displayName}: no se reportaron modelos adicionales.")
                        }
                    }
                }.onFailure { err ->
                    val safeMsg = ProviderErrorClassifier.sanitizeErrorMessage(
                        err.message ?: "Error al actualizar el catálogo de modelos.",
                        effectiveKey
                    )
                    if (force) {
                        _uiState.update {
                            it.copy(errorMessage = "${provider.displayName}: $safeMsg", statusMessage = null)
                        }
                    }
                }
            } finally {
                refreshingModelProviderIds.remove(normalizedId)
                syncConnectionStates()
            }
        }
    }

    /**
     * Controlled automatic refresh: only checks configured providers whose cache is STALE
     * and whose auto-refresh cooldown has elapsed.
     */
    fun autoRefreshStaleProvidersIfNeeded() {
        syncConnectionStates()
        val stateSnapshot = _uiState.value
        val now = clockMillis()
        for (provider in ModelProvider.entries) {
            val conn = stateSnapshot.providerConnectionStates[provider.id] ?: continue
            if (!conn.isConfigured || conn.requiresKeyReentry || conn.isValidating) continue
            if (conn.cacheStatus == ModelCacheStatus.STALE) {
                val lastAttempt = lastAutoRefreshAttemptByProvider[provider.id] ?: 0L
                if (now - lastAttempt >= ProviderModelCacheEntry.AUTO_REFRESH_MIN_INTERVAL_MS) {
                    refreshProviderModels(provider.id, force = false)
                }
            }
        }
    }

    fun clearProviderValidation(providerId: String) {
        val id = providerId.lowercase()
        lastValidationByProvider.remove(id)
        validatedFingerprintByProvider.remove(id)
        syncConnectionStates()
    }

    fun updateApiKey(apiKey: String) {
        updateProviderApiKey(ModelProvider.GEMINI.id, apiKey)
    }

    fun updateProviderApiKey(providerId: String, apiKey: String) {
        val normalizedId = providerId.lowercase()
        val trimmed = apiKey.trim()
        viewModelScope.launch {
            if (normalizedId == ModelProvider.GEMINI.id) {
                settingsRepository.updateApiKey(trimmed)
            } else {
                settingsRepository.updateProviderApiKey(normalizedId, trimmed)
            }

            // Always invalidate dependent cache, validation, and client/router state when a key changes or is deleted
            invalidateLocalAndDependentState(
                normalizedId = normalizedId,
                newAvailability = if (trimmed.isNotBlank()) {
                    ProviderAvailabilityState.UNKNOWN
                } else {
                    ProviderAvailabilityState.DISCONNECTED
                }
            )
            settingsRepository.invalidateProviderCache(normalizedId)

            _uiState.update { state ->
                val updatedKeys = state.providerApiKeys.toMutableMap()
                if (trimmed.isBlank()) {
                    updatedKeys.remove(normalizedId)
                } else {
                    updatedKeys[normalizedId] = trimmed
                }
                val updatedDecryptErrors = state.decryptionErrorProviders.toMutableMap().apply {
                    remove(normalizedId)
                }
                val providerName = providerClientRegistry.resolveProvider(normalizedId)?.displayName ?: normalizedId
                state.copy(
                    apiKey = if (normalizedId == ModelProvider.GEMINI.id) trimmed.ifBlank { null } else state.apiKey,
                    providerApiKeys = updatedKeys,
                    decryptionErrorProviders = updatedDecryptErrors,
                    keyDecryptionError = updatedDecryptErrors.isNotEmpty(),
                    statusMessage = if (trimmed.isNotBlank()) {
                        "Clave de $providerName guardada de forma cifrada. Caché anterior invalidada; pulsa Verificar."
                    } else {
                        "Clave de $providerName eliminada y caché de modelos limpiada."
                    },
                    errorMessage = null
                )
            }
            syncConnectionStates()
        }
    }

    fun deleteProviderApiKey(providerId: String) {
        updateProviderApiKey(providerId, "")
    }

    fun updateCustomOpenAiEndpoint(endpoint: String) {
        updateProviderBaseUrl(ModelProvider.CUSTOM_OPENAI.id, endpoint)
    }

    fun updateProviderBaseUrl(providerId: String, baseUrl: String) {
        val normalizedId = providerId.trim().lowercase()
        val trimmed = baseUrl.trim().trimEnd('/')
        viewModelScope.launch {
            if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                settingsRepository.updateCustomOpenAiEndpoint(trimmed)
            } else {
                settingsRepository.updateProviderBaseUrl(normalizedId, trimmed)
            }

            // Always invalidate dependent cache, validation, and client/router state when URL changes
            val stillConfigured = if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                trimmed.isNotBlank()
            } else {
                !_uiState.value.effectiveProviderKeys()[normalizedId].isNullOrBlank()
            }
            invalidateLocalAndDependentState(
                normalizedId = normalizedId,
                newAvailability = if (stillConfigured) {
                    ProviderAvailabilityState.UNKNOWN
                } else {
                    ProviderAvailabilityState.DISCONNECTED
                }
            )
            settingsRepository.invalidateProviderCache(normalizedId)

            val providerName = providerClientRegistry.resolveProvider(normalizedId)?.displayName ?: normalizedId
            _uiState.update { state ->
                val updatedUrls = state.providerBaseUrls.toMutableMap()
                if (trimmed.isBlank()) {
                    updatedUrls.remove(normalizedId)
                } else {
                    updatedUrls[normalizedId] = trimmed
                }
                state.copy(
                    providerBaseUrls = updatedUrls,
                    customOpenAiEndpoint = if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
                        trimmed.ifBlank { null }
                    } else {
                        state.customOpenAiEndpoint
                    },
                    statusMessage = if (trimmed.isNotBlank()) {
                        "URL de $providerName actualizada. Caché anterior invalidada; pulsa Verificar."
                    } else {
                        "URL de $providerName eliminada y caché de modelos limpiada."
                    },
                    errorMessage = null
                )
            }
            syncConnectionStates()
        }
    }

    private fun invalidateLocalAndDependentState(
        normalizedId: String,
        newAvailability: ProviderAvailabilityState
    ) {
        lastValidationByProvider.remove(normalizedId)
        validatedFingerprintByProvider.remove(normalizedId)
        availableModelsByProvider.remove(normalizedId)
        lastAutoRefreshAttemptByProvider.remove(normalizedId)
        modelCacheByProvider[normalizedId] = ProviderModelCacheEntry(
            providerId = normalizedId,
            models = emptyList(),
            configFingerprint = null,
            updatedAtMillis = clockMillis(),
            expiresAtMillis = 0L,
            isInvalidated = true
        )
        val prev = persistedStateByProvider[normalizedId] ?: ProviderPersistedState(providerId = normalizedId)
        val preservedSelected = prev.selectedModelId?.takeIf { modelId ->
            ModelRegistry.ALL_MODELS.any { it.id == modelId && it.provider.id == normalizedId }
        }
        persistedStateByProvider[normalizedId] = prev.copy(
            validationStatus = null,
            lastValidatedAtMillis = null,
            lastValidationMessage = null,
            lastValidationHttpCode = null,
            lastValidatedFingerprint = null,
            selectedModelId = preservedSelected,
            lastErrorMessage = null,
            availabilityState = newAvailability,
            requiresKeyReentry = false,
            decryptionErrorMessage = null
        )
        providerClientRegistry.invalidateProviderConfig(normalizedId)
        providerClientRegistry.resolveProvider(normalizedId)?.let { provider ->
            modelRouter?.onProviderConfigChanged(provider)
        }
    }

    fun updateSelectedGeminiModel(model: String) {
        viewModelScope.launch {
            val resolved = ModelRegistry.findByIdOrNull(model, _uiState.value.discoveredModelsByProvider)
            if (resolved == null) {
                _uiState.update {
                    it.copy(errorMessage = "El modelo '$model' no está registrado o no se encontró en el catálogo.")
                }
                return@launch
            }
            settingsRepository.updateSelectedGeminiModel(resolved.id)
            val prev = persistedStateByProvider[resolved.provider.id]
                ?: ProviderPersistedState(providerId = resolved.provider.id)
            val updated = prev.copy(selectedModelId = resolved.id)
            persistedStateByProvider[resolved.provider.id] = updated
            settingsRepository.updateProviderPersistedState(updated)
            _uiState.update {
                it.copy(
                    selectedGeminiModel = resolved.id,
                    statusMessage = "Modelo seleccionado: ${resolved.name}",
                    errorMessage = null
                )
            }
            syncConnectionStates()
        }
    }

    fun setFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFallbackEnabled(enabled)
            _uiState.update {
                it.copy(
                    fallbackEnabled = enabled,
                    statusMessage = if (enabled) {
                        "Respaldo controlado entre proveedores activado."
                    } else {
                        "Respaldo automático desactivado: solo se usará el modelo seleccionado."
                    }
                )
            }
        }
    }

    fun toggleFallbackProvider(providerId: String, enabled: Boolean) {
        val id = providerId.lowercase()
        viewModelScope.launch {
            val current = _uiState.value.fallbackProviderOrder.toMutableList()
            if (enabled) {
                if (current.none { it.equals(id, ignoreCase = true) }) {
                    current.add(id)
                }
            } else {
                current.removeAll { it.equals(id, ignoreCase = true) }
            }
            settingsRepository.setFallbackProviderOrder(current)
            _uiState.update { it.copy(fallbackProviderOrder = current) }
        }
    }

    fun moveFallbackProvider(providerId: String, direction: Int) {
        val id = providerId.lowercase()
        viewModelScope.launch {
            val current = _uiState.value.fallbackProviderOrder.toMutableList()
            val idx = current.indexOfFirst { it.equals(id, ignoreCase = true) }
            if (idx == -1) return@launch
            val targetIdx = (idx + direction).coerceIn(0, current.lastIndex)
            if (targetIdx == idx) return@launch
            val item = current.removeAt(idx)
            current.add(targetIdx, item)
            settingsRepository.setFallbackProviderOrder(current)
            _uiState.update { it.copy(fallbackProviderOrder = current) }
        }
    }

    fun setSelectedAgent(agentId: String) {
        viewModelScope.launch {
            settingsRepository.setSelectedAgentId(agentId)
            val agent = com.example.jarvisai.domain.model.Agent.findById(agentId)
            _uiState.update {
                it.copy(
                    selectedAgentId = agentId,
                    statusMessage = "Asistente seleccionado: ${agent.name}"
                )
            }
        }
    }

    fun testVoice(text: String = "Hola, estoy listo para ayudarte cuando lo necesites.") {
        viewModelScope.launch {
            try {
                val settings = settingsRepository.getSettings().first()
                ttsRepository.speak(text, settings.ttsPitch, settings.ttsSpeed)
            } catch (e: Exception) {
                Log.e(TAG, "Error testing voice", e)
            }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun effectiveBaseUrlFor(
        providerId: String,
        state: ModelsUiState,
        overrideInput: String? = null
    ): String? {
        val candidate = overrideInput
            ?: state.providerBaseUrls[providerId]
            ?: if (providerId == ModelProvider.CUSTOM_OPENAI.id) state.customOpenAiEndpoint else null
        return candidate?.trim()?.trimEnd('/')?.ifBlank { null }
    }

    private fun syncConnectionStates() {
        val now = clockMillis()
        _uiState.update { state ->
            val keys = state.effectiveProviderKeys()
            val verifiedModelsMap = mutableMapOf<String, List<String>>()
            val typedDiscoveredMap = mutableMapOf<ModelProvider, List<String>>()

            val states = ModelProvider.entries.associate { provider ->
                val id = provider.id
                val decryptErrorMsg = state.decryptionErrorProviders[id]
                val persisted = persistedStateByProvider[id]
                val requiresReentry = decryptErrorMsg != null || persisted?.requiresKeyReentry == true
                val key = keys[id].orEmpty().trim()
                val endpoint = effectiveBaseUrlFor(id, state)
                val isConfigured = !requiresReentry && if (provider == ModelProvider.CUSTOM_OPENAI) {
                    !endpoint.isNullOrBlank()
                } else {
                    key.isNotBlank()
                }
                val currentFingerprint = if (isConfigured) {
                    ProviderConnectionState.fingerprintFor(id, key, endpoint)
                } else {
                    null
                }
                val cachedValidation = lastValidationByProvider[id]
                val cachedFingerprint = validatedFingerprintByProvider[id]

                // If credential/URL changed or requires re-entry, clear stale VALID state
                val effectiveValidation = when {
                    requiresReentry -> null
                    cachedValidation == null -> null
                    !isConfigured && cachedValidation.isValid -> null
                    cachedFingerprint != null && cachedFingerprint != currentFingerprint -> null
                    else -> cachedValidation
                }
                if (effectiveValidation == null && cachedValidation != null) {
                    lastValidationByProvider.remove(id)
                    validatedFingerprintByProvider.remove(id)
                }

                // Resolve model cache strictly against the active config fingerprint
                val cacheEntry = modelCacheByProvider[id]
                val cacheStatus = when {
                    requiresReentry -> ModelCacheStatus.INVALIDATED
                    cacheEntry != null -> cacheEntry.cacheStatus(currentFingerprint, now)
                    availableModelsByProvider[id].orEmpty().isNotEmpty() && isConfigured -> ModelCacheStatus.FRESH
                    else -> ModelCacheStatus.EMPTY
                }
                val verifiedModels = when {
                    requiresReentry -> emptyList()
                    cacheEntry != null -> cacheEntry.verifiedModelsFor(currentFingerprint)
                    else -> if (isConfigured) availableModelsByProvider[id].orEmpty() else emptyList()
                }
                val rawCachedModels = if (cacheEntry != null && !cacheEntry.isInvalidated && cacheEntry.matchesConfig(currentFingerprint)) {
                    cacheEntry.models
                } else if (cacheEntry != null && cacheEntry.configFingerprint == null && !cacheEntry.isInvalidated) {
                    cacheEntry.models
                } else {
                    emptyList()
                }

                if (verifiedModels.isNotEmpty() && cacheStatus == ModelCacheStatus.FRESH) {
                    verifiedModelsMap[id] = verifiedModels
                    typedDiscoveredMap[provider] = verifiedModels
                } else if (verifiedModels.isNotEmpty()) {
                    // Keep verified-for-this-key models visible for inspection, while cacheStatus flags STALE
                    verifiedModelsMap[id] = verifiedModels
                }

                val availability = when {
                    requiresReentry -> ProviderAvailabilityState.REQUIRES_REENTRY
                    !isConfigured -> ProviderAvailabilityState.DISCONNECTED
                    effectiveValidation?.isValid == true -> ProviderAvailabilityState.AVAILABLE
                    effectiveValidation?.status == ValidationStatus.RATE_LIMITED ||
                        effectiveValidation?.status == ValidationStatus.QUOTA_EXCEEDED -> ProviderAvailabilityState.DEGRADED
                    effectiveValidation != null && !effectiveValidation.isValid -> ProviderAvailabilityState.UNAVAILABLE
                    else -> persisted?.availabilityState ?: ProviderAvailabilityState.UNKNOWN
                }

                val lastError = when {
                    requiresReentry -> decryptErrorMsg ?: persisted?.decryptionErrorMessage
                    effectiveValidation != null && !effectiveValidation.isValid -> effectiveValidation.message
                    else -> null
                }

                id to ProviderConnectionState(
                    provider = provider,
                    isConfigured = isConfigured,
                    isValidating = id in validatingProviderIds,
                    lastValidation = effectiveValidation,
                    availableModels = verifiedModels,
                    lastValidatedFingerprint = validatedFingerprintByProvider[id],
                    lastValidatedAtMillis = effectiveValidation?.validatedAtMillis?.takeIf { it > 0L }
                        ?: persisted?.lastValidatedAtMillis,
                    selectedModelId = persisted?.selectedModelId,
                    lastErrorMessage = lastError,
                    availabilityState = availability,
                    requiresKeyReentry = requiresReentry,
                    decryptionErrorMessage = decryptErrorMsg ?: persisted?.decryptionErrorMessage,
                    cacheStatus = cacheStatus,
                    cacheUpdatedAtMillis = cacheEntry?.updatedAtMillis?.takeIf { it > 0L },
                    cacheExpiresAtMillis = cacheEntry?.expiresAtMillis?.takeIf { it > 0L },
                    cachedModels = rawCachedModels,
                    baseUrlOverride = endpoint
                )
            }
            state.copy(
                isValidatingApiKey = validatingProviderIds.isNotEmpty(),
                refreshingModelProviderIds = refreshingModelProviderIds.toSet(),
                providerConnectionStates = states,
                providerAvailableModels = verifiedModelsMap,
                discoveredModelsByProvider = typedDiscoveredMap,
                providerModelCaches = modelCacheByProvider.toMap()
            )
        }
    }
}
