package com.example.jarvisai.presentation.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.jarvisai.domain.model.Agent
import com.example.jarvisai.presentation.chat.components.ModelSelectionBottomSheet
import com.example.jarvisai.presentation.components.JarvisInfoBanner
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisTopAppBar
import com.example.jarvisai.presentation.models.ModelsViewModel
import com.example.jarvisai.presentation.settings.components.AgentSelectorSection
import com.example.jarvisai.presentation.settings.components.BackupSettingsSection
import com.example.jarvisai.presentation.settings.components.GenerationParamsSection
import com.example.jarvisai.presentation.settings.components.MemoryDocsSection
import com.example.jarvisai.presentation.settings.components.ProactivitySettingsSection
import com.example.jarvisai.presentation.settings.components.ProviderApiKeySection
import com.example.jarvisai.presentation.settings.components.SettingsCategory
import com.example.jarvisai.presentation.settings.components.SettingsCategoryTabs
import com.example.jarvisai.presentation.settings.components.SettingsHeader
import com.example.jarvisai.presentation.settings.components.SettingsSectionCard
import com.example.jarvisai.presentation.settings.components.UserProfileSection
import com.example.jarvisai.presentation.settings.components.VoiceSettingsSection
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurface
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: ModelsViewModel,
    onBackClick: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToDeviceControl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var isModelSheetOpen by remember { mutableStateOf(false) }

    var isApiKeysExpanded by remember { mutableStateOf(true) }
    var isUserProfileExpanded by remember { mutableStateOf(false) }
    var isAgentExpanded by remember { mutableStateOf(false) }
    var isGenParamsExpanded by remember { mutableStateOf(false) }
    var isVoiceExpanded by remember { mutableStateOf(false) }
    var isProactivityExpanded by remember { mutableStateOf(false) }
    var isDeviceControlExpanded by remember { mutableStateOf(false) }
    var isMemoryExpanded by remember { mutableStateOf(false) }
    var isBackupExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isHotwordActive by viewModel.isHotwordEnabled.collectAsState()
    val isMorningBriefingActive by viewModel.isMorningBriefingEnabled.collectAsState()

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.restoreBackup(uri) {}
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.toggleHotword(true)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisBackground),
        containerColor = JarvisBackground,
        topBar = {
            JarvisTopAppBar(
                title = "Ajustes",
                subtitle = "Proveedores, personalización y sistema",
                onBackClick = onBackClick,
                backButtonTestTag = "settings_back_button"
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = JarvisSpacing.maxContentWidth),
                contentPadding = PaddingValues(
                    start = JarvisSpacing.screenHorizontal,
                    end = JarvisSpacing.screenHorizontal,
                    top = JarvisSpacing.screenVertical,
                    bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(JarvisSpacing.section)
            ) {
                item { SettingsHeader(uiState = uiState) }

                item {
                    SettingsCategoryTabs(
                        selectedCategory = selectedCategory,
                        onSelectCategory = { category ->
                            selectedCategory = category
                            scope.launch { listState.animateScrollToItem(0) }
                        }
                    )
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.MODELS_API) {
                    item {
                        val configuredCount = uiState.configuredProvidersCount
                        val connectedCount = uiState.connectedProvidersCount

                        val sectionBadgeText = when {
                            connectedCount > 0 -> "$connectedCount conect."
                            configuredCount > 0 -> "$configuredCount config."
                            else -> "Sin clave"
                        }
                        val sectionBadgeColor = when {
                            connectedCount > 0 -> JarvisAccentGreen
                            configuredCount > 0 -> JarvisAccentGold
                            else -> JarvisTextTertiary
                        }

                        SettingsSectionCard(
                            title = "Proveedores de IA",
                            subtitle = "Gemini, OpenAI, Claude, NVIDIA, Groq, DeepSeek, OpenRouter y propio",
                            icon = Icons.Default.Key,
                            badgeText = sectionBadgeText,
                            badgeColor = sectionBadgeColor,
                            isExpanded = isApiKeysExpanded || selectedCategory == SettingsCategory.MODELS_API,
                            onToggleExpand = { isApiKeysExpanded = !isApiKeysExpanded }
                        ) {
                            ProviderApiKeySection(
                                uiState = uiState,
                                onSaveGeminiKey = { key -> viewModel.updateApiKey(key) },
                                onSaveProviderKey = { provider, key -> viewModel.updateProviderApiKey(provider, key) },
                                onDeleteProviderKey = { provider -> viewModel.deleteProviderApiKey(provider) },
                                onSaveCustomEndpoint = { endpoint -> viewModel.updateCustomOpenAiEndpoint(endpoint) },
                                onSelectModel = { modelId -> viewModel.updateSelectedGeminiModel(modelId) },
                                onVerifyKey = { provider, key, customEndpoint ->
                                    viewModel.verifyProviderConnection(
                                        providerId = provider,
                                        apiKeyInput = key,
                                        customEndpointInput = customEndpoint
                                    )
                                },
                                onClearValidation = { provider -> viewModel.clearProviderValidation(provider) },
                                onToggleFallback = { enabled -> viewModel.setFallbackEnabled(enabled) },
                                onToggleFallbackProvider = { provId, enabled -> viewModel.toggleFallbackProvider(provId, enabled) },
                                onMoveFallbackProvider = { provId, dir -> viewModel.moveFallbackProvider(provId, dir) },
                                onOpenModelSelector = { isModelSheetOpen = true }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.USER_PROFILE) {
                    item {
                        SettingsSectionCard(
                            title = "Perfil de usuario",
                            subtitle = "Nombre, trato preferido y contexto personal",
                            icon = Icons.Default.Person,
                            badgeText = if (uiState.userProfile.isConfigured) uiState.userProfile.effectiveDisplayName else null,
                            badgeColor = JarvisAccentGreen,
                            isExpanded = isUserProfileExpanded || selectedCategory == SettingsCategory.USER_PROFILE,
                            onToggleExpand = { isUserProfileExpanded = !isUserProfileExpanded }
                        ) {
                            UserProfileSection(
                                userProfile = uiState.userProfile,
                                onSaveProfile = { newProfile -> viewModel.updateUserProfile(newProfile) }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.AGENTS) {
                    item {
                        val currentAgent = Agent.findById(uiState.selectedAgentId)
                        SettingsSectionCard(
                            title = "Personalidad",
                            subtitle = "Rol y estilo de conversación del asistente",
                            icon = Icons.Default.SmartToy,
                            badgeText = currentAgent.name,
                            badgeColor = JarvisPrimary,
                            isExpanded = isAgentExpanded || selectedCategory == SettingsCategory.AGENTS,
                            onToggleExpand = { isAgentExpanded = !isAgentExpanded }
                        ) {
                            AgentSelectorSection(
                                selectedAgentId = uiState.selectedAgentId,
                                onSelectAgent = { agentId -> viewModel.setSelectedAgent(agentId) }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.PARAMETERS) {
                    item {
                        SettingsSectionCard(
                            title = "Parámetros de respuesta",
                            subtitle = "Creatividad, muestreo e instrucciones personalizadas",
                            icon = Icons.Default.Tune,
                            badgeText = if (uiState.settings.hasCustomSystemPrompt) "Personalizada" else null,
                            badgeColor = JarvisAccentGreen,
                            isExpanded = isGenParamsExpanded || selectedCategory == SettingsCategory.PARAMETERS,
                            onToggleExpand = { isGenParamsExpanded = !isGenParamsExpanded }
                        ) {
                            GenerationParamsSection(
                                settings = uiState.settings,
                                onUpdateTemperature = { viewModel.updateTemperature(it) },
                                onUpdateTopP = { viewModel.updateTopP(it) },
                                onUpdateTopK = { viewModel.updateTopK(it) },
                                onUpdateSystemPrompt = { viewModel.updateSystemPrompt(it) },
                                onResetSystemPrompt = { viewModel.resetSystemPrompt() },
                                onResetDefaults = { viewModel.resetGenerationParameters() }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.VOICE) {
                    item {
                        SettingsSectionCard(
                            title = "Voz y lectura",
                            subtitle = "Síntesis de voz, velocidad y tono",
                            icon = Icons.Default.RecordVoiceOver,
                            badgeText = if (uiState.settings.autoTts) "Automática" else "Manual",
                            badgeColor = if (uiState.settings.autoTts) JarvisAccentGreen else JarvisTextTertiary,
                            isExpanded = isVoiceExpanded || selectedCategory == SettingsCategory.VOICE,
                            onToggleExpand = { isVoiceExpanded = !isVoiceExpanded }
                        ) {
                            VoiceSettingsSection(
                                settings = uiState.settings,
                                onUpdateAutoTts = { viewModel.updateAutoTts(it) },
                                onUpdateVoiceName = { viewModel.updateAndroidVoiceName(it) },
                                onUpdateSpeed = { viewModel.updateTtsSpeed(it) },
                                onUpdatePitch = { viewModel.updateTtsPitch(it) },
                                onTestVoice = { viewModel.testVoice() }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.VOICE) {
                    item {
                        SettingsSectionCard(
                            title = "Escucha activa y avisos",
                            subtitle = "Activación por voz 'Oye Jarvis' y resumen diario",
                            icon = Icons.Default.Hearing,
                            badgeText = if (isHotwordActive) "Activa" else null,
                            badgeColor = JarvisAccentGreen,
                            isExpanded = isProactivityExpanded,
                            onToggleExpand = { isProactivityExpanded = !isProactivityExpanded }
                        ) {
                            ProactivitySettingsSection(
                                isHotwordActive = isHotwordActive,
                                hotwordSensitivity = uiState.hotwordSensitivity,
                                hotwordAutoLaunchApp = uiState.hotwordAutoLaunchApp,
                                isMorningBriefingActive = isMorningBriefingActive,
                                onToggleHotword = { enable ->
                                    if (enable) {
                                        if (ContextCompat.checkSelfPermission(
                                                context,
                                                android.Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                        ) {
                                            viewModel.toggleHotword(true)
                                        } else {
                                            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                        }
                                    } else {
                                        viewModel.toggleHotword(false)
                                    }
                                },
                                onSetSensitivity = { viewModel.setHotwordSensitivity(it) },
                                onSetAutoLaunchApp = { viewModel.setHotwordAutoLaunchApp(it) },
                                onToggleMorningBriefing = { viewModel.toggleMorningBriefing(it) }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.DEVICE_CONTROL) {
                    item {
                        SettingsSectionCard(
                            title = "Control del dispositivo",
                            subtitle = "Permisos de accesibilidad, notificaciones y hardware",
                            icon = Icons.Default.Smartphone,
                            isExpanded = isDeviceControlExpanded || selectedCategory == SettingsCategory.DEVICE_CONTROL,
                            onToggleExpand = { isDeviceControlExpanded = !isDeviceControlExpanded }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)) {
                                Text(
                                    text = "Administra los permisos que permiten ajustar el volumen, encender la linterna o interactuar con la pantalla cuando se lo pidas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisTextSecondary
                                )
                                JarvisPrimaryButton(
                                    text = "Abrir centro de control",
                                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                                    onClick = onNavigateToDeviceControl,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.DATA) {
                    item {
                        SettingsSectionCard(
                            title = "Memoria y documentos",
                            subtitle = "Notas persistentes y archivos de consulta",
                            icon = Icons.Default.Description,
                            isExpanded = isMemoryExpanded || selectedCategory == SettingsCategory.DATA,
                            onToggleExpand = { isMemoryExpanded = !isMemoryExpanded }
                        ) {
                            MemoryDocsSection(
                                onNavigateToMemory = onNavigateToMemory,
                                onNavigateToDocuments = onNavigateToDocuments
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.DATA) {
                    item {
                        SettingsSectionCard(
                            title = "Copia de seguridad",
                            subtitle = "Exporta o restaura chats, documentos y recuerdos",
                            icon = Icons.Default.Backup,
                            isExpanded = isBackupExpanded,
                            onToggleExpand = { isBackupExpanded = !isBackupExpanded }
                        ) {
                            BackupSettingsSection(
                                onExportClick = {
                                    viewModel.exportBackup { res ->
                                        if (res != null) {
                                            try {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    res.file
                                                )
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/octet-stream"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(Intent.EXTRA_SUBJECT, "Copia de Seguridad Jarvis AI")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Guardar o compartir copia"))
                                            } catch (_: Exception) {}
                                        }
                                    }
                                },
                                onRestoreClick = {
                                    backupRestoreLauncher.launch(
                                        arrayOf("application/octet-stream", "application/json", "*/*")
                                    )
                                }
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(JarvisRadii.md),
                            color = JarvisSurface.copy(alpha = 0.7f),
                            border = BorderStroke(JarvisSizes.borderThin, JarvisBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = JarvisSpacing.lg, vertical = JarvisSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = JarvisTextTertiary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Apariencia",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = JarvisTextPrimary
                                    )
                                    Text(
                                        text = "Jarvis Oscuro · Obsidiana y cian eléctrico",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = JarvisTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(JarvisSpacing.sm)) }
            }

            AnimatedVisibility(
                visible = uiState.statusMessage != null || uiState.errorMessage != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = JarvisSpacing.maxContentWidth)
                    .padding(JarvisSpacing.lg)
            ) {
                val isError = uiState.errorMessage != null
                JarvisInfoBanner(
                    message = uiState.errorMessage ?: uiState.statusMessage.orEmpty(),
                    accentColor = if (isError) JarvisAccentRed else JarvisAccentGreen,
                    icon = if (isError) Icons.Default.ErrorOutline else null,
                    onDismiss = { viewModel.dismissMessage() }
                )
            }
        }
    }

    ModelSelectionBottomSheet(
        isOpen = isModelSheetOpen,
        onDismiss = { isModelSheetOpen = false },
        selectedModelId = uiState.selectedGeminiModel,
        onModelSelected = { modelId -> viewModel.updateSelectedGeminiModel(modelId) },
        isProviderReady = { provider -> uiState.isProviderConfigured(provider.id) },
        onConfigureKeysClick = {
            selectedCategory = SettingsCategory.MODELS_API
            isApiKeysExpanded = true
        },
        discoveredModelsByProvider = uiState.discoveredModelsByProvider
    )
}
