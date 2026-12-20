package com.example.jarvisai.presentation.models

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvisai.data.api.gemini.GeminiApiClient
import com.example.jarvisai.data.api.provider.AiProviderClientRegistry
import com.example.jarvisai.data.api.provider.ProviderErrorClassifier
import com.example.jarvisai.domain.model.AppThemeMode
import com.example.jarvisai.domain.model.GenerationSettings
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ProviderValidationResult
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
    private val providerClientRegistry: AiProviderClientRegistry = AiProviderClientRegistry(GeminiApiClient())
) : ViewModel() {

    companion object {
        private const val TAG = "ModelsViewModel"
    }

    private val _uiState = MutableStateFlow(ModelsUiState())
    val uiState: StateFlow<ModelsUiState> = _uiState.asStateFlow()

    val isHotwordEnabled = MutableStateFlow(com.example.jarvisai.data.service.JarvisHotwordService.isServiceRunning)
    val isMorningBriefingEnabled = MutableStateFlow(false)

    private val validatingProviderIds = mutableSetOf<String>()
    private val lastValidationByProvider = mutableMapOf<String, ProviderValidationResult>()
    private val validatedFingerprintByProvider = mutableMapOf<String, String>()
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
        observeDiscoveredModels()
        syncConnectionStates()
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

    private fun observeDiscoveredModels() {
        viewModelScope.launch {
            settingsRepository.getDiscoveredModelsByProvider().collect { rawMap ->
                availableModelsByProvider.clear()
                availableModelsByProvider.putAll(rawMap)
                val typedMap = buildMap<ModelProvider, List<String>> {
                    for ((provId, models) in rawMap) {
                        val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                        if (provider != null && models.isNotEmpty()) {
                            put(provider, models)
                        }
                    }
                }
                _uiState.update { it.copy(discoveredModelsByProvider = typedMap) }
                syncConnectionStates()
            }
        }
    }

    private fun observeKeyDecryptionError() {
        viewModelScope.launch {
            settingsRepository.hasKeyDecryptionError().collect { hasError ->
                _uiState.update { it.copy(keyDecryptionError = hasError) }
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
        val effectiveEndpoint = if (normalizedId == ModelProvider.CUSTOM_OPENAI.id) {
            (customEndpointInput ?: stateSnapshot.customOpenAiEndpoint).orEmpty().trim().ifBlank { null }
        } else {
            null
        }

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
                val fingerprint = ProviderConnectionState.fingerprint(effectiveKey, effectiveEndpoint)
                lastValidationByProvider[normalizedId] = result
                validatedFingerprintByProvider[normalizedId] = fingerprint
                if (result.availableModels.isNotEmpty()) {
                    availableModelsByProvider[normalizedId] = result.availableModels
                    settingsRepository.updateDiscoveredModelsForProvider(normalizedId, result.availableModels)
                }

                validatingProviderIds.remove(normalizedId)
                syncConnectionStates()

                val retryHint = if (!result.isValid && result.isRetryable) {
                    " (error temporal; puedes reintentar)"
                } else {
                    ""
                }
                val safeMessage = ProviderErrorClassifier.sanitizeErrorMessage(
                    "${result.provider.displayName}: ${result.status.displayLabel} — ${result.message}$retryHint",
                    effectiveKey
                )
                _uiState.update {
                    if (result.isValid) {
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
                val provider = providerClientRegistry.resolveProvider(normalizedId) ?: ModelProvider.CUSTOM_OPENAI
                val classified = ProviderErrorClassifier.classifyException(provider, t, effectiveKey, testModelId)
                lastValidationByProvider[normalizedId] = classified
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

            // Invalidate previous connection check whenever credential changes or is deleted
            lastValidationByProvider.remove(normalizedId)
            validatedFingerprintByProvider.remove(normalizedId)
            if (trimmed.isBlank()) {
                availableModelsByProvider.remove(normalizedId)
                settingsRepository.updateDiscoveredModelsForProvider(normalizedId, emptyList())
            }

            _uiState.update { state ->
                val updatedKeys = state.providerApiKeys.toMutableMap()
                if (trimmed.isBlank()) {
                    updatedKeys.remove(normalizedId)
                } else {
                    updatedKeys[normalizedId] = trimmed
                }
                val providerName = providerClientRegistry.resolveProvider(normalizedId)?.displayName ?: normalizedId
                state.copy(
                    apiKey = if (normalizedId == ModelProvider.GEMINI.id) trimmed.ifBlank { null } else state.apiKey,
                    providerApiKeys = updatedKeys,
                    statusMessage = if (trimmed.isNotBlank()) {
                        "Clave de $providerName guardada de forma cifrada. Pulsa Verificar para comprobar la conexión."
                    } else {
                        "Clave de $providerName eliminada."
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
        val trimmed = endpoint.trim().trimEnd('/')
        viewModelScope.launch {
            settingsRepository.updateCustomOpenAiEndpoint(trimmed)
            lastValidationByProvider.remove(ModelProvider.CUSTOM_OPENAI.id)
            validatedFingerprintByProvider.remove(ModelProvider.CUSTOM_OPENAI.id)
            if (trimmed.isBlank()) {
                availableModelsByProvider.remove(ModelProvider.CUSTOM_OPENAI.id)
                settingsRepository.updateDiscoveredModelsForProvider(ModelProvider.CUSTOM_OPENAI.id, emptyList())
            }
            _uiState.update {
                it.copy(
                    customOpenAiEndpoint = trimmed.ifBlank { null },
                    statusMessage = if (trimmed.isNotBlank()) {
                        "Dirección del servidor personalizada guardada."
                    } else {
                        "Dirección del servidor personalizada eliminada."
                    },
                    errorMessage = null
                )
            }
            syncConnectionStates()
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
            _uiState.update {
                it.copy(
                    selectedGeminiModel = resolved.id,
                    statusMessage = "Modelo seleccionado: ${resolved.name}",
                    errorMessage = null
                )
            }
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

    private fun syncConnectionStates() {
        _uiState.update { state ->
            val keys = state.effectiveProviderKeys()
            val states = ModelProvider.entries.associate { provider ->
                val id = provider.id
                val key = keys[id].orEmpty()
                val endpoint = if (provider == ModelProvider.CUSTOM_OPENAI) state.customOpenAiEndpoint else null
                val isConfigured = if (provider == ModelProvider.CUSTOM_OPENAI) {
                    !endpoint.isNullOrBlank()
                } else {
                    key.isNotBlank()
                }
                val currentFingerprint = ProviderConnectionState.fingerprint(key, endpoint)
                val cachedValidation = lastValidationByProvider[id]
                val cachedFingerprint = validatedFingerprintByProvider[id]

                // If the saved key/endpoint changed after a previous VALID check, clear stale VALID state
                val effectiveValidation = when {
                    cachedValidation == null -> null
                    !isConfigured && cachedValidation.isValid -> null
                    cachedValidation.isValid && isConfigured && cachedFingerprint != null && cachedFingerprint != currentFingerprint -> null
                    else -> cachedValidation
                }
                if (effectiveValidation == null && cachedValidation != null) {
                    lastValidationByProvider.remove(id)
                    validatedFingerprintByProvider.remove(id)
                }

                id to ProviderConnectionState(
                    provider = provider,
                    isConfigured = isConfigured,
                    isValidating = id in validatingProviderIds,
                    lastValidation = effectiveValidation,
                    availableModels = availableModelsByProvider[id].orEmpty(),
                    lastValidatedFingerprint = validatedFingerprintByProvider[id]
                )
            }
            state.copy(
                isValidatingApiKey = validatingProviderIds.isNotEmpty(),
                providerConnectionStates = states,
                providerAvailableModels = availableModelsByProvider.toMap()
            )
        }
    }
}
