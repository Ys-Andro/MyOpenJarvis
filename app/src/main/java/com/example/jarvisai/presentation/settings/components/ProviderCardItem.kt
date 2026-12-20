package com.example.jarvisai.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvisai.domain.model.CloudAiModel
import com.example.jarvisai.domain.model.ModelAvailabilityStatus
import com.example.jarvisai.domain.model.ModelProvider
import com.example.jarvisai.domain.model.ProviderConnectionState
import com.example.jarvisai.presentation.components.JarvisIconBadge
import com.example.jarvisai.presentation.components.JarvisOutlinedButton
import com.example.jarvisai.presentation.components.JarvisPrimaryButton
import com.example.jarvisai.presentation.components.JarvisSectionLabel
import com.example.jarvisai.presentation.components.JarvisStatusPill
import com.example.jarvisai.presentation.components.JarvisSubtleDivider
import com.example.jarvisai.presentation.components.ProviderVisualMeta
import com.example.jarvisai.presentation.components.jarvisOutlinedFieldColors
import com.example.jarvisai.ui.theme.JarvisAccentCyan
import com.example.jarvisai.ui.theme.JarvisAccentGreen
import com.example.jarvisai.ui.theme.JarvisAccentOrange
import com.example.jarvisai.ui.theme.JarvisAccentRed
import com.example.jarvisai.ui.theme.JarvisBorder
import com.example.jarvisai.ui.theme.JarvisMonoFont
import com.example.jarvisai.ui.theme.JarvisMotion
import com.example.jarvisai.ui.theme.JarvisOnPrimary
import com.example.jarvisai.ui.theme.JarvisPrimary
import com.example.jarvisai.ui.theme.JarvisRadii
import com.example.jarvisai.ui.theme.JarvisSizes
import com.example.jarvisai.ui.theme.JarvisSpacing
import com.example.jarvisai.ui.theme.JarvisSurfaceElevated
import com.example.jarvisai.ui.theme.JarvisSurfaceVariant
import com.example.jarvisai.ui.theme.JarvisTextPrimary
import com.example.jarvisai.ui.theme.JarvisTextSecondary
import com.example.jarvisai.ui.theme.JarvisTextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnifiedProviderCard(
    meta: ProviderVisualMeta,
    savedKey: String,
    savedEndpoint: String,
    connectionState: ProviderConnectionState?,
    providerModels: List<CloudAiModel>,
    selectedModelId: String,
    selectedModelOnProvider: CloudAiModel?,
    verifiedModelIds: List<String>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSaveKey: (key: String, endpoint: String) -> Unit,
    onVerify: (key: String, endpoint: String) -> Unit,
    onDelete: () -> Unit,
    onClearValidation: () -> Unit,
    onSelectModel: (String) -> Unit
) {
    val isCustom = meta.provider == ModelProvider.CUSTOM_OPENAI
    val isConfigured = connectionState?.isConfigured ?: if (isCustom) savedEndpoint.isNotBlank() else savedKey.isNotBlank()
    val isValidating = connectionState?.isValidating == true
    val lastValidation = connectionState?.lastValidation

    val (connLabel, connColor) = resolveBadgeAppearance(
        connectionState = connectionState,
        hasSavedKey = savedKey.isNotBlank(),
        hasCustomEndpoint = savedEndpoint.isNotBlank(),
        isCustomProvider = isCustom
    )

    var keyInput by remember(meta.id, savedKey) { mutableStateOf(savedKey) }
    var endpointInput by remember(meta.id, savedEndpoint) { mutableStateOf(savedEndpoint) }
    var isPasswordVisible by remember(meta.id) { mutableStateOf(false) }

    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(JarvisMotion.standardMs),
        label = "provider_arrow_${meta.id}"
    )

    val borderColor = when {
        isExpanded -> meta.brandColor.copy(alpha = 0.6f)
        selectedModelOnProvider != null -> JarvisPrimary.copy(alpha = 0.4f)
        else -> JarvisBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_tab_${meta.id}"),
        shape = RoundedCornerShape(JarvisRadii.md),
        color = JarvisSurfaceElevated,
        border = BorderStroke(if (isExpanded) JarvisSizes.borderActive else JarvisSizes.border, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable { onToggleExpand() }
                    .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
            ) {
                JarvisIconBadge(
                    icon = meta.icon,
                    tint = meta.brandColor,
                    size = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = JarvisRadii.sm
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                    ) {
                        Text(
                            text = meta.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedModelOnProvider != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(JarvisPrimary)
                            )
                        }
                    }

                    val configText = if (isConfigured) "Configurada" else "Sin clave"
                    val modelText = selectedModelOnProvider?.let { "Activo: ${it.name}" }
                        ?: "${providerModels.size} modelo${if (providerModels.size == 1) "" else "s"}"
                    Text(
                        text = "$configText · $modelText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedModelOnProvider != null) JarvisPrimary else JarvisTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.xs)
                ) {
                    JarvisStatusPill(
                        text = connLabel,
                        color = connColor,
                        showDot = true,
                        modifier = Modifier.testTag("provider_status_badge_${meta.id}")
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Contraer ${meta.name}" else "Configurar ${meta.name}",
                        tint = if (isExpanded) meta.brandColor else JarvisTextTertiary,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(arrowRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(JarvisMotion.standardMs)) + fadeIn(tween(JarvisMotion.fastMs)),
                exit = shrinkVertically(tween(JarvisMotion.standardMs)) + fadeOut(tween(JarvisMotion.fastMs))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = JarvisSpacing.md,
                            end = JarvisSpacing.md,
                            bottom = JarvisSpacing.md
                        ),
                    verticalArrangement = Arrangement.spacedBy(JarvisSpacing.md)
                ) {
                    JarvisSubtleDivider()

                    Text(
                        text = meta.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextSecondary
                    )

                    if (isCustom) {
                        OutlinedTextField(
                            value = endpointInput,
                            onValueChange = {
                                endpointInput = it
                                onClearValidation()
                            },
                            label = { Text("URL base del servidor") },
                            placeholder = { Text("https://tu-servidor.com/v1") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = meta.brandColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (endpointInput.isNotEmpty()) {
                                    IconButton(onClick = {
                                        endpointInput = ""
                                        onClearValidation()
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
                            colors = jarvisOutlinedFieldColors(meta.brandColor),
                            shape = RoundedCornerShape(JarvisRadii.sm),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_endpoint_input")
                        )
                    }

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = {
                            keyInput = it
                            onClearValidation()
                        },
                        label = { Text(if (isCustom) "Clave API (opcional)" else "Clave API") },
                        placeholder = { Text(meta.keyPlaceholder) },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (keyInput.isNotEmpty()) {
                                    IconButton(onClick = {
                                        keyInput = ""
                                        onClearValidation()
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Limpiar clave",
                                            tint = JarvisTextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                    Icon(
                                        imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (isPasswordVisible) "Ocultar clave" else "Mostrar clave",
                                        tint = meta.brandColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = jarvisOutlinedFieldColors(meta.brandColor),
                        shape = RoundedCornerShape(JarvisRadii.sm),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input_${meta.id}")
                    )

                    ProviderValidationStatusBanner(
                        metaName = meta.name,
                        metaId = meta.id,
                        isValidating = isValidating,
                        lastValidation = lastValidation
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        JarvisOutlinedButton(
                            text = if (isValidating) "Verificando" else "Verificar",
                            onClick = { onVerify(keyInput, endpointInput) },
                            enabled = !isValidating,
                            accentColor = meta.brandColor,
                            borderColor = JarvisBorder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("verify_key_button_${meta.id}")
                        )

                        JarvisPrimaryButton(
                            text = if (isConfigured) "Actualizar" else "Guardar",
                            onClick = { onSaveKey(keyInput, endpointInput) },
                            icon = Icons.Default.Save,
                            containerColor = meta.brandColor,
                            contentColor = JarvisOnPrimary,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("save_key_button_${meta.id}")
                        )

                        if (savedKey.isNotBlank() || (isCustom && savedEndpoint.isNotBlank())) {
                            Surface(
                                onClick = {
                                    keyInput = ""
                                    if (isCustom) endpointInput = ""
                                    onDelete()
                                },
                                shape = RoundedCornerShape(JarvisRadii.sm),
                                color = JarvisAccentRed.copy(alpha = 0.1f),
                                border = BorderStroke(JarvisSizes.border, JarvisAccentRed.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .size(JarvisSizes.minTouchTarget)
                                    .testTag("delete_key_button_${meta.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar credencial de ${meta.name}",
                                        tint = JarvisAccentRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (providerModels.isNotEmpty()) {
                        JarvisSubtleDivider()
                        JarvisSectionLabel(
                            title = "Modelos de ${meta.shortName}",
                            trailing = {
                                Text(
                                    text = "${providerModels.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisTextTertiary
                                )
                            }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            providerModels.forEach { model ->
                                val isModelSelected = model.id == selectedModelId
                                val isDeprecated = model.availabilityStatus == ModelAvailabilityStatus.DEPRECATED
                                val isVerifiedOnAccount = verifiedModelIds.any { it.equals(model.id, ignoreCase = true) }

                                Surface(
                                    onClick = { onSelectModel(model.id) },
                                    shape = RoundedCornerShape(JarvisRadii.sm),
                                    color = if (isModelSelected) JarvisPrimary.copy(alpha = 0.12f) else JarvisSurfaceVariant.copy(alpha = 0.6f),
                                    border = BorderStroke(
                                        JarvisSizes.border,
                                        when {
                                            isModelSelected -> JarvisPrimary
                                            isDeprecated -> JarvisAccentOrange.copy(alpha = 0.45f)
                                            else -> JarvisBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (isConfigured || isModelSelected) 1f else 0.72f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = JarvisSizes.minTouchTarget)
                                            .padding(horizontal = JarvisSpacing.md, vertical = JarvisSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = model.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (isModelSelected) JarvisPrimary else JarvisTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isVerifiedOnAccount) {
                                                    JarvisStatusPill(text = "Verificado", color = JarvisAccentGreen)
                                                } else if (isDeprecated) {
                                                    JarvisStatusPill(text = "Obsoleto", color = JarvisAccentOrange)
                                                }
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                val caps = buildList {
                                                    if (model.modalities.supportsText) add("Texto")
                                                    if (model.modalities.supportsImages) add("Visión")
                                                    if (model.modalities.supportsAudio) add("Audio")
                                                    if (model.modalities.supportsVideo) add("Vídeo")
                                                    if (model.generationCapabilities.supportsReasoning) add("Razonamiento")
                                                }.joinToString(" · ")
                                                Text(
                                                    text = caps,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = JarvisTextTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (isModelSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(JarvisPrimary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Seleccionado",
                                                    tint = JarvisOnPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderValidationStatusBanner(
    metaName: String,
    metaId: String,
    isValidating: Boolean,
    lastValidation: com.example.jarvisai.domain.model.ProviderValidationResult?
) {
    if (isValidating) {
        Surface(
            color = JarvisAccentCyan.copy(alpha = 0.1f),
            shape = RoundedCornerShape(JarvisRadii.sm),
            border = BorderStroke(JarvisSizes.borderThin, JarvisAccentCyan.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("validation_loading_$metaId")
        ) {
            Row(
                modifier = Modifier.padding(JarvisSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(JarvisSpacing.sm)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = JarvisAccentCyan
                )
                Text(
                    text = "Verificando conexión con $metaName...",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisAccentCyan
                )
            }
        }
    } else if (lastValidation != null) {
        val (statusIcon, statusColor) = resolveStatusVisuals(lastValidation.status)
        Surface(
            color = statusColor.copy(alpha = 0.1f),
            shape = RoundedCornerShape(JarvisRadii.sm),
            border = BorderStroke(JarvisSizes.borderThin, statusColor.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("validation_result_$metaId")
        ) {
            Column(
                modifier = Modifier.padding(JarvisSpacing.md),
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
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lastValidation.status.displayLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColor
                        )
                    }
                    if (lastValidation.httpCode != null) {
                        Text(
                            text = "HTTP ${lastValidation.httpCode}",
                            fontFamily = JarvisMonoFont,
                            fontSize = 10.sp,
                            color = statusColor.copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = lastValidation.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextPrimary
                )
                if (lastValidation.availableModels.isNotEmpty()) {
                    Text(
                        text = "${lastValidation.availableModels.size} modelos accesibles en tu cuenta",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisAccentGreen
                    )
                }
            }
        }
    }
}
