package com.example.jarvisai.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.presentation.components.JARVIS_PROVIDER_VISUALS
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisInfoBanner
import com.example.jarvisai.presentation.models.ModelsUiState
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

/**
 * Single unified section managing all 8 AI providers (including NVIDIA NIM).
 * Eliminates duplicated provider sections, clarifies connection vs configuration state,
 * and groups model selection cleanly by provider.
 */
@Composable
fun ProviderApiKeySection(
    uiState: ModelsUiState,
    onSaveGeminiKey: (String) -> Unit,
    onSaveProviderKey: (String, String) -> Unit,
    onDeleteProviderKey: (String) -> Unit,
    onSaveCustomEndpoint: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onVerifyKey: (providerId: String, apiKey: String, customEndpoint: String?) -> Unit,
    onClearValidation: (providerId: String) -> Unit = {},
    onToggleFallback: (Boolean) -> Unit = {},
    onToggleFallbackProvider: (String, Boolean) -> Unit = { _, _ -> },
    onMoveFallbackProvider: (String, Int) -> Unit = { _, _ -> },
    onOpenModelSelector: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeModel = remember(uiState.selectedGeminiModel, uiState.discoveredModelsByProvider) {
        CloudAiModel.findByIdOrNull(uiState.selectedGeminiModel, uiState.discoveredModelsByProvider)
    }
    var expandedProviderId by remember { mutableStateOf<String?>(null) }
    var isFallbackExpanded by remember { mutableStateOf(false) }

    val mergedKeys = remember(uiState.apiKey, uiState.providerApiKeys) {
        uiState.effectiveProviderKeys()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
    ) {
        if (uiState.keyDecryptionError) {
            JarvisInfoBanner(
                title = "Error de descifrado",
                message = "No se pudo recuperar tu clave almacenada. Vuelve a ingresarla para restablecer el acceso.",
                accentColor = JarvisAccentRed,
                icon = Icons.Default.ErrorOutline,
                modifier = Modifier.testTag("key_decryption_error_banner")
            )
        }

        if (onOpenModelSelector != null) {
            Surface(
                onClick = onOpenModelSelector,
                shape = RoundedCornerShape(JarvisRadii.sm),
                color = JarvisSurfaceElevated,
                border = BorderStroke(JarvisSizes.border, JarvisPrimary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = JarvisSizes.minTouchTarget)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                        modifier = Modifier.weight(1f)
                    ) {
                        JarvisIconBadge(
                            icon = Icons.Default.Tune,
                            tint = JarvisPrimary,
                            size = 32.dp,
                            iconSize = 16.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modelo seleccionado",
                                style = MaterialTheme.typography.labelMedium,
                                color = JarvisTextTertiary
                            )
                            Text(
                                text = activeModel?.let { "${it.name} · ${it.provider.displayName}" }
                                    ?: uiState.selectedGeminiModel,
                                style = MaterialTheme.typography.titleSmall,
                                color = JarvisTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Cambiar",
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisPrimary
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)) {
            JARVIS_PROVIDER_VISUALS.forEach { meta ->
                val isExpanded = expandedProviderId == meta.id
                val savedKey = mergedKeys[meta.id].orEmpty()
                val savedEndpoint = if (meta.provider == ModelProvider.CUSTOM_OPENAI) {
                    uiState.customOpenAiEndpoint.orEmpty()
                } else {
                    ""
                }
                val connectionState = uiState.providerConnectionStates[meta.id]
                val providerModels = remember(meta.provider, uiState.discoveredModelsByProvider) {
                    val catalog = ModelRegistry.ALL_MODELS.filter { it.provider == meta.provider }
                    val knownIds = catalog.map { it.id }.toSet()
                    val discovered = uiState.discoveredModelsByProvider[meta.provider]
                        .orEmpty()
                        .filter { it.isNotBlank() && it !in knownIds }
                        .distinct()
                        .mapNotNull { id -> CloudAiModel.findByIdOrNull(id, uiState.discoveredModelsByProvider) }
                    catalog + discovered
                }
                val selectedModelOnProvider = activeModel?.takeIf { it.provider == meta.provider }

                UnifiedProviderCard(
                    meta = meta,
                    savedKey = savedKey,
                    savedEndpoint = savedEndpoint,
                    connectionState = connectionState,
                    providerModels = providerModels,
                    selectedModelId = uiState.selectedGeminiModel,
                    selectedModelOnProvider = selectedModelOnProvider,
                    verifiedModelIds = uiState.providerAvailableModels[meta.id].orEmpty(),
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedProviderId = if (isExpanded) null else meta.id
                    },
                    onSaveKey = { key, endpoint ->
                        val trimmedKey = key.trim()
                        when (meta.provider) {
                            ModelProvider.CUSTOM_OPENAI -> {
                                onSaveCustomEndpoint(endpoint.trim())
                                onSaveProviderKey(meta.id, trimmedKey)
                            }
                            ModelProvider.GEMINI -> onSaveGeminiKey(trimmedKey)
                            else -> onSaveProviderKey(meta.id, trimmedKey)
                        }
                    },
                    onVerify = { key, endpoint ->
                        onVerifyKey(
                            meta.id,
                            key,
                            if (meta.provider == ModelProvider.CUSTOM_OPENAI) endpoint else null
                        )
                    },
                    onDelete = {
                        onDeleteProviderKey(meta.id)
                        if (meta.provider == ModelProvider.CUSTOM_OPENAI) {
                            onSaveCustomEndpoint("")
                        }
                    },
                    onClearValidation = { onClearValidation(meta.id) },
                    onSelectModel = onSelectModel
                )
            }
        }

        Spacer(modifier = Modifier.height(JarvisSpacing.xxs))

        ControlledFallbackCard(
            uiState = uiState,
            isExpanded = isFallbackExpanded,
            onToggleExpand = { isFallbackExpanded = !isFallbackExpanded },
            onToggleFallback = onToggleFallback,
            onToggleFallbackProvider = onToggleFallbackProvider,
            onMoveFallbackProvider = onMoveFallbackProvider
        )
    }
}

internal fun resolveBadgeAppearance(
    connectionState: ProviderConnectionState?,
    hasSavedKey: Boolean,
    hasCustomEndpoint: Boolean,
    isCustomProvider: Boolean
): Pair<String, Color> {
    if (connectionState?.isValidating == true) {
        return "Verificando" to JarvisAccentCyan
    }
    val validation = connectionState?.lastValidation
    if (validation != null) {
        return if (validation.isValid) {
            "Conectado" to JarvisAccentGreen
        } else {
            validation.status.displayLabel to resolveStatusVisuals(validation.status).second
        }
    }
    val configured = connectionState?.isConfigured ?: if (isCustomProvider) hasCustomEndpoint else hasSavedKey
    return if (configured) {
        "Sin verificar" to JarvisAccentGold
    } else {
        "Sin clave" to JarvisTextTertiary
    }
}

internal fun resolveStatusVisuals(status: ValidationStatus): Pair<ImageVector, Color> = when (status) {
    ValidationStatus.VALID -> Icons.Default.CheckCircle to JarvisAccentGreen
    ValidationStatus.INVALID_KEY -> Icons.Default.ErrorOutline to JarvisAccentRed
    ValidationStatus.INSUFFICIENT_PERMISSIONS -> Icons.Default.Lock to JarvisAccentRed
    ValidationStatus.QUOTA_EXCEEDED -> Icons.Default.WarningAmber to JarvisAccentOrange
    ValidationStatus.RATE_LIMITED -> Icons.Default.Speed to JarvisAccentGold
    ValidationStatus.MODEL_UNAVAILABLE -> Icons.Default.WarningAmber to JarvisAccentOrange
    ValidationStatus.CONNECTION_ERROR -> Icons.Default.CloudOff to JarvisAccentRed
    ValidationStatus.UNKNOWN_ERROR -> Icons.Default.ErrorOutline to JarvisAccentRed
}
