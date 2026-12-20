package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelCacheStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ModelRegistry
import com.example.jarvisai.domain.model.ProviderConfigStage
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.domain.model.ValidationStatus
import com.example.jarvisai.presentation.models.ModelsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGold
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBackground
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisPrimaryLight
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary

data class ProviderMeta(
    val id: String,
    val name: String,
    val tabLabel: String,
    val badge: String,
    val placeholder: String,
    val hint: String,
    val brandColor: Color
)

const val SHOW_ADVANCED_PROVIDERS = true

val ALL_PROVIDERS_META = listOf(
    ProviderMeta(
        id = "gemini",
        name = "Google Gemini",
        tabLabel = "Gemini",
        badge = "GOOGLE",
        placeholder = "AIzaSy...",
        hint = "Respuestas rápidas, análisis multimodal de imágenes y asistencia general.",
        brandColor = Color(0xFF4285F4)
    ),
    ProviderMeta(
        id = "openai",
        name = "OpenAI",
        tabLabel = "OpenAI",
        badge = "OPENAI",
        placeholder = "sk-proj-...",
        hint = "Modelos GPT-4o para redacción, análisis de imágenes y conversación avanzada.",
        brandColor = Color(0xFF10A37F)
    ),
    ProviderMeta(
        id = "anthropic",
        name = "Anthropic Claude",
        tabLabel = "Claude",
        badge = "CLAUDE",
        placeholder = "sk-ant-api...",
        hint = "Redacción cuidada, visión multimodal y razonamiento en tareas complejas.",
        brandColor = Color(0xFFD97706)
    ),
    ProviderMeta(
        id = "groq",
        name = "Groq",
        tabLabel = "Groq",
        badge = "GROQ",
        placeholder = "gsk_...",
        hint = "Generación ultrarrápida de texto para comandos y conversaciones ágiles.",
        brandColor = Color(0xFFF55036)
    ),
    ProviderMeta(
        id = "openrouter",
        name = "OpenRouter",
        tabLabel = "OpenRouter",
        badge = "ROUTER",
        placeholder = "sk-or-v1-...",
        hint = "Acceso unificado a múltiples proveedores y modelos desde una sola clave.",
        brandColor = Color(0xFF651FFF)
    ),
    ProviderMeta(
        id = "deepseek",
        name = "DeepSeek",
        tabLabel = "DeepSeek",
        badge = "DEEPSEEK",
        placeholder = "sk-...",
        hint = "Especializado en lógica, programación y razonamiento profundo.",
        brandColor = Color(0xFF0070F3)
    ),
    ProviderMeta(
        id = "nvidia",
        name = "NVIDIA NIM",
        tabLabel = "NVIDIA",
        badge = "NVIDIA",
        placeholder = "nvapi-...",
        hint = "Modelos Nemotron Super, Lightning y visión acelerados en NVIDIA NIM.",
        brandColor = Color(0xFF76B900)
    ),
    ProviderMeta(
        id = "custom",
        name = "Servidor Personalizado",
        tabLabel = "Propio",
        badge = "OPENAI API",
        placeholder = "Clave Bearer opcional",
        hint = "Conecta con tu propio servidor compatible con OpenAI (Ollama, LM Studio, vLLM).",
        brandColor = Color(0xFF00B0FF)
    )
)

val PROVIDERS_META = if (SHOW_ADVANCED_PROVIDERS) {
    ALL_PROVIDERS_META
} else {
    ALL_PROVIDERS_META.filter { it.id in listOf("gemini", "nvidia", "groq", "custom") }
}

@OptIn(ExperimentalLayoutApi::class)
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
    onRefreshModels: (providerId: String) -> Unit = {},
    onToggleFallback: (Boolean) -> Unit = {},
    onToggleFallbackProvider: (String, Boolean) -> Unit = { _, _ -> },
    onMoveFallbackProvider: (String, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedProviderId by remember { mutableStateOf("gemini") }
    val currentProvider = PROVIDERS_META.firstOrNull { it.id == selectedProviderId } ?: PROVIDERS_META[0]

    val mergedKeys = remember(uiState.apiKey, uiState.providerApiKeys) {
        uiState.effectiveProviderKeys()
    }
    val currentSavedKey = mergedKeys[selectedProviderId].orEmpty()
    val currentSavedEndpoint = uiState.customOpenAiEndpoint.orEmpty()
    val connectionState = uiState.providerConnectionStates[selectedProviderId]

    var keyInput by remember(selectedProviderId, currentSavedKey) { mutableStateOf(currentSavedKey) }
    var endpointInput by remember(selectedProviderId, currentSavedEndpoint) { mutableStateOf(currentSavedEndpoint) }
    var isPasswordVisible by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Overview strip: Configured vs Connected across all 8 providers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PROVEEDORES DE IA (8)",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusSummaryPill(
                    text = "${uiState.configuredProvidersCount} CONFIG",
                    color = if (uiState.configuredProvidersCount > 0) JarvisAccentGold else JarvisTextSecondary
                )
                StatusSummaryPill(
                    text = "${uiState.connectedProvidersCount} CONECT",
                    color = if (uiState.connectedProvidersCount > 0) JarvisAccentGreen else JarvisTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Horizontal Provider Tabs for all 8 providers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PROVIDERS_META.forEach { provider ->
                val isSelected = selectedProviderId == provider.id
                val provState = uiState.providerConnectionStates[provider.id]
                val dotColor = when (provState?.stage) {
                    ProviderConfigStage.CONNECTED -> JarvisAccentGreen
                    ProviderConfigStage.VALIDATING -> JarvisAccentCyan
                    ProviderConfigStage.REQUIRES_REENTRY -> JarvisAccentRed
                    ProviderConfigStage.ERROR -> JarvisAccentRed
                    ProviderConfigStage.CONFIGURED_UNVERIFIED -> JarvisAccentGold
                    else -> JarvisBorder
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedProviderId = provider.id
                        }
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            brush = if (isSelected) {
                                Brush.horizontalGradient(listOf(JarvisPrimary, provider.brandColor))
                            } else {
                                Brush.horizontalGradient(listOf(JarvisBorder, JarvisBorder))
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("provider_tab_${provider.id}"),
                    color = if (isSelected) JarvisSurfaceElevated else JarvisSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )

                        Text(
                            text = provider.tabLabel,
                            color = if (isSelected) JarvisPrimary else JarvisTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Provider Details Banner with distinct Configured vs Connected badge
        val (badgeLabel, badgeColor) = resolveBadgeAppearance(
            connectionState = connectionState,
            hasSavedKey = currentSavedKey.isNotBlank(),
            hasCustomEndpoint = currentSavedEndpoint.isNotBlank(),
            isCustomProvider = selectedProviderId == "custom"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(JarvisSurfaceElevated)
                .border(1.dp, JarvisBorder, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currentProvider.name.uppercase(),
                        color = currentProvider.brandColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        color = badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("provider_status_badge_${currentProvider.id}")
                    ) {
                        Text(
                            text = badgeLabel,
                            color = badgeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = currentProvider.hint,
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                if (connectionState != null) {
                    val lastValidatedText = connectionState.lastValidatedAtMillis?.takeIf { it > 0L }?.let { millis ->
                        runCatching {
                            SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(millis))
                        }.getOrNull()
                    }
                    val cacheLabel = connectionState.cacheStatus.displayLabel
                    val cacheColor = when (connectionState.cacheStatus) {
                        ModelCacheStatus.FRESH -> JarvisAccentCyan
                        ModelCacheStatus.STALE -> JarvisAccentGold
                        ModelCacheStatus.INVALIDATED -> JarvisAccentOrange
                        ModelCacheStatus.EMPTY -> JarvisTextSecondary
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusSummaryPill(
                            text = "DISP: ${connectionState.availabilityState.displayLabel.uppercase()}",
                            color = when {
                                connectionState.requiresKeyReentry -> JarvisAccentRed
                                connectionState.isConnected -> JarvisAccentGreen
                                connectionState.isConfigured -> JarvisAccentGold
                                else -> JarvisTextSecondary
                            }
                        )
                        StatusSummaryPill(
                            text = "CACHÉ: ${cacheLabel.uppercase()}",
                            color = cacheColor
                        )
                        if (lastValidatedText != null) {
                            StatusSummaryPill(
                                text = "VALIDADO: $lastValidatedText",
                                color = JarvisTextSecondary
                            )
                        }
                    }
                    if (!connectionState.selectedModelId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Último modelo en proveedor: ${connectionState.selectedModelId}",
                            color = JarvisTextSecondary,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val providerDecryptError = uiState.decryptionErrorProviders[currentProvider.id]
            ?: connectionState?.decryptionErrorMessage
        if (uiState.keyDecryptionError || providerDecryptError != null) {
            val alertText = providerDecryptError ?: if (uiState.decryptionErrorProviders.isNotEmpty()) {
                uiState.decryptionErrorProviders.values.joinToString("\n")
            } else {
                "Tu clave no se pudo recuperar, ingrésala de nuevo"
            }
            Surface(
                color = JarvisAccentRed.copy(alpha = 0.15f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, JarvisAccentRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("key_decryption_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error de descifrado",
                        tint = JarvisAccentRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = alertText,
                        color = JarvisAccentRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Custom OpenAI Server URL field
        if (selectedProviderId == "custom") {
            Text(
                text = "URL BASE DEL SERVIDOR (OPENAI COMPATIBLE)",
                color = JarvisTextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = endpointInput,
                onValueChange = {
                    endpointInput = it
                    onClearValidation("custom")
                },
                placeholder = {
                    Text(
                        text = "https://tu-servidor.com/v1 o http://localhost:11434/v1",
                        color = JarvisTextSecondary.copy(alpha = 0.45f),
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = "URL del servidor",
                        tint = currentProvider.brandColor,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (endpointInput.isNotEmpty()) {
                        IconButton(onClick = {
                            endpointInput = ""
                            onSaveCustomEndpoint("")
                        }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Limpiar URL",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = currentProvider.brandColor,
                    unfocusedBorderColor = JarvisBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedContainerColor = JarvisSurfaceVariant,
                    unfocusedContainerColor = JarvisSurfaceVariant
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_endpoint_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
        }

        // API Key Input Field
        OutlinedTextField(
            value = keyInput,
            onValueChange = {
                keyInput = it
                onClearValidation(currentProvider.id)
            },
            placeholder = {
                Text(
                    text = currentProvider.placeholder,
                    color = JarvisTextSecondary.copy(alpha = 0.4f),
                    fontSize = 12.sp
                )
            },
            singleLine = true,
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (keyInput.isNotEmpty()) {
                        IconButton(onClick = {
                            keyInput = ""
                            onClearValidation(currentProvider.id)
                        }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Limpiar campo de clave",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (isPasswordVisible) "Ocultar clave" else "Mostrar clave",
                            tint = JarvisPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = JarvisPrimary,
                unfocusedBorderColor = JarvisBorder,
                focusedTextColor = JarvisTextPrimary,
                unfocusedTextColor = JarvisTextPrimary,
                focusedContainerColor = JarvisSurfaceVariant,
                unfocusedContainerColor = JarvisSurfaceVariant
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("api_key_input_${currentProvider.id}")
        )

        // Real Validation Result Card
        val isValidating = connectionState?.isValidating == true
        val lastValidation = connectionState?.lastValidation

        AnimatedVisibility(
            visible = isValidating || lastValidation != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (isValidating) {
                Surface(
                    color = JarvisAccentCyan.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, JarvisAccentCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("validation_loading_${currentProvider.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = JarvisAccentCyan
                        )
                        Text(
                            text = "Verificando conexión real con ${currentProvider.name}...",
                            color = JarvisAccentCyan,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            } else if (lastValidation != null) {
                val (statusIcon, statusColor) = resolveStatusVisuals(lastValidation.status)
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("validation_result_${currentProvider.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = lastValidation.status.displayLabel,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = lastValidation.status.displayLabel,
                                    color = statusColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (lastValidation.httpCode != null) {
                                Text(
                                    text = "HTTP ${lastValidation.httpCode}",
                                    color = statusColor.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Text(
                            text = lastValidation.message,
                            color = JarvisTextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )

                        if (lastValidation.availableModels.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                lastValidation.availableModels.take(4).forEach { modelName ->
                                    Surface(
                                        color = JarvisSurfaceVariant,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(0.5.dp, JarvisBorder)
                                    ) {
                                        Text(
                                            text = modelName,
                                            color = JarvisTextSecondary,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (lastValidation.availableModels.size > 4) {
                                    Text(
                                        text = "+${lastValidation.availableModels.size - 4} más",
                                        color = JarvisAccentCyan,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Buttons Row: VERIFICAR + GUARDAR/MODIFICAR + ELIMINAR
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    onVerifyKey(
                        currentProvider.id,
                        keyInput,
                        if (selectedProviderId == "custom") endpointInput else null
                    )
                },
                enabled = !isValidating,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, JarvisBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisPrimary),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("verify_key_button_${currentProvider.id}")
            ) {
                if (isValidating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = JarvisPrimary
                    )
                } else {
                    Text(
                        text = "VERIFICAR",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Button(
                onClick = {
                    val trimmedKey = keyInput.trim()
                    if (currentProvider.id == "custom") {
                        onSaveCustomEndpoint(endpointInput.trim())
                        onSaveProviderKey("custom", trimmedKey)
                    } else if (currentProvider.id == "gemini") {
                        onSaveGeminiKey(trimmedKey)
                    } else {
                        onSaveProviderKey(currentProvider.id, trimmedKey)
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisPrimary,
                    contentColor = JarvisBackground
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("save_key_button_${currentProvider.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        tint = JarvisBackground,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (currentSavedKey.isNotBlank()) "MODIFICAR" else "GUARDAR",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            val hasDeletableCredential = currentSavedKey.isNotBlank() ||
                (selectedProviderId == "custom" && currentSavedEndpoint.isNotBlank())
            if (hasDeletableCredential) {
                OutlinedButton(
                    onClick = {
                        keyInput = ""
                        onDeleteProviderKey(currentProvider.id)
                        if (selectedProviderId == "custom") {
                            endpointInput = ""
                            onSaveCustomEndpoint("")
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, JarvisAccentRed.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisAccentRed),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_key_button_${currentProvider.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar credencial de ${currentProvider.name}",
                        tint = JarvisAccentRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val isRefreshingModels = currentProvider.id in uiState.refreshingModelProviderIds
        if (connectionState?.isConfigured == true && !connectionState.requiresKeyReentry) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onRefreshModels(currentProvider.id) },
                enabled = !isRefreshingModels && !isValidating,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, JarvisAccentCyan.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisAccentCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("refresh_models_button_${currentProvider.id}")
            ) {
                if (isRefreshingModels) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = JarvisAccentCyan
                    )
                } else {
                    Text(
                        text = "ACTUALIZAR CATÁLOGO DE ${currentProvider.tabLabel.uppercase()}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Controlled Fallback Section
        ControlledFallbackSection(
            uiState = uiState,
            onToggleFallback = onToggleFallback,
            onToggleFallbackProvider = onToggleFallbackProvider,
            onMoveFallbackProvider = onMoveFallbackProvider
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Model Picker Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CATÁLOGO DE MODELOS IA",
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )

            Surface(
                color = JarvisSurfaceVariant,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "${ModelRegistry.ALL_MODELS.size} REGISTRADOS",
                    color = JarvisTextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Models List
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModelRegistry.ALL_MODELS.forEach { model ->
                val isSelected = uiState.selectedGeminiModel == model.id
                val provConn = uiState.providerConnectionStates[model.provider.id]
                val cacheStatus = provConn?.cacheStatus ?: ModelCacheStatus.EMPTY
                val isVerifiedOnAccount = cacheStatus == ModelCacheStatus.FRESH &&
                    provConn?.availableModels?.any { it.equals(model.id, ignoreCase = true) } == true
                val isCachedStale = cacheStatus == ModelCacheStatus.STALE &&
                    provConn?.cachedModels?.any { it.equals(model.id, ignoreCase = true) } == true
                ModelOptionCard(
                    model = model,
                    isSelected = isSelected,
                    isConnected = provConn?.isConnected == true,
                    isConfigured = provConn?.isConfigured == true,
                    isVerifiedOnAccount = isVerifiedOnAccount,
                    isCachedStale = isCachedStale,
                    onSelect = { onSelectModel(model.id) }
                )
            }
        }
    }
}

@Composable
private fun ControlledFallbackSection(
    uiState: ModelsUiState,
    onToggleFallback: (Boolean) -> Unit,
    onToggleFallbackProvider: (String, Boolean) -> Unit,
    onMoveFallbackProvider: (String, Int) -> Unit
) {
    val orderedProviderIds = remember(uiState.fallbackProviderOrder) {
        val enabled = uiState.fallbackProviderOrder
        val remaining = ModelProvider.entries.map { it.id }.filter { id ->
            enabled.none { it.equals(id, ignoreCase = true) }
        }
        enabled + remaining
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(JarvisSurfaceElevated)
            .border(1.dp, JarvisBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RESPALDO CONTROLADO (FALLBACK)",
                    color = JarvisAccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Solo actúa ante fallos, límites de tasa o incompatibilidad de imagen usando proveedores con clave configurada. Siempre informa el cambio.",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
            Switch(
                checked = uiState.fallbackEnabled,
                onCheckedChange = onToggleFallback,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = JarvisAccentCyan,
                    checkedTrackColor = JarvisAccentCyan.copy(alpha = 0.35f)
                ),
                modifier = Modifier.testTag("fallback_enabled_switch")
            )
        }

        if (uiState.fallbackEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                orderedProviderIds.forEach { provId ->
                    val provider = ModelProvider.entries.firstOrNull { it.id.equals(provId, ignoreCase = true) }
                        ?: return@forEach
                    val isEnabledInFallback = uiState.fallbackProviderOrder.any { it.equals(provId, ignoreCase = true) }
                    val isConfigured = uiState.isProviderConfigured(provider.id)
                    val isConnected = uiState.isProviderConnected(provider.id)
                    val idxInEnabled = uiState.fallbackProviderOrder.indexOfFirst { it.equals(provId, ignoreCase = true) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(JarvisSurfaceVariant)
                            .border(
                                0.75.dp,
                                if (isEnabledInFallback && isConfigured) JarvisAccentCyan.copy(alpha = 0.4f) else JarvisBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (idxInEnabled >= 0) "#${idxInEnabled + 1}" else "—",
                                color = if (idxInEnabled >= 0) JarvisAccentCyan else JarvisTextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = provider.displayName,
                                color = JarvisTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            StatusSummaryPill(
                                text = when {
                                    isConnected -> "CONECT"
                                    isConfigured -> "CONFIG"
                                    else -> "SIN CLAVE"
                                },
                                color = when {
                                    isConnected -> JarvisAccentGreen
                                    isConfigured -> JarvisAccentGold
                                    else -> JarvisAccentRed
                                }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isEnabledInFallback) {
                                IconButton(
                                    onClick = { onMoveFallbackProvider(provider.id, -1) },
                                    enabled = idxInEnabled > 0,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Subir prioridad de ${provider.displayName}",
                                        tint = if (idxInEnabled > 0) JarvisAccentCyan else JarvisBorder
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveFallbackProvider(provider.id, 1) },
                                    enabled = idxInEnabled in 0 until uiState.fallbackProviderOrder.lastIndex,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Bajar prioridad de ${provider.displayName}",
                                        tint = if (idxInEnabled in 0 until uiState.fallbackProviderOrder.lastIndex) JarvisAccentCyan else JarvisBorder
                                    )
                                }
                            }
                            Switch(
                                checked = isEnabledInFallback,
                                onCheckedChange = { checked -> onToggleFallbackProvider(provider.id, checked) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = JarvisPrimary,
                                    checkedTrackColor = JarvisPrimary.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusSummaryPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
        return "VERIFICANDO..." to JarvisAccentCyan
    }
    if (connectionState?.requiresKeyReentry == true) {
        return "REINGRESAR" to JarvisAccentRed
    }
    val validation = connectionState?.lastValidation
    if (validation != null) {
        return if (validation.isValid) {
            "CONECTADO" to JarvisAccentGreen
        } else {
            validation.status.displayLabel.uppercase() to resolveStatusVisuals(validation.status).second
        }
    }
    val configured = connectionState?.isConfigured ?: if (isCustomProvider) hasCustomEndpoint else hasSavedKey
    return if (configured) {
        "CONFIGURADO" to JarvisAccentGold
    } else {
        "SIN CLAVE" to JarvisAccentRed
    }
}

internal fun resolveStatusVisuals(status: ValidationStatus): Pair<ImageVector, Color> = when (status) {
    ValidationStatus.VALID -> Icons.Default.CheckCircle to JarvisAccentGreen
    ValidationStatus.INVALID_KEY -> Icons.Default.Error to JarvisAccentRed
    ValidationStatus.INSUFFICIENT_PERMISSIONS -> Icons.Default.Lock to JarvisAccentRed
    ValidationStatus.QUOTA_EXCEEDED -> Icons.Default.Warning to JarvisAccentOrange
    ValidationStatus.RATE_LIMITED -> Icons.Default.Speed to JarvisAccentGold
    ValidationStatus.MODEL_UNAVAILABLE -> Icons.Default.Warning to JarvisAccentOrange
    ValidationStatus.CONNECTION_ERROR -> Icons.Default.CloudOff to JarvisAccentRed
    ValidationStatus.UNKNOWN_ERROR -> Icons.Default.Error to JarvisAccentRed
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelOptionCard(
    model: CloudAiModel,
    isSelected: Boolean,
    isConnected: Boolean,
    isConfigured: Boolean,
    isVerifiedOnAccount: Boolean = false,
    isCachedStale: Boolean = false,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) JarvisPrimary else JarvisBorder
    val bgColor = if (isSelected) JarvisPrimary.copy(alpha = 0.12f) else JarvisSurfaceElevated

    val (availLabel, availColor) = when (model.availabilityStatus) {
        ModelAvailabilityStatus.ACTIVE -> model.availabilityStatus.displayLabel.uppercase() to JarvisAccentGreen
        ModelAvailabilityStatus.PREVIEW -> model.availabilityStatus.displayLabel.uppercase() to JarvisAccentCyan
        ModelAvailabilityStatus.DEPRECATED -> model.availabilityStatus.displayLabel.uppercase() to JarvisAccentOrange
        ModelAvailabilityStatus.DYNAMIC -> model.availabilityStatus.displayLabel.uppercase() to JarvisAccentCyan
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onSelect() }
            .padding(12.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = model.name,
                        color = if (isSelected) JarvisPrimary else JarvisTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Surface(
                        color = JarvisSurfaceVariant,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, JarvisBorder)
                    ) {
                        Text(
                            text = model.provider.displayName.split(" ").first(),
                            color = JarvisPrimaryLight,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusSummaryPill(text = availLabel, color = availColor)
                    if (isVerifiedOnAccount) {
                        StatusSummaryPill(text = "VERIFICADO", color = JarvisAccentCyan)
                    } else if (isCachedStale) {
                        StatusSummaryPill(text = "CACHÉ OBSOLETA", color = JarvisAccentGold)
                    } else if (isConnected) {
                        StatusSummaryPill(text = "CONECTADO", color = JarvisAccentGreen)
                    } else if (isConfigured) {
                        StatusSummaryPill(text = "CONFIG", color = JarvisAccentGold)
                    }

                    if (isSelected) {
                        Surface(
                            color = JarvisAccentGreen.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, JarvisAccentGreen)
                        ) {
                            Text(
                                text = "ACTIVO",
                                color = JarvisAccentGreen,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "ID: ${model.id}",
                color = JarvisTextSecondary.copy(alpha = 0.75f),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = model.description,
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusSummaryPill(text = formatTokens(model.defaultContextLength), color = JarvisTextSecondary)
                if (model.modalities.supportsText) StatusSummaryPill(text = "Texto", color = JarvisAccentCyan)
                if (model.modalities.supportsImages) StatusSummaryPill(text = "Imágenes", color = JarvisAccentGreen)
                if (model.modalities.supportsAudio) StatusSummaryPill(text = "Audio", color = JarvisPrimaryLight)
                if (model.modalities.supportsVideo) StatusSummaryPill(text = "Vídeo", color = JarvisAccentGold)
            }

            if (model.knownRestrictions.isNotEmpty() || model.replacementModelId != null) {
                Spacer(modifier = Modifier.height(5.dp))
                val note = buildString {
                    model.knownRestrictions.firstOrNull()?.let { append(it) }
                    model.replacementModelId?.let {
                        if (isNotEmpty()) append(" ")
                        append("Reemplazo sugerido: $it")
                    }
                }
                Text(
                    text = "⚠ $note",
                    color = if (model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED) JarvisAccentOrange else JarvisTextSecondary,
                    fontSize = 9.5.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

private fun formatTokens(tokens: Int): String {
    return when {
        tokens >= 1000000 -> "${tokens / 1000000}M tokens"
        tokens >= 1000 -> "${tokens / 1000}k tokens"
        else -> "$tokens tokens"
    }
}
